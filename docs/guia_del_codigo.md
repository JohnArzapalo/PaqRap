# Guía del código de PaqRap

Guía para que cada integrante entienda y defienda el código. Todo está en el paquete `pe.edu.pucp.gamesoft.paqrap` (`src/main/java/...`); las pruebas están en `src/test/java/...`.

---

## 1. Mapa de clases por módulo

### 1.1 Modelo de datos
| Clase | Responsabilidad |
|---|---|
| `TipoUnidad` | Tipos AUTO / MOTO / BICICLETA: capacidad (24/8/4), costo por km (8/6/3) y velocidad configurada (`parametros.properties`, fija). Un cambio en caliente rige solo en su simulación (`Contexto.velocidad`, `Simulador.velocidad`; etapa 24). |
| `UnidadTransporte` | Una unidad de la flota (código TA01…TB12 y tipo). |
| `Almacen` | Almacén con código y coordenadas (central, Nor-Oeste, Este). |
| `Pedido` | Una **entrega** (un pedido o una parte suya): posición, cantidad, plazo, registro y origen de los paquetes (en almacén, `aBordoDe` o `enAveriada`). Las unidades entregan **productos** (SI-28): `parte` y `conCantidad` reparten los productos de una entrega entre unidades; todas las partes comparten `idOriginal`. |
| `ParadaAlg` | Parada de una ruta: ENTREGA, RECARGA (en un almacén) o TRASVASE (en una unidad averiada). |
| `TipoParada` | Tipos de parada. |
| `RutaAlg` | Ruta de una unidad: lista de paradas, km y costo. |
| `Solucion` | Plan completo: rutas, entregas sin asignar, H (productos sin asignar + productos tarde, SI-28) y S (costo). |
| `Parametros` | Lee `config/parametros.properties`, con los valores del enunciado por defecto. |

### 1.2 Evaluación y contexto (núcleo común a ambos algoritmos)
| Clase | Responsabilidad |
|---|---|
| `Contexto` | "El mundo" en el instante de planificar: instante base, mapa vial, almacenes con stock, posición y hora de inicio de cada unidad, unidades averiadas, plan vigente, regla de destino bloqueado, hora límite efectiva (`limiteEfectivo`), penalidad de estabilidad, **alimentación escalonada** (`desfaseComida`: cada unidad come 1 h dentro de su turno, de 1 a 6 h después del cambio de las 07, 15 y 23 h, según su número; `comida(unidad)`, `finConAlimentacion(inicio, duración, desfase)`) y **costo de espera** (`costoEsperaHora`, S/ por producto y hora hasta la entrega, solo con estado). Es por hilo; el contexto por defecto reproduce el modelo simple de `Main`. |
| `Compartido` | Función objetivo: `evaluarRuta` (una pasada: tiempos, km, costo, tardanzas y factibilidad; partes seguidas del mismo pedido son una sola visita, `mismaVisita`), `evaluarSolucion` (H en productos, S, violaciones), `mejorQue` (primero H, luego S) y métricas. |
| `Hito` | Paso de la línea de tiempo de una ruta (TRAMO, ENTREGA, RECARGA, TRASVASE, FIN), producido por `evaluarRuta` para el simulador. |

### 1.3 Búsqueda Tabú (Arzapalo, Alcca)
| Clase | Responsabilidad |
|---|---|
| `BusquedaTabu` | Ciclo tabú: lista de candidatos, aspiración y parada por tiempo o por evaluaciones. `ejecutarDesdeCero` parte del plan vigente o de C&W. Es un objeto por ejecución (`new BusquedaTabu(semilla)`), con su generador aleatorio y sus contadores (etapa 24). |
| `ListaTabu`, `ParTabu` | Atributos prohibidos (pedido, unidad, posición) con su iteración de vencimiento. |
| `Movimiento` | Un vecino evaluado con sus atributos tabú. |
| `OperadoresVecindario` | Operadores compartidos: Reubicación, Intercambio, 2-opt, Cross-exchange (los dos últimos provisionales), Recarga, Inserción y **Reparto** (solo Tabú: divide o une partes de un pedido entre unidades, SI-28); `mejorInsercion`, `mejorPieza` (una unidad lleva los productos que le caben y el resto va a otra; si el pedido cabe entero, `piezaPorUsoDeFlota` compara el costo por producto de llevarlo entero con el de una pieza de 8 o 4 productos en una moto o bicicleta, para usar más flota) y `conUnidadesLibres`. |
| `Heuristicaconstructiva` | Clarke & Wright (ahorros, fusión por extremos) y paso de inserción: solución inicial del primer ciclo. |

