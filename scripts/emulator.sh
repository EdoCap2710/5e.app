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
#   scripts/emulator.sh wait "Next" 20   # until it is on screen, 10 seconds unless told otherwise; tap waits too (5)
#   scripts/emulator.sh scroll down 1    # or up; the number picks the pane when several scroll (0 is the first)
#   scripts/emulator.sh find "Zephyr Strike"      # scrolls until it is on screen; takes "up" and a pane like scroll
#   scripts/emulator.sh crashes          # the last crash of the app, and fails if there is one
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

# Reads the dump on stdin. "find TEXT N" prints the centre of the nth node with that text; "list" prints every text;
# "scrollable - N" prints the middle x, the top and the bottom of the nth area that scrolls up and down.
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
        continue
    x0, y0, x1, y1 = map(int, re.findall(r"\d+", attribute(node, "bounds")))
    if mode == "scrollable":
        # A row of chips scrolls too, but sideways: it is low.
        if attribute(node, "scrollable") == "true" and y1 - y0 > 400:
            hits.append(f"{(x0 + x1) // 2} {y0} {y1}")
    elif want in labels:
        hits.append(f"{(x0 + x1) // 2} {(y0 + y1) // 2}")
print(" | ".join(hits) if mode == "list" else (hits[index] if len(hits) > index else ""))
' "$@"
}

# wait_for TEXT N SECONDS: prints the centre of the nth node that reads TEXT as soon as there is one.
wait_for() {
  local centre deadline=$((SECONDS + $3))
  until centre="$(dump | nodes find "$1" "$2")" && [[ -n "$centre" ]]; do
    if ((SECONDS >= deadline)); then
      echo "error: nothing on screen reads '$1' after $3 seconds" >&2
      return 1
    fi
  done
  printf '%s\n' "$centre"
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
  wait)
    wait_for "${1:?text}" 0 "${2:-10}" >/dev/null
    ;;
  find)
    before=""
    until [[ -n "$(dump | nodes find "${1:?text}" 0)" ]]; do
      # The end of the list: scrolling changes nothing any more.
      now="$("$0" texts)"
      if [[ "$now" == "$before" ]]; then
        echo "error: nothing reads '$1' down to the end of the screen" >&2
        exit 1
      fi
      before="$now"
      "$0" scroll "${2:-down}" "${3:-0}"
    done
    ;;
  tap)
    require_front
    centre="$(wait_for "${1:?text}" "${2:-0}" 5)"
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
    area="$(dump | nodes scrollable "" "${2:-0}")"
    if [[ -z "$area" ]]; then
      echo "error: nothing on screen scrolls" >&2
      exit 1
    fi
    read -r x top bottom <<<"$area"
    from=$((bottom - (bottom - top) / 5)) to=$((top + (bottom - top) / 5))
    if [[ "${1:-down}" == up ]]; then read -r from to <<<"$to $from"; fi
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
  crashes)
    crash="$(device logcat -d -b crash -v raw | grep -A 40 "Process: $PACKAGE" | tail -n 41 || true)"
    if [[ -n "$crash" ]]; then
      printf '%s\n' "$crash"
      exit 1
    fi
    ;;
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
