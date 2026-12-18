# CONTEXTO.md — PaqRap (1INF54, PUCP, Eq5E)

Contexto del proyecto para cualquier persona que vaya a trabajar con él: integrantes del equipo, jefes de práctica o quien retome el código. Léelo completo antes de tocar el código. Se responde y se documenta **en español**.

## 1. Qué es el proyecto

Planificador y simulador de rutas de reparto (MD-HVRP-TW dinámico) del curso **1INF54 Proyecto de Diseño y Desarrollo de Software**, semestre 2026-2, equipo **Eq5E**.

- **Integrantes y algoritmo que defiende cada uno:**
  - Alcca y Arzapalo: **Búsqueda Tabú**.
  - Alvarado y Torres: **Algoritmo Genético Híbrido + Split**.
  - Los cuatro deben poder explicar ambos algoritmos, porque hay evaluación individual de programación.
- **Objetivo de esta fase:** construir, probar y comparar ambos algoritmos con **experimentación numérica y análisis estadístico** para **elegir el mejor**.
- El código debe ser **simple y explicable** en una defensa oral ante el JP. Se prefiere claridad sobre sofisticación.

## 2. Reglas del problema que no se negocian

Fuentes: enunciado, hoja de preguntas y respuestas (P&R) e indicaciones del profesor en clase.

- **Plazos:** normal de 36 h; priorizados de 4, 8, 12 o 18 h. **Hora límite = registro + plazo.** La hora de entrega en el cliente (1 h) no cuenta dentro del plazo.
- **Mapa:** retícula de 70 × 50 km, nodos cada 1 km, origen (0,0) abajo a la izquierda y calles de doble sentido.
- **Almacenes:**
  - Central en **(27,14)**, con inventario infinito.
  - Intermedios Nor-Oeste en **(12,38)** y Este en **(57,27)**, de 1 000 unidades cada uno, que se recargan a las 23:59:59.
  - Las unidades salen del central la primera vez y recargan en cualquier almacén con stock.
- **Flota (correo del profesor del 27-nov-2026; antes 10/15/12):**
  - 28 autos (24 paquetes, 40 km/h, S/ 8 por km).
  - 52 motos (8 paquetes, 25 km/h, S/ 6 por km).
  - 64 bicicletas (4 paquetes, 12 km/h, S/ 3 por km).
  - Capacidad total: 1 344 productos. El experimento de las etapas 26 a 30 se hizo con 10/15/12.
  - Velocidades: las del enunciado, 40/25/12 km/h (decisión del equipo; la hoja auxiliar dice 20/40/14).
- **Bloqueos:** solo planificados y **conocidos de antemano** (archivo `aaaamm.bloqueadas`). Un nodo bloqueado no se atraviesa. Solo hay polígonos abiertos.
- **Averías:** tipos 1, 2 y 3. Con trasvase, otra unidad recoge la carga en 30 min. **Las unidades son almacenes móviles.**
- **Las unidades entregan productos, no pedidos** (indicación del profesor, etapa 31, SI-28): un pedido puede repartirse entre varias unidades según su capacidad libre. Una lleva n productos y otra el resto. H se cuenta en productos.
- **Colapso logístico (definición binaria del profesor):** basta **un producto no entregado dentro de su plazo** para que la simulación termine. La definición multivariable del ISA quedó descartada.
- **Función objetivo jerárquica, igual para ambos algoritmos:**
  - Primero **H** = productos sin asignar + productos fuera de plazo.
  - Luego **S** = costo en soles, más las penalidades internas del planificador.
  - Ningún ahorro en S compensa un producto tarde.
- **Replanificar, no planificar desde cero:** se parte del plan vigente y del estado real. Se replanifica cada **Sa** (60 min) con un presupuesto **Ta** y ante eventos; en las corridas del visualizador, **por bloques de 1 h simulada planificados con 30 min de adelanto** (SI-30, etapa 33). En cada iteración se replanifican todas las unidades.
- **El planificador nunca se detiene por un pedido tarde**; el colapso lo detecta el **simulador**.
- **Experimento (indicación del profesor):**
  - Ambos algoritmos se comparan en **las mismas situaciones**: mismos pedidos, mismos bloqueos a las mismas horas, misma flota, mismos almacenes y mismos parámetros.
  - Incluye bloqueos y almacenes intermedios con stock.
  - **Es normal que algunas corridas colapsen.** El mejor algoritmo es el que tiene **menor porcentaje de corridas con colapso** sobre el total de corridas. Ese es el criterio principal de la comparación; el costo y la estabilidad solo desempatan.
- **Escenarios:**
  - **Día a día (DIA_A_DIA):** operación en tiempo real con el visualizador. Es la demostración del sistema, no se usa para el experimento.
  - **Simulación de 5 días (SIM_5D):** 5 días simulados en 30 a 60 min reales. Cada corrida termina en «colapsó» o «no colapsó» dentro de los 5 días.
  - **Hasta el colapso:** se simula hasta que colapsa (tope de 30 días). Toda corrida termina colapsando; lo que se mide es **cuánto dura**.
