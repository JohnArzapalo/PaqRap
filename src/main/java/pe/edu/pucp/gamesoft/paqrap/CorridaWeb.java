package pe.edu.pucp.gamesoft.paqrap;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Una corrida de un escenario lanzada desde el visualizador web.
 * Arma la simulación con los datos oficiales a partir de la fecha elegida, la
 * corre en su propio hilo (ServicioSimulacion) y le da al servidor el estado
 * en JSON. Planifica con Búsqueda Tabú, el algoritmo elegido.
 *
 * Escenarios:
 *  - SIM_5D: 5 días a ritmo escalado (por defecto, 5 días en 60 min reales; también 30).
 *  - COLAPSO: hasta el primer pedido tarde (tope de sim.horizonte_max_dias días).
 *  - DIA_A_DIA: reloj real; además de los pedidos del archivo, admite pedidos
 *    registrados desde el visualizador.
 * En los tres, la corrida termina al primer colapso (definición del profesor).
 */
final class CorridaWeb {

    final Simulador.Escenario escenario;
    /** Fecha y hora simuladas de inicio. */
    final LocalDateTime inicio;
    /** La misma fecha en milisegundos del navegador que la pidió (las fechas se muestran en su zona horaria). */
    final long inicioMs;
    final long inicioRealMs = System.currentTimeMillis();
    /** Minutos simulados por minuto real. */
    final double factor;
    final int autos, motos, bicicletas;
    private final ServicioSimulacion servicio;
    /** Clave del operador: solo la recibe el dispositivo que inició la corrida. Los demás son espectadores. */
    private final String claveOperador = java.util.UUID.randomUUID().toString();
    private volatile long finRealMs = 0;
    private int pedidosRegistrados = 0;

    private CorridaWeb(Simulador.Escenario escenario, LocalDateTime inicio, long inicioMs, double factor,
                       int autos, int motos, int bicicletas, ServicioSimulacion servicio) {
        this.escenario = escenario;
        this.inicio = inicio;
        this.inicioMs = inicioMs;
        this.factor = factor;
        this.autos = autos;
        this.motos = motos;
        this.bicicletas = bicicletas;
        this.servicio = servicio;
    }

    /** Horizonte (min) de cada escenario. */
    static double horizonteMin(Simulador.Escenario esc) {
        switch (esc) {
            case SIM_5D: return 5 * 1440;
            case DIA_A_DIA: return Parametros.decimal("web.diaadia_dias", 30) * 1440;
            default: return Parametros.decimal("sim.horizonte_max_dias", 30) * 1440;
        }
    }

    /** Flota con códigos como los del profesor: TA01.., TM01.., TB01... */
    static List<UnidadTransporte> flota(int autos, int motos, int bicicletas) {
        List<UnidadTransporte> f = new ArrayList<>();
        for (int i = 1; i <= autos; i++) f.add(new UnidadTransporte(String.format("TA%02d", i), TipoUnidad.AUTO));
        for (int i = 1; i <= motos; i++) f.add(new UnidadTransporte(String.format("TM%02d", i), TipoUnidad.MOTO));
        for (int i = 1; i <= bicicletas; i++) f.add(new UnidadTransporte(String.format("TB%02d", i), TipoUnidad.BICICLETA));
        return f;
    }

    /**
     * Presupuesto de los planes calculados con adelanto: una fracción del adelanto en
     * tiempo real, nunca menos que Ta ni más que el tope. La otra parte queda de margen: copiar y
     * proyectar el estado, una PC más lenta y más pedidos cerca del colapso (el tiempo crece con
     * la demanda). Con 5 días en 60 min, el adelanto dura 15 s y Tabú usa 7.5 s; en 30 min, 3.75 s.
     */
    static long taBloqueMs(long taMs, double adelantoRealMs, double fraccion, long topeMs) {
        return Math.max(taMs, Math.min(topeMs, (long) (fraccion * adelantoRealMs)));
    }

