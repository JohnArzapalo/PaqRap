# Avance semana 07: etapas 8 a 15 y 23 a 30 (indicaciones nuevas del profesor)

Cada etapa se cierra con: compilación, todas las pruebas JUnit y un resumen aquí.
Donde una indicación del profesor choca con el IEN v01 o con una decisión anterior, **prevalece la del profesor** y se anota en la sección "Choques resueltos".

## Etapa 8: preparación y datos

- **8.1** Copia congelada en `DP1/PaqRap_version_referencia_sem07` con `LEEME.md` (tabla de Main vigente: I1 708 / 672 / 672; I2 816 / 816 / 816, todas con H = 0).
- **8.2** No hay archivos oficiales en `datos/`. Se generaron `datos/ventas202609_SINTETICO_MES.txt` (3 600 pedidos, 30 días, 24 h con más densidad de día) y `datos/202609_SINTETICO.bloqueadas` (241 polilíneas abiertas; se descartaron 48 candidatos por alcanzabilidad o por tocar un almacén). Parámetros en `docs/datos_sinteticos.md`. Generador: `GeneradorDatosSinteticos` (semilla fija).
- **8.3** `GeneradorCarga` ya remuestrea conservando la hora del día y la posición. Con el archivo mensual, la carga se reparte en las 24 h. El modo simulación usa el archivo mensual por defecto y genera 30 días por nivel (tope de seguridad).
- `MapaVial` (Etapa 9.1) se escribió antes para que el generador valide los bloqueos con el mismo BFS del simulador.
- Pruebas: 28 de 28 pasan.

## Etapas 9 a 12 (núcleo con estado)

Se implementaron juntas porque comparten el mismo cambio de fondo: **una sola función de evaluación de rutas** (`Compartido.evaluarRuta`) que usa un **contexto de planificación** (`Contexto`). Con el contexto por defecto, reproduce exactamente el modelo anterior; se verificó con `Main`, que da los mismos 708 / 672 / 672 y 816 / 816 / 816.

**Etapa 9: red vial con bloqueos**
- `MapaVial`:
  - retícula de 71 × 51 nodos y lector de `aaaamm.bloqueadas` (todos los nodos de cada tramo, extremos incluidos);
  - consulta `bloqueado(x, y, t)`;
  - BFS que no atraviesa nodos bloqueados;
  - caché LRU por (intervalo de estado constante, origen), guardada como `short[]`.
- **Destino bloqueado:** la entrega espera a que el nodo se libere (`finBloqueo`).
- **Aproximación del planificador (9.3):** cada tramo evita los bloqueos activos al salir **y los que empiezan antes de su llegada estimada**: la unión de los estados de la ventana del tramo, que se amplía si el rodeo la alarga. Es conservador.
- **Movimiento (9.4):** el simulador mueve las unidades nodo a nodo por ese mismo camino. Si un nodo se bloquea antes de llegar (por ejemplo, porque la alimentación alargó el tramo), la unidad se detiene en el nodo anterior y se replanifica en ese instante.
- **Resguardos:**
  - Si el bloqueo aparece justo en el instante en que se compromete el plan, la unidad espera en su nodo; replanificar en ese momento repetía el mismo plan y **se detectó un ciclo infinito en una prueba de humo, ya corregido**.
  - Una replanificación por evento que se repite más de 3 veces en el mismo instante se omite y queda registrada.
- **Parámetro:** `red.bloqueos=si|no`.

**Etapa 10: almacenes, recargas y entregas parciales**
- **Stock:** central infinito; Nor-Oeste y Este con 1 000, repuestos a las 23:59:59. El stock se descuenta al cargar. El plan no puede cargar más que el stock de un almacén: es una restricción dura en `evaluarSolucion`, y `mejorInsercion` descarta esas opciones.
- **Varios viajes:** la ruta es una secuencia de viajes; cada viaje empieza con una parada `RECARGA`, o con la salida desde un almacén (carga implícita).
  - **AG:** `splitConEstado` corta la permutación en tramos y elige, para cada tramo, la unidad y el almacén o trasvase que minimizan (tardanzas, costo) reales desde el estado de la unidad.
  - **Tabú:** operador `recarga` (insertar, cambiar de almacén o quitar una RECARGA).
- **Reparto del stock dentro de un plan:**
  - **AG:** reserva en el orden en que se asignan los tramos.
  - **Tabú y C&W:** se verifica la suma de lo cargado en todo el plan.
  - **Simulador:** descuenta cuando la unidad efectivamente carga.
- **Entregas parciales flexibles (10.3):** estrategia `urgentes`.
  - Las entregas pendientes de más de 8 paquetes con plazo de 8 h o menos se ordenan por urgencia.
  - Las primeras quedan enteras, tantas como autos libres haya en la próxima hora; el resto se divide en partes de hasta 8 (lo que cabe en una moto).
  - Cada parte puede ir en cualquier unidad y suma 1 h de acondicionamiento.
  - **Efecto:** medido en la Etapa 14.

**Etapa 11: replanificación con estado (P5, P6, P16)**
- **Planificador:** recibe `EstadoPlanificacion` (contexto, entregas, flota) y devuelve el plan de **todas** las unidades operativas. El contexto lleva el instante, la posición, la hora de inicio y la carga de cada unidad, los almacenes con stock, las unidades averiadas y el plan vigente.
- **Restricciones:**
  - una entrega a bordo solo la entrega su unidad (salvo trasvase);
  - una unidad en ruta empieza en el siguiente nodo de su camino, o termina la actividad en curso.
- **Tabú** parte del plan vigente reparado (se quita lo hecho y se insertan los pedidos nuevos con la inserción de C&W). C&W solo se usa en el primer ciclo.
- **AG:** siembra el 30 % de la población con el plan vigente codificado y variaciones suyas. Nunca devuelve algo peor que ese plan.
- **Estabilidad:** `cambios_de_unidad`, las entregas que cambian de unidad entre ciclos consecutivos.

**Etapa 12: averías y trasvase**
- **Formato provisional (por confirmar):** `##d##h##m:TTNN:tipo`, con lector y generador con semilla.
- **Reglas por tipo** (sección 2 del pedido):
  - la unidad averiada queda como almacén temporal en su nodo;
  - otra unidad puede hacer `TRASVASE` (30 min, parámetro `trasvase.minutos`) si le alcanza la capacidad;
  - al dejar el lugar, lo no trasvasado vuelve al stock del central (tipos 2 y 3); en el tipo 1, la unidad sigue con su carga.
- Una avería dispara una replanificación inmediata.
- **Mantenimiento preventivo:** lector de `mant.preventivo`. La unidad no se planifica en su ventana y sus rutas deben terminar antes. Duración por tipo: parámetro pendiente de confirmar.
- **Encuentros entre unidades en movimiento:** no implementados (mejora futura).

**Pruebas nuevas (19):** `MapaVialTest` (7), `ReplanificacionTest` (5), `AveriaTest` (4, incluido el ejemplo del profesor) y 3 nuevas en `SimuladorTest` (parciales, registro de eventos, DIA_A_DIA).

En la prueba del ejemplo del profesor, la moto se avería en el minuto 36; el auto sale del central, trasvasa y entrega en el minuto 111, antes del límite de 180, sin colapso. Si nadie puede llegar, el colapso ocurre exactamente en el minuto 180, con la causa "a bordo de unidad averiada".

Total: **47 pruebas, todas pasan.**

## Etapa 13: colapso y escenarios

- **Colapso (P3):** el primer instante en que una entrega (unidad de producto) supera su hora límite sin entregarse, esté a bordo, en una averiada o sin asignar. Se detecta en el minuto exacto con una cola de plazos; la simulación termina ahí.
  - Se registran el pedido, la unidad y la causa: `sin asignar`, `a bordo de unidad averiada`, `bloqueo`, `capacidad` o `llegada tardía (a bordo | planificada)`.
- **Escenarios:** `--escenario EXPERIMENTO | SIM_5D | COLAPSO | DIA_A_DIA`.
  - `EXPERIMENTO` y `COLAPSO`: sin esperas, hasta el colapso o el tope `sim.horizonte_max_dias` (30); si no colapsa, queda censurada.
  - `SIM_5D`: 5 días con ritmo escalado (`sim5d.minutos_reales=30`). Se detiene al colapsar según `sim5d.detener_en_colapso=si`; con `no`, registra el primer colapso y sigue. `--acelerado si` quita las esperas.
  - `DIA_A_DIA`: reloj 1:1. Por ahora hay estructura (interfaz `Reloj`) y una prueba corta con un reloj de prueba.
- **Registro de eventos (13.3):** con `--eventos prefijo.csv` se escribe un CSV por corrida con salidas, entregas, recargas, trasvases, averías, bloqueos encontrados, replanificaciones y el colapso. Los pasos nodo a nodo no se escriben, para no inflar el archivo.

## Etapa 14: experimento alineado con el profesor

- **Modo simulación:** algoritmo × carga × réplicas en escenario EXPERIMENTO, con bloqueos del mes, almacenes intermedios, replanificación con estado, averías opcionales (`--averias si`, el mismo archivo para todas las corridas) y los mismos pedidos y bloqueos por nivel (`datos/generados/`).
- **Corrida corta (1 réplica, Ta = 1000 ms):**
  - colapsos entre el día 5 y el día 10; no hizo falta recalibrar;
  - **3 de 6 colapsos por "destino bloqueado"** (inevitables con la regla actual). Se agregó esa causa y se anotó como pregunta al profesor;
  - resultados en `docs/resultados_para_exposicion.md`.
- **Tiempo estimado:** ≈ 3 h para las 30 corridas en 1 PC; reparto por nivel en 3 PCs (`docs/capacidad_y_carga.md`).
- **Efecto de las parciales:** +27 h en MEDIA y +3.8 h en ALTA (1 réplica).

## Etapa 15: documentos

- `docs/propuesta_cambios_IEN.md`: reescrito con las indicaciones del profesor (C-01 a C-12, supuestos SI-01 a SI-13, amenazas AV-01 a AV-10). Mantiene la nota "Pendiente verificar contra el IEN v01".
- `docs/preguntas_para_el_profesor.md`: 12 preguntas con el supuesto vigente de cada una.
- `docs/resultados_para_exposicion.md`, `docs/capacidad_y_carga.md`, `docs/datos_sinteticos.md` y `docs/diseno_simulador.md` actualizados.
- Pruebas al cierre: **47 de 47 pasan.**

## Choques resueltos (prevalece el profesor)

| Tema | Antes (IEN v01 / decisión previa) | Ahora (indicación del profesor) |
|---|---|---|
| Colapso | Pedido original no entregado en plazo (criterio operativo propuesto) | Al menos una **unidad de producto** fuera de plazo (P3). Equivale a la primera entrega parcial tardía; la simulación termina en ese instante. |
| Bloqueos | IEN v01: una configuración estática (la ventana de 24 h con más tramos) | Bloqueos por archivo y **por horario** (P1) |
| Almacenes | Solo el central en el simulador mínimo | Almacenes intermedios con stock y recargas (P2, P10) |
| Replanificación | Rutas despachadas fijas (P16 pendiente) | Replanificar todas las unidades desde el plan vigente y el estado real (P5, P6, P16) |
| Entregas parciales | Solo bloques de 24 paquetes | División flexible entre unidades de cualquier tipo (P13-P14) |

## Criterio de comparación (indicación del profesor)

- Es normal que algunas corridas terminen en colapso logístico (un pedido no entregado dentro de su plazo).
- El mejor algoritmo es el de **menor porcentaje de corridas con colapso**. El equipo decidió calcularlo sobre la **simulación de 5 días (SIM_5D)**: cada corrida colapsa o no dentro de las 120 h. Falta la confirmación del profesor (pregunta 13).
- El tiempo hasta el colapso, el costo y la estabilidad quedan como criterios de desempate.
- Detalle del diseño: `docs/protocolo_experimento.md`.

## Etapa 23: hora límite efectiva (SI-23)

- **Problema:** si el destino se bloquea antes de la hora límite y el bloqueo dura más allá de ella, llegar después del **inicio** del bloqueo obliga a esperar el desbloqueo y la entrega sale tarde.
  - H ya contaba esa entrega como tarde, porque `evaluarRuta` espera en el destino bloqueado.
  - Pero la holgura de seguridad (SI-20) medía el margen hasta la hora límite. Un plan que llegaba 5 minutos antes del bloqueo parecía tener horas de margen, y cualquier retraso lo convertía en colapso.
