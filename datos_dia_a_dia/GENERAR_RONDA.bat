@echo off
REM Genera rondaN.txt (carga masiva del dia a dia) con la hora actual + 2 minutos.
REM Uso: GENERAR_RONDA.bat 1   (16 pedidos de 90 productos, plazo 36 h, esquina noreste)
REM      GENERAR_RONDA.bat 2   (16 pedidos de 70 productos, plazo 4 h, esquina noroeste)
REM Ejecutarlo justo antes de subir el archivo: una linea cuya hora ya paso se rechaza.
setlocal
cd /d "%~dp0"
set R=%1
if "%R%"=="" set R=2
powershell -NoProfile -Command "$r=%R%; $t=(Get-Date).AddMinutes(2); $h=$t.ToString('dd')+'d'+$t.ToString('HH')+'h'+$t.ToString('mm')+'m'; $l=@(); foreach($y in 49,47){ if($r -eq 1){ foreach($x in 69..62){ $c=if($y -eq 49){9930+$x}else{9920+$x}; $l+=$h+':'+$x+','+$y+',c'+$c+',90,36' } } else { foreach($x in 1..8){ $c=if($y -eq 49){10000-$x}else{9990-$x}; $l+=$h+':'+$x.ToString('00')+','+$y+',c'+$c+',70,4' } } }; $l | Set-Content -Encoding ascii ('ronda'+$r+'.txt'); Get-Content ('ronda'+$r+'.txt')"
echo.
echo Listo: ronda%R%.txt. Subalo en "Registro de pedidos" ^> "Carga masiva".
pause
endlocal
