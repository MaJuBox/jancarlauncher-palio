#!/usr/bin/env bash
# Roda o Mya Car no emulador (GitHub Actions) e tira prints das telas.
# Best-effort: um toque que não acha o texto só pula a tela, não falha o job.
# Uso (dentro do workflow screenshots.yml, com o emulador já ligado):
#   bash tools/screenshots/capture.sh
set -u
mkdir -p screenshots
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

adb wait-for-device
# Deita a tela (o app é feito para paisagem, 1024x600).
adb shell settings put system accelerometer_rotation 0 || true
adb shell settings put system user_rotation 1 || true

adb install -r app/build/outputs/apk/release/app-release.apk
# Permissões para o app não parar nas telas de pedido (o tablet real pede na tela).
for p in android.permission.BLUETOOTH_SCAN android.permission.BLUETOOTH_CONNECT \
         android.permission.ACCESS_FINE_LOCATION \
         android.permission.READ_MEDIA_AUDIO android.permission.READ_MEDIA_VIDEO \
         android.permission.READ_MEDIA_IMAGES android.permission.RECORD_AUDIO; do
  adb shell pm grant com.rocha.jancarlauncher "$p" || true
done

adb shell am start -n com.rocha.jancarlauncher/.MainActivity
sleep 6
adb exec-out screencap -p > screenshots/01-home.png

# Cada tela: tenta tocar no texto, espera, tira o print e volta.
shot() { # $1 = texto do botão, $2 = nome do arquivo
  python3 "$SCRIPT_DIR/tap_text.py" "$1"
  sleep 3
  adb exec-out screencap -p > "screenshots/$2"
  adb shell input keyevent 4
  sleep 2
}

shot "OBD" 02-obd.png
shot "Painel" 03-painel.png
shot "Rádio" 04-radio.png
shot "Música" 05-musica.png
shot "Vídeo" 06-video.png
shot "Galeria" 07-galeria.png
shot "Ajustes" 08-ajustes.png

# Tela do carro em 3D: Ajustes -> Meus veículos -> Ver em 3D (best-effort).
python3 "$SCRIPT_DIR/tap_text.py" "Ajustes"
sleep 3
python3 "$SCRIPT_DIR/tap_text.py" "Meus veículos"
sleep 3
python3 "$SCRIPT_DIR/tap_text.py" "Ver em 3D"
sleep 5
adb exec-out screencap -p > screenshots/09-carro-3d.png

ls -la screenshots/