    /** Arma la simulación con los datos oficiales desde "inicio" y la arranca en su hilo. */
    static CorridaWeb iniciar(Simulador.Escenario esc, LocalDateTime inicio, long inicioMs, double factor,
                              int autos, int motos, int bicicletas) throws IOException {
        if (esc == Simulador.Escenario.EXPERIMENTO) throw new IllegalArgumentException("Escenario no disponible en la web");
        if (factor <= 0) throw new IllegalArgumentException("El ritmo debe ser positivo");
        if (autos + motos + bicicletas == 0) throw new IllegalArgumentException("La flota está vacía");
        Simulador.Config cfg = new Simulador.Config();
        cfg.escenario = esc;
        cfg.inicioMin = (inicio.getDayOfMonth() - 1) * 1440.0 + inicio.getHour() * 60 + inicio.getMinute();
        cfg.horizonteMin = horizonteMin(esc);
        cfg.detenerEnColapso = true;
        cfg.reloj = Reloj.escalado(factor);
        // Planificación por bloques con adelanto, en otro hilo, para que el reloj
        // no se detenga a esperar al planificador. El planificador debe terminar dentro del
        // adelanto en tiempo real (Ta < adelanto: si no, el bloque llega tarde y el reloj espera).
        cfg.bloqueMin = Parametros.decimal("bloque.min", 60);
        cfg.adelantoEnParalelo = true;
        cfg.regresoSinTareas = true;   // Las unidades sin tareas vuelven a un almacén con stock
        if (esc == Simulador.Escenario.DIA_A_DIA) {
            // Operación día a día (SI-47; prueba del profesor del 17-dic): cada pedido registrado replanifica al
            // llegar (no espera al bloque siguiente), sale primero toda la flota libre y, si un pedido urgente no
            // tiene unidad libre a tiempo, una unidad en ruta le entrega los productos que lleva para uno holgado.
            cfg.urgenteMin = Parametros.decimal("diaadia.urgente_min", 2400);
            cfg.penalidadRecargaProducto = Parametros.decimal("diaadia.penalidad_recarga_producto", 200);
            cfg.intercambioABordo = !"no".equalsIgnoreCase(Parametros.texto("diaadia.intercambio_a_bordo", "si"));
        }
        double adelantoRealMs = cfg.adelantoMin / factor * 60_000;
        if (cfg.bloqueMin > 0 && cfg.taMs >= adelantoRealMs)
            throw new IllegalArgumentException(String.format(java.util.Locale.US,
                    "Con este ritmo el adelanto dura %.0f ms reales y el planificador necesita %d ms (Ta): elija un ritmo menor",
                    adelantoRealMs, cfg.taMs));
        cfg.factorReloj = factor;
        cfg.taBloqueMs = taBloqueMs(cfg.taMs, adelantoRealMs, Parametros.decimal("bloque.fraccion_ta", 0.5),
                Parametros.entero("bloque.ta_max_ms", 10_000));
        // Los pedidos se leen por partes, línea a línea, hasta el bloque siguiente;
        // los bloqueos y mantenimientos (conocidos de antemano) se cargan por mes, como antes.
        // El día a día puede empezar sin archivo de ventas: los pedidos los registra el operador.
        boolean exigirVentas = esc != Simulador.Escenario.DIA_A_DIA;
        DatosOficiales datos = DatosOficiales.cargar(YearMonth.from(inicio), cfg.inicioMin, cfg.horizonteMin, false, exigirVentas);
        cfg.mapa = new MapaVial(datos.bloqueos);
        cfg.mantenimientos = datos.mantenimientos;
        FuentePedidos pedidos = new LectorVentasIncremental(YearMonth.from(inicio), cfg.inicioMin,
                cfg.inicioMin + cfg.horizonteMin, exigirVentas);
        ServicioSimulacion servicio = new ServicioSimulacion(pedidos, flota(autos, motos, bicicletas),
                Planificador.tabu((int) Parametros.entero("tabu.duracion", 8)), cfg);
        CorridaWeb c = new CorridaWeb(esc, inicio, inicioMs, factor, autos, motos, bicicletas, servicio);
        servicio.iniciar();
        return c;
    }