- **Cambio (en el evaluador común, igual para ambos algoritmos):**
  - `MapaVial.inicioBloqueo` y `MapaVial.limiteEfectivo`: si el destino está bloqueado en la hora límite, la hora límite efectiva es el inicio de ese bloqueo (los bloqueos encadenados cuentan como uno).
  - `Contexto.limiteEfectivo(pedido)`: la misma regla en horas relativas. Con `nodo_vecino` rige la hora límite, porque no se espera en el destino.
  - `Compartido.evaluarRuta`: la holgura se mide hasta la hora límite efectiva. Solo cambia S; la definición de «tarde» (H) no cambia.
  - La urgencia de los pedidos usa la hora límite efectiva: `Heuristicaconstructiva` (orden de C&W y de inserción), `Simulador.dividirUrgentes` y la inserción de faltantes en `Simulador.armarReparado`.
  - El colapso se sigue declarando en la hora límite real. Si el bloqueo dura más que el plazo, la replanificación decide con el estado real.
- **Pruebas:** `LimiteEfectivoTest` tiene 5 pruebas: inicio del bloqueo que cubre el plazo, bloqueos encadenados, horas relativas y regla de destino, holgura medida hasta la hora límite efectiva, y llegada dentro del bloqueo que cuenta como tarde. **Total: 69 pruebas, todas pasan.**
- `Main` no cambia (708/672/672 y 816/816/816), porque sin mapa la hora límite efectiva es la hora límite.
- **Pendiente:** repetir la verificación de SIM_5D (`docs/configuracion_5_dias.md` §5) y recalcular la potencia y el número de réplicas para proporciones pareadas.

## Etapa 24: sin estado estático en los algoritmos (SI-19 superado)

- **Problema:** `BusquedaTabu` y `AlgoritmoGenetico` guardaban en campos `static` su generador aleatorio, su presupuesto y sus contadores, y el cambio de velocidad en caliente modificaba `TipoUnidad` para todo el proceso. Dos simulaciones en el mismo proceso se pisaban, así que había que correr una por JVM (SI-19). Eso impedía correr en paralelo las muchas réplicas que exige el % de colapsos.
- **Cambio (la lógica de los algoritmos no cambia; solo dónde se guarda el estado):**
  - `BusquedaTabu` y `AlgoritmoGenetico` son **objetos**: `new BusquedaTabu(semilla)` y `new AlgoritmoGenetico(semilla)`, cada uno con su generador aleatorio, su presupuesto y sus contadores (`ultimasIteraciones`, `ultimasEvaluaciones`, etc.). Desaparece `setSemilla`.
  - Los parámetros (candidatos, pesos, población, búsqueda local) son constantes (`static final`) leídas una vez del archivo. `AlgoritmoGenetico.BUSQUEDA_LOCAL` se puede cambiar con `--busqueda-local` al iniciar, igual para todas las corridas.
  - `Planificador.tabu()` y `Planificador.genetico()` crean un objeto por llamada con la semilla del ciclo, que es lo que antes hacía `setSemilla`.
  - La velocidad configurada en `TipoUnidad` es `final`. Un cambio en caliente (P16) rige solo en su simulación: `Simulador.velocidad` y `Contexto.velocidad`.
  - `ExperimentoSimulacion`: opción `--hilos N` (N simulaciones a la vez; 1 por defecto). Las filas del CSV salen en el mismo orden aleatorio, con cualquier N.
  - `Main` usa un objeto por algoritmo para toda la demostración, así que la secuencia aleatoria es la de antes.
- **Verificación:**
  - **Mismos resultados que antes del cambio:** una simulación de 24 h (30 pedidos sintéticos, con bloqueos, semilla 1001, 400 evaluaciones) da exactamente el mismo costo, km, entregas, evaluaciones, iteraciones y cambios de unidad con el código de la etapa 23 y con el nuevo, para Tabú y para AG.
  - **Paralelo = serie:** SIM_5D, nivel BAJA, 2 réplicas × 2 algoritmos, 300 evaluaciones por ciclo. El CSV con `--hilos 2` es idéntico al de `--hilos 1`, salvo las columnas de tiempo real (`tiempo_real_ms`, `planificador_ms_*`). Tardó 25 s frente a 30 s. *(SINTETICO)*
  - `Main` no cambia (708/672/672 y 816/816/816).
- **Pruebas:**
  - `ReproducibilidadTest.simulacionesEnParaleloDanLoMismoQueEnSerie` corre 4 simulaciones a la vez (Tabú, AG, Tabú, AG) y exige el mismo resultado que en serie.
  - `IntegracionTest.cambioDeVelocidadEnLaSiguienteReplanificacion` verifica que el cambio de velocidad no afecta a otra simulación.
  - **Total: 70 pruebas, todas pasan.**
- **Cuidado con la parada por tiempo (Ta):** con `--hilos N` los hilos se reparten la CPU, así que cada planificador hace menos trabajo en el mismo Ta. Hay que usar N ≤ núcleos físicos, o la parada por evaluaciones, cuyo resultado no depende de N.
- **Observación al pasar (SINTETICO, no es resultado):** con solo 300 evaluaciones por ciclo (muy por debajo de Ta = 2 s), Tabú réplica 2 colapsó en BAJA a las 67.9 h por una «llegada tardía (a bordo)». Con poco presupuesto también aparecen colapsos; hay que tenerlo en cuenta al calibrar el experimento del % de colapsos.

## Etapa 25: situaciones por réplica, calibración de la carga y análisis del % de colapsos (SI-24)

- **Diseño (decisión del equipo):** la variable principal es el **% de corridas de SIM_5D con colapso** (indicación del profesor; pregunta 13). En cada nivel, la réplica r es **una situación propia**: una muestra de pedidos con semilla `semilla_base + 1000·(k+1) + r`. TABU y AG corren **exactamente la misma** situación, así que el diseño es pareado. Antes, todas las réplicas de un nivel usaban el mismo archivo, y el porcentaje solo habría medido el azar del algoritmo en una única situación.
- **Código:**
  - `ExperimentoSimulacion`: `Situacion` (archivo generado, sus pedidos se leen en el hilo de la corrida); `--situaciones por_replica|por_nivel` (parámetro `experimento.situaciones`, por defecto `por_replica`); `--cargas NOMBRE=fracción,...` para niveles a medida; columnas nuevas `situaciones` y `semilla_carga`; hash de cada situación.
  - `ejecutar_nivel.bat`: SIM_5D acelerado por defecto (`ESCENARIO=COLAPSO` para el complementario), `--situaciones por_replica`, `HILOS` y `REPLICAS=40`.
  - `analisis/analisis_experimento.py`:
    - sección 0 con el % de colapsos por nivel y algoritmo, IC de Clopper-Pearson, pares discordantes y McNemar exacta por nivel y global;
    - GEE logística con los pares como grupos;
    - gráfico `pct_colapso.png`;
    - costo y km **por pedido entregado** (el costo acumulado premiaba al que colapsa antes);
    - comparaciones secundarias **pareadas** (t pareada o Wilcoxon);
    - regla: % de colapsos → tiempo hasta el colapso → costo por pedido → estabilidad.
  - `analisis/potencia.py`: pares necesarios para la McNemar exacta. Usa la fórmula de Connor, corregida con la potencia exacta por enumeración (verificada con Monte Carlo: 0.581 frente a 0.576). Incluye `--tabla` de planificación, estimación combinada con los niveles en transición y el modo anterior `--variable colapso_h`.
- **Pruebas:** `ExperimentoSimulacionTest` tiene 2 pruebas: por réplica, TABU y AG comparten situación y las réplicas difieren; por nivel, una sola situación. **Total: 72 pruebas, todas pasan.**

**Calibración de la carga (SIM_5D, Ta = 2 s, 6 hilos en 8 núcleos físicos) — SINTETICO, no válido para el informe:**

| Carga (% de C_max = 1 536 paq./día) | Pares | % colapso TABU | % colapso AG | % colapso total | min por corrida |
|---|---|---|---|---|---|
| 30 / 60 / 90 % (etapa 22) | 21 | 0 | 0 | 0 % | ~4 |
| 100 % | 4 | 25 | 50 | 38 % | 4.3 |
| 105 % | 4 | 50 | 75 | 62 % | 4.4 |
| 110 % | 4 | 100 | 25 | 62 % | 4.0 |
| 115 % | 4 | 75 | 75 | 75 % | 3.3 |
| 120 % a 180 % | 3 c/u | 100 | 100 | 100 % | 1.3 a 2.8 |

CSV: `barrido1_SINTETICO.csv` (120-180 %) y `barrido2_SINTETICO.csv` (100-115 %), en la carpeta temporal de la sesión (no versionados). Se repiten con `--cargas` (`docs/protocolo_experimento.md` §4).

- **Lectura:**
  - La zona útil está entre **100 % y 115 % de C_max**. Por debajo, ninguna corrida colapsa en 5 días; por encima, todas.
  - Con 4 pares por nivel **no hay diferencia significativa** entre algoritmos. Global: solo TABU colapsa en 5 pares, solo AG en 4 (p = 1).
  - Las causas son «llegada tardía (planificada)» y «(a bordo)». No hubo colapsos por destino bloqueado.
- **Réplicas necesarias:**
  - La discordancia combinada es alta (psi = 0.56): si una corrida colapsa depende bastante del azar del algoritmo.
  - Detectar 20 puntos requiere **118 pares**: 40 réplicas por nivel para la decisión global con 3 niveles, o 118 por nivel para decidir en cada uno.
  - Tiempo: con 6 hilos, unos 55 min por nivel y PC (40 réplicas).
- **Pendiente:**
  - Fijar los tres niveles, con los datos oficiales y según la respuesta a la pregunta 14. Con los sintéticos, la propuesta sería alrededor de 95-100 %, 105 % y 115 % de C_max.
  - Correr el experimento completo.

## Etapa 26: niveles provisionales y ensayo completo del experimento (SI-25) — SINTETICO

- **Calibración al 95 % de C_max** (6 pares): colapsan 5 de 12 corridas (TABU 1/6, AG 4/6).
- **Niveles provisionales** (`config/parametros.properties`, SI-25; los del IEN eran 30 / 60 / 90 %):
  - para el ensayo se usaron BAJA 95 %, MEDIA 105 % y ALTA 115 %;
  - después del ensayo, **ALTA se bajó a 110 %**, porque 115 % casi satura (97 %) y aporta pocos pares discordantes.
- **Ensayo:** SIM_5D, situaciones por réplica, 3 niveles × 40 réplicas × 2 algoritmos = **240 corridas**, Ta = 2 s, 7 hilos (8 núcleos físicos), 2.6 h de reloj (4.6 min por corrida). Salidas en `salidas/verificacion_etapa26/` (no versionada): `ensayo_SIM_5D_SINTETICO.csv` y `analisis/`.

**Variable principal: % de corridas con colapso (McNemar exacta, pares TABU/AG en la misma situación):**

| Nivel | Pares | TABU | AG | Ambos | Solo TABU | Solo AG | Ninguno | p |
|---|---|---|---|---|---|---|---|---|
| BAJA (95 %) | 40 | 10 % [3, 24] | 20 % [9, 36] | 1 | 3 | 7 | 29 | 0.34 |
| MEDIA (105 %) | 40 | 45 % [29, 62] | 57.5 % [41, 73] | 12 | 6 | 11 | 11 | 0.33 |
| ALTA (115 %) | 40 | 100 % [91, 100] | 95 % [83, 99] | 38 | 2 | 0 | 0 | 0.50 |
| **Global** | 120 | 51.7 % | 57.5 % | | 11 | 18 | | **0.26** |

- **GEE** (colapso ~ algoritmo + nivel, pares como grupos): odds ratio TABU/AG = 0.645, p = 0.19.
- **Robustez:** sin los 10 colapsos por «destino bloqueado» (5 por algoritmo, en las mismas situaciones: los deciden los datos), el resultado es el mismo (p global = 0.26).
- **Lectura:** TABU colapsa algo menos que AG en BAJA y MEDIA (11 pares contra 18), pero **la diferencia no es significativa**. Con 120 pares solo se detectarían diferencias de unos 20 puntos, y la observada es de unos 6.

**Desempates (pruebas pareadas):**