### 1.4 Algoritmo Genético (Alvarado, Torres)
| Clase | Responsabilidad |
|---|---|
| `AlgoritmoGenetico` | Población (sembrada con el plan vigente), torneo, cruce OX, mutación, búsqueda local memética y decodificadores `splitClasico` y `splitConEstado`. Es un objeto por ejecución (`new AlgoritmoGenetico(semilla)`), con su generador aleatorio, presupuesto y contadores (etapa 24). |
| `Cromosoma`, `Poblacion` | Permutación de entregas + tipo de vehículo por entrega, con su aptitud (H, S). |

### 1.5 Simulador, mapa vial e integración
| Clase | Responsabilidad |
|---|---|
| `Simulador` | Eventos discretos: reloj, llegada de pedidos, replanificación con estado cada Sa y por evento (también al llegar un pedido urgente, SI-29), movimiento nodo a nodo, averías, trasvase, stock, mantenimiento, colapso, registro de eventos, instantánea JSON, bitácora (`eventosJson`) y reporte (`reporteJson`). Adopta las partes que crea el planificador (`adoptarReparto`) y acepta pedidos registrados desde fuera (`inyectarPedido`). **Etapa 33 (SI-30), planificación por bloques** (`bloqueMin > 0`): en el corte de cada bloque copia su estado (constructor de copia), lo avanza hasta el inicio del bloque con el plan vigente (`avanzarProyeccion`) y planifica sobre esa copia, en otro hilo si `adelantoEnParalelo` (`lanzarAdelanto`, `planificarProyectado`). Al empezar el bloque aplica ese plan si la `firma` del estado real coincide con la de la copia (`aplicarBloque`) e inserta los pedidos llegados después del corte (`insertarLlegadasTardias`). La replanificación se divide en `preparar` (estado de partida), `calcular` (el algoritmo) y `aplicarPlan` (líneas de tiempo), que usan por igual el modo periódico y los bloques. `Resultado.saltos` cuenta los pasos a un nodo que no es vecino (debe ser 0). **Etapa 35:** lee los pedidos por partes de una `FuentePedidos` (`leerPedidos`, solo hasta el bloque siguiente; SI-33); pausa el reloj mientras espera al planificador y descarta el plan adelantado ante una excepción (`descartarAdelanto`, `presupuestoAdelanto`; SI-32); da las trayectorias del bloque en curso y del siguiente (`bloquesJson`), la ruta anterior de un envío con sus escalas y tramos (`historialJson`), el origen, el destino y la hora de cada parada de cada unidad y lo entregado en las últimas 24 h (instantánea), y la última planificación estable en el reporte (`reporteJson`, objeto `plan`). Con `Config.regresoSinTareas` (solo la web) las unidades sin tareas vuelven al almacén (`comprometerRegreso`, SI-34); `programarPedido` registra un pedido del operador en su hora (SI-35). **Etapa 41:** la instantánea da por unidad `comida_desfase_h` (su hora de alimentación) y el reporte, por tipo, las unidades `usadas`; el reporte se puede pedir con la corrida en curso (corte parcial). **Etapa 42 (SI-46), replanificación continua** (`Config.replanContinua`, solo con reloj escalado y bloques): una excepción no llama a `replanificar` con el reloj en pausa; lanza la optimización sobre la copia proyectada a la excepción más `margenContinuoMin` (`lanzarOptimizacionContinua`), que pasa a ser el inicio del bloque siguiente, y ralentiza el reloj en ese tramo si hace falta. Con un pedido urgente, `retenerEstacionadas` deja en su almacén a las unidades vacías que iban a salir. Una excepción con un plan que ya rige dentro del margen marca `reoptimizar`, y al aplicarlo se lanza otra optimización. |
| `Planificador` | Interfaz entre el simulador y los algoritmos (`EstadoPlanificacion` → `Plan`); adaptadores `tabu()` y `genetico()`, que crean un objeto del algoritmo por llamada con la semilla del ciclo. |
| `MapaVial` | Retícula 71 × 51, lector de bloqueos, BFS con caché por intervalo, `distanciaTramo`, `caminoTramo` (ambos con el desfase de alimentación de la unidad), `finBloqueo`/`inicioBloqueo` y `limiteEfectivo` (Etapa 23). Las cachés están sincronizadas (etapa 33), porque con bloques el planificador y el simulador usan el mismo mapa desde hilos distintos. |
| `Averia`, `Mantenimiento` | Reglas y lectores de averías (tipos 1-3; formato provisional) y de mantenimiento preventivo (solo los registros del mes simulado, etapa 28). |
| `Reloj` | Ritmo: sin espera, escalado (SIM_5D) o real (DIA_A_DIA); espera interrumpible. `pausa(ms)` descuenta el tiempo que la simulación esperó al planificador, para que el reloj no salte (etapa 35, SI-32). **Etapa 42 (SI-46):** `ralentizar(desde, hasta, ms)` hace que un tramo de minutos simulados dure al menos `ms` reales (el reloj va más lento, no se detiene) y `ritmo()` da los minutos simulados por minuto real vigentes. |
| `ServicioSimulacion` | Fachada para un visualizador: corre el simulador en un hilo, da la instantánea, la bitácora, las trayectorias del bloque (`bloques`), la ruta anterior de un envío (`historial`) y el reporte, y recibe averías, cambios de velocidad y pedidos nuevos (al instante o programados en su hora, `programarPedido`). |
| `ServidorWeb` | **Solución integrada (etapa 32):** servidor HTTP de Java (sin dependencias) que sirve el visualizador (`web/`) y la API REST con una corrida por escenario. Etapa 35: `GET …/bloques`, `GET …/historial?id=` y `POST …/DIA_A_DIA/pedidos/lote`. Es la clase principal del proyecto (`exec.mainClass`). Ver `docs/diseno/diagrama_integracion.md` y `docs/despliegue_aws.md`. Etapa 38: `GET/POST /api/parametros`, `GET/POST /api/archivos` y `POST /api/archivos/eliminacion`; al iniciar una corrida toma la flota y el ritmo de `ParametrosSistema`. |
| `CorridaWeb` | Una corrida lanzada desde el visualizador: arma la simulación con los datos oficiales desde la fecha elegida (Búsqueda Tabú) y da su estado en JSON. Lee los pedidos con `LectorVentasIncremental` (etapa 35), activa el regreso de las unidades sin tareas y valida la carga masiva del día a día (`registrarLote`). **Etapa 40:** guarda la clave del operador (`claveOperador`, `esOperador`; SI-40) y el día a día arranca sin archivo de ventas (SI-39). |
| `DatosOficiales` | Carga pedidos, bloqueos y mantenimientos de los meses que cubre una corrida, con los tiempos contados desde el primer mes (permite cruzar el fin de mes). Con `conPedidos = false` (la web, etapa 35) solo carga bloqueos y mantenimientos. |
| `ParametrosSistema` | **Etapa 38 (SI-36):** flota, ritmo de cada escenario y umbrales del semáforo que se ajustan en la opción «Parámetros» del visualizador. Valida y guarda en `config/sistema.properties`; sin ese archivo rigen los valores por defecto. **Etapa 40 (SI-38):** por defecto 28 autos, 52 motos y 64 bicicletas (`flota.*`), hasta 99 por tipo. |
| `ArchivosCargados` | **Etapa 38 (SI-37):** carga de ventas, bloqueos y mantenimiento desde el visualizador: los valida con `ValidadorEntradas` y los guarda en `datos_cargados/` con el nombre del formato del profesor. `DatosOficiales` prefiere el archivo cargado de cada mes. |
| `FuentePedidos` | **Etapa 35 (SI-33):** de dónde saca el simulador los pedidos, por partes (`leerHasta(minuto)`). `deLista` envuelve una lista (experimento, pruebas, `Main`). |
| `LectorVentasIncremental` | **Etapa 35 (SI-33):** `FuentePedidos` que lee los archivos mensuales de ventas del profesor línea a línea, solo hasta el minuto pedido, y cruza el fin de mes con los mismos ids (`aaaamm/`) y tiempos que `DatosOficiales`. |
| `EscritorJson` | Escritor JSON mínimo para la instantánea (`paso` escribe un paso de trayectoria: salida, llegada, x, y). |

