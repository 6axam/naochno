#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
ANDROID_SDK_PATH="${ANDROID_HOME:-$HOME/.cache/naochno-android-sdk}"
ADB="$ANDROID_SDK_PATH/platform-tools/adb"
if [[ ! -x "$ADB" ]]; then echo "Не найден adb: $ADB" >&2; exit 1; fi
mapfile -t DEVICES < <("$ADB" devices | awk 'NR>1 && $2=="device" && $1 !~ /^emulator-/ {print $1}')
if [[ ${#DEVICES[@]} -ne 1 ]]; then
    echo "Нужен один подключённый телефон; сейчас доступно: ${#DEVICES[@]}." >&2
    "$ADB" devices -l >&2
    exit 1
fi
if [[ -x /tmp/naochno-build-tools/jdk/bin/java && -x /tmp/naochno-build-tools/gradle-8.11.1/bin/gradle ]]; then
    export JAVA_HOME=/tmp/naochno-build-tools/jdk
    GRADLE=/tmp/naochno-build-tools/gradle-8.11.1/bin/gradle
else
    GRADLE=./gradlew
fi
export ANDROID_HOME="$ANDROID_SDK_PATH"
"$GRADLE" assembleDebug
VERSION=$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" app/build.gradle | head -1)
if [[ -z "$VERSION" ]]; then echo 'Не удалось определить версию' >&2; exit 1; fi
APK="Наочно-${VERSION}.apk"
cp app/build/outputs/apk/debug/app-debug.apk "$APK"
"$ADB" -s "${DEVICES[0]}" install -r "$APK"
"$ADB" -s "${DEVICES[0]}" shell am start -n ua.naochno.app/.MainActivity
printf 'Обновлено: %s на %s\n' "$APK" "${DEVICES[0]}"