| Variable | BAJA | MEDIA | ALTA |
|---|---|---|---|
| Tiempo hasta el colapso (log-rank) | sin diferencia (p = 0.19) | sin diferencia (p = 0.33) | sin diferencia (p = 0.96) |
| Costo por pedido (S/, TABU vs. AG) | 188.1 vs. 186.3, sin diferencia | 195.7 vs. 193.0, sin diferencia | 196.7 vs. 193.7, sin diferencia |
| km por pedido | AG 1.4 % menos (p = 0.01) | AG 1.6 % menos (p = 0.04) | sin diferencia |
| Cambios de unidad (mediana) | **TABU 14.5 vs. AG 185** (p < 10⁻¹⁹) | **TABU 12.5 vs. 174.5** | **TABU 11.5 vs. 117.5** |

- **Regla de decisión** (% de colapsos → tiempo hasta el colapso → costo por pedido → estabilidad): **TABU en los tres niveles, decidido por la estabilidad.** Es preliminar: son datos sintéticos.
- **Hallazgo que afecta la justicia de la comparación:**
  - **el AG usa en promedio 2 752 ms por replanificación, frente a Ta = 2 000 ms; TABU usa 2 003 ms.**
  - El AG revisa el presupuesto al terminar cada generación, y con estas cargas una generación es larga. Así recibe cerca de un 38 % más de cómputo que TABU.
  - Hay que corregirlo antes del experimento con los datos oficiales: revisar el reloj también dentro de la generación, en el evaluador de cada hijo.
- **Réplicas:**
  - Discordancia combinada psi = 0.24.
  - Detectar 20 puntos requiere 49 pares en total para la prueba global (≈ 17 por nivel con 3 niveles); 15 puntos requieren 90 en total.
  - La diferencia observada (unos 6 puntos) necesitaría varios cientos de pares. Si en los oficiales se mantiene, la decisión la tomarán los desempates.

## Etapa 27: el AG respeta Ta dentro de la generación

- **Problema (etapa 26):**
  - El AG revisaba el presupuesto solo al terminar cada generación. Con cargas altas una generación es larga, y más aún si varias corridas comparten la CPU.
  - En el ensayo (7 hilos, nivel MEDIA) el AG usaba **2 601 ms de media y hasta 3 823 ms** con Ta = 2 000 ms, mientras TABU usaba 2 003 ms: el AG tenía más cómputo.
  - En modo por evaluaciones pasaba lo mismo: con tope 45 hacía 59 evaluaciones.
- **Cambio (`AlgoritmoGenetico.ejecutar`):**
  - El presupuesto se revisa **antes de cada hijo**. Si se agota, la generación queda incompleta y sus hijos ya evaluados cuentan.
  - En la población inicial, si se agota, se conservan los individuos ya evaluados. Siempre queda al menos uno: el primero es el plan vigente sembrado.
  - La lógica del AG (torneo, OX, mutación, búsqueda local, Split) no cambia.
- **Verificación *(SINTETICO)*, SIM_5D nivel MEDIA:**

| Condición | Antes: medio / máx. (ms) | Después: medio / máx. (ms) |
|---|---|---|
| 1 hilo (réplica 1) | 2 074 / 2 224 | 2 007 / 2 029 |
| 7 hilos (ensayo, 40 réplicas; después, 7 réplicas) | 2 601 / 3 823 | 2 050 / 2 200 |

  El exceso que queda, unos 50 ms, es la decodificación del último hijo y la final. TABU usa 2 003 ms.
- **Pruebas:**
  - `PresupuestoAgTest` tiene 3 pruebas: tope de evaluaciones a mitad de generación, tope agotado en la población inicial y tiempo por llamada.
  - Las dos primeras **fallan con el código anterior** (59 y 30 evaluaciones) y pasan con el nuevo.
  - **Total: 75 pruebas, todas pasan.** `Main` no cambia (708/672/672 y 816/816/816).
- **Consecuencia para el ensayo de la etapa 26:** el AG corrió con cerca de un 30 % más de cómputo que TABU. Aun así no hubo diferencia significativa en el % de colapsos. Hay que repetir el ensayo, o correr directamente el experimento con los datos oficiales, con esta corrección.

## Etapa 28: datos oficiales, ventanas reales y experimento completo (SI-26)

- **Datos oficiales** en `juego_de_datos/`, publicados por el profesor y no versionados:
  - ventas y bloqueos mensuales de 2026-01 a 2028-12;
  - mantenimiento de 2026-09/10.
  - Los 36 meses pasan `ValidadorEntradas` sin errores; solo hay avisos de clientes ubicados en un almacén.
- **La demanda del profesor crece mes a mes:** 5 000 pedidos por mes en cada vez menos días. Va del 9 % de C_max (2026-01) al 73 % (2026-09), 106 % (2027-01) y 350 % (2028-12). C_max oficial = 1 296 paquetes/día.
- **Correcciones:**
  1. `MapaVial` compartido entre corridas en paralelo: sus cachés no son seguras entre hilos. Con los bloqueos oficiales la memoria se agotó, y podía dar distancias equivocadas. Error introducido en la etapa 24. Ahora `ExperimentoSimulacion.copiar` da un mapa propio a cada corrida.
  2. `Mantenimiento.leer` ignoraba el mes: el archivo oficial trae septiembre y octubre, y al simular septiembre se aplicaban 37 mantenimientos en lugar de 19. Ahora se filtra por el mes de las ventas.
  3. El análisis usaba la hora absoluta del mes como tiempo hasta el colapso; ahora usa `horas_desde_inicio`.
  4. Los eventos de cada corrida ya no se guardan en memoria hasta el final.
- **Ventanas reales** (decisión del equipo, SI-26):
  - `--situaciones ventanas --carpeta-ventas --carpeta-bloqueos --meses NOMBRE=aaaamm-aaaamm,... --paso-ventana N`.
  - Cada situación es un tramo real de 5 días, con los pedidos, bloqueos y mantenimientos de su mes, que termina antes del último pedido del archivo. Los niveles son grupos de meses.
- **Calibración previa** (septiembre, 4 réplicas): la demanda real de septiembre (73 %, días 1-5) dio 0 de 8 corridas con colapso. Con carga remuestreada al 90-115 %, colapsa entre 38 % y 75 %. Por eso se eligieron meses reales de 78 a 115 %.
- **Pruebas:** hay 4 nuevas (mapa propio por corrida, ventanas comunes a ambos algoritmos, ventanas dentro de los días con pedidos con niveles por grupo, mantenimiento por mes). **Total: 79 pruebas, todas pasan.**

**Experimento oficial** (SIM_5D, Ta = 2 s, 7 hilos, 206 corridas, 1.7 h de reloj). Salidas en `salidas/verificacion_etapa28/` (no versionada): `experimento_oficial_SIM_5D.csv` y `analisis/`.

| Nivel (meses reales) | Carga | Pares | % colapso TABU | % colapso AG | Solo TABU | Solo AG | p (McNemar) |
|---|---|---|---|---|---|---|---|
| BAJA (2026-09/10) | 78 % | 40 | 27.5 [15, 44] | 25.0 [13, 41] | 4 | 3 | 1.00 |
| MEDIA (2026-11/12) | 98 % | 35 | 34.3 [19, 52] | 42.9 [26, 61] | 3 | 6 | 0.51 |
| ALTA (2027-01/02) | 115 % | 28 | 89.3 [72, 98] | 92.9 [76, 99] | 1 | 2 | 1.00 |
| **Global** | | 103 | **46.6** | **49.5** | 8 | 11 | **0.65** |

- **GEE:** odds ratio TABU/AG = 0.85, p = 0.49. **Sin los colapsos por destino bloqueado** (el ruido que afecta a ambos): global, solo TABU 7 pares y solo AG 9, p = 0.80.
- **Potencia:** con psi = 0.18, 103 pares alcanzan para detectar diferencias de unos 15 puntos (65 pares necesarios). La diferencia observada es de unos 3 puntos, así que **si existe, es pequeña**.

**Desempates (pruebas pareadas):**

| Variable | BAJA | MEDIA | ALTA |
|---|---|---|---|
| Tiempo hasta el colapso (log-rank) | sin diferencia (p = 0.77) | sin diferencia (p = 0.43) | sin diferencia (p = 0.76) |
| Costo por pedido (S/, TABU vs. AG) | 160.9 vs. **153.4** (AG 4.8 % menos, p < 10⁻⁹) | 161.8 vs. **160.2** (AG 1.0 % menos, p = 0.003) | sin diferencia |
| km por pedido | AG 6.4 % menos | AG 1.9 % menos | sin diferencia |
| Cambios de unidad (mediana) | **TABU 29** vs. 290 | **TABU 28** vs. 185 | **TABU 19.5** vs. 90.5 |
| Tiempo por replanificación | TABU 2 004 ms; AG 2 045 ms (Ta = 2 000) | | |

- **Regla acordada** (% de colapsos → tiempo hasta el colapso → costo por pedido → estabilidad):
  - **AG en BAJA y MEDIA**, decidido por el costo por pedido;
  - **TABU en ALTA**, decidido por la estabilidad.
- **Lectura:** los dos algoritmos son **equivalentes en lo principal**: colapsan en la misma proporción y al mismo tiempo. Se diferencian en un intercambio:
  - el AG es algo más barato con carga baja o media (1-5 % por pedido);
  - Tabú es mucho más estable: de 3 a 10 veces menos reasignaciones de unidades al replanificar.
- La elección final depende de cuánto pese cada criterio y queda para decisión del equipo.

## Etapa 29: tres corridas con semillas distintas y veredicto

- **Objetivo:** comprobar que la conclusión de la etapa 28 no depende del azar de los algoritmos, que pesa porque en cerca del 18 % de los tramos colapsa uno solo.
- **Cambios:**
  - `--semilla-base S`: la réplica r usa la semilla S + r en los algoritmos. Los tramos no cambian (los fija `carga.semilla_base`).
  - Análisis y `unir_csv.py`: el par TABU/AG se identifica por réplica, semilla y tramo, así que se pueden unir corridas.
  - Tabla «0b» por corrida.
  - La GEE se agrupa por tramo: con varias corridas es la prueba combinada válida, porque la McNemar global cuenta el mismo tramo varias veces.
- **Resultados** en `Resultados/` (versionados): `corrida1_semilla1000/`, `corrida2_semilla2000/`, `corrida3_semilla3000/` y `combinado/`, cada uno con su CSV, hashes, registro y análisis. Ver `Resultados/LEEME.md`.

| Corrida (semilla) | % colapso TABU | % colapso AG | Solo TABU / solo AG | p (McNemar) |
|---|---|---|---|---|
| 1 (1000) | 46.6 | 49.5 | 8 / 11 | 0.65 |
| 2 (2000) | 49.5 | 44.7 | 14 / 9 | 0.40 |
| 3 (3000) | 42.7 | 50.5 | 8 / 16 | 0.15 |
| **Combinadas (309 pares)** | **46.3** | **48.2** | 30 / 36 | **GEE p = 0.46** (odds ratio TABU/AG = 0.90) |

Por nivel, con las tres corridas combinadas: BAJA 27.5 % frente a 26.7 %, MEDIA 35.2 % frente a 43.8 % (p = 0.18) y ALTA 86.9 % frente a 84.5 %. Ninguno es significativo.

- **Veredicto sobre la variable principal:** los dos algoritmos son **equivalentes en el % de colapsos**. Ninguna corrida muestra diferencia significativa, la dirección cambia de una corrida a otra (en la 2 colapsa más TABU) y la prueba combinada tampoco la encuentra. El tiempo hasta el colapso tampoco difiere (log-rank p = 0.19 a 0.91).
- **Desempates, con las tres corridas combinadas** (los p son orientativos, porque repiten tramos; el sentido es el mismo en las tres):
  - Costo por pedido: AG 4.5 % más barato en BAJA y 1.4 % en MEDIA; igual en ALTA.
  - km por pedido: AG de 0.7 a 5.8 % menos.
  - Cambios de unidad (mediana): TABU 27 frente a 289.5 (BAJA), 27 frente a 175 (MEDIA) y 20 frente a 87 (ALTA).
- **Con la regla escrita** (costo antes que estabilidad): AG en BAJA y MEDIA, TABU en ALTA. Igual en las tres corridas.
- **Pendiente:** la decisión del equipo sobre el orden costo/estabilidad y, con ella, el algoritmo elegido.
- **Pruebas:** 79, todas pasan.