- **Las reglas dudosas las decide el profesor**, porque de él depende la nota. Mientras no responda, se usa un supuesto configurable anotado en `docs/preguntas_para_el_profesor.md`; cuando responda, rige su respuesta.

## 3. Estado del código (etapa 40)

- Java 21, Maven, NetBeans. Paquete `pe.edu.pucp.gamesoft.paqrap` (ruta `src/main/java/pe/edu/pucp/gamesoft/paqrap/`).
- Guía detallada de clases: `docs/guia_del_codigo.md`. Diagramas: `docs/diseno/`.
- **Resultado de la etapa 22 (datos sintéticos):** 42 de 42 corridas de SIM_5D sin colapso (`docs/configuracion_5_dias.md`). Es decir, 0 % frente a 0 %: con esas condiciones el % de colapsos todavía **no distingue** entre algoritmos (ver §5).

| | Búsqueda Tabú | Algoritmo Genético |
|---|---|---|
| Costo por pedido | S/ 171.7 | S/ 162.4 (5.4 % menos) |
| km por pedido | 28.3 | 25.9 |
| Cambios de unidad al replanificar (5 días) | ~36 | ~343 |

- **Cambios de configuración de la etapa 22:**
  - tolerancia de 10⁻⁶ min en el límite (SI-21);
  - `plan.holgura_min=60` y `plan.penalidad_holgura=200` (SI-20);
  - la ventana del tramo incluye la hora de alimentación (SI-22);
  - `red.destino_bloqueado=no_evaluable` (SI-15), pendiente de confirmar con el profesor (pregunta 11).
- **Etapa 23:** hora límite efectiva (SI-23). La holgura se mide hasta el inicio del bloqueo del destino que cubre la hora límite, y la urgencia de los pedidos usa esa hora. Hay 69 pruebas (`docs/avance_sem07.md`).
- **Etapa 24:** sin estado estático en los algoritmos (SI-19 superado). Cada ejecución es un objeto (`new BusquedaTabu(semilla)`, `new AlgoritmoGenetico(semilla)`), la velocidad cambiada en caliente es por simulación y `--hilos N` corre N simulaciones a la vez con resultados idénticos a correrlas en serie. Hay 70 pruebas.
- **Etapa 25:** situaciones por réplica (SI-24): la réplica r de cada nivel es una muestra de pedidos propia, la misma para TABU y AG (diseño pareado). Se agregaron `--cargas` para niveles a medida, el análisis del % de colapsos con McNemar exacta y `potencia.py` para proporciones pareadas. Calibración sintética: la zona útil está entre 100 % y 115 % de C_max (`docs/avance_sem07.md`). Hay 72 pruebas.
- **Etapa 26 (ensayo SINTETICO, 240 corridas):** niveles provisionales BAJA 95 %, MEDIA 105 % y ALTA 110 % (SI-25). % de colapsos: TABU 51.7 % frente a AG 57.5 %, **sin diferencia significativa** (McNemar global p = 0.26). Los desempates dan TABU por estabilidad (unos 13 cambios de unidad frente a unos 160); el costo por pedido no difiere y el AG hace de 1.4 a 1.6 % menos km en BAJA y MEDIA. **El AG excede Ta: 2 752 ms de media frente a 2 000** (`docs/avance_sem07.md`).
- **Etapa 27:** el AG revisa Ta antes de cada hijo (antes, solo al terminar la generación). Con 7 hilos pasó de 2 601 ms de media (máximo 3 823) a 2 050 ms (máximo 2 200); Tabú usa 2 003 ms. Hay 75 pruebas. El ensayo de la etapa 26 se hizo con el AG excedido y hay que repetirlo.
- **Etapa 28 (datos oficiales):** los datos del profesor están en `juego_de_datos/` (versionados; 36 meses, sin errores de validación). Se corrigieron dos errores: el `MapaVial` era compartido entre hilos (falta de memoria y posibles distancias equivocadas; ahora hay uno por corrida) y el mantenimiento ignoraba el mes (ahora solo se usan los del mes simulado). Se agregaron las **ventanas reales** (SI-26): los niveles son grupos de meses con demanda creciente. Hay 79 pruebas.
- **Resultado del experimento oficial (etapa 28, 103 pares):** % de colapsos TABU 46.6 % frente a AG 49.5 %, **sin diferencia significativa** (McNemar global p = 0.65; con 103 pares se detectarían unos 15 puntos). El tiempo hasta el colapso no difiere. El AG es de 1 a 5 % más barato por pedido en BAJA y MEDIA; Tabú es de 3 a 10 veces más estable. Con la regla acordada: AG en BAJA y MEDIA (costo) y TABU en ALTA (estabilidad). **La elección final queda para decisión del equipo** (`docs/avance_sem07.md`).
- **Etapa 29, veredicto con 3 corridas** (semillas 1000, 2000 y 3000; 309 pares; `Resultados/`): % de colapsos TABU 46.3 % frente a AG 48.2 %, **equivalentes** (GEE agrupada por tramo p = 0.46; ninguna corrida es significativa y la dirección cambia). Los desempates son estables: AG de 1.4 a 4.5 % más barato en BAJA y MEDIA; TABU de 4 a 10 veces más estable. **Falta que el equipo decida el orden costo/estabilidad.** Nueva opción `--semilla-base`; el análisis combina corridas.
- **Etapa 30, ALGORITMO ELEGIDO: Búsqueda Tabú** (decisión del equipo, SI-27). Empatan en % de colapsos y en tiempo hasta el colapso. El desempate pone la **estabilidad antes que el costo** porque el profesor pidió replanificar sin empezar de cero (la estabilidad ya estaba en la función objetivo, SI-16); porque 1-5 % de costo pesa poco frente a 4-10 veces más reasignaciones; y porque con carga alta el AG pierde su ventaja de costo. Tabú gana en los tres niveles y en las tres corridas. Material para la exposición: `docs/insumo_exposicion.md`.
- **Etapa 31, reparto por productos** (SI-28): `reparto.productos=si`. La inserción reparte un pedido que no cabe entero a tiempo (`OperadoresVecindario.mejorPieza`) y Tabú tiene el operador Reparto, que divide o une partes. Partes seguidas del mismo pedido son una sola visita; H se cuenta en productos y el simulador adopta las partes (`Simulador.adoptarReparto`). Reemplaza la estrategia «urgentes». El AG no reparte por su cuenta, porque ya no se usa en la solución. Hay 85 pruebas.
- **Etapa 32, solución integrada** (entregable `sol.integrada.sem08`):
  - `ServidorWeb` (servidor HTTP de Java, sin dependencias) sirve el visualizador `web/index.html`, basado en el prototipo v03 del equipo, y una API REST con una corrida por escenario: SIM_5D, COLAPSO y DIA_A_DIA, que pueden correr a la vez.
  - Planifica con Búsqueda Tabú sobre los datos oficiales desde la fecha elegida (`CorridaWeb`, `DatosOficiales`).
  - Replanificación ante pedidos urgentes (SI-29).
  - Diagrama en `docs/diseno/diagrama_integracion.md` y despliegue en `docs/despliegue_aws.md`.
  - Hay 89 pruebas.
