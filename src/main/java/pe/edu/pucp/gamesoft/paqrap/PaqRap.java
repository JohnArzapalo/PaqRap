package pe.edu.pucp.gamesoft.paqrap;

/**
 * PaqRap - planificador y simulador de rutas de reparto.
 * 1INF54 Proyecto de Diseño y Desarrollo de Software (PUCP), equipo Eq5E.
 *
 * La solución integrada se inicia con ServidorWeb (exec.mainClass del pom.xml);
 * la demostración de los algoritmos, con Main.
 *
 * @author Jose
 * @author John
 * @author Kevin
 * @author Miguel
 */
public class PaqRap {

    /** Integrantes del equipo Eq5E. */
    static final String[] INTEGRANTES = {"Jose", "John", "Kevin", "Miguel"};

    public static void main(String[] args) {
        System.out.println("PaqRap - equipo Eq5E: " + String.join(", ", INTEGRANTES));
        System.out.println("Solución integrada: ServidorWeb. Demostración de los algoritmos: Main.");
    }
}