## Etapa 30: elección del algoritmo (SI-27)

- **Decisión del equipo: se elige la Búsqueda Tabú.**
- **Base:**
  - Con las tres corridas oficiales (etapa 29, 309 pares) los algoritmos empatan en el criterio del profesor (% de colapsos: Tabú 46.3 %, AG 48.2 %, GEE p = 0.46) y en el tiempo hasta el colapso.
  - En los desempates, Tabú reasigna de 4 a 10 veces menos pedidos entre unidades al replanificar, y el AG es de 1.4 a 4.5 % más barato por pedido con carga baja y media (igual con carga alta).
- **Orden de los desempates (SI-27):** tiempo hasta el colapso → **estabilidad** → costo por pedido. La estabilidad va antes que el costo por tres razones:
  1. el profesor pidió «replanificar, no planificar desde cero», y por eso la estabilidad ya estaba en la función objetivo (SI-16);
  2. un 1-5 % de costo pesa poco frente a reasignar cientos de pedidos (choferes y carga ya asignada);
  3. con carga alta el AG pierde incluso su ventaja de costo.
- El orden se precisó después de que el criterio principal empatara. Queda registrado así, con honestidad, en SI-27 y en el insumo de la exposición.
- **Cambios:**
  - `analisis/analisis_experimento.py` (`REGLA_SIMULACION`): la estabilidad ahora va antes que el costo.
  - Se regeneraron los análisis de las tres corridas y del combinado: **Tabú gana en BAJA, MEDIA y ALTA en las tres corridas y en el combinado, decidido por la estabilidad** (`Resultados/*/analisis/decision.md`).
- **Documentación:**
  - SI-27 en `docs/propuesta_cambios_IEN.md`;
  - `docs/insumo_exposicion.md` §9 (conclusión y cómo exponerla);
  - `Resultados/LEEME.md` y `docs/protocolo_experimento.md`.
- **Lo que se cede al elegir Tabú:** entre 1.4 y 4.5 % más de costo por pedido con carga baja y media, y de 0.7 a 5.8 % más km. No se cede nada en colapsos ni en tiempo hasta el colapso.

### Orden de carpetas

La raíz del repositorio queda solo con código, configuración, datos, documentación y resultados.

| Antes | Después |
|---|---|
| `ejecutar_pc1/2/3.bat` y `ejecutar_nivel.bat` en la raíz | `scripts/`. El script vuelve a la raíz (`cd /d "%~dp0.."`), así que las rutas de datos no cambian. Se ejecuta con `scripts\ejecutar_pc1.bat`. |
| CSV del experimento (`resultados_*.csv`) en la raíz | `salidas/` |
| PNG de `Main` en la raíz | `salidas/figuras/`. `Visualizadorrutas` crea la carpeta si no existe. |
| `verificacion_etapa26/` y `verificacion_etapa28/` en la raíz | `salidas/` |
| `Resultados/Experimento oficial PaqRap_1.html` | `Resultados/corrida1_semilla1000/resumen_corrida1.html` |
| `exposicion/` (diapositivas) sin versionar | sigue sin versionar, ahora en `.gitignore` |

- `salidas/` y `exposicion/` están en `.gitignore`.
- Se actualizaron las referencias en `README.md`, `Resultados/LEEME.md`, `docs/protocolo_experimento.md`, `docs/guia_del_codigo.md`, `docs/modulos_por_integrante.md` y `docs/insumo_exposicion.md`. Los avances de etapas anteriores conservan las rutas de su momento.
- **Pruebas:** se agregó una (`VisualizadorrutasTest`: la imagen se guarda aunque la carpeta no exista). **Total: 80 pruebas, todas pasan.**

## Etapa 31: las unidades entregan productos, no pedidos (SI-28)

**Indicación del profesor:** cada unidad recibe productos, no necesariamente el pedido completo. Hasta la etapa 30 un pedido de hasta 24 productos iba entero en una sola unidad. Con los datos oficiales de septiembre de 2026 (pedidos de 1 a 10 productos, media 5.5), **el 61 % no cabía en una bicicleta y el 20 % solo cabía en un auto**.

**Cambios** (todos en el evaluador y los operadores comunes; el AG no reparte por su cuenta, porque ya no se usa en la solución):

| Pieza | Qué hace |
|---|---|
| `Pedido.parte`, `Pedido.conCantidad` | Reparten los productos de una entrega en almacén; todas las partes comparten `idOriginal`. |
| `OperadoresVecindario.mejorPieza` | Si el pedido cabe entero a tiempo, va entero. Si no, una unidad lleva la pieza más grande que llega a tiempo y el resto queda para otra. La usan C&W, la reparación del plan vigente y la Inserción de Tabú. |
| `OperadoresVecindario.reparto` (operador de Tabú, `tabu.peso_reparto = 0.15`) | Divide una entrega entre dos unidades o une dos partes del mismo pedido; atributo tabú (pedido original, unidad). |
| `Compartido.evaluarRuta` | Partes seguidas del mismo pedido son **una visita** (una llegada, una hora de entrega). **H en productos**. La estabilidad de una parte nueva se mide contra la unidad de la entrega de la que salió (`idPadre`). |
| `Simulador.adoptarReparto` | Registra las partes que crea o une el planificador y verifica que se conserven los productos de cada pedido. |
| `reparto.productos=si` | `no` vuelve a la regla anterior; `parciales.estrategia` pasa a `ninguna`. |

**Pruebas:** hay 5 nuevas en `RepartoProductosTest`: dos motos llevan un pedido de 10, sin reparto queda sin asignar con H = 10, visita única, el operador Reparto conserva los productos y el simulador entrega los 10. Se ajustaron 4 existentes (H en productos; un pedido de 12 con una bicicleta ya no colapsa, porque ahora se reparte; una configuración explícita de reparto; contexto propio por corrida). **Total: 85 pruebas, todas pasan.**

## Etapa 32: solución integrada (planificador + visualizador web)

Entregable de la semana 8: la solución integrada y desplegada, con la GUI de los tres escenarios.

- **Planificador como servicio** (`ServidorWeb`):
  - usa el servidor HTTP que trae Java, sin dependencias;
  - corre una corrida por escenario (SIM_5D, COLAPSO y DIA_A_DIA), cada una en su hilo, y las tres pueden ir a la vez;
  - API REST en `docs/diseno/diagrama_integracion.md`;
  - planifica con Búsqueda Tabú sobre los datos oficiales desde la fecha que se elija (`CorridaWeb`, `DatosOficiales`, que también cruza el fin de mes).
- **Visualizador** (`web/index.html`):
  - parte del prototipo v03 del equipo, con la misma paleta, componentes y lógica de dibujo, pero sin el backend simulado en JavaScript: lee la instantánea cada segundo y la bitácora, y envía comandos;
  - el **mapa ocupa alrededor del 75-80 % del ancho y casi todo el alto**; los paneles van en una columna lateral con pestañas (Resumen, Flota y Bitácora) y los indicadores clave flotan sobre el mapa;
  - roles de control y observador; cualquier dispositivo ve la misma corrida.
- **Simulador:**
  - instantánea con lo que dibuja el visualizador: inicio, capacidad, km por unidad, entregas por plazo, utilización y estado «asignado»;
  - bitácora (`eventosJson`) y reporte (`reporteJson`);
  - **pedidos registrados en vivo** (`inyectarPedido`) para la operación día a día.
- **Replanificación ante pedidos urgentes (SI-29):** al analizar los colapsos de la simulación de 5 días con los datos oficiales, todos los casos por «destino bloqueado» eran pedidos de 4 h cuyo destino se bloquea entre 33 y 62 min después del registro. Entraban al plan en la siguiente replanificación periódica, cuando ya no había tiempo. Ahora su llegada dispara una replanificación (`simulacion.urgente_min = 120`).
- **Despliegue:** `scripts/compilar.sh` (sin Maven), `scripts/iniciar_servidor.sh/.bat`, `scripts/paqrap.service` (systemd) y `docs/despliegue_aws.md` (EC2; Vercel solo serviría para el frontend y exigiría HTTPS en el planificador).
- **Entregable:** `scripts/empaquetar_solucion.sh` genera `sol.integrada.sem08/PaqRap_sol_integrada_sem08.zip` desde el último commit.
- **Pruebas:** hay 4 nuevas en `SolucionIntegradaTest`: pedido registrado desde fuera, replanificación por pedido urgente, datos que cruzan el fin de mes y campos que lee el visualizador. **Total: 89 pruebas, todas pasan.**

**Simulación de 5 días con los datos oficiales, solo Tabú** (6 ventanas reales por nivel, paso de 5 días; BAJA = 2026-09/10, MEDIA = 2026-11/12, ALTA = 2027-01/02; salidas locales en `salidas/etapa31/`):

| Configuración | BAJA | MEDIA | ALTA | Sin colapso |
|---|---|---|---|---|
| Regla anterior: pedido entero, «urgentes», sin replanificación por urgencia | 5/6 | 4/6 | 1/6 | 10/18 |
| Reparto por productos (etapa 31) | 5/6 | 4/6 | 3/6 | 12/18 |
| Reparto + replanificación por urgencia (etapa 32, configuración por defecto) | **6/6** | 4/6 | 1/6 | 11/18 |

- El reparto por productos no empeora ningún nivel y mejora con carga alta.
- La replanificación por urgencia resuelve el colapso por bloqueo que había con carga baja (la ventana del 21/10).
- Con 6 ventanas por nivel y Ta medido en tiempo real, las diferencias en ALTA (3 frente a 1) están dentro del azar de una sola corrida por ventana; no son concluyentes.
- Los colapsos que quedan son de carga media y alta. La mitad son por «destino bloqueado» (pedidos de 4 h cuyo destino se bloquea poco después del registro; pregunta 17) y la otra mitad por llegada tardía con la flota saturada (ALTA = 115 % de C_max).

**Demostración (visualizador, SIM_5D desde el 16/09/2026, ritmo de 30 min):** terminó sin colapso. Hubo 796 entregas, 100 % en plazo y un costo de S/ 126 031, en 30.0 min reales. Uso de la flota: autos 17 %, motos 16 % y bicicletas 36 %; con el reparto, las bicicletas llevan partes de pedidos que antes no les cabían.

## Etapa 33: planificación por bloques con adelanto, lado del planificador (SI-30)

Indicación del profesor (semana 8): toda la simulación va en bloques, y el bloque siguiente se planifica antes de que empiece, para que el visualizador no se detenga ni salte. Diseño completo en `docs/diseno/propuesta_bloques.md`.

- **Cómo funciona** (`Simulador.planificarPorBloques`):
  - el tiempo se divide en bloques de `bloque.min` minutos **simulados** (por defecto 60; ver la decisión al final);
  - en el **corte** (`bloque.adelanto_min` = 30 antes del inicio del bloque) el simulador copia su estado, avanza la copia hasta el inicio del bloque con el plan vigente y planifica sobre ella. En el visualizador lo hace en otro hilo, así que el reloj no se detiene;
  - al empezar el bloque compara el estado real con el de la copia (`firma`). Si coinciden, aplica el plan tal cual, y cada unidad sigue desde donde estaba (`Resultado.saltos` cuenta los pasos a un nodo no vecino; da 0);
  - los pedidos que llegaron después del corte se **insertan** en ese momento (inserción del plan vigente reparado, sin correr Tabú) y el bloque siguiente los optimiza;
  - **vía de excepción** (pregunta 18): un pedido urgente (urgencia medida al inicio del bloque siguiente), una avería o un bloqueo en el camino replanifican en el instante y descartan el plan adelantado. En la operación día a día, el pedido que registra el operador también.
- **Código:**
  - la replanificación se dividió en `preparar` / `calcular` / `aplicarPlan`, que usan el modo periódico y los bloques por igual;
  - las transiciones programadas (averías, mantenimiento, reposición) pasaron a `aplicarTransiciones`;
  - las cachés de `MapaVial` están sincronizadas, porque con bloques el planificador y el simulador usan el mismo mapa desde hilos distintos;
  - `CorridaWeb` usa bloques siempre y rechaza un ritmo con el que el adelanto real quede por debajo de Ta;
  - el experimento acepta `--bloque N --adelanto M`. Sin esas opciones replanifica cada Sa, igual que en las etapas 28 a 31: el modo periódico no cambió (las 89 pruebas anteriores pasan y `Main` da 708/672/672 y 816/816/816).
