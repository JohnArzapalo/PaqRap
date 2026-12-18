# Datos para probar la operación día a día

Prueba del escenario día a día del profesor (OpeDiaDia, 17-dic-2026). Su propósito es comprobar la **replanificación**:

1. La primera ronda de pedidos hace salir a **toda la flota**.
2. La segunda ronda (plazo de 4 h) obliga a **redirigir unidades que ya van en ruta**.

## Contenido

| Archivo | Qué es |
|---|---|
| `bloqueo.2612.txt` | Bloqueo de (23,17) a (50,17) durante todo diciembre de 2026, ampliado como en la prueba del profesor |
| `bloqueo_hoja_profesor/bloqueo.2612.txt` | El bloqueo de la hoja del profesor: de (23,17) a (28,17) |
| `mant.preventivo.txt` | Mantenimiento preventivo del juego de datos vigente (flota de 28 autos, 52 motos y 64 bicicletas) |
| `INICIAR_SIN_DATOS.bat` / `iniciar_sin_datos.sh` | Inician PaqRap **sin datos precargados**, como la entrega y la VM, para que la tabla de envíos empiece limpia |
| `GENERAR_RONDA.bat` / `generar_ronda.sh` | Generan `ronda1.txt` o `ronda2.txt` para la carga masiva, con la hora actual más 2 minutos |

Los dos `bloqueo.2612.txt` se llaman igual porque el sistema saca el mes del nombre del archivo (2612 = diciembre de 2026). Si se suben los dos, el último reemplaza al anterior.

## Cómo hacer la prueba

1. **Iniciar el servidor sin datos:**
   - Windows: doble clic en `INICIAR_SIN_DATOS.bat`.
   - Linux o macOS: `./iniciar_sin_datos.sh`.
   - Requiere Java 21 o superior; en Windows se usa `JAVA_HOME` si está definido.
   - Luego abrir http://localhost:8080/.
   - Con `scripts/iniciar_servidor`, el repositorio usaría las ventas de `juego_de_datos/` y llegarían solos los pedidos del profesor de diciembre. Esta prueba pide la tabla de envíos limpia.
2. **Cargar los archivos:** en «Carga de archivos», subir `bloqueo.2612.txt` y `mant.preventivo.txt`. No subir ventas.
3. **Revisar los parámetros:** en «Parámetros», dejar la flota por defecto (28 / 52 / 64) y el ritmo del día a día en ×1.
4. **Iniciar el día a día** con la fecha y hora actuales y dejar esa pantalla a la vista.
5. **Primera ronda**, en «Registro de pedidos», en otra pestaña del mismo navegador: cantidad **90**, plazo **36 h**, con al menos 20 s entre pedidos.

   | Estudiante | Cliente → X,Y |
   |---|---|
   | 1 | c9999 → 69,49 · c9998 → 68,49 · c9997 → 67,49 · c9996 → 66,49 |
   | 2 | c9995 → 65,49 · c9994 → 64,49 · c9993 → 63,49 · c9992 → 62,49 |
   | 3 | c9989 → 69,47 · c9988 → 68,47 · c9987 → 67,47 · c9986 → 66,47 |
   | 4 | c9985 → 65,47 · c9984 → 64,47 · c9983 → 63,47 · c9982 → 62,47 |

   Para hacer esta ronda por archivo: `GENERAR_RONDA.bat 1` (o `./generar_ronda.sh 1`) y subir `ronda1.txt` en «Carga masiva».
6. **Esperar** a que las unidades salgan y recorran 4 km o más.
7. **Segunda ronda**, por archivo: justo antes de subirla, ejecutar `GENERAR_RONDA.bat 2` (o `./generar_ronda.sh 2`) y subir `ronda2.txt` en «Carga masiva» con «Validar y registrar».
   - Son 16 pedidos de **70** productos, plazo **4 h**, en (1..8, 49) y (1..8, 47).
   - Si pasan más de 2 minutos antes de subirlo, las líneas se rechazan por «hora anterior»: volver a generarlo.

## Qué se debe ver

- **Primera ronda:** salen las 144 unidades. Son 1 440 productos para 1 344 de capacidad, así que algunas hacen un segundo viaje.
- **Segunda ronda:** varias unidades en ruta hacia el noreste cambian de destino hacia el noroeste. Entregan al pedido urgente los productos que llevaban para uno de 36 h; el producto P es uno solo. La bitácora lo registra como «intercambio a bordo: TA05 lleva a c9999 … productos que llevaba para c9982», y el pedido de 36 h vuelve a planificarse.
- **Ninguna unidad entra a un almacén intermedio sin cargar.**
- **Sin colapso:** los pedidos de 4 h llegan a tiempo.

La misma prueba está automatizada en `src/test/java/.../PruebaProfesorDiaADiaTest.java`.
