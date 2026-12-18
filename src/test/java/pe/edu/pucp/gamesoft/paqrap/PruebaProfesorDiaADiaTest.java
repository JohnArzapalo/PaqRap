package pe.edu.pucp.gamesoft.paqrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Prueba del escenario día a día del profesor (17-dic-2026), SI-47. Flota por defecto (28 autos, 52 motos y
 * 64 bicicletas), bloqueo de (23,17) a (50,17) todo el día, primera ronda de 16 pedidos de 90 productos con
 * plazo de 36 h en la esquina noreste y, 20 min después, segunda ronda de 16 pedidos de 70 productos con plazo
 * de 4 h en la esquina noroeste. Se espera que:
 *  - la primera ronda despache toda la flota (1 440 productos para 1 344 de capacidad);
 *  - la segunda obligue a replanificar: unidades en ruta entregan a los urgentes los productos que llevaban
 *    para los de 36 h (intercambio a bordo), y
 *  - no haya colapso ni recargas vacías en almacenes intermedios.
 */
class PruebaProfesorDiaADiaTest {

    @AfterEach
    void limpiar() {
        Contexto.restablecer();
    }

    /** Las entregas de un pedido registrado como en la web: partes de hasta 24 productos. */
    private static List<Pedido> pedido(String id, int x, int y, int cantidad, int plazo, double minuto) {
        LectorPedidos.Registro r = LectorPedidos.leerLinea(String.format("01d00h00m:%d,%d,%s,%d,%d", x, y, "c0", cantidad, plazo), 1);
        List<Pedido> partes = LectorPedidos.entregas(r, minuto / 60.0);
        for (int k = 0; k < partes.size(); k++) {
            partes.get(k).idOriginal = id;
            partes.get(k).id = id + "-" + (k + 1);
        }
        return partes;
    }

    static List<Pedido> pedidosDelProfesor(double minutoRonda2) {
        List<Pedido> ps = new ArrayList<>();
        int k = 0;
        for (int y : new int[]{49, 47})
            for (int x = 69; x >= 62; x--, k++) ps.addAll(pedido("R1-" + x + "_" + y, x, y, 90, 36, k / 3.0));
        k = 0;
        for (int y : new int[]{49, 47})
            for (int x = 1; x <= 8; x++, k++) ps.addAll(pedido("R2-" + x + "_" + y, x, y, 70, 4, minutoRonda2 + k / 3.0));
        return ps;
    }

    static Simulador.Config configDiaADia() {
        Simulador.Config c = SimuladorTest.config(60);
        c.escenario = Simulador.Escenario.DIA_A_DIA;
        c.horizonteMin = 600;
        c.bloqueMin = 60;
        c.adelantoMin = 30;
        c.regresoSinTareas = true;
        c.urgenteMin = 2400;
        c.penalidadRecargaProducto = 200;
        c.intercambioABordo = true;
        int[] nodos = new int[50 - 23 + 1];
        for (int x = 23; x <= 50; x++) nodos[x - 23] = MapaVial.nodo(x, 17);
        c.mapa = new MapaVial(List.of(new MapaVial.Bloqueo(0, 1000, nodos)));
        c.reglaDestino = Contexto.ReglaDestino.NO_EVALUABLE;
        return c;
    }

    @Test
    void laPruebaDelProfesorDespachaTodaLaFlotaYRedirigeSinColapsar() {
        double ronda2 = 20;
        Simulador.Resultado r = Simulador.crear(pedidosDelProfesor(ronda2), CorridaWeb.flota(28, 52, 64),
                Planificador.tabu(8), configDiaADia()).ejecutar();

        Set<String> cargaronAntes = new HashSet<>();
        int recargasVacias = 0;
        for (Simulador.Evt e : r.registro) {
            if (e.tipo != Simulador.Evt.T.RECARGA) continue;
            boolean vacia = e.detalle.endsWith(" carga 0");
            if (!vacia && e.min < ronda2) cargaronAntes.add(e.unidad);
            if (vacia && !e.detalle.startsWith(Compartido.ALMACEN_CENTRAL.codigo)) recargasVacias++;
        }
        long intercambios = r.registro.stream().filter(e -> e.detalle != null && e.detalle.startsWith("intercambio a bordo")).count();
        System.out.printf("unidades cargadas antes de la ronda 2: %d/144; intercambios: %d; recargas vacías en intermedios: %d;"
                        + " colapso: %s %s; en plazo %d/%d%n", cargaronAntes.size(), intercambios, recargasVacias,
                !r.censurada, r.pedidoColapso, r.pedidosEnPlazo, r.pedidosLlegados);

        assertEquals(144, cargaronAntes.size(), "toda la flota sale con la primera ronda");
        assertTrue(intercambios > 0, "la segunda ronda redirige unidades en ruta");
        assertEquals(0, recargasVacias, "ninguna unidad entra a un almacén intermedio sin cargar");
        assertTrue(r.censurada, "sin colapso: " + r.pedidoColapso + " " + r.causaColapso);
    }
}