- **Pruebas:** 8 nuevas en `BloquesTest`:
  - cada bloque usa el plan adelantado;
  - no hay saltos;
  - un pedido llegado después del corte entra al empezar el bloque;
  - un pedido urgente rompe el bloque;
  - en la operación día a día, el pedido registrado se planifica al registrarse;
  - en otro hilo da lo mismo;
  - con reloj real, el plan está listo antes del inicio del bloque;
  - el adelanto no puede superar al bloque.
  - **Total: 97 pruebas, todas pasan.**

**Verificación con los datos oficiales** (solo Tabú, MEDIA = 2026-11/12, 12 ventanas de 5 días, `--semilla-base 3000`, **Ta = 500 ms** para que corra rápido; salidas locales en `salidas/verificacion_bloques/`):

| Configuración | Colapsos | Bloques con plan adelantado | Saltos |
|---|---|---|---|
| Periódico, Sa = 60 min (como en el experimento) | 4/12 | — | 0 |
| Bloques de 2 h, adelanto 1 h, sin inserción | 7/12 | todos menos el primero | 0 |
| Bloques de 2 h, adelanto 1 h, con inserción | 11/12 | todos menos el primero | 0 |
| Bloques de 1 h, adelanto 30 min, sin inserción | 11/12 | todos menos el primero | 0 |
| Bloques de 1 h, adelanto 1 min (control) | 4/12 | todos menos el primero | 0 |
| **Bloques de 1 h, adelanto 30 min, con inserción** | **3/12** | todos menos el primero | 0 |

- **La mecánica es exacta:** en las 72 corridas con bloques, el estado proyectado coincidió siempre con el real, ningún bloque esperó al planificador y no hubo saltos.
- **El % de colapsos depende de cuánto espera un pedido nuevo para entrar al plan:**
  - sin inserción, un pedido espera hasta un bloque más el adelanto;
  - con inserción, hasta un bloque;
  - en el modo periódico, hasta Sa = 60 min.
  - Con la flota al 99 % de su capacidad, 30 min extra de espera bastan para colapsar. El control lo confirma: con adelanto de 1 min, los bloques de 1 h colapsan igual que el periódico.
- Con bloques de 2 h sin inserción, las ~90 replanificaciones por urgencia en 5 días compensaban en parte (7/12). Con la inserción, un pedido de 4 h normal ya no es urgente (le quedan al menos 2 h al empezar el bloque), pero 2 h de espera es demasiado.
- **Conclusión:** para no perder en el criterio principal, el bloque debe durar en tiempo simulado lo mismo que Sa, **1 h**, con 30 min de adelanto y la inserción. A ×60 son bloques de 1 min real; con 5 días en 30 min (×240), de 15 s. **Decisión del equipo: bloques de 1 h con 30 min de adelanto** (valor por defecto desde esta etapa). Volver a 2 h es cambiar `bloque.min=120` y `bloque.adelanto_min=60` y reiniciar el servidor. Con 30 min de adelanto, el ritmo «1 s = 20 min» del escenario hasta el colapso deja 1.5 s reales para planificar, menos que Ta, así que se quitó del visualizador. Con 12 ventanas y Ta = 500 ms es una comprobación, no el experimento: la diferencia entre 4/12 y 3/12 está dentro del azar.

**Decisiones del equipo sobre la etapa 33:**

| Tema | Decisión |
|---|---|
| Tamaño del bloque | 1 h simulada, planificada 30 min antes (`bloque.min=60`, `bloque.adelanto_min=30`) |
| Avería o pedido urgente durante un bloque (pregunta 18) | Se corta el bloque y se replanifica en el instante; se acepta la pausa breve (unos 2 s), porque son imprevistos raros. Falta que el profesor lo confirme |
| Ritmo de SIM_5D | 60 min por defecto (`sim5d.minutos_reales=60`); también 30 min. Se quitó «5 días en 15 min», fuera del rango que fijó el profesor |
| Tiempo de Tabú en los planes adelantados | La mitad del adelanto real, entre Ta y 10 s (`bloque.fraccion_ta=0.5`, `bloque.ta_max_ms=10000`): 7.5 s con 5 días en 60 min. Las excepciones siguen con 2 s |
| Repetir el experimento con bloques | No: los bloques cambian cuándo se calcula el plan, no el algoritmo |
| Pedidos «por planificar» en el visualizador | No se muestran: esperan como mucho 1 h simulada (30 s reales) |
| Operación día a día | En espera; por ahora el pedido que registra el operador se planifica al registrarse |

Además, el visualizador ya no ofrece el ritmo «1 s = 20 min» en el escenario hasta el colapso, porque con 30 min de adelanto quedaban 1.5 s reales para planificar, menos que Ta.

- **Pruebas:** se agregaron 2 más:
  - el plan adelantado usa su propio presupuesto;
  - el cálculo del presupuesto en la web.
  - **Total: 99 pruebas, todas pasan.**
- **Verificación en la solución integrada** (servidor web, SIM_5D desde el 10/11/2026 con los datos oficiales, 5 días en 60 min):
  - cada hora simulada, el bloque llegó planificado con adelanto, con Tabú usando 7 500 ms;
  - la inserción de los pedidos llegados después del corte tardó de 17 a 27 ms;
  - el reloj simulado siguió al real sin retraso: 256.5 min simulados frente a 256.7 esperados tras 128 s.

## Etapa 34: rediseño del visualizador

Pedido del equipo para aprovechar el espacio que piden los profesores. Solo cambia `web/index.html`; el planificador y la API no cambian.

- **Pantalla de inicio:**
  - al entrar se elige uno de los tres escenarios, en tarjetas centradas y con márgenes a los lados en cualquier tamaño de pantalla;
  - al elegir uno aparece su formulario de inicio (fecha, ritmo, flota y umbrales) con el botón **Iniciar**. Si ya hay una corrida en curso, ofrece verla;
  - el rol, el estado de la conexión y el enlace al registro de pedidos también están aquí.
- **Barras superiores eliminadas:** se quitaron la barra de PaqRap con las pestañas y la barra de datos de la corrida. El mapa ocupa todo el alto y todo el ancho que deja la barra lateral, y se vuelve a encuadrar solo al cambiar el tamaño de la ventana o al ocultar la barra lateral.
- **Barra lateral con cuatro secciones desplegables** (Simulación, Resumen, Flota y Bitácora). Cada nombre abre o cierra su sección, y al entrar a un escenario se abre Simulación. La sección **Simulación** reúne lo que antes iba arriba:
  - fecha de inicio, vehículos, ritmo, tiempo real transcurrido y hora real;
  - en grande, el tiempo operativo, con el día, la fecha, el turno, la alimentación y el tiempo transcurrido;
  - la barra de avance de los 5 días;
  - los botones Finalizar y Reporte, y el regreso a los escenarios.
- **Mapa:**
  - se quitaron los botones Rutas, Pedidos y Bloqueos, y queda Encuadrar;
  - paleta oscura, con retícula blanca semitransparente (líneas más marcadas cada 10 km) y rutas celestes.
- **Sin emojis:**
  - los vehículos son círculos de color con su letra (A, M, B) y los almacenes llevan un ícono dibujado en SVG;
  - las tarjetas de inicio usan íconos de línea en SVG;
  - las flechas desplegables están dibujadas con CSS.
- **Verificado en el navegador** con una SIM_5D en curso:
  - con 1440 × 860, el mapa mide 1100 × 860 px con la barra lateral y 1440 × 860 sin ella, y la retícula ocupa el 93-94 % del lado que la limita;
  - en pantalla angosta (700 px), las tarjetas se apilan y el mapa queda arriba, con las secciones debajo.
- **Ojo con la Guía del software en vivo:** el criterio 33 pide un mecanismo para mostrar u ocultar la línea de la ruta. Al quitar el botón Rutas, la ruta solo se aísla al elegir una unidad (se muestra solo la suya).

## Etapa 35: formulario de evaluación del software en «Conforme»

Encargo del equipo: dejar en «Conforme» los 126 ítems que aplican del formulario de evaluación del software (hoja `91.EvaSw`), incluidos los opcionales y las secciones F y G. Todo va en la rama `feature/etapa35-eval-sw`, un commit por tarea. Las reglas del planificador y del evaluador (`Compartido`, `Contexto`, `BusquedaTabu`) **no cambiaron**. El frontend sigue sin dependencias externas: los íconos son SVG en el mismo archivo. Las capturas de la verificación están en `salidas/capturas_etapa35/` (local).

**Decisiones del equipo:**

| Tema | Decisión |
|---|---|
| Sentido del semáforo de llenado | El que pidió la JP el 21-oct: bajo = rojo, medio = ámbar, alto = verde; vacío aparte (SI-31) |
| Unidades sin tareas | Vuelven al almacén más cercano con stock, solo en la web (SI-34) |
| Lectura de pedidos por bloques (A22) | Diseño aprobado tal cual (`docs/diseno/propuesta_lectura_incremental.md`, SI-33) |
| Operación día a día | Plan aprobado tal cual (`docs/diseno/propuesta_dia_a_dia.md`, SI-35) |
| Clase principal del proyecto (`pom.xml`) | `ServidorWeb`, en lugar de la plantilla `PaqRap` |

**Tarea 1, mapa (sección C y D):**
- íconos SVG de auto, moto y bicicleta que giran hacia donde avanza la unidad, con flecha de dirección;
- averías con un color por tipo y la marca del número; la instantánea trae hasta cuándo dura cada una;
- un solo semáforo de llenado para unidades y almacenes, con el estado vacío y el sentido en una constante (`SENTIDO_SEMAFORO`, SI-31);
- leyenda desplegable y botón de rutas (pendientes, recorridas u ocultas; criterio 33 de la Guía);
- cuatro relojes al minuto (fecha y hora simulada, tiempo simulado transcurrido, hora real y tiempo real transcurrido) y el tramo recorrido desde la última parada, punteado;
- fecha de inicio con campos propios (dd/mm/aaaa y hh:mm), que no dependen del idioma del navegador.

**Tarea 2, reloj y trayectorias (SI-32):**
- mientras la simulación espera al planificador, el reloj se pausa (`Reloj.pausa`) y al seguir no salta;
- una excepción descarta el plan adelantado sin esperarlo (antes lo esperaba hasta 7.5 s);
- `GET /api/corridas/{ESC}/bloques` da la línea de tiempo nodo a nodo del bloque en curso y del siguiente, y el visualizador la reproduce con su propio reloj en vez de interpolar entre fotos;
- medido en el navegador (20 s de SIM_5D): de unos 60 saltos de hasta 1.4 km a **ninguno**, también con una avería (la pausa dura de 1.5 a 2 s).

**Tarea 3, panel (sección E):**
- flota: carga en número, orden por ocupación, horas de salida y llegada y distancia por recorrer y recorrida; filtros combinables por tipo, semáforo (con vacío), origen y estado; búsqueda por minutos y km al destino y al origen;
- almacenes en su propia sección: llenado, semáforo y, por almacén, los envíos en camino, por salir en X horas y entregados en las últimas X horas;
- envíos: cada pedido con todas sus partes, unidad, ruta, horas, hora límite y estado, con filtros;
- lo que no cumple los filtros se atenúa en el mapa (F15 a F18).

**Tarea 4, vinculación mapa-panel (sección F):**
- buscador por unidad, pedido, parte o producto;
- ruta anterior de un envío, a pedido, con sus escalas y los tramos recorridos a bordo de cada unidad (`GET …/historial?id=`);
- clic en el mapa abre la tarjeta o la fila del panel, y clic en el panel enfoca el mapa (almacenes, unidades y envíos);
- dos navegadores sobre la misma corrida: selección, filtros y orden son de cada uno; una avería registrada en uno la ven ambos (C06, G06).

**Tarea 5, lectura incremental (A22, SI-33):**
- `FuentePedidos` y `LectorVentasIncremental`: el simulador lee los pedidos línea a línea, solo hasta el bloque siguiente; nunca más de 1 h simulada por delante del reloj;
- el experimento sigue pasando listas: con 2 ventanas de MEDIA, TABU y AG, periódico y por bloques, **el CSV da idéntico** en las 59 columnas de resultados (`salidas/verificacion_etapa35/`).

