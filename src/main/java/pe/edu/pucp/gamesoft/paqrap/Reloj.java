package pe.edu.pucp.gamesoft.paqrap;

/**
 * Ritmo de la simulación respecto del tiempo real.
 *  - sinEspera: EXPERIMENTO y COLAPSO (lo más rápido posible).
 *  - escalado: SIM_5D (p. ej., 5 días simulados en unos 30 min reales).
 *  - real: DIA_A_DIA (1 minuto simulado = 1 minuto real).
 * El simulador llama a esperarHasta antes de procesar cada instante simulado.
 * La espera se puede INTERRUMPIR: si llega un evento externo (una
 * avería registrada desde el visualizador), el hilo de la simulación se
 * interrumpe, esperarHasta devuelve false y ahora() da el minuto simulado que
 * corresponde al tiempo real transcurrido.
 *
 * PAUSA: mientras el hilo de la simulación espera al planificador
 * (una replanificación en el instante, con Ta = 2 s), el tiempo simulado no debe
 * avanzar. pausa(ms) descuenta ese tiempo real: el reloj escalado corre su origen
 * real, así que al seguir no «salta» ms × factor minutos para alcanzar al reloj real.
 *
 * RALENTIZAR: en vez de detenerse, el reloj puede ir más lento en un tramo de minutos simulados
 * [desde, hasta], que dura entonces msReales milisegundos reales. Así el planificador gana tiempo real
 * sin que el reloj se detenga ni salte: las unidades se siguen moviendo, más despacio.
 */
interface Reloj {

    /** Espera hasta el minuto simulado indicado; devuelve false si la espera se interrumpió. */
    boolean esperarHasta(double minutoSimulado);

    /** Minuto simulado que corresponde al instante real actual (sin espera: el objetivo). */
    default double ahora(double minutoObjetivo) {
        return minutoObjetivo;
    }

    /** La simulación estuvo detenida ms milisegundos reales: no cuentan como tiempo simulado.
     *  Sin espera (experimento) no hace nada. */
    default void pausa(long ms) {
    }

    /** El tramo simulado [desde, hasta] dura al menos msReales milisegundos reales (si a su ritmo duraría menos).
     *  Sin espera (experimento) no hace nada. */
    default void ralentizar(double desde, double hasta, long msReales) {
    }

    /** Minutos simulados por minuto real en este momento (0 = sin espera); menor dentro de un tramo ralentizado. */
    default double ritmo() {
        return 0;
    }

    static Reloj sinEspera() {
        return t -> true;
    }

    /** Ritmo fijo: factor minutos simulados por minuto real, a partir del primer instante recibido. */
    static Reloj escalado(double factor) {
        return new Reloj() {
            private double inicioSim = Double.NaN;
            private long inicioReal;
            // Tramo ralentizado: [a, b] simulado dura extraMs más de lo normal (extra repartido en el tramo)
            private double a = Double.NaN, b = Double.NaN;
            private double extraMs;

            /** Milisegundos reales en que se alcanza el minuto simulado t. */
            private double objetivo(double t) {
                double base = inicioReal + (t - inicioSim) / factor * 60_000;
                if (Double.isNaN(a) || t <= a) return base;
                return base + extraMs * Math.min(1, (t - a) / (b - a));
            }

            /** Al pasar el tramo, su tiempo extra queda en el origen real (como una pausa). */
            private void cerrarTramo(double t) {
                if (!Double.isNaN(a) && t >= b) {
                    inicioReal += (long) extraMs;
                    a = b = Double.NaN;
                    extraMs = 0;
                }
            }

            @Override
            public synchronized void ralentizar(double desde, double hasta, long msReales) {
                if (Double.isNaN(inicioSim) || hasta <= desde) return;
                cerrarTramo(desde);
                if (!Double.isNaN(a)) {   // ya hay un tramo: se cierra en desde y el nuevo empieza ahí
                    inicioReal += (long) (extraMs * Math.min(1, (desde - a) / (b - a)));
                    a = b = Double.NaN;
                    extraMs = 0;
                }
                double normal = (hasta - desde) / factor * 60_000;
                if (msReales <= normal) return;
                a = desde;
                b = hasta;
                extraMs = msReales - normal;
            }

            @Override
            public boolean esperarHasta(double t) {
                if (Double.isNaN(inicioSim)) {
                    inicioSim = t;
                    inicioReal = System.currentTimeMillis();
                    return true;
                }
                long objetivo;
                synchronized (this) {
                    objetivo = (long) objetivo(t);
                }
                long espera = objetivo - System.currentTimeMillis();
                if (espera > 0) {
                    try {
                        Thread.sleep(espera);
                    } catch (InterruptedException e) {
                        return false;   // evento externo: el simulador lo atiende en ahora()
                    }
                }
                synchronized (this) {
                    cerrarTramo(t);
                }
                return true;
            }

            @Override
            public synchronized double ahora(double minutoObjetivo) {
                if (Double.isNaN(inicioSim)) return minutoObjetivo;
                long r = System.currentTimeMillis();
                double s = inicioSim + (r - inicioReal) * factor / 60_000.0;
                if (Double.isNaN(a) || s <= a) return s;
                double ra = objetivo(a), rb = objetivo(b);
                if (r <= rb) return a + (r - ra) / (rb - ra) * (b - a);   // dentro del tramo lento
                return inicioSim + (r - inicioReal - extraMs) * factor / 60_000.0;
            }

            @Override
            public synchronized double ritmo() {
                if (Double.isNaN(inicioSim) || Double.isNaN(a)) return factor;
                double s = ahora(inicioSim);
                if (s <= a || s >= b) return factor;
                return (b - a) / ((objetivo(b) - objetivo(a)) / 60_000.0);
            }

            @Override
            public synchronized void pausa(long ms) {
                if (!Double.isNaN(inicioSim) && ms > 0) inicioReal += ms;   // el origen real se corre lo que duró la pausa
            }
        };
    }

    static Reloj real() {
        return escalado(1.0);
    }
}