- **Etapa 33, planificación por bloques con adelanto, lado del planificador** (SI-30):
  - bloques de **1 h simulada** (`bloque.min=60`; 15 s reales con 5 días en 30 min, 1 min a ×60). Cada bloque se planifica 30 min simulados antes (`bloque.adelanto_min=30`) sobre una **copia del simulador avanzada hasta su inicio** con el plan vigente, en otro hilo;
  - al empezar el bloque se aplica el plan si el estado real coincide con el proyectado (`firma`), así que no hay saltos (`Resultado.saltos` = 0), y se **insertan** los pedidos llegados después del corte (sin esa inserción los colapsos se multiplicaban con los datos oficiales);
  - lo urgente, las averías y los bloqueos en el camino **cortan el bloque** y replanifican en el instante con Ta = 2 s (decisión del equipo; falta la confirmación del profesor, pregunta 18);
  - el plan adelantado usa la mitad del adelanto real (`bloque.fraccion_ta=0.5`, entre Ta y 10 s): 7.5 s con 5 días en 60 min, que es el ritmo por defecto (`sim5d.minutos_reales=60`; ya no se ofrece 15 min);
  - decisiones del equipo: no se repite el experimento con bloques, no se muestran pedidos «por planificar» y la operación día a día queda en espera (se completó en la etapa 35);
  - las corridas web usan bloques siempre; el experimento, solo con `--bloque 120 --adelanto 60` (sin la opción replanifica cada Sa, igual que en las etapas 28 a 31);
  - las cachés de `MapaVial` están sincronizadas. La parte del visualizador (API `/bloques` y reproducción de trayectorias) se hizo en la etapa 35. Hay 99 pruebas.
  - **Datos oficiales (MEDIA, 12 ventanas, Ta = 500 ms):** el periódico colapsa en 4 de 12; bloques de 2 h con inserción, en 11 de 12; bloques de 1 h (adelanto de 30 min) con inserción, en 3 de 12. Lo que decide es cuánto espera un pedido nuevo para entrar al plan (hasta un bloque). **Decisión del equipo: bloques de 1 h** (`docs/avance_sem07.md`, etapa 33). Para volver a 2 h: `bloque.min=120`, `bloque.adelanto_min=60` y reiniciar el servidor.