**Unidades sin tareas (SI-34):** en la web, una unidad que queda sin ruta vuelve al almacén más cercano con stock. Antes, cada plan nuevo cancelaba su regreso y quedaba varada a mitad de camino.

**Tarea 6, operación día a día (SI-35):**
- el pedido del operador entra al plan del bloque siguiente; solo uno urgente replanifica al llegar;
- carga masiva (`POST …/DIA_A_DIA/pedidos/lote`, formato del profesor): cada línea se registra en su fecha y hora; las que ya pasaron o son inválidas se rechazan con su motivo;
- «Cerrar operaciones» y reporte de cierre con la **última planificación estable**: cada parada de cada unidad, con su carga y su hora estimada, el regreso al almacén, los pendientes y los pedidos que esperan el bloque. También va en el CSV;
- **corrección (revisión de la rama):** la lectura incremental agregaba los pedidos del archivo al final de la cola. Si la carga masiva había programado un pedido para más adelante, los del archivo que llegaban antes quedaban detrás de él y no entraban al plan hasta su hora (en la prueba, un pedido del minuto 100 con plazo de 4 h no se entregaba y la corrida colapsaba); los urgentes tampoco replanificaban. Ahora `Simulador.leerPedidos` inserta cada pedido, y su llegada urgente, en su lugar por hora (`insertarPorLlegar`, `insertarUrgente`), igual que la carga masiva. Con una lista ya ordenada (el experimento) el resultado no cambia. Prueba: `DiaADiaTest.unProgramadoFuturoNoRetieneALosDelArchivo`.

**Tarea 7, indicadores y cierre (sección G):**
- **indicadores globales con semáforo (G01 a G04):** ocupación de toda la flota operativa (suma de las cargas sobre la suma de las capacidades) y llenado de los almacenes intermedios en conjunto, en los indicadores sobre el mapa. Pasan a una segunda fila, o debajo de los botones, cuando no caben;
- el reporte con la última planificación estable se abre al terminar la SIM_5D, al cerrar el día a día y al llegar al colapso (G08 a G10);
- **corrección:** al terminar una corrida, su reloj seguía avanzando con el tiempo real, y la barra lateral mostraba una hora posterior al fin (por ejemplo, el día 7 de una SIM_5D). Ahora el reloj se detiene en el último instante (`Simulador.minutoDelReloj`; prueba `TrayectoriasTest.alTerminarElRelojSeDetiene`);
- **verificado en corridas reales** (datos oficiales, ritmo ×800; capturas `t7_03` a `t7_06`):

| Corrida | Resultado | Última planificación estable en el reporte |
|---|---|---|
| SIM_5D desde el 10/11/2026 | Sin colapso: 1 116 entregas, 100 % en plazo, S/ 176 129 | Aplicada el 14/11 a las 23:00: 22 unidades con ruta, 179 paradas |
| COLAPSO desde el 01/06/2027 (unos 357 pedidos por día) | Colapsó el 02/06/2027 a las 02:21 (26.4 h; causa: destino bloqueado) | Aplicada a las 02:00: 32 unidades con ruta, 262 paradas |
| COLAPSO desde el 01/01/2027 | **No colapsó en 30 días:** 5 016 entregas, 100 % en plazo, S/ 789 239 | Sin paradas pendientes al cierre |
| Día a día (×60, unas 2.5 h) | «Cerrar operaciones» | 6 unidades con ruta, 29 paradas |

- **Ojo con la fecha del escenario hasta el colapso.** Cada archivo mensual trae 5 000 pedidos, que cubren cada vez menos días: enero de 2027 llega hasta el día 20, y el horizonte de 30 días no alcanza a febrero. Desde el 01/01/2027 (la fecha anotada en B14), la solución actual entrega todo y no colapsa. Para mostrar el colapso conviene empezar en un mes con más demanda, por ejemplo el 01/06/2027;
- **G05** (permanencia mínima de las maletas en los aeropuertos) es del dominio aéreo. Lo más cercano en PaqRap es la hora de acondicionamiento en el cliente, que ya se cumple: `entrega.horas = 1` (`Compartido.HORAS_ENTREGA`) no cuenta dentro del plazo, pero retrasa las entregas siguientes de la unidad, y cada parada trae su hora de llegada y de fin. No se agregó ninguna regla.

**Pruebas:** 18 nuevas: `TrayectoriasTest` (7), `PanelTest` (2), `VinculacionTest` (1), `LecturaIncrementalTest` (2), `DiaADiaTest` (4), `IntegracionTest` (1) y `BloquesTest` (1). La prueba del día a día de `BloquesTest` cambió a la regla nueva. **Total: 117 pruebas, todas pasan.** Los cambios del visualizador se verificaron en Chromium (Playwright), con capturas.

## Etapa 36: indicadores fuera del mapa

Pedido del equipo (4-nov-2026): dejar el mapa sin marcos flotantes. Solo cambia `web/index.html`; el planificador y el simulador no se tocaron.

| Marco sobre el mapa (antes) | Ahora |
|---|---|
| Ocupación de la flota | Sección Flota, arriba de «Ordenar por» y «Sentido» |
| Llenado de almacenes | Sección Almacenes, arriba de «Semáforo de llenado» |
| En plazo | Solo en Resumen («Entregas en plazo») |
| Entregas | Solo en Resumen («Entregas realizadas») |
| Pendientes | Solo en Resumen («Pedidos vigentes» y «Pedidos en riesgo») |
| Costo | Solo en Resumen («Costo acumulado») |

- `pintarHud` se reemplazó por `pintarIndicadoresGlobales`, que pinta los dos indicadores aunque su sección esté cerrada.
- «Entregas en plazo», en Resumen, ahora se pone en rojo al colapsar, como hacía el marco que se quitó.
- **Punto abierto:** G01 a G04 del formulario dicen «mapa: indicadores global», y estos indicadores ya no están en el mapa. Falta confirmar con el profesor o la JP que cuentan como conformes en los paneles (`docs/evaluacion_software_etapa35.md`).

## Etapa 37: registro rápido de averías

El registro manual ya existía desde la etapa 32 (Resumen → Acciones de operación), pero estaba escondido. El profesor dijo que si registrar una avería toma más de dos minutos «ya pasó la oportunidad», y mencionó el clic sobre la unidad. Ahora hay dos accesos, solo para quien tiene el control, y ambos piden confirmación (decisión del equipo):

| Acceso | Cómo funciona |
|---|---|
| Botón «Registrar avería», en la esquina superior derecha del mapa | Abre el formulario de siempre (unidad y tipo). Es lo único en esa esquina. |
| Ficha del vehículo, debajo de «Paradas del plan» | Un botón por tipo, con el color de ese tipo en el mapa. Abre el mismo formulario con la unidad y el tipo ya elegidos. Solo aparece si la unidad está operativa y la corrida en ejecución. |

- Los botones de la ficha están fuera de `drBody`, que se repinta cada segundo y podría perder el clic. Quedan visibles aunque la lista de paradas sea larga.
- **`Simulador.inyectarAveria` ahora rechaza lo que no podría aplicar:** unidad inexistente, ya averiada o en mantenimiento, o corrida terminada. El servidor responde 400 con el motivo y el visualizador lo muestra; antes respondía `ok` sin aplicar nada.
- Si la unidad elegida deja de estar operativa con el formulario abierto, la selección queda vacía y pide elegir otra; antes pasaba sin aviso a la primera de la lista.
- Se quitó el botón de Resumen; «Acciones de operación» queda con el cambio de velocidad. El planificador, el evaluador común y el experimento no cambian.

**Pruebas:** 2 nuevas en `IntegracionTest` (119 en total). Verificado en el navegador desde el 16/09/2026 en SIM_5D, COLAPSO y DIA_A_DIA: la avería se registra desde la ficha y el formulario en los tres escenarios. En SIM_5D, la unidad sigue operativa mientras el formulario está abierto y después de cancelar; se rechazan una segunda avería y una unidad inexistente. Los accesos se ocultan con la clase `observer`.

## Etapa 38: revisión del profesor del 14-nov-2026

En la reunión del 14-nov-2026 (1 h 05 min, grabada; la transcripción la tiene el equipo) el profesor revisó la SIM_5D en el visualizador y pidió cambios de forma: «el mapa está bien en varios aspectos, solo algunos con temas de forma menor». Rama `feature/etapa38-revision-profesor`, desde `main` en `e445491`. El planificador, el evaluador común y el experimento **no cambian**.

| Lo que pidió el profesor | Qué se hizo |
|---|---|
| La pantalla de inicio de cada escenario solo con la fecha, la hora y el botón Iniciar; los archivos y los parámetros son otras opciones del menú, que se configuran una vez | Inicio con solo fecha y hora. Opciones nuevas en la pantalla de escenarios: **Parámetros** (flota, ritmo de cada escenario y umbrales del semáforo, guardados en el servidor y válidos para todos los navegadores; SI-36) y **Carga de archivos** (ventas y bloqueos de un mes y el mantenimiento, validados antes de guardarlos aparte de `juego_de_datos/`; SI-37) |
| El mensaje «Esta corrida no se ha iniciado» confunde mientras la corrida arranca | «Iniciando la corrida…» hasta que llega la primera instantánea |
| Nada encima de la retícula: los clientes de los extremos deben verse; el mapa, tan alto como se pueda, con 3-4 mm de margen y los números de los ejes sin taparse, sin scroll | Encuadre con márgenes en píxeles (15 px arriba y 16 px bajo los números) y los números a una distancia fija de la retícula. Las acciones (Encuadrar, Acercar, Alejar, Rutas, Leyenda y Buscar) son íconos en una columna a la izquierda, fuera de la retícula |
| Íconos de almacenes y vehículos de menos de 2 cuadrículas, para no tapar los nodos vecinos, y sin círculos ni recuadros de fondo | Dibujo solo, con el color de su estado, de 1.6 cuadrículas; cambia con el zoom (`--cel`). Medido: 1.57-1.59 cuadrículas |
| Distinguir la moto de la bicicleta | Bicicleta de trazos delgados (como tubos) y moto más gruesa y llena (motor y tanque) |
| El central no en ámbar: el color de «lleno», con su nombre; rótulos livianos y datos al pasar el mouse con poco texto | Central con el color del llenado alto, borde blanco y el rótulo «Central»; cada almacén con su nombre corto. Tooltip «936/1 000» con el % sobre el color del semáforo |
| Rutas más finas y tenues; lo pendiente, segmentado | Pendiente segmentada (1.6 px, 55 % de opacidad); lo recorrido, punteado y más tenue |
| Los tiempos, en un control flotante que se mueva y se pliegue, con pocas letras: «Simulación F/H y Duración», luego «Actual», y al final el inicio; sin el ritmo | **Tablero** sobre el mapa que se arrastra y se pliega (cada navegador recuerda dónde lo dejó). También lleva los indicadores globales de la flota y de los almacenes (G01 a G04, que la etapa 36 había llevado a los paneles) |
| Filtros por tipo y por color a un clic, en ese control: una fila de botones con los vehículos y otra con los colores | Filtro rápido en el tablero: tipos con sus íconos y colores con el vacío. Es el mismo filtro de Flota (lista y mapa) |
| La avería, solo en el mapa, sin panel adicional | Clic derecho (o mantener presionado) sobre el vehículo: menú con los tres tipos y la confirmación ahí mismo. Se quitó el botón de la esquina (etapa 37); la ficha conserva sus botones |
| Panel con pestañas, plegado al inicio, más ancho, y filas compactas para ver más elementos sin scroll | Pestañas Corrida, Resumen, Flota, Almacenes, Envíos y Bitácora; empieza plegado (solo la columna de pestañas) y abierto mide 420 px. Flota en una línea por unidad (22 px; entran 36 de 37 sin scroll) con el detalle desplegable; Envíos en una línea por pedido y por parte |
| (Rúbrica del equipo, E11: el filtro por km solo tenía un límite) | Filtro de distancia «entre X e Y km», además de ≤ y ≥ |

**Decisiones del equipo (15-nov-2026):**

| Tema | Decisión |
|---|---|
| Carga de archivos | Subida real al servidor, validada y guardada aparte (`datos_cargados/`); no se permite con una corrida en ejecución |
| Parámetros | Del sistema, en el servidor (`config/sistema.properties`), iguales para todos los navegadores; solo los cambia el rol Control |
| Avería en el mapa | Menú sobre el ícono del vehículo con la confirmación en el mismo menú; sin el botón de la esquina |