### 1.6 Experimento, datos y herramientas
| Clase | Responsabilidad |
|---|---|
| `Experimento` | Punto de entrada del experimento. Modo estático (ventanas) y lectura de argumentos. |
| `ExperimentoSimulacion` | Modo simulación: C_max, niveles, matriz algoritmo × nivel × réplica, hashes, calibración y CSV. `--hilos N` corre N simulaciones a la vez (etapa 24). Situaciones por réplica (`--situaciones por_replica`, por defecto): la réplica r de cada nivel usa su propia muestra de pedidos, la misma para TABU y AG; `--cargas NOMBRE=fracción` define niveles a medida (etapa 25). Ventanas reales (`--situaciones ventanas --carpeta-ventas --carpeta-bloqueos --meses`): cada réplica es un tramo real de 5 días de un mes del profesor, con sus pedidos, bloqueos y mantenimientos; cada corrida recibe su propio `MapaVial` (etapa 28). |
| `CapacidadFlota` | C_max = Σ n·q·⌊21/t⌋. |
| `GeneradorCarga` | Pedidos por nivel (bootstrap del archivo base, semilla fija). |
| `GeneradorDatosSinteticos` | Pedidos y bloqueos sintéticos del mes. |
| `LectorPedidos` | Lee `ventas2026mm` (ventana o absoluto) y divide los pedidos de más de 24 paquetes. `leerLinea` interpreta una línea (la usan el lector incremental y la carga masiva). |
| `ValidadorEntradas` | Valida ventas, bloqueos y mantenimiento antes de correr. **Etapa 40:** el mantenimiento se valida por formato; una unidad fuera de la flota vigente solo se avisa (SI-38). |
| `Main`, `Visualizadorrutas` | Demostración con instancias de juguete e imágenes PNG (Swing), guardadas en `salidas/figuras/` (la carpeta se crea si no existe). |
| `PaqRap` | Presentación del proyecto: nombra a los integrantes del equipo (Jose, John, Kevin y Miguel) e indica las dos entradas: `ServidorWeb` (solución integrada, `exec.mainClass`) y `Main` (demostración de los algoritmos). |