- **Etapa 34, rediseño del visualizador** (`web/index.html`): pantalla de inicio para elegir el escenario e iniciarlo; sin barras superiores, el mapa ocupa todo el espacio que deja la barra lateral; barra lateral con cuatro secciones desplegables (Simulación, Resumen, Flota y Bitácora); paleta oscura con retícula blanca; sin emojis. Detalle en `docs/avance_sem07.md`.
- **Etapa 35, formulario de evaluación del software** (rama `feature/etapa35-eval-sw`, fusionada a `main` el 28-oct-2026 en `d9674a6`; detalle en `docs/avance_sem07.md`):
  - mapa: íconos SVG por tipo que giran hacia donde avanzan, averías por tipo, un solo semáforo de llenado con estado vacío (SI-31: bajo = rojo, medio = ámbar, alto = verde, pedido de la JP), leyenda desplegable, botón de rutas y cuatro relojes;
  - el reloj se pausa mientras la simulación espera al planificador (SI-32) y el visualizador reproduce las trayectorias del bloque (`GET /bloques`): ya no hay saltos;
  - panel de flota, almacenes y envíos con orden, filtros y búsqueda; vinculación mapa-panel, buscador y ruta anterior de un envío (`GET /historial`);
  - lectura incremental de los pedidos, solo hasta el bloque siguiente (SI-33, A22; el experimento da idéntico);
  - en la web, las unidades sin tareas vuelven al almacén más cercano con stock (SI-34);
  - operación día a día completa (SI-35): pedidos del operador por bloques, carga masiva en su hora y «Cerrar operaciones»;
  - indicadores globales con semáforo (ocupación de la flota y llenado de los almacenes) y reporte de la última planificación estable en los tres escenarios;
  - diagramas A22 y A23 actualizados; `exec.mainClass` = `ServidorWeb`. Hay 117 pruebas.
- **Etapa 36, indicadores fuera del mapa:** el mapa queda sin marcos flotantes. Ocupación de la flota pasa a la sección Flota y Llenado de almacenes a la sección Almacenes; los demás ya estaban en Resumen. **Falta confirmar** si G01 a G04 («mapa: indicadores global») valen en los paneles.
- **Etapa 37, registro de averías** (fusionada a `main` el 4-nov-2026 en `e445491`): botón en la esquina superior derecha del mapa y botones por tipo en la ficha del vehículo, debajo de las paradas del plan. Ambos abren el mismo formulario y nada se aplica sin confirmar (decisión del equipo); se quitó el botón de Resumen. `Simulador.inyectarAveria` rechaza con su motivo una unidad inexistente, ya averiada o en mantenimiento, o una corrida terminada. Hay 119 pruebas.
- **Etapa 38, revisión del profesor del 14-nov-2026** (rama `feature/etapa38-revision-profesor`, fusionada a `main` el 18-nov-2026; detalle en `docs/avance_sem07.md`):
  - inicio de cada escenario con solo fecha y hora; opciones **Parámetros** (flota y semáforo en el servidor, `config/sistema.properties`; el ritmo es fijo y no se ofrece; SI-36) y **Carga de archivos** (validados y guardados en `datos_cargados/`, sin tocar `juego_de_datos/`; SI-37). Ambos archivos son del servidor y git los ignora;
  - mapa sin nada encima de la retícula: acciones en una columna a la izquierda, márgenes de 3-4 mm y números de los ejes visibles; íconos sin fondo de 1.6 cuadrículas que cambian con el zoom; bicicleta delgada y moto gruesa; central con el color de «lleno»; rutas finas, tenues y segmentadas;
  - **tablero flotante** (se mueve y se pliega) con los tiempos («F/H» y «Duración»), los indicadores globales y el filtro rápido por tipo y color; el encuadre le reserva espacio del lado en que esté y no tapa la retícula. Abrir o cerrar el panel reencuadra solo si el usuario no hizo zoom ni movió el mapa (ajuste del 18-nov);
  - avería desde un menú sobre el vehículo (clic derecho), con la confirmación ahí mismo;
  - panel con pestañas, plegado al inicio y de 420 px; filas compactas en Flota, Almacenes y Envíos; rango de km en el filtro de distancia.
  - Hay 124 pruebas.
- **Etapa 39, entregable final** (`sol.final.v02/sol_final_v02.zip`, sin este archivo de contexto; no está en git): comentarios depurados (sin números de etapa, SI-nn ni criterios del formulario; las líneas «Supuestos» del Javadoc se quitaron) e integrantes (Jose, John, Kevin y Miguel) en `PaqRap`, `ServidorWeb` y `Main`. Sin cambios de comportamiento: 124 pruebas.
- **Etapa 40, versión final v03** (detalle en `docs/avance_sem07.md`; entregable `sol.final.v03/sol.final.v03.zip`, sin este archivo de contexto ni datos):
  - flota nueva 28/52/64 por defecto y hasta 99 por tipo; mantenimiento validado por formato (SI-38);
  - **sin datos precargados** (indicación del 25-nov): el ZIP y la VM no llevan `juego_de_datos/` ni `datos/`; se cargan en «Carga de archivos» (varios a la vez, el mes sale del nombre). Sin ventas, SIM_5D y COLAPSO piden cargarlas; el día a día arranca igual (SI-39);
  - **operador y espectadores** (SI-40): clave del servidor para el dispositivo que inicia; sin ella, 403 en las acciones; parámetros y archivos solo sin corridas en ejecución;
  - pedido imposible por bloqueo excluido con `no_evaluable` (SI-41; 2 casos en 28 meses de datos nuevos);
  - juego de datos nuevo: ventas 2026-01 a 2030-12 en `../juego de datos nuevo/` (fuera del repositorio); bloqueos, los anteriores (hasta 2028-12). SIM_5D sin colapso de sep-2026 a ago-2028 (hasta ~65 % de C_max = 5 536 productos/día); colapsa desde dic-2028 (76 %). Hasta el colapso: sugerido 01/06/2029 (~68 h). Hay 131 pruebas.
