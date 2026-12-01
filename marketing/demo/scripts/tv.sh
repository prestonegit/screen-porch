a(){ ~/Library/Android/sdk/platform-tools/adb -s 192.168.50.233:5555 "$@"; }
k(){ for x in "$@"; do case $x in [0-9]*.[0-9]*|[0-9]) sleep $x;; *) a shell input keyevent $x;; esac; done; }
sp(){ a shell am start -n app.screenporch.tv/.MainActivity "$@" >/dev/null; }
shot(){ a exec-out screencap -p > "$1"; }
rec(){ a shell "screenrecord --bit-rate 20000000 --time-limit ${2:-170} /sdcard/$1.mp4" & RP=$!; sleep 1; }
stoprec(){ a shell pkill -INT screenrecord; wait $RP 2>/dev/null; sleep 1; a pull /sdcard/$1.mp4 $V/$1.mp4 >/dev/null; a shell rm /sdcard/$1.mp4; }
endin(){ a shell am broadcast -a app.screenporch.tv.DEBUG_ENDIN --ei s $1 >/dev/null; }
V="$(cd "$(dirname "${BASH_SOURCE[0]}")/../raw" && pwd)"