    boolean enCurso() {
        return servicio.enCurso();
    }

    String claveOperador() {
        return claveOperador;
    }

    /** true si la clave es la del dispositivo que inició la corrida. */
    boolean esOperador(String clave) {
        return clave != null && claveOperador.equals(clave.trim());
    }

    /** EN_EJECUCION, COLAPSO, FINALIZADA (horizonte cumplido o detenida) o ERROR. */
    String estadoCorrida() {
        if (servicio.enCurso()) return "EN_EJECUCION";
        if (finRealMs == 0) finRealMs = System.currentTimeMillis();
        if (servicio.error() != null) return "ERROR";
        Simulador.Resultado r = servicio.resultado();
        return r != null && !r.censurada ? "COLAPSO" : "FINALIZADA";
    }

    /** Datos de la corrida (no de la simulación) para el visualizador. */
    String corridaJson() {
        String estado = estadoCorrida();
        EscritorJson j = new EscritorJson().abrirObjeto(null).valor("escenario", escenario.name())
                .valor("estado", estado).valor("inicio", inicio.toString()).valor("inicio_ms", inicioMs)
                .valor("inicio_real_ms", inicioRealMs).valor("fin_real_ms", finRealMs).valor("factor", factor)
                .valor("autos", autos).valor("motos", motos).valor("bicicletas", bicicletas)
                .valor("algoritmo", "Búsqueda Tabú");
        if (servicio.error() != null) j.valor("error", String.valueOf(servicio.error()));
        return j.cerrarObjeto().toString();
    }

    /** {"corrida": {...}, "estado": instantánea de la simulación}. */
    String estadoJson() {
        return estadoJson(null);
    }

    /** Instantánea para un dispositivo: «operador» dice si su clave es la del que inició la corrida. */
    String estadoJson(String clave) {
        return "{\"operador\":" + esOperador(clave) + ",\"corrida\":" + corridaJson() + ",\"estado\":" + servicio.instantanea() + "}";
    }

    String eventosJson(int desde) {
        return servicio.eventos(desde);
    }

    String historialJson(String id) {
        return servicio.historial(id);
    }

    String bloquesJson() {
        return servicio.bloques();
    }

    String reporteJson() {
        return servicio.reporte();
    }

    void finalizar() {
        servicio.detener();
    }

    void registrarAveria(String unidad, int tipo) {
        servicio.registrarAveria(unidad, tipo);
    }

    void cambiarVelocidad(TipoUnidad tipo, double kmPorHora) {
        servicio.cambiarVelocidad(tipo, kmPorHora);
    }

    /** Pedido nuevo en la operación día a día: llega en el instante actual. Devuelve su id. */
    synchronized String registrarPedido(String cliente, int x, int y, int cantidad, int plazoHoras) {
        if (escenario != Simulador.Escenario.DIA_A_DIA)
            throw new IllegalArgumentException("Solo la operación día a día admite pedidos nuevos");
        if (x < 0 || x >= MapaVial.ANCHO || y < 0 || y >= MapaVial.ALTO)   // ANCHO y ALTO cuentan nodos (71 × 51)
            throw new IllegalArgumentException("Destino fuera del mapa");
        if (cantidad < 1) throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
        if (plazoHoras < 1) throw new IllegalArgumentException("Plazo inválido");
        String id = (cliente == null || cliente.isBlank() ? "web" : cliente.trim()) + "-R" + (++pedidosRegistrados);
        // Más de 24 productos: en partes de hasta 24, como el archivo y la carga masiva (SI-47). Antes iba
        // como una sola entrega, que no cabía en ninguna unidad, y el reparto encadenaba viajes de los autos.
        int max = LectorPedidos.MAX_PAQUETES_POR_ENTREGA, partes = (cantidad + max - 1) / max, restante = cantidad;
        for (int k = 1; k <= partes; k++) {
            int q = Math.min(restante, max);
            restante -= q;
            servicio.registrarPedido(new Pedido(partes > 1 ? id + "-" + k : id, id, x, y, q, plazoHoras, 0));
        }
        return id;
    }