- **Etapa 41, versión final v04** (rama `feature/etapa41-sol-final-v04`; revisión del profesor del 6 y 9-dic-2026, hoja de evaluación y guía del equipo; detalle en `docs/avance_sem07.md`; entregable `sol.final.v04/sol.final.v04.zip`, sin este archivo de contexto ni datos):
  - **uso de la flota** en el evaluador común: alimentación escalonada por unidad (SI-42, `turnos.alimentacion_escalonada`), costo de espera de S/ 3 por producto y hora, que va a S y nunca a H, más la pieza por uso de flota en `mejorPieza` (SI-43, `plan.costo_espera_hora`), y urgencia de 240 min (SI-44, `simulacion.urgente_min`);
  - SIM_5D desde el 15/08/2029: v04 sin colapso en 5 días (44 % de unidades activas por hora); sin estos cambios colapsa a las 77.8 h. Prueba de los dos grupos del profesor: sin colapso (antes, a las 4.7 h);
  - visualizador (SI-45): rutas solo de las unidades que salieron y hasta su próxima parada; tablero con dos secciones; filtros en la columna izquierda; resaltar sin zoom; envíos por vehículo; reporte parcial. Hay 136 pruebas.
  - Lo siguiente, según el equipo: el escenario de operación día a día.
- **Etapa 42** (rama `feature/etapa42-paquetes-por-vehiculo`, commit del 13-dic-2026; incluida en `sol.final.v04`): envíos y paquetes de cada vehículo en la ficha y en la fila desplegada de Flota; pestañas de Almacenes legibles; **replanificación continua sin pausar el reloj** (SI-46): una excepción optimiza en otro hilo y el plan rige 2 min simulados después (6 s en el día a día); si hace falta, el reloj va más lento, sin detenerse. SIM_5D sin colapso ni pausas. Hay 140 pruebas.
- **Etapa 43** (rama `feature/etapa43-replanificacion-visible`, 17-dic-2026; veredicto del profesor en la prueba OpeDiaDia en local, porque la VM no estaba disponible): en la prueba solo salieron 24 autos y 2 bicicletas, la segunda ronda (4 h) no redirigió a nadie y algunas unidades entraban llenas a almacenes intermedios. Corregido en el día a día (SI-47): cada pedido replanifica al llegar, sale primero toda la flota libre (penalidad por producto cargado en RECARGA y pieza de menor costo por producto), el pedido manual se divide en partes de 24, **intercambio de productos a bordo** hacia los urgentes (la unidad en ruta se redirige y el pedido holgado vuelve al almacén) y sin recargas vacías; además, se corrigió el «Reparto inconsistente» que detenía la corrida (contador de ids de partes). Prueba del profesor (`PruebaProfesorDiaADiaTest` y web a ×20): 144/144 unidades salen, ~100 intercambios, sin colapso. Hay 141 pruebas. Para presentar en local: `salidas/presentacion_final/INICIAR_PAQRAP_LOCAL.bat` (sin datos precargados, como la VM).
- **Despliegue vigente: máquina virtual del curso** (instalada el 21-oct-2026 y actualizada el 4-nov-2026 con la etapa 37; pasos en `docs/despliegue_aws.md`, §2):
  - **http://1inf54-982-5e.inf.pucp.edu.pe/** (200.16.7.154). Usuario SSH `1inf54.982.5e`; la contraseña la tiene el equipo y **nunca se escribe en el repositorio**.
  - Ubuntu 24.04, 2 núcleos, 3.8 GB y OpenJDK 21. Solo están abiertos los puertos 22, 80 y 443, y Tomcat ocupa el 8080.
  - PaqRap corre como servicio `paqrap` en el **puerto 8090**, y nginx (puerto 80) le pasa las peticiones. La memoria del servidor se bajó a `-Xmx1500m`, editando `scripts/iniciar_servidor.sh` en la máquina.
  - Se copió como carpeta (no con `git clone`), con el paquete `salidas/despliegue_vm/PaqRap_vm.tar.gz`, **sin este archivo de contexto ni menciones a herramientas de asistencia con IA**. Versión desplegada (revisada desde fuera el 27-nov-2026): `eb271f9` (etapa 38), con los 36 meses de `juego_de_datos/` precargados; falta subir la v03 y borrar los datos (`docs/despliegue_aws.md`, §2). Antes: antes, `d9674a6` (etapa 35) y `7bdde4f` (etapa 34). El paquete del 4-nov se revisó descomprimido: sin menciones a herramientas de asistencia con IA, sin claves ni contraseñas; y la página servida se comparó desde fuera con la de `main` (idéntica).
  - Para actualizar: regenerar el paquete desde el último commit, copiarlo con `scp`, descomprimirlo encima, volver a bajar la memoria con `sed`, compilar con `scripts/compilar.sh` y reiniciar con `sudo systemctl restart paqrap`.
  - La instancia de AWS (EC2) queda solo de respaldo.
