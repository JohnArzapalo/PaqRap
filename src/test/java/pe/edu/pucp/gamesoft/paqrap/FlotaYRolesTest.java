package pe.edu.pucp.gamesoft.paqrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Flota del juego de datos vigente (28 autos, 52 motos y 64 bicicletas), corridas sin datos precargados
 * y roles: solo el dispositivo que inicia una corrida es su operador.
 */
class FlotaYRolesTest {

    /** Mes sin archivos oficiales: la corrida depende solo de lo que se cargue. */
    private static final LocalDateTime SIN_DATOS = LocalDateTime.of(2031, 3, 2, 8, 0);

    @TempDir
    Path tmp;
    private Path carpetaAntes, archivoAntes;

    @BeforeEach
    void usarCarpetasTemporales() {
        carpetaAntes = ArchivosCargados.carpeta;
        archivoAntes = ParametrosSistema.archivo;
        ArchivosCargados.carpeta = tmp.resolve("datos_cargados");
        ParametrosSistema.archivo = tmp.resolve("sistema.properties");
        ParametrosSistema.recargar();
    }

    @AfterEach
    void restaurar() {
        ArchivosCargados.carpeta = carpetaAntes;
        ParametrosSistema.archivo = archivoAntes;
        ParametrosSistema.recargar();
        Contexto.restablecer();
    }

    @Test
    void laFlotaPorDefectoEsLaDelJuegoDeDatosVigente() {
        ParametrosSistema p = ParametrosSistema.vigentes();
        assertEquals(28, p.autos);
        assertEquals(52, p.motos);
        assertEquals(64, p.bicicletas);
        assertEquals(28 * 24 + 52 * 8 + 64 * 4, 1344, "capacidad total del correo del profesor");
    }

    @Test
    void seAceptanHasta99UnidadesPorTipo() throws IOException {
        ParametrosSistema p = ParametrosSistema.actualizar(Map.of("autos", "28", "motos", "52", "bicicletas", "64"));
        assertEquals(64, p.bicicletas);
        p = ParametrosSistema.actualizar(Map.of("motos", "99"));
        assertEquals(99, p.motos);
        assertThrows(IllegalArgumentException.class, () -> ParametrosSistema.actualizar(Map.of("bicicletas", "100")));
        assertEquals(64, ParametrosSistema.vigentes().bicicletas, "un cambio inválido no se guarda");
    }

    @Test
    void elMantenimientoAceptaLasUnidadesDeLaFlotaNueva() throws IOException {
        Path f = tmp.resolve("mant.txt");
        Files.writeString(f, "20260901:TA28\n20260902:TM52\n20260903:TB64\n");
        ValidadorEntradas.Informe inf = ValidadorEntradas.validarMantenimiento(f.toString());
        assertTrue(inf.errores.isEmpty(), "sin errores: " + inf.errores);
        assertEquals(3, inf.validas);
        assertTrue(inf.avisos.isEmpty(), "todas están en la flota vigente");

        // Una unidad fuera de la flota configurada solo se avisa; un código inválido es error
        Files.writeString(f, "20260901:TB70\n20260902:TX01\n20260903:TA00\n");
        inf = ValidadorEntradas.validarMantenimiento(f.toString());
        assertEquals(1, inf.validas);
        assertEquals(2, inf.errores.size());
        assertEquals(1, inf.avisos.size());
    }

    @Test
    void sinVentasCargadasLaSimulacionPideCargarlas() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> CorridaWeb.iniciar(Simulador.Escenario.SIM_5D, SIN_DATOS, 0, 600, 28, 52, 64));
        assertTrue(e.getMessage().contains("Carga de archivos"), e.getMessage());
    }

    @Test
    void elDiaADiaArrancaSinArchivoDeVentas() throws IOException {
        CorridaWeb c = CorridaWeb.iniciar(Simulador.Escenario.DIA_A_DIA, SIN_DATOS, 0, 1, 28, 52, 64);
        try {
            assertTrue(c.enCurso());
            String id = c.registrarPedido("c1", 10, 20, 5, 8);
            assertTrue(id.contains("c1"), id);
        } finally {
            c.finalizar();
        }
    }

    @Test
    void soloElQueIniciaLaCorridaEsOperador() throws IOException {
        Files.createDirectories(ArchivosCargados.carpeta);
        CorridaWeb a = CorridaWeb.iniciar(Simulador.Escenario.DIA_A_DIA, SIN_DATOS, 0, 1, 2, 2, 2);
        CorridaWeb b = CorridaWeb.iniciar(Simulador.Escenario.DIA_A_DIA, SIN_DATOS, 0, 1, 2, 2, 2);
        try {
            assertTrue(a.esOperador(a.claveOperador()));
            assertFalse(a.esOperador(null), "sin clave: espectador");
            assertFalse(a.esOperador(""), "clave vacía: espectador");
            assertFalse(a.esOperador(b.claveOperador()), "la clave de otra corrida no sirve");
            assertNotEquals(a.claveOperador(), b.claveOperador());
            assertTrue(a.estadoJson(a.claveOperador()).startsWith("{\"operador\":true"));
            assertTrue(a.estadoJson("otra").startsWith("{\"operador\":false"));
        } finally {
            a.finalizar();
            b.finalizar();
        }
    }
}