---

## 2. Flujo completo de una corrida del simulador

Entrada: `Experimento.main` → `ExperimentoSimulacion.ejecutar` → `Simulador.simular(pedidos, flota, planificador, cfg)`.

1. **`Simulador.crear` → constructor:** crea el estado de cada unidad (`Unidad`: nodo, eventos, carga a bordo), ordena los pedidos por registro y fija el stock (central ∞, intermedios 1 000).
2. **`ejecutar()` → `correr()`**, ciclo principal. En cada vuelta:
   1. **Próximo instante T:** el mínimo entre la próxima replanificación periódica (cada Sa), el próximo evento de cualquier unidad (llegada a un nodo, entrega, carga), el próximo encuentro con un bloqueo, la próxima avería, el cambio de estado de una averiada, el mantenimiento, el **plazo más próximo** (`siguientePlazo`) y la reposición de stock de las 23:59:59.
   2. **`cfg.reloj.esperarHasta(T)`:** no espera en EXPERIMENTO; espera escalada en SIM_5D. Si llega un evento externo, se interrumpe (`Reloj.ahora`).
   3. **`aplicarEventosHasta(T)` → `aplicar`:**
      - NODO: avanza 1 km y suma el costo;
      - RECARGA: los pedidos pasan a bordo y se descuenta el stock;
      - TRASVASE: los paquetes pasan de la averiada a la unidad;
      - ENTREGA: la entrega queda hecha;
      - FIN: la unidad llega a un almacén.
   4. **`verificarColapso(T)`:** si alguna entrega superó su hora límite sin entregarse, se registran el colapso, el pedido, la unidad y la `causa`, y el ciclo termina (P3).
   5. **Transiciones:** bloqueo encontrado en el camino, averías del archivo y averías externas (`aplicarAveria`), fin de la avería en el lugar (`reactivar`, o paso al central), mantenimiento, reposición de stock.
   6. **`replanificar(T)`** si toca por Sa o por evento (ver §3).