- **Entregable de la semana 10:** `sol.integrada.sem10/PaqRap_sol_integrada_sem10.zip` (commit `7bdde4f`, sin este archivo de contexto ni menciones a herramientas de asistencia con IA). Se generó pero **no está en git**.
- **Supuestos** SI-01 a SI-35 y cambios al IEN: `docs/propuesta_cambios_IEN.md`.
- **Datos oficiales del profesor: `juego_de_datos/`** (ventas y bloqueos mensuales de 2026-01 a 2028-12, más el mantenimiento de 2026-09/10). **Los datos de `datos/` son SINTÉTICOS.** Toda salida hecha con ellos lleva la marca «SINTETICO» y **no sirve para el informe**. Cuando lleguen los oficiales, seguir `docs/protocolo_experimento.md`.

## 4. Cómo compilar, probar y ejecutar

Todos los comandos van en la raíz del repositorio.

```bash
mvn -o test                      # todas las pruebas JUnit 5; deben pasar antes de cada commit
mvn -o -q compile
java -cp target/classes pe.edu.pucp.gamesoft.paqrap.Main          # demostración con instancias pequeñas
java -cp target/classes pe.edu.pucp.gamesoft.paqrap.Experimento --modo simulacion --escenario SIM_5D --acelerado si --archivo datos/ventas202609_SINTETICO_MES.txt --bloqueos datos/202609_SINTETICO.bloqueadas --niveles ARCHIVO --replicas 3 --salida cinco_dias_SINTETICO.csv
```

- **Solución integrada (etapa 32):** `scripts/iniciar_servidor.sh` en Linux o `scripts\iniciar_servidor.bat` en Windows. Compila si hace falta y abre `http://localhost:8080/`. Sin Maven: `scripts/compilar.sh`. El ZIP del entregable sale con `scripts/empaquetar_solucion.sh`, desde el último commit.
- **Entregables y paquetes para terceros (ZIP del curso, copia a la máquina virtual):** siempre desde el último commit con `git archive`, **excluyendo `CONTEXTO.md`, `.gitattributes` y los ZIP de entregas anteriores** (`sol.integrada.semNN`). Después hay que descomprimir y comprobar que ningún archivo mencione herramientas de asistencia con IA (pedido del equipo).
- **En la PC del equipo:** el `java` del PATH es Java 8. Fuera de Maven se usa `C:\Program Files\Java\jdk-22\bin\java`. No hay Python, y Maven funciona con `mvn -o`.
- Los parámetros están comentados en `config/parametros.properties`.
- **Carpetas de la raíz:**
  - `scripts/`: los `.bat` del experimento y los scripts del servidor y del empaquetado (trabajan desde la raíz).
  - `web/`: el visualizador (`index.html` y `vendor/leaflet`).
  - `salidas/`: todo lo local y regenerable (figuras de `Main` en `salidas/figuras/`, CSV de los scripts, carpetas `verificacion_*`). Git la ignora.
  - `exposicion/`: diapositivas. Git la ignora.
  - `baseline/`: salida de referencia congelada de `Main`.
- Resultados oficiales versionados en `Resultados/` (ver `Resultados/LEEME.md`). Experimento: `scripts/ejecutar_pc1/2/3.bat` (una PC por nivel de carga; los CSV quedan en `salidas/`). Por defecto corren SIM_5D con situaciones por réplica, `REPLICAS=40` y `HILOS=1`; con `ESCENARIO=COLAPSO` corren hasta el colapso. Pasos completos en `docs/protocolo_experimento.md`.
- Análisis en Python: `analisis/analisis_experimento.py`, `analisis/potencia.py` y `analisis/unir_csv.py`. Requieren pandas, scipy, matplotlib, statsmodels y lifelines.
- **Varias simulaciones por proceso** (etapa 24): `--hilos N` las corre en paralelo. Con parada por evaluaciones el resultado no depende de N. Con parada por tiempo (Ta), usar N ≤ núcleos físicos, porque los hilos se reparten la CPU.

## 5. Diseño del experimento vigente

