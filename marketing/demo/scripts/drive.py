"""Record the TV while pressing remote keys, logging when each press was sent.

usage: python3 drive.py <name> <steps>
steps: space-separated; a number = wait seconds, KEY = keyevent (DPAD_LEFT, DPAD_CENTER, BACK...),
       !b:<secs> = debug session-end broadcast, !am:<extras> = start Screen Porch with extras (comma-separated).
Writes v2/<name>.mp4 and v2/<name>.keys.json ({"t": seconds since recording start, "key": ...}).
"""
import json, subprocess, sys, time, os

ADB = [os.path.expanduser("~/Library/Android/sdk/platform-tools/adb"), "-s", "192.168.50.233:5555"]
V = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "raw")
name, steps = sys.argv[1], sys.argv[2].split()

rec = subprocess.Popen(ADB + ["shell", f"screenrecord --bit-rate 20000000 --time-limit 175 /sdcard/{name}.mp4"])
t0 = time.monotonic()
log = []
for s in steps:
    try:
        time.sleep(float(s)); continue
    except ValueError:
        pass
    t = time.monotonic() - t0
    if s.startswith("!b:"):
        subprocess.run(ADB + ["shell", "am", "broadcast", "-a", "app.screenporch.tv.DEBUG_ENDIN", "--ei", "s", s[3:]], capture_output=True)
        log.append({"t": round(t, 3), "key": "event:endin" + s[3:]})
    elif s.startswith("!am:"):
        extra = s[4:].replace(",", " ").split()
        subprocess.run(ADB + ["shell", "am", "start", "-n", "app.screenporch.tv/.MainActivity"] + extra, capture_output=True)
        log.append({"t": round(t, 3), "key": "event:am"})
    else:
        subprocess.run(ADB + ["shell", "input", "keyevent", s], capture_output=True)
        log.append({"t": round(t, 3), "key": s})
time.sleep(0.5)
subprocess.run(ADB + ["shell", "pkill", "-INT", "screenrecord"])
rec.wait()
time.sleep(1)
subprocess.run(ADB + ["pull", f"/sdcard/{name}.mp4", f"{V}/{name}.mp4"], capture_output=True)
subprocess.run(ADB + ["shell", "rm", f"/sdcard/{name}.mp4"])
json.dump(log, open(f"{V}/{name}.keys.json", "w"), indent=0)
print(name, len(log), "events")
