#!/bin/bash
# PaqRap sin datos precargados (como la entrega y la VM): la tabla de envíos empieza limpia y el
# día a día solo recibe los pedidos que se registran. Abrir luego http://localhost:8080/
# Requiere Java 21 o superior.
set -e
cd "$(dirname "$0")/.."
if [ ! -f target/classes/pe/edu/pucp/gamesoft/paqrap/ServidorWeb.class ]; then
    echo "Compilando..."
    mkdir -p target/classes
    javac --release 21 -encoding UTF-8 -d target/classes $(find src/main/java -name '*.java')
fi
mkdir -p target
sed -e 's#^web.carpeta_ventas=.*#web.carpeta_ventas=sin_datos/ventas#' \
    -e 's#^web.carpeta_bloqueos=.*#web.carpeta_bloqueos=sin_datos/bloqueos#' \
    -e 's#^web.mantenimiento=.*#web.mantenimiento=sin_datos/mantenimiento.txt#' \
    config/parametros.properties > target/parametros_sin_datos.properties
exec java -Xmx3g -Dstdout.encoding=UTF-8 -Dpaqrap.config=target/parametros_sin_datos.properties \
    -cp target/classes pe.edu.pucp.gamesoft.paqrap.ServidorWeb "$@"
