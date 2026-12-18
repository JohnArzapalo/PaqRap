# Guía para presentar las tres operaciones (versión final v05)

La solución no trae datos. Las ventas, los bloqueos y el mantenimiento del profesor se cargan desde el visualizador, en **Carga de archivos**. Se pueden subir varios archivos a la vez, y el mes sale del nombre de cada archivo.

## 1. Iniciar

- Windows: `scripts\iniciar_servidor.bat`.
- Linux o macOS: `scripts/iniciar_servidor.sh`.
- Requiere Java 21 o superior. Compila la primera vez.
- Abrir **http://localhost:8080/**. Desde otro dispositivo de la misma red, abrir la IP del servidor.
- El dispositivo que inicia una corrida es su **operador**: registra pedidos y averías, y finaliza la corrida. Los demás son **espectadores**.
- En **Parámetros**: flota por defecto de 28 autos, 52 motos y 64 bicicletas; ritmo de cada escenario; semáforo. Solo se cambian sin corridas en marcha.

## 2. Simulación de 5 días (SIM_5D)

1. En **Carga de archivos**, subir:
   - las ventas (`ventas.aaaamm.txt`) del mes de inicio y del siguiente, si los 5 días cruzan de mes;
   - sus bloqueos (`bloqueo.aamm.txt`);
   - el mantenimiento preventivo.
2. Elegir la fecha y hora de inicio. Con el juego de datos vigente, los 5 días terminan sin colapso entre septiembre de 2026 y agosto de 2028. Para la presentación se sugiere el **15/01/2027** (ventas y bloqueos de enero de 2027). Conviene no usar el mes en curso (diciembre de 2026): sus ventas también entrarían a la operación día a día.
3. Los 5 días se muestran en 60 min reales. Qué mostrar:
   - el semáforo;
   - la flota en movimiento (la mayoría de las unidades sale);
   - el plan por bloques de 1 h, que se replanifica sin detener el reloj ante un pedido urgente, una avería o un bloqueo;
   - la avería registrada por el operador;
   - el reporte de cierre.

## 3. Simulación hasta el colapso (COLAPSO)

1. Subir las ventas de diciembre de 2030 (`ventas.203012.txt`). Los bloqueos del juego vigente llegan hasta diciembre de 2028, así que esta corrida va sin bloqueos.
2. Iniciar el **20/12/2030 00:00**. Colapsa a las 43.5 h simuladas (21/12 19:31, llegada tardía de c0429), en unos 17 min reales. Con los cambios de la v05, el 01/06/2029 llegó a 112 h sin colapso.
3. Qué mostrar: el instante del colapso, el pedido y la unidad que lo causaron, y el reporte.

## 4. Operación día a día (prueba del profesor)

No es una simulación: el reloj es el del servidor (×1) y la tabla de envíos empieza limpia. **No debe haber ventas cargadas del mes en curso** (diciembre de 2026). Si se subieron, quitarlas en **Carga de archivos** antes de iniciar. Las de otros meses (para SIM_5D y COLAPSO) no afectan. Las tres operaciones pueden correr a la vez, pero los archivos y los parámetros solo se cambian sin corridas en marcha: conviene cargarlo todo antes de iniciar la primera.

1. **Cargar el bloqueo:** en **Carga de archivos**, subir un archivo `bloqueo.2612.txt` con la línea `01d01h10m-31d23h40m:23,17,50,17`. Es el bloqueo de diciembre de 2026, ampliado a x = 50 como en la prueba. También se sube el mantenimiento. No se suben ventas.
2. **Iniciar el día a día** con la fecha y hora actuales y compartir esa pantalla.
3. **Primera ronda:** en **Registro de pedidos**, en otra pestaña del mismo navegador, ingresar 16 pedidos de **90** productos con plazo **36 h**, al menos 20 s entre uno y otro:
   - clientes c9999 a c9992 en (69..62, 49);
   - clientes c9989 a c9982 en (69..62, 47).
   - **Se debe ver:** salen las 144 unidades (1 440 productos para 1 344 de capacidad).
4. **Esperar** a que las unidades recorran 4 km o más.
5. **Segunda ronda:** en **Carga masiva**, subir 16 pedidos de **70** productos con plazo **4 h**:
   - clientes c9999 a c9992 en (01..08, 49);
   - clientes c9989 a c9982 en (01..08, 47).
   - Formato: `ddDhhHmmM:x,y,cliente,cantidad,plazo`, con una hora igual o posterior a la actual. Una hora pasada se rechaza.
   - **Se debe ver:** unidades en ruta hacia el noreste cambian de destino hacia el noroeste. Como el producto P es uno solo, entregan al pedido urgente lo que llevaban para uno de 36 h, y ese pedido vuelve a planificarse. La bitácora lo registra como «intercambio a bordo». Ninguna unidad entra a un almacén intermedio sin cargar, y los pedidos de 4 h llegan a tiempo.
6. Durante la prueba se pueden mostrar otras funciones: avería de una unidad, cambio de velocidad, filtros, historial de un envío y reporte parcial.
7. **Cerrar operaciones:** el reporte trae la última planificación completa.