- **Factores:** algoritmo (TABU, AG) × carga. **Con los datos oficiales (SI-26), la carga son grupos de meses reales**, porque la demanda del profesor crece mes a mes: BAJA = 2026-09/10 (78 % de C_max), MEDIA = 2026-11/12 (98 %) y ALTA = 2027-01/02 (115 %). Los niveles del IEN (30/60/90 %) no producen colapsos en 5 días. Los niveles calibrados de SI-25 (95/105/110 %) solo se usan con los sintéticos.
- **Variable principal (indicación del profesor): % de corridas con colapso.**
  - Cada corrida da un resultado sí/no. El **horizonte** es el tiempo simulado dentro del cual se mira si hubo colapso; en SIM_5D son **los 5 días**.
  - **Decisión del equipo:** se usa **SIM_5D**, porque todos trabajan con ese escenario. Falta la confirmación del profesor (pregunta 13).
  - El escenario **hasta el colapso** no sirve para el porcentaje (siempre llega al 100 %), pero da una variable complementaria: **tiempo hasta el colapso**, con censura a los 30 días (Kaplan-Meier y log-rank).
- **Situaciones por réplica (SI-24):** en cada nivel, la réplica r es una muestra de pedidos propia, y **TABU y AG corren exactamente la misma**: mismos pedidos, bloqueos, flota, almacenes y parámetros. Así el porcentaje resume muchas situaciones y el diseño es pareado.
- **Calibración de las condiciones:** para que el porcentaje compare algo, las condiciones deben producir colapsos en una parte de las corridas (idealmente entre 20 % y 80 %). Con 0 % en ambos algoritmos no se puede elegir. Si hace falta, se sube la carga o se agregan averías, **igual para ambos algoritmos**.
- **Regla de destino bloqueado (pregunta 11):** con `no_evaluable`, los pedidos imposibles por bloqueo no cuentan como colapso, lo que cambia directamente el porcentaje. Se reportan aparte y se ajusta la regla según lo que responda el profesor.
- **Variables secundarias (desempate, en este orden; SI-27):**
  - tiempo hasta el colapso;
  - cambios de unidad (estabilidad), antes que el costo (decisión del equipo, SI-27);
  - costo por pedido entregado (no el acumulado, que premia al que colapsa antes).
  - También se reportan km por pedido, % en plazo y pedidos no entregables por bloqueo.
- **Reproducibilidad:**
  - Semillas del algoritmo: 1000 + r. Semilla de la situación: `semilla_base + 1000·(k+1) + r`.
  - Orden aleatorio de las corridas y hashes de cada archivo de entrada.
  - El reparto entre PCs es **por nivel, no por algoritmo**.
- **Análisis** (`analisis/analisis_experimento.py`):
  - Variable principal: % de colapsos con IC de Clopper-Pearson, **McNemar exacta** por nivel y global sobre los pares discordantes, y regresión logística **GEE** con los pares como grupos.
  - Variables secundarias: pruebas **pareadas** (t pareada o Wilcoxon) y Kaplan-Meier con log-rank.
- **Réplicas** (`analisis/potencia.py`, McNemar exacta):
  - Con los sintéticos, la discordancia es alta (psi = 0.56), así que detectar 20 puntos requiere 118 pares.
  - Eso equivale a **40 réplicas por nivel** para la decisión global con 3 niveles, o 118 por nivel para decidir en cada uno.
  - Hay que recalcularlo con los datos oficiales.

## 6. Próximo trabajo (en orden sugerido)

