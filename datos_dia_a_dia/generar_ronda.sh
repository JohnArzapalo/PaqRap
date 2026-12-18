#!/bin/bash
# Genera rondaN.txt (carga masiva del día a día) con la hora actual + 2 minutos.
# Uso: ./generar_ronda.sh 1   (16 pedidos de 90 productos, plazo 36 h, esquina noreste)
#      ./generar_ronda.sh 2   (16 pedidos de 70 productos, plazo 4 h, esquina noroeste)
# Ejecutarlo justo antes de subir el archivo: una línea cuya hora ya pasó se rechaza.
cd "$(dirname "$0")"
R="${1:-2}"
T=$(date -d '+2 min' +%dd%Hh%Mm 2>/dev/null || date -v+2M +%dd%Hh%Mm)
: > "ronda$R.txt"
for y in 49 47; do
  if [ "$R" = 1 ]; then
    for x in 69 68 67 66 65 64 63 62; do c=$([ $y = 49 ] && echo $((9930+x)) || echo $((9920+x))); echo "$T:$x,$y,c$c,90,36" >> "ronda$R.txt"; done
  else
    for x in 1 2 3 4 5 6 7 8; do c=$([ $y = 49 ] && echo $((10000-x)) || echo $((9990-x))); printf '%s:%02d,%s,c%s,70,4\n' "$T" $x $y $c >> "ronda$R.txt"; done
  fi
done
cat "ronda$R.txt"
echo "Listo: ronda$R.txt. Súbalo en «Registro de pedidos» > «Carga masiva»."