- **Respuesta del profesor sobre el día a día:** al empezar a operar no hay datos anteriores; la tabla de envíos parte vacía. Ya se cumple: la corrida lee los pedidos desde la hora de inicio.
- **Pendiente:** el profesor dijo que mandaría un correo con todos los comentarios y que, con los ajustes, se puede presentar otra vez.
- **Pruebas:** 5 nuevas en `CargaYParametrosTest`: los archivos cargados reemplazan a los oficiales del mes y al quitarlos vuelven los oficiales; un archivo con errores no se guarda; los bloqueos y el mantenimiento cargados los usa la corrida; los parámetros se guardan y sobreviven al reinicio, y un cambio inválido se rechaza sin guardar. **Total: 124 pruebas, todas pasan.**
- **Verificado en Chromium** con una SIM_5D desde el 16/09/2026 (capturas en `salidas/capturas_etapa38/`, local): inicio, parámetros y carga de archivos; encuadre y tamaño de los íconos; tablero, filtro rápido y su posición recordada; avería desde el menú; pestañas, filas compactas y el rango de km. Sin errores en la consola.

**Ajustes del 18-nov-2026** (revisión de la rama frente a la transcripción de la reunión; solo `web/index.html` y documentación):

| Detalle encontrado | Ajuste |
|---|---|
| El tablero, en su lugar inicial (arriba a la derecha), tapaba la esquina noreste de la retícula (x 63-70, y 30-50) | Mientras no se mueva, el encuadre le reserva su ancho a la derecha (`reservaTablero`). Con el panel plegado la retícula no se achica; con el panel abierto se achica para que nada la tape. Si el usuario mueve el tablero, no se reserva nada |
| Quedaba el ritmo: «mostrados en 60 o 30 minutos» en la tarjeta de inicio y un selector en «Parámetros» | Se quitó la frase y el selector; el ritmo es fijo (SI-36) |
| Envíos abría con un párrafo explicativo | Plegado en «¿Cómo leer los identificadores?» |
| Tarjetas de almacén de cuatro líneas | Nombre, código y % en una línea; stock y unidades en otra; coordenadas y reposición al pasar el mouse; botones con rótulos cortos |
| Las notas internas del repositorio y `docs/despliegue_aws.md` decían que en la máquina virtual estaba la etapa 35 | Corregido: etapa 37 (`e445491`, 4-nov-2026), como en `feature/JL` |

**Ajustes del equipo, 18-nov-2026** (después de fusionar la etapa 38 a `main` en `f4bd756`; solo `web/index.html`):

| Pedido del equipo | Ajuste |
|---|---|
| Al cerrar el panel lateral, el tablero quedaba sobre la retícula y había que pulsar Encuadrar. Pasaba sobre todo si el tablero se había arrastrado alguna vez: el navegador recuerda esa posición y desde ahí no se le reservaba espacio | El encuadre le reserva espacio al tablero **del lado en que esté** (derecha por defecto o donde el usuario lo dejó; nunca más del 45 % del ancho). Mientras el usuario no haga zoom ni mueva el mapa, abrir o cerrar el panel (o cambiar el tamaño de la ventana) reencuadra solo. Si hizo zoom, movió el mapa o enfocó algo, se respeta su vista: solo se ajusta el tamaño, sin mover lo que se veía. El botón Encuadrar vuelve al modo automático |
| En Resumen → Riesgo de colapso, la nota «Solo avisa: el colapso lo declara el planificador…» no corresponde a un producto terminado | Se quitó |
| ¿Llevar los tiempos del tablero a una subsección de Resumen? | No: el profesor pidió expresamente que no estén en el panel lateral sino en un control flotante que se mueva y se pliegue (reunión del 14-nov, minuto 33) |

Verificado con una SIM_5D local desde el 16/09/2026 a 1600 × 900: con el tablero en su lugar y arrastrado a la izquierda, abrir y cerrar el panel nunca deja la retícula debajo del tablero; tras un zoom, la vista no se mueve; Encuadrar vuelve al modo automático.

## Etapa 39: entregable final (sol.final.v02)

- **Comentarios del código depurados** (`src/`, `web/index.html` y `config/parametros.properties`): se quitaron las referencias internas al historial de desarrollo que no explican el código (números de etapa, supuestos SI-nn, criterios del formulario de evaluación y de la hoja «Guía», notas «antes/ahora») y las líneas «Supuestos (docs/propuesta_cambios_IEN.md)» del Javadoc. Se conservan los comentarios que explican qué hace cada clase y método, los algoritmos y las reglas del problema. La trazabilidad de los supuestos sigue en `docs/propuesta_cambios_IEN.md`.
- **Integrantes en el código:** `PaqRap` (antes, la plantilla de NetBeans), `ServidorWeb` (clase principal) y `Main` llevan los nombres del equipo (Jose, John, Kevin y Miguel); el servidor los muestra al iniciar.
- Sin cambios de comportamiento: las 124 pruebas pasan con `mvn -o test`.
- Entregable: `sol.final.v02/sol_final_v02.zip`, generado con `git archive` desde el estado de esta etapa, sin los archivos internos del repositorio ni los ZIP de entregas anteriores.

## Etapa 40: versión final v03 (flota y juego de datos nuevos, sin datos precargados, operador y espectadores)

Correo del profesor del 27-nov-2026: la flota pasa a 28 autos, 52 motos y 64 bicicletas (capacidad 1 344 productos); hay ventas nuevas de 2026-01 a 2030-12 y el juego anterior vale para fechas anteriores al 20-dic-2026. Indicaciones del 25-nov: la solución final no trae datos (se cargan en los bloques A y B de la hoja de evaluación). Pedido del equipo: solo el dispositivo que inicia una corrida la opera.

| Cambio | Qué se hizo |
|---|---|
| Flota nueva (SI-38) | Valores por defecto 28/52/64 en «Parámetros» (`flota.*`); hasta 99 unidades por tipo (antes 30) en el servidor y el formulario |
| Mantenimiento | Se valida por formato (TA, TM o TB y dos dígitos), no contra la flota de 10/15/12: el archivo nuevo (144 registros) se carga sin errores; una unidad fuera de la flota vigente solo se avisa |
| Sin datos precargados (SI-39) | El ZIP y la VM no llevan `juego_de_datos/` ni `datos/`. Sin ventas del mes, SIM_5D y COLAPSO piden cargarlas en «Carga de archivos»; el día a día arranca sin archivo de ventas |
| Carga de archivos | Varios archivos a la vez; el mes sale del nombre (ventas.aaaamm.txt, bloqueo.aamm.txt). Fecha sugerida: el primer mes con ventas si la sugerida no está cargada |
| Operador y espectadores (SI-40) | Al iniciar, el servidor entrega una clave solo a ese dispositivo (se guarda en el navegador). Registrar pedidos o averías, cambiar velocidades y finalizar exigen la clave (403 sin ella). Los demás ven «Espectador»: sin acciones, con filtros. Parámetros y archivos solo sin corridas en ejecución (409). Se quitó el botón «Rol: Control/Observador» |
| Pedido imposible por bloqueo (SI-41) | Con `no_evaluable` también se excluye el pedido cuyo destino se bloquea antes de que se pueda llegar desde el almacén más cercano a la mayor velocidad. Las ventas nuevas con los bloqueos anteriores traen 2 en 28 meses |

**Pruebas:** `FlotaYRolesTest` (6) y una nueva en `DestinoBloqueadoTest`; se ajustaron 3 que suponían la flota anterior. **131 pruebas, todas pasan.**

**SIM_5D sin espera con la configuración de la web** (bloques de 1 h, adelanto de 30 min, Tabú con 7.5 s por bloque, 28/52/64, ventas nuevas, bloqueos del juego anterior, mantenimiento nuevo; `-Xmx1500m`). Carga = productos por día / C_max teórico (5 536):

| Inicio | Carga | Resultado |
|---|---|---|
| 16/09/2026 | 15 % | 5 días sin colapso, 100 % en plazo |
| 20/12/2026 | 21 % | 5 días sin colapso, 100 % en plazo |
| 10/03/2027 14:30 | 27 % | 5 días sin colapso, 100 % en plazo |
| 01/06/2027 | 33 % | 5 días sin colapso, 100 % en plazo |
| 15/08/2027 | 39 % | 5 días sin colapso, 100 % en plazo |
| 20/12/2027 | 47 % | 5 días sin colapso, 100 % en plazo (sin SI-41, colapso a las 36 h por c4222) |
| 01/06/2028 | 61 % | 5 días sin colapso, 100 % en plazo |
| 15/08/2028 | 65 % | 5 días sin colapso, 100 % en plazo (sin SI-41, colapso a las 88 h por c7243) |
| 20/12/2028 | 76 % | colapso a las 46 h (llegada tardía) |
| 01/06/2029 | 90 % | colapso a las 68 h; **con 12 s por bloque, 5 días sin colapso** |
| 15/06/2030 08:00 | 121 % | colapso a las 49 h |
| 20/12/2030 | 138 % | colapso a las 31 h |

- En todas: 0 bloques tardíos y 0 saltos. Hasta el colapso desde el 01/01/2027: 30 días sin colapso (tope). Para la demostración del colapso se sugiere el 01/06/2029 (unas 68 h).
- El presupuesto por bloque (`bloque.fraccion_ta`, `bloque.ta_max_ms`) se deja en 7.5 s por la VM de 2 núcleos; con más carga, más tiempo ayuda.
- **Verificado en Chromium** con el paquete v03 descomprimido (sin datos): sin ventas, la SIM_5D pide cargarlas; carga de ventas y bloqueos de dic-2026 a feb-2027 y del mantenimiento; SIM_5D desde el 20/12/2026 en tiempo real con 144 unidades; operador con Finalizar y avería (TA02); espectador sin acciones ni formulario de registro de pedidos; 403 sin clave y 409 en Parámetros con la corrida en marcha. **La SIM_5D web terminó los 5 días en 60 min reales sin colapso** (reporte: 448 entregas, 100 % en plazo, 1 avería), con otras cinco simulaciones ocupando la CPU. Día a día sin ventas del mes: arranca y el operador registra un pedido. Hasta el colapso en la web: ×600 exacto, sin pausas.

## Etapa 41: versión final v04 (uso de la flota y visualizador, revisión del 6 y 9-dic-2026)

Fuentes: transcripciones de las reuniones con el profesor (14-nov, 6-dic y 9-dic), su hoja de evaluación (`EVALUACION_REUNIONES.xlsx`) y la guía del equipo (`CRITERIO PROPIO.txt`). El punto central del 6 y 9-dic: **con 144 unidades, la mayoría no se movía** mientras unas pocas cargaban pedidos que esperaban; y toda la flota se detenía a la vez para alimentarse. Los cambios del planificador y del visualizador apuntan a lo mismo: que la simulación de 5 días use la flota y que se vea.

### Planificador (evaluador común, igual para ambos algoritmos)

| Cambio | Qué se hizo |
|---|---|
| Alimentación escalonada (SI-42) | Cada unidad para 1 h por turno, de 1 a 6 h después del cambio (07, 15 y 23 h) según su número. Nunca para toda la flota a la vez. `turnos.alimentacion_escalonada=si` |
| Costo de espera (SI-43) | Con estado, cada producto suma S/ 3 por hora hasta su entrega (`plan.costo_espera_hora=3`). Va a S, nunca a H |
| Pieza por uso de flota (SI-43) | Si un pedido cabe entero, se compara el costo por producto con el de una pieza de 8 o 4 productos en una moto o bicicleta |
| Ventana de urgencia (SI-44) | `simulacion.urgente_min` de 120 a 240: un pedido de 4 h corta el bloque y se replanifica en el instante |

**Uso de la flota, 36 h desde el 15/08/2029 08:00** (ventas 2026-2030, Ta = 1 s, mismo modo que la web: bloques, regreso sin tareas):

| Configuración | Unidades con entregas (de 144) | Autos / motos / bicis | Activas por hora (media / máx.) | Productos entregados | Tarde |
|---|---|---|---|---|---|
| v03 | 64 | 28 / 15 / 21 | 20 % / 33 % | 4 597 | 0 |
| + costo de espera 3 | 77 | — | — | 6 725 | 0 |
| + pieza por uso de flota | 134 | — | 39 % / 59 % | 7 093 | 0 |
| **v04 (+ alimentación escalonada)** | **142** | 28 / 50 / 64 | — | **7 238** | **0** |