1. **Hora límite efectiva** (hecha en la etapa 23; potencia recalculada en la etapa 25): anticipar los bloqueos conocidos del destino. Si el destino se bloquea antes de la hora límite y el bloqueo dura más allá de ella, hay que entregar antes de que empiece. Los bloqueos pueden durar más que el plazo del pedido; para esos casos está la replanificación. Debe hacerse en ambos algoritmos, en el evaluador común `Compartido.evaluarRuta`, sin lógica duplicada. Después, recalcular la potencia y el número de réplicas **para proporciones pareadas** (§5).
2. **Quitar el estado estático** (hecho en la etapa 24) de los algoritmos, para correr varias simulaciones en paralelo y los 3 escenarios en un servidor. Es necesario porque el % de colapsos exige muchas réplicas.
3. **Calibrar las condiciones de SIM_5D** (herramientas y calibración sintética hechas en la etapa 25; falta repetirla con los datos oficiales y fijar los niveles, pregunta 14) para que haya colapsos en una parte de las corridas (§5), y actualizar `docs/protocolo_experimento.md` y el análisis en Python con la variable principal nueva.
4. **Corregir el exceso de tiempo del AG** (hecho en la etapa 27): el AG revisa Ta solo al terminar cada generación y usa 2.75 s de media con Ta = 2 s. Debe revisar el reloj también dentro de la generación (antes de evaluar cada hijo) y agregar una prueba que verifique que el tiempo por llamada no supera Ta más un margen pequeño. Coordinar con Torres, porque cambia código que defiende.
5. **Experimento comparativo completo** (hecho en las etapas 28 y 29; **algoritmo elegido: Búsqueda Tabú**, etapa 30) con réplicas suficientes, CSV unidos, análisis estadístico y una **conclusión sobre qué algoritmo elegir**: gana el de **menor % de colapsos**. Si no hay diferencia significativa, desempatan el tiempo hasta el colapso, el costo y la estabilidad.
6. Verificar **2-opt y cross-exchange** frente al §4.2 del ISA, porque están marcados como provisionales.
7. ~~`inyectarPedido` para el escenario DIA_A_DIA~~ (hecho en la etapa 32: `Simulador.inyectarPedido` y `POST /api/corridas/DIA_A_DIA/pedidos`).
8. ~~Solución integrada (etapa 32, entregable de la semana 8)~~ (hecha; ZIP en `sol.integrada.sem08/`). **Desplegada en la máquina virtual del curso** el 21-oct-2026 (§3).
9. ~~Planificación por bloques con adelanto~~ (SI-30; planificador en la etapa 33 y visualizador en la etapa 35: `GET /api/corridas/{ESC}/bloques` y reproducción de las trayectorias con el reloj en pausa, SI-32).
10. **Decisiones abiertas del equipo** (al 26-oct-2026):
    - ~~Vehículos sin tareas~~: decidido en la etapa 35, vuelven al almacén más cercano con stock, solo en la web (SI-34).
    - ~~Criterio 33 de la Guía~~: en la etapa 35 volvió el botón de rutas junto a Encuadrar (pendientes, recorridas u ocultas).
    - **Alimentación:** hoy es fija a las 03, 11 y 19 h para toda la flota (SI-06). Falta decidir si cada unidad elige su hora dentro de la ventana del turno; sería un cambio en el evaluador común.
    - **Pedido de la JP de no replanificar los vehículos en ruta:** choca con P16 del Sheet («todo vehículo en el almacén o en ruta es vuelto a planificar»). La solución ya lo cubre en la práctica (Tabú parte del plan vigente y penaliza cada cambio de unidad con S/ 16; solo 20 a 27 cambios en 5 días). Si la JP insiste, conviene preguntárselo por escrito al profesor.
    - ~~Operación día a día~~: completada en la etapa 35 (SI-35).
    - **Revisión del 14-nov-2026 (etapa 38):** falta el correo que prometió el profesor con sus comentarios, presentar otra vez y, si el equipo lo aprueba, fusionar `feature/etapa38-revision-profesor` a `main` y actualizar la máquina virtual. Al actualizarla, `datos_cargados/` y `config/sistema.properties` se conservan, porque no van en el paquete.
    - **Fecha del escenario hasta el colapso para la demostración:** desde el 01/01/2027 no colapsa en 30 días (los pedidos de enero de 2027 terminan el día 20); desde el 01/06/2027 colapsa en unas 26 h (etapa 35).
    - ~~Fusión de `feature/etapa35-eval-sw` a `main`~~: hecha el 28-oct-2026 (`main` en `d9674a6`, con la corrección de orden de la carga masiva), y la máquina virtual quedó actualizada (§3).
11. **Preguntas al profesor que siguen abiertas:** 11 (destino bloqueado), 13 (escenario del experimento), 18 (si lo urgente y las averías cortan el bloque; hoy sí lo cortan) y las de `docs/preguntas_para_el_profesor.md`. Contexto completo del curso (Sheet de P&R, hoja «Guía» con 108 criterios del software en vivo, sesiones): `C:\Users\MARIA GRACIA\Downloads\JL\DP1\1INF54_hallazgos_maestro_v11.md`, fuera del repositorio.

## 7. Convenciones de trabajo

- **Rama de trabajo:** `feature/JL` (Alvarado). No hacer commit en `main` ni forzar pushes.
- **Commits:**
  - Mensajes en español con el formato `Etapa N: <qué se hizo>`.
  - Commit y push solo cuando el usuario lo pida.
- **Pruebas:** cada cambio de comportamiento lleva su prueba JUnit, y todas deben pasar con `mvn -o test`.
- **Evaluador único:**
  - Toda regla que afecte la factibilidad o el costo va en `Compartido` o `Contexto`.
  - Nunca en un solo algoritmo, porque la comparación debe ser justa.
  - Los mismos parámetros valen para ambos algoritmos.
- **Documentación:**
  - Cada etapa actualiza `docs/avance_sem0X.md`.
  - Si cambia un supuesto, se registra como SI-nn en `docs/propuesta_cambios_IEN.md`.
  - Si cambia una clase, se actualiza `docs/guia_del_codigo.md`.
- **Resultados:**
  - Tablas con antes y después, y la ruta del CSV de origen.
  - Marcar siempre «SINTETICO» cuando corresponda.
- **Dudas del enunciado:** no inventar. Anotarlas en `docs/preguntas_para_el_profesor.md` y elegir un supuesto explícito y configurable.
