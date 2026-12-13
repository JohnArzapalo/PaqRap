package pe.edu.pucp.gamesoft.paqrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Uso de la flota (revisión del profesor del 6 y 9-dic): con la flota de 144 unidades no
 * deben quedar unidades sin moverse mientras otras cargan pedidos que esperan su turno.
 *  - Alimentación escalonada: cada unidad come 1 h dentro de su turno, de 1 a 6 h después
 *    del cambio (07, 15 y 23 h), según su número; nunca se detiene toda la flota a la vez.
 *  - Costo de espera: cada producto suma S/ por hora hasta su entrega (plan.costo_espera_hora),
 *    así entregar antes con otra unidad libre pesa en S (nunca en H).
 *  - Pieza por uso de flota: si conviene, una moto o una bicicleta lleva una pieza del pedido.
 */
class UsoDeFlotaTest {

    @AfterEach
    void limpiar() {
        Contexto.restablecer();
    }

    @Test
    void cadaUnidadComeEnSuPropiaHoraDentroDelTurno() {
        assertEquals(1, Contexto.desfaseComida("TA01"), 1e-12);
        assertEquals(6, Contexto.desfaseComida("TM06"), 1e-12);
        assertEquals(1, Contexto.desfaseComida("TB07"), 1e-12, "se repite cada 6 unidades");
        assertEquals(4, Contexto.desfaseComida("TB64"), 1e-12);
        Set<Double> horas = new HashSet<>();
        for (int i = 1; i <= 12; i++) {
            double d = Contexto.desfaseComida(String.format("TA%02d", i));
            assertTrue(d >= 1 && d <= 6, "al menos 1 h libre antes y después del cambio de turno");
            horas.add(d);
        }
        assertEquals(6, horas.size(), "seis horas distintas: la flota no se detiene entera");
    }

    @Test
    void laAlimentacionSeSumaEnLaHoraDeCadaUnidad() {
        // Desfase 1: come a las 08, 16 y 00 h. Una actividad de 07:00 a 09:00 termina a las 10:00.
        assertEquals(10, Contexto.finConAlimentacion(7, 2, 1), 1e-12);
        // Desfase 6: come a las 13 h; la misma actividad no la cruza.
        assertEquals(9, Contexto.finConAlimentacion(7, 2, 6), 1e-12);
        // Sin desfase explícito se usa la hora común de antes (03, 11 y 19 h).
        assertEquals(Contexto.finConAlimentacion(10, 2, 4), Contexto.finConAlimentacion(10, 2), 1e-12);
        assertEquals(13, Contexto.finConAlimentacion(10, 2), 1e-12, "cruza las 11 h");
        // Día siguiente: desfase 1 a las 24 h (00 h).
        assertEquals(26, Contexto.finConAlimentacion(23, 2, 1), 1e-12);
    }

    @Test
    void elCostoDeEsperaSumaProductosPorHorasHastaLaEntrega() {
        Pedido p = new Pedido("A", 40, 14, 6, 36);
        RutaAlg r = new RutaAlg();
        r.unidad = new UnidadTransporte("TM01", TipoUnidad.MOTO);
        r.paradas.add(ParadaAlg.entrega(p));

        Contexto cx = Contexto.actual();
        cx.conEstado = true;
        cx.costoEsperaHora = 0;
        Compartido.EvalRuta sin = Compartido.evaluarRuta(r);
        cx.costoEsperaHora = 3;
        Compartido.EvalRuta con = Compartido.evaluarRuta(r);

        assertTrue(sin.esperaProductoH > 0);
        assertEquals(6 * sin.llegada[0], sin.esperaProductoH, 1e-9, "productos × horas hasta la llegada");
        assertEquals(sin.costo + 3 * sin.esperaProductoH, con.costo, 1e-9);
        assertEquals(sin.km, con.km, 1e-12, "la ruta no cambia: solo su costo");
        assertEquals(sin.tarde, con.tarde, "el costo de espera nunca toca H");
    }

    @Test
    void sinEstadoNoHayCostoDeEspera() {
        Pedido p = new Pedido("A", 40, 14, 6, 36);
        RutaAlg r = new RutaAlg();
        r.unidad = new UnidadTransporte("TM01", TipoUnidad.MOTO);
        r.paradas.add(ParadaAlg.entrega(p));
        Contexto cx = Contexto.actual();
        cx.costoEsperaHora = 0;
        double base = Compartido.evaluarRuta(r).costo;
        cx.costoEsperaHora = 3;
        assertEquals(base, Compartido.evaluarRuta(r).costo, 1e-12, "el experimento sin estado queda igual");
    }

    /** El auto ya va lejos con 24 productos; llega un pedido de 12 que no cabe en una moto. Sin costo de
     *  espera va entero detrás del viaje del auto; con costo de espera la moto libre lleva 8 ya y queda el resto. */
    @Test
    void conCostoDeEsperaUnaMotoLibreLlevaUnaPiezaDelPedido() {
        for (double w : new double[]{0, 3}) {
            Contexto.restablecer();
            Contexto cx = Contexto.actual();
            cx.conEstado = true;
            cx.costoEsperaHora = w;
            RutaAlg auto = new RutaAlg();
            auto.unidad = new UnidadTransporte("TA01", TipoUnidad.AUTO);
            auto.paradas.add(ParadaAlg.entrega(new Pedido("LEJOS", 68, 48, 24, 36)));
            RutaAlg moto = new RutaAlg();
            moto.unidad = new UnidadTransporte("TM01", TipoUnidad.MOTO);
            Solucion s = new Solucion();
            s.rutas.add(auto);
            s.rutas.add(moto);
            Pedido p = new Pedido("N", 33, 20, 12, 36);
            OperadoresVecindario.Pieza pieza = OperadoresVecindario.mejorPieza(s, s.rutas, p);
            assertEquals(0, pieza.posicion.deltaTarde, "nunca a costa de un producto tarde");
            if (w == 0) {
                assertEquals(null, pieza.resto, "sin costo de espera va entero");
                assertEquals("TA01", pieza.posicion.ruta.unidad.codigo);
            } else {
                assertEquals("TM01", pieza.posicion.ruta.unidad.codigo, "la moto libre lleva una pieza");
                assertEquals(4, pieza.resto.cantidad, "8 en la moto y 4 quedan para la siguiente inserción");
            }
        }
    }
}