**Prueba del profesor (9-dic): dos grupos simultáneos** (`2032-02-01 08:00`, 24 h): 60 pedidos de 20 productos a la esquina superior derecha con 36 h y, 40 min después, 60 de 20 a la esquina superior izquierda con 4 h:

| urgente_min | Costo de espera | Ta | Resultado |
|---|---|---|---|
| 120 (v03) | 0 o 3 | 1 s | colapso a las 4.7 h |
| 240 | 0 | 2 s | 1 producto tarde |
| 240 | 1 | 1 y 2 s | colapso |
| **240** | **3** | **2 s** | **sin colapso, 98 unidades usadas** |
| 240 | 3 | 4 s | sin colapso, 92 unidades |

Decisión: costo de espera 3 y urgencia 240 min.

**SIM_5D completa desde el 15/08/2029 08:00** (5 días, Ta = 2 s por planificación, modo de la web; ambas con alimentación escalonada):

| Configuración | Resultado | Productos entregados | En plazo | Activas por hora (media / máx.) | Planificaciones |
|---|---|---|---|---|---|
| Sin costo de espera, urgencia 120 min (como la v03) | **colapso a las 77.8 h** (llegada tardía de c2630) | 23 289 | 99.8 % | 34 % / 61 % | 238 |
| **v04: costo de espera 3, urgencia 240 min** | **5 días sin colapso** | **25 849** | **100 %** | **44 % / 76 %** | 493 |

En ambas las 144 unidades entregan algo en los 5 días; la diferencia está en cuántas trabajan a la vez. Medido con un banco de medición local que corre la simulación igual que la web.

### Visualizador (SI-45)

| Punto del profesor | Qué se hizo |
|---|---|
| Rutas: solo de las unidades que salieron y hasta su próxima parada | Se dibuja solo el tramo hasta el destino actual de cada unidad en movimiento (no las que atienden ni las que esperan en un almacén); se borra al recorrerlo. Más finas. La unidad elegida muestra además el resto de su plan, tenue |
| Tablero: solo tiempos y flota/almacenes, sin «F/H» ni «Duración» | Dos grupos con el título sobre el borde («Simulación», «Actual»), fecha y hora grandes y duración con cronómetro; debajo, los indicadores de flota y almacenes. Día, turno e inicio al pasar el mouse |
| Filtros a la izquierda, sin tapar el mapa | El filtro por tipo y por color pasa a una lista vertical debajo de los botones del mapa, con el contador de unidades; se achica en pantallas bajas |
| No acercar al elegir | Almacén, vehículo o envío elegido: anillo que late sobre él y resaltado; sin zoom (solo se desplaza si está fuera de la vista) |
| Flota: qué lleva cada vehículo | La fila muestra minutos y km hasta el destino; al elegir la unidad, los envíos y productos a bordo y los planificados con su hora de entrega. La ficha muestra sus horas de alimentación |
| Almacenes | En camino, salen en X h y entregados en X h, con envíos y paquetes (ya estaba; el almacén elegido queda resaltado en el mapa) |
| Reporte sin terminar | El botón Reporte funciona con la corrida en curso (reporte parcial, exportable a CSV) e incluye unidades usadas por tipo |
| Íconos | Vehículos de 1.3 cuadrículas (antes 1.6); número de unidades cuando hay varias en un nodo; pedidos de tamaño fijo |

**Pruebas:** `UsoDeFlotaTest` (5: hora de alimentación por unidad, alimentación sumada en la hora de cada unidad, costo de espera en S y nunca en H, sin estado no cambia, y la moto libre que lleva una pieza solo con costo de espera). Tres pruebas que aíslan otra regla (holgura en `CincoDiasTest` y `LimiteEfectivoTest`, pausas del reloj en `TrayectoriasTest`) fijan el costo de espera en 0. **136 pruebas, todas pasan.**

**Verificado en Edge** (servidor local, SIM_5D desde el 01/06/2027): tablero con los dos grupos y los indicadores, filtro rápido en la columna izquierda (termina 10 px antes del borde del mapa), solo los tramos de las unidades que ya salieron, número de unidades juntas, unidad elegida resaltada sin cambiar el zoom con sus envíos a bordo y sus horas de alimentación, y reporte parcial a las 10 h con las unidades usadas por tipo (2/28 autos, 22/52 motos, 56/64 bicicletas). Sin errores en la consola.

**Entregable:** `sol.final.v04/sol.final.v04.zip`, sin archivos internos del equipo, entregas anteriores ni datos (`juego_de_datos/`, `datos/`), como la v03.

## Etapa 42: paquetes en ruta de cada vehículo en la ficha

Observación del equipo al revisar la v04: al elegir un vehículo no se veían los paquetes que lleva. La ficha solo mostraba el código de cada envío a bordo, y el detalle de la fila del panel era pequeño y quedaba dentro del grupo plegado de motos o bicicletas.

| Antes | Ahora |
|---|---|
| «Productos a bordo»: solo los códigos de los envíos | «En ruta a bordo: N envíos · M paquetes»: por envío, la cantidad, los paquetes (·p1 a ·pN), el destino, la entrega estimada y la hora límite, en el orden de entrega; un clic muestra su ruta |
| Los envíos planificados no aparecían en la ficha | «Por cargar (planificados)»: los envíos del plan que la unidad todavía no carga |
| Detalle de la fila en letra pequeña y tenue | Letra más grande y con contraste |

Criterios E04 (envíos que traslada) y E05 (productos que traslada).

### Fila desplegada de Flota y pestañas de Almacenes

- **Flota:** al desplegar la fila de un vehículo (flecha), sin elegirlo, también se ven sus envíos y paquetes: «En ruta a bordo» y «Por cargar (planificados)». Por envío: pedido, cantidad, paquetes (·p1 a ·pN), destino, entrega estimada y hora límite, en el orden de entrega.
- **Almacenes:** las pestañas decían, por ejemplo, «Salen 4 h 2 · 21». Eso significaba 2 envíos con 21 paquetes que salen de ese almacén en las próximas 4 h. Ahora dicen «En camino / Salen (próx. 4 h) / Entregados (últ. 4 h)» y debajo «N envíos · M paq.». Se agregó una leyenda con el significado de cada una.

### Replanificación continua, sin pausar el reloj (SI-46)

Observación del equipo: el aviso «Replanificando · reloj en pausa» aparecía cada pocos minutos y la simulación se congelaba unos 2 s. En la v04 había más pausas que en la v03 (493 frente a 238 replanificaciones en 5 días), porque la urgencia pasó a 240 min.

Ahora una excepción (pedido urgente, avería o bloqueo en el camino) no detiene el reloj:
- las unidades siguen con su plan;
- Tabú optimiza en otro hilo sobre la copia proyectada a la excepción más un margen;
- el plan rige desde ese instante.

El margen es el tiempo real que necesita el planificador, convertido a minutos simulados, con un máximo de 2: 6 s reales en el día a día (×1) y 2 min simulados en SIM_5D (×120). Si a ese ritmo el tramo dura menos que lo que necesita el planificador, el reloj va más lento en el tramo, sin detenerse. El visualizador sigue ese ritmo y precarga la trayectoria del plan nuevo; si su reloj quedó adelante, avanza más despacio en vez de quedarse quieto. Con `simulacion.replan_continua=no` se vuelve al modo anterior.

SIM_5D desde el 15/08/2029, 5 días con Ta = 2 s, ejecutado con `BancoFlota` (sin reloj; el ritmo ×120 solo fija el margen):

| | Instante con pausa (v04) | Continua (etapa 42) |
|---|---|---|
| Colapso | no (5 días) | no (5 días) |
| En plazo | 100 % | 100 % |
| Productos entregados | 25 998 | 25 819 |
| Costo (S/) | 625 432 | 619 793 |
| Unidades activas por hora (media) | 44 % | 45 % |
| Planes con el reloj detenido | 265 excepciones | 0 (solo el primero, antes de empezar) |

En la prueba de los dos grupos del profesor (1 200 productos a 8 h y 1 200 a 4 h), al ritmo del visualizador, colapsan a las 4.7 h los dos modos. Es un caso límite: con 0 minutos de retraso tampoco cumple siempre. La replanificación continua no lo empeora.

Verificación en vivo (servidor con los parámetros de la v04, 110 s en cada escenario, con averías y pedidos urgentes inyectados):
- SIM_5D: 0 instantes con pausa, el reloj nunca retrocede y el ritmo baja a ×41 mientras se optimiza.
- Día a día: 0 pausas; el pedido urgente y la avería se replanifican en unos 6 s.
- Edge: no aparece el aviso de pausa y el reloj mostrado nunca queda quieto más de 0.2 s.

Hay 140 pruebas (4 nuevas, en `TrayectoriasTest`), todas pasan.

## Etapa 43: la prueba del día a día del profesor (SI-47)

Prueba OpeDiaDia del 17-dic-2026, presentada en local porque la VM no estaba disponible: bloqueo de (23,17) a (50,17) todo diciembre; primera ronda de 16 pedidos de 90 productos con plazo de 36 h en la esquina noreste (x 62 a 69, y 47 y 49) y, unos minutos después, segunda ronda de 16 pedidos de 70 productos con plazo de 4 h en la esquina noroeste (x 1 a 8). El profesor esperaba que la primera ronda hiciera salir a todos los vehículos y que la segunda obligara a redirigirlos.

| Lo que pasó | Causa | Corrección (solo en el día a día) |
|---|---|---|
| Salieron 24 autos y 2 bicicletas | El pedido manual iba como una entrega de 90, que no cabía en ninguna unidad, y el reparto tomaba siempre la pieza más grande a tiempo: un segundo viaje de auto | El pedido manual se divide en partes de hasta 24; cada producto cargado en una RECARGA paga S/ 200 en S y la pieza que gana es la de menor costo por producto. Salen las 144 unidades |
| Los pedidos de 36 h esperaban hasta 1 h | Entraban al plan del bloque siguiente | Cada pedido registrado replanifica al llegar (`diaadia.urgente_min` = 2400) |
| La segunda ronda no redirigió a nadie | Los productos a bordo quedaban atados al pedido para el que se cargaron | Intercambio de productos a bordo: una unidad en ruta entrega al urgente los productos que llevaba para un pedido de 36 h, se redirige, y ese pedido vuelve al almacén. En la bitácora: «intercambio a bordo: TA05 lleva a …» |
| Unidades llenas iban a un almacén intermedio | Una RECARGA que no cargaba nada quedaba en el plan si el almacén estaba de paso | La RECARGA vacía no se recorre ni se muestra (en todos los escenarios) |
| (en la prueba local de la etapa) la corrida se detenía con «Reparto inconsistente» | Dos `preparar` en el mismo instante repetían ids de partes | El contador de ids avanza al adoptar el reparto (en todos los escenarios) |

Resultado con la prueba del profesor: `PruebaProfesorDiaADiaTest` (determinista) y el servidor web a ×20 con las mismas dos rondas: 144/144 unidades cargadas antes de la segunda ronda, unos 90 a 100 intercambios, ninguna recarga vacía en almacenes intermedios y sin colapso pasada la hora límite de los pedidos de 4 h. Hay 141 pruebas, todas pasan.

En SIM_5D y COLAPSO solo cambian la RECARGA vacía y el contador de ids, pero el colapso llega más tarde: el 01/06/2029, que en la v04 colapsaba a unas 68 h, llegó a 112 h sin colapso. Para la demostración del colapso se usa ahora el **20/12/2030**, que colapsa a las 43.5 h simuladas (unos 17 min reales).

**Entregable:** `sol.final.v05/sol.final.v05.zip`, sin archivos internos del equipo, entregas anteriores ni datos (`juego_de_datos/`, `datos/`, `datos_dia_a_dia/`), como la v04. Verificado descomprimido: compila con Java 21 y, sin datos precargados, corren a la vez la prueba del día a día del profesor (×20: 144/144 unidades, 102 intercambios, sin colapso ni recargas vacías), SIM_5D desde el 15/01/2027 (36 h simuladas, 100 % en plazo) y COLAPSO desde el 20/12/2030. Cómo presentar las tres operaciones: [guia_presentacion.md](guia_presentacion.md).
