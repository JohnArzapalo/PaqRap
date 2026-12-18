@echo off
REM PaqRap sin datos precargados (como la entrega y la VM): la tabla de envios empieza limpia y el
REM dia a dia solo recibe los pedidos que se registran. Abrir luego http://localhost:8080/
REM Requiere Java 21 o superior (si JAVA_HOME esta definido, se usa ese).
setlocal
cd /d "%~dp0.."
set JAVA=java
if defined JAVA_HOME set JAVA="%JAVA_HOME%\bin\java.exe"
if not exist "target\classes\pe\edu\pucp\gamesoft\paqrap\ServidorWeb.class" (
    echo Compilando...
    if not exist target\classes mkdir target\classes
    dir /s /b src\main\java\*.java > target\fuentes.txt
    javac --release 21 -encoding UTF-8 -d target\classes @target\fuentes.txt
    if errorlevel 1 ( echo ERROR: no compilo & exit /b 1 )
)
if not exist target mkdir target
powershell -NoProfile -Command "(Get-Content config\parametros.properties) -replace '^web.carpeta_ventas=.*','web.carpeta_ventas=sin_datos/ventas' -replace '^web.carpeta_bloqueos=.*','web.carpeta_bloqueos=sin_datos/bloqueos' -replace '^web.mantenimiento=.*','web.mantenimiento=sin_datos/mantenimiento.txt' | Set-Content -Encoding utf8 target\parametros_sin_datos.properties"
%JAVA% -Xmx3g -Dstdout.encoding=UTF-8 -Dpaqrap.config=target\parametros_sin_datos.properties -cp target\classes pe.edu.pucp.gamesoft.paqrap.ServidorWeb %1
pause
endlocal