3. **`cerrarMetricas()`:** pedidos entregados, % en plazo, viajes y tiempos del planificador.

**`replanificar(T)` paso a paso:**
1. Aplica los cambios de velocidad pendientes (P16).
2. Admite los pedidos llegados; marca los inentregables por bloqueo si la regla es `no_evaluable`.
3. `dividirUrgentes`: entregas parciales flexibles.
4. Arma el **`Contexto`**:
   - instante, mapa y almacenes con su stock;
   - para cada unidad operativa, su `Inicio`: el siguiente nodo si está viajando, o el fin de la actividad en curso;
   - las unidades averiadas con carga;
   - la asignación vigente (estabilidad).
5. Arma las entregas a planificar como copias relativas: pendientes en almacén, a bordo (`aBordoDe`) o en una averiada (`enAveriada`).
6. `planVigenteReparado`: la ruta que le quedaba a cada unidad, sin lo ya hecho, más los pedidos nuevos insertados con `OperadoresVecindario.mejorInsercion`. Si queda infactible, se reconstruye desde las entregas a bordo.
7. `planificador.planificar(EstadoPlanificacion)`, con el cerrojo liberado.
8. `comprometer`:
   - `Compartido.evaluarRuta(r, hitos)` produce la línea de tiempo;
   - cada TRAMO se expande nodo a nodo con `MapaVial.caminoTramo`;
   - se detectan los encuentros con bloqueos (`encuentroMin`);
   - se mide la estabilidad (`cambiosDeUnidad`).

---

## 3. Flujo de una llamada al planificador con estado

`Planificador.tabu(d)` o `Planificador.genetico(p)` reciben un `EstadoPlanificacion` (contexto, entregas, flota, Ta, tope de evaluaciones, semilla) y activan el contexto (`Contexto.usar`). Cada llamada crea su propio objeto del algoritmo (`new BusquedaTabu(semilla)` o `new AlgoritmoGenetico(semilla)`), así que no hay estado compartido entre simulaciones (etapa 24).

### Búsqueda Tabú
1. `BusquedaTabu.ejecutarDesdeCero`: la solución inicial es el **plan vigente reparado** (`Contexto.planBase`), o `Heuristicaconstructiva.construirSolucionInicial` (C&W) en el primer ciclo.
2. `buscar`:
   - `OperadoresVecindario.conUnidadesLibres` agrega las unidades sin ruta;
   - en cada iteración se generan 20 candidatos (`generarVecino`): si hay entregas sin asignar, el primero es una Inserción; el resto, un operador elegido al azar por pesos;
   - cada operador copia la solución, la modifica y la descarta si `Compartido.esFactible` falla (capacidad, stock, a bordo, trasvase, mantenimiento);
   - se acepta el mejor candidato no tabú, o uno tabú que cumpla aspiración, o el menos malo;
   - la lista tabú registra los atributos de `Movimiento.prohibir`.
