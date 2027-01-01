#!/usr/bin/env bash
# Cria e liga um emulador no GitHub Actions e espera ele ficar pronto. Uso: emulador.sh NIVEL_DA_API
set -uo pipefail
api="$1"
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
ferramentas="$ANDROID_HOME/cmdline-tools/latest/bin"
imagem="system-images;android-$api;default;x86_64"
aviso() { echo "::notice title=$1::$(tail -c 2500 "$2" | sed 's/%/%25/g' | awk '{printf "%s%%0A", $0}')"; }

(yes | "$ferramentas/sdkmanager" --install "emulator" "platform-tools" "$imagem") > sdk.log 2>&1 || aviso "sdkmanager" sdk.log
echo no | "$ferramentas/avdmanager" create avd -f -n teste -k "$imagem" -d pixel_4 > avd.log 2>&1 || aviso "avdmanager" avd.log
printf 'hw.ramSize=3072\nhw.keyboard=yes\ndisk.dataPartition.size=2G\n' >> "$ANDROID_AVD_HOME/teste.avd/config.ini"
nohup "$ANDROID_HOME/emulator/emulator" -avd teste -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -no-snapshot \
  -camera-back none -camera-front none -no-metrics > emulador.log 2>&1 &
pid=$!
export PATH="$ANDROID_HOME/platform-tools:$PATH"
for i in $(seq 1 100); do
  if ! kill -0 "$pid" 2> /dev/null; then aviso "O emulador fechou" emulador.log; exit 1; fi
  if [ "$(timeout 8 adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = "1" ]; then
    echo "::notice title=Emulador::pronto em $((i * 4)) s"
    adb shell input keyevent 82
    exit 0
  fi
  sleep 4
done
adb devices >> emulador.log
aviso "O emulador não ligou" emulador.log
exit 1
