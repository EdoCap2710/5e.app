#!/usr/bin/env bash
# Drives the app on ONE emulator for manual checks and screenshots. Taps are refused unless the app (or the
# system file picker / share sheet it opened) is in front, so a script can never act on another app.
#
#   export EMULATOR_PORT=5554            # this session's own emulator, never shared
#   export SHOTS_DIR=/tmp/my-task/shots  # this session's own directory, never shared
#   scripts/emulator.sh start Medium_Phone_API_37.0
#   scripts/emulator.sh install android/app/build/outputs/apk/debug/app-debug.apk
#   scripts/emulator.sh launch
#   scripts/emulator.sh texts            # what is on screen
#   scripts/emulator.sh tap "Characters" # exact text or content description; a second number picks the nth match
#   scripts/emulator.sh shot home        # $SHOTS_DIR/home.png
#   scripts/emulator.sh locale it-IT     # "" follows the system again
#   scripts/emulator.sh tablet           # phone restores the size
#   scripts/emulator.sh stop             # resets size, font scale and app language, then shuts down
set -euo pipefail

readonly PACKAGE=io.github.edocap2710.fiveeapp
readonly SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
readonly ADB="$SDK/platform-tools/adb"
: "${EMULATOR_PORT:?set EMULATOR_PORT to the port of your own emulator (for example 5554)}"
: "${SHOTS_DIR:?set SHOTS_DIR to your own screenshot directory, outside the repo}"
readonly SERIAL="emulator-$EMULATOR_PORT"

device() { "$ADB" -s "$SERIAL" "$@"; }

require_front() {
  local top
  top="$(device shell dumpsys activity activities | grep -m1 topResumedActivity || true)"
  if ! grep -qE "$PACKAGE/|documentsui|intentresolver|photopicker|providers.media" <<<"$top"; then
    echo "error: the app is not in front on $SERIAL: $top" >&2
    exit 1
  fi
}

dump() {
  device shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  device shell cat /sdcard/ui.xml
}

# Reads the dump on stdin. "find TEXT N" prints the centre of the nth node with that text; "list" prints every text.
nodes() {
  python3 -I -c '
import html, re, sys
mode, want, index = sys.argv[1], sys.argv[2], int(sys.argv[3])
def attribute(node, name):
    match = re.search(" " + name + "=\"([^\"]*)\"", node)
    return html.unescape(match.group(1)) if match else ""
hits = []
for match in re.finditer("<node [^>]*>", sys.stdin.read()):
    node = match.group(0)
    labels = [label for label in (attribute(node, "text"), attribute(node, "content-desc")) if label]
    if mode == "list":
        hits += labels
    elif want in labels:
        x0, y0, x1, y1 = map(int, re.findall(r"\d+", attribute(node, "bounds")))
        hits.append(f"{(x0 + x1) // 2} {(y0 + y1) // 2}")
print(" | ".join(hits) if mode == "list" else (hits[index] if len(hits) > index else ""))
' "$@"
}

command="${1:?usage: $0 <command> [arguments], see the header}"
shift
case "$command" in
  start)
    "$SDK/emulator/emulator" -avd "${1:?AVD name}" -port "$EMULATOR_PORT" -no-snapshot-save -no-audio -no-window \
      >/dev/null 2>&1 &
    device wait-for-device
    until [[ "$(device shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; do sleep 3; done
    ;;
  install) device install -r "${1:?APK path}" ;;
  clear) device shell pm clear "$PACKAGE" ;;
  launch)
    device shell am start -W -n "$PACKAGE/.MainActivity" >/dev/null
    sleep 2
    require_front
    ;;
  restart)
    device shell am force-stop "$PACKAGE"
    "$0" launch
    ;;
  texts) dump | nodes list "" 0 ;;
  tap)
    require_front
    centre="$(dump | nodes find "${1:?text}" "${2:-0}")"
    if [[ -z "$centre" ]]; then
      echo "error: nothing on screen reads '$1'" >&2
      exit 1
    fi
    read -r x y <<<"$centre"
    device shell input tap "$x" "$y"
    sleep 1
    ;;
  type)
    require_front
    device shell input text "${1// /%s}"
    ;;
  back)
    require_front
    device shell input keyevent 4
    sleep 1
    ;;
  scroll)
    require_front
    size="$(device shell wm size | tail -n 1 | grep -oE '[0-9]+x[0-9]+')"
    x=$((${size%x*} / 2)) height="${size#*x}"
    if [[ "${1:-down}" == up ]]; then from=$((height * 3 / 10)) to=$((height * 7 / 10)); else from=$((height * 7 / 10)) to=$((height * 3 / 10)); fi
    device shell input swipe "$x" "$from" "$x" "$to" 400
    sleep 1
    ;;
  shot)
    mkdir -p "$SHOTS_DIR"
    device exec-out screencap -p >"$SHOTS_DIR/${1:?name}.png"
    ;;
  push) device push "${1:?file}" /sdcard/Download/ ;;
  locale) device shell cmd locale set-app-locales "$PACKAGE" --locales "${1-}" ;;
  font) device shell settings put system font_scale "${1:?scale}" ;;
  tablet) device shell wm size 2560x1600 && device shell wm density 320 ;;
  phone) device shell wm size reset && device shell wm density reset ;;
  crashes) device logcat -d -b crash | tail -n 40 ;;
  adb) device "$@" ;;
  stop)
    device shell wm size reset
    device shell wm density reset
    device shell settings put system font_scale 1.0
    device shell cmd locale set-app-locales "$PACKAGE" --locales "" || true
    device emu kill
    ;;
  *)
    echo "error: unknown command '$command', see the header of $0" >&2
    exit 2
    ;;
esac