3. Se devuelve la mejor solución global; `Plan.de` se queda con las rutas no vacías.

### Algoritmo Genético
1. `AlgoritmoGenetico.ejecutar` → `inicializarPoblacion`: el 30 % se siembra con el plan vigente codificado (`aCromosoma`) y variaciones suyas (mutaciones); el resto es aleatorio.
2. `evaluar(c)` → `split(c)` → **`splitConEstado`**:
   - las entregas a bordo van a su unidad;
   - `cortar` hace una programación dinámica de tramos homogéneos (un solo origen) que caben en el tipo del gen;
   - `asignarTramo` pone cada tramo al final de la ruta de la unidad y con el punto de carga (almacén con stock, carga implícita o TRASVASE) que minimizan (Δtardanzas, Δcosto) **reales**, con desempate por la unidad previa.
3. Generaciones: torneo, `cruceOX` (0.85), `mutar` (0.15), `busquedaLocal` (al 20 % de los hijos y siempre al mejor) y elitismo.
4. Al final: se decodifica el mejor; si el plan vigente es mejor, se devuelve el plan vigente (**nunca peor**).

---

## 4. Cómo se evalúa una ruta (`Compartido.evaluarRuta` + `Contexto`)

Una sola pasada por las paradas:

1. **Inicio:** `Contexto.inicioDe(unidad)` da el nodo y la hora relativa (0 = instante de planificación) desde la que la unidad puede empezar; por defecto, el central en la hora 0.
2. **Carga inicial:** las entregas `aBordoDe` de esta unidad. Una entrega a bordo de **otra** unidad hace la ruta infactible.
3. **Carga implícita:** si la unidad arranca en un almacén, carga ahí las entregas en almacén hasta la primera RECARGA.
4. **Por cada parada:**
   - con `nodo_vecino`, `Contexto.puntoDeEntrega` puede mover la entrega al nodo vecino;
   - `Contexto.distanciaTramo` usa la distancia por la red, con los bloqueos de la ventana del tramo;
   - `Contexto.avanzar` suma el viaje y la hora de alimentación **de esa unidad** si la cruza (alimentación escalonada);
   - con estado, cada entrega suma `cantidad × horas hasta su llegada` a `esperaProductoH`, y al final `costo += esperaProductoH × costoEsperaHora` (va a S, nunca a H).
   - **ENTREGA:** `esperaDestino` espera si el destino está bloqueado; se compara la llegada con `horaLimite` (tarde +1); si llega a tiempo, el margen para la holgura se mide hasta `Contexto.limiteEfectivo` (Etapa 23: el inicio del bloqueo del destino que cubre la hora límite, si lo hay); suma 1 h de acondicionamiento y baja la carga.
   - **RECARGA:** carga las entregas en almacén hasta la próxima RECARGA (uso del almacén) y verifica la capacidad.
   - **TRASVASE:** verifica que la averiada siga en el lugar al terminar (30 min), carga sus entregas y verifica la capacidad.
5. **Regreso** al almacén más cercano (`almacenMasCercano`).
6. **Fin:** si pasa del próximo mantenimiento, la ruta es infactible.
7. **Costo** = km × costo/km + (con plan vigente) cambios de unidad × penalidad de estabilidad + (en el simulador) horas de margen faltante × penalidad de holgura (Etapa 22: una entrega a tiempo con menos de 60 min de margen es un plan frágil; Etapa 23: el margen se cuenta hasta la hora límite efectiva).