    /**
     * Carga masiva de la operación día a día: cada línea con el formato del profesor
     * (##d##h##m:x,y,cliente,cantidad,plazo) se registra en SU fecha y hora: ##d es el día del mes en curso de
     * la operación. Las líneas con hora ya pasada, fecha inválida, destino fuera del mapa o formato inválido
     * se rechazan con su motivo. Devuelve {"aceptados": [...], "rechazados": [...]}.
     */
    synchronized String registrarLote(String texto) {
        if (escenario != Simulador.Escenario.DIA_A_DIA)
            throw new IllegalArgumentException("Solo la operación día a día admite pedidos nuevos");
        double ahora = servicio.minutoDelReloj();
        // Los minutos de la corrida se cuentan desde el día 1 a las 00:00 del mes de inicio
        LocalDateTime base = inicio.toLocalDate().withDayOfMonth(1).atStartOfDay();
        YearMonth mes = YearMonth.from(base.plusSeconds(Math.round(ahora * 60)));
        double inicioMes = java.time.Duration.between(base, mes.atDay(1).atStartOfDay()).toMinutes();
        EscritorJson acept = new EscritorJson().abrirArreglo(null), rech = new EscritorJson().abrirArreglo(null);
        String[] lineas = texto.split("\\r?\\n");
        for (int n = 1; n <= lineas.length; n++) {
            String linea = lineas[n - 1].trim();
            if (linea.isEmpty()) continue;
            LectorPedidos.Registro r = LectorPedidos.leerLinea(linea, n);
            String motivo = r == null ? "Formato inválido (##d##h##m:x,y,cliente,cantidad,plazo)"
                    : !lineaValida(linea, mes) ? "Fecha u hora inválida para " + mes
                    : r.x < 0 || r.x >= MapaVial.ANCHO || r.y < 0 || r.y >= MapaVial.ALTO ? "Destino fuera del mapa"
                    : r.cantidad < 1 ? "La cantidad debe ser mayor que cero" : r.hl < 1 ? "Plazo inválido" : null;
            double minuto = r == null ? 0 : inicioMes + r.llegadaHoras * 60;
            if (motivo == null && minuto < ahora - 1e-9) motivo = "Hora anterior a la actual de la operación";
            if (motivo != null) {
                rech.abrirObjeto(null).valor("linea", n).valor("texto", linea).valor("motivo", motivo).cerrarObjeto();
                continue;
            }
            String id = r.cliente + "-R" + (++pedidosRegistrados);
            List<Pedido> partes = LectorPedidos.entregas(r, minuto / 60.0);   // más de 24 productos: en partes, como el archivo
            for (int k = 0; k < partes.size(); k++) {
                Pedido p = partes.get(k);
                p.idOriginal = id;
                p.id = id + (partes.size() > 1 ? "-" + (k + 1) : "");
                servicio.programarPedido(p);
            }
            acept.abrirObjeto(null).valor("linea", n).valor("id", id).valor("x", r.x).valor("y", r.y).valor("cantidad", r.cantidad)
                 .valor("plazo", r.hl).valor("registro_min", minuto).valor("limite_min", minuto + r.hl * 60).valor("ahora_min", ahora).cerrarObjeto();
        }
        return "{\"aceptados\":" + acept.cerrarArreglo() + ",\"rechazados\":" + rech.cerrarArreglo() + "}";
    }

    /** Día, hora y minuto de la línea dentro de rango para el mes. */
    private static boolean lineaValida(String linea, YearMonth mes) {
        int d = Integer.parseInt(linea.substring(0, linea.indexOf('d'))), h = Integer.parseInt(linea.substring(linea.indexOf('d') + 1, linea.indexOf('h'))),
                m = Integer.parseInt(linea.substring(linea.indexOf('h') + 1, linea.indexOf('m')));
        return d >= 1 && d <= mes.lengthOfMonth() && h <= 23 && m <= 59;
    }

    double minutoActual() {
        return servicio.minutoDelReloj();   // el minuto del reloj (el último evento procesado puede ir atrás)
    }
}