**Hora límite efectiva (Etapa 23, SI-23).** `MapaVial.limiteEfectivo(x, y, límite)`: si el destino está bloqueado en la hora límite, devuelve el inicio de ese bloqueo (`inicioBloqueo`, que une bloqueos encadenados); si no, la hora límite. `Contexto.limiteEfectivo(pedido)` la da en horas relativas y respeta la regla de destino (con `nodo_vecino` rige la hora límite). Se usa en la holgura de `evaluarRuta` y como urgencia al ordenar pedidos (`Heuristicaconstructiva`, `Simulador.dividirUrgentes` y la inserción de faltantes en `armarReparado`). El colapso se sigue declarando en la hora límite real.

`evaluarSolucion` suma las rutas y verifica el stock total por almacén. H = sin asignar + tarde (+ violaciones como resguardo); S = costo.

---

## 5. Ejemplo trazado a mano: el ejemplo del profesor (`AveriaTest.otraUnidadTrasvasaYEntregaATiempo`)

**Datos:**
- Pedido E: 8 paquetes en (57,14), 30 km al este del central (27,14); registro en el minuto 0; plazo 3 h, así que la hora límite es el minuto 180.
- Flota: moto TM01 (25 km/h) y auto TA01 (40 km/h), este último en mantenimiento del minuto 0 al 30.
- Avería tipo 1 de TM01 en el minuto 36. Sa = 60 min, sin alimentación ni almacenes intermedios.

| Minuto | Qué pasa | Método |
|---|---|---|
| 0 | Llega E. TA01 entra en mantenimiento y queda disponible solo TM01. Primer plan (C&W): TM01 = [E], sale cargada del central. Llegada: 30 km / 25 = 1.2 h = **72 min**. | `replanificar`, `construirSolucionInicial`, `evaluarRuta` |
| 0 | Línea de tiempo: RECARGA implícita en el minuto 0 (E a bordo de TM01), 30 nodos cada 2.4 min, ENTREGA en el minuto 72. | `comprometer`, `caminoTramo` |
| 30 | Termina el mantenimiento de TA01 y se replanifica. E está a bordo de TM01, así que solo TM01 puede entregarla: el plan no cambia. | `replanificar`, restricción `aBordoDe` |
| 36 | **Avería tipo 1 de TM01** en el nodo (42,14), a 15 km × 2.4 min. E pasa a "en averiada" (A:TM01). TM01 queda en el lugar hasta el minuto 156 (2 h). Se replanifica de inmediato. | `aplicarAveria` |
| 36 | Contexto: averiada TM01 en (42,14), disponible para trasvase hasta 120 min después; TA01 libre en el central. E tiene `enAveriada=TM01`. `mejorInsercion` prueba [TRASVASE(TM01), E] en TA01: central → (42,14) son 15 km / 40 = 22.5 min; trasvase de 30 min (termina a los 52.5 min relativos, antes de 120); (42,14) → (57,14) son 15 km = 22.5 min. **Llegada: 36 + 75 = 111 min**, antes de 180. H = 0. | `planVigenteReparado`, `mejorInsercion`, `evaluarRuta` (caso TRASVASE) |
| 58.5 | TA01 llega a (42,14) y trasvasa: E pasa a bordo de TA01 (ocupado hasta 88.5). | `aplicar` (TRASVASE) |
| 60 | Replanificación periódica: TA01 está trasvasando, así que su Inicio es (42,14) en el minuto 88.5. E ya está a bordo de TA01; el plan no cambia. | `replanificar` |
| 111 | **ENTREGA de E**, a tiempo (límite 180). TA01 vuelve al almacén más cercano. | `aplicar` (ENTREGA) |
| 180 | No hay colapso: E ya se entregó. | `verificarColapso` |
| 600 | Fin del horizonte de la prueba: corrida censurada, `trasvases = 1`. | `correr` |

**Contraste** (`siNadieLlegaElColapsoEsEnLaHoraLimiteExacta`): sin TA01 y con una avería tipo 2 (la moto queda hasta 4 h en el lugar), nadie puede llevar E. El colapso ocurre **exactamente en el minuto 180**, con la causa "a bordo de unidad averiada".
