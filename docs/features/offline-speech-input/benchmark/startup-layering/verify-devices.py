"""仅在本会话已授权的设备上验证首页初始姿态、静音重入及取消；不保存记事。"""
import concurrent.futures
import argparse
import json
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[5]
OUT = ROOT / "build/offline-speech-home/startup-pose-20261025"
APP = "com.ywwynm.everythingdone"
DEVICES = {"samsung": "R5CW20BLNKL", "meizu": "192.168.100.67:40807", "oneplus": "3B1629006YC00000"}
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("devices", nargs="*", default=list(DEVICES))
parser.add_argument("--mode", choices=["normal", "compatibility"])
parser.add_argument("--kind", choices=["startup", "silent", "cancel"])
parser.add_argument("--output", type=Path, default=OUT)
args = parser.parse_args()
assert all(name in DEVICES for name in args.devices), "只允许预先授权设备"


def run(name):
    serial = DEVICES[name]
    def adb(*args):
        return subprocess.run(["E:/AndroidSDK/platform-tools/adb.exe", "-s", serial, *args],
                              capture_output=True, text=True, encoding="utf-8", errors="replace",
                              timeout=180, check=True).stdout
    out = args.output / name
    out.mkdir(parents=True, exist_ok=True)
    assert "Success" in adb("install", "-r", str(ROOT / "app/build/outputs/apk/debug/app-debug.apk"))
    for compatibility in ([False, True] if name == "meizu" else [False]):
        mode = "compatibility" if compatibility else "normal"
        if args.mode and args.mode != mode: continue
        for kind in ("startup", "silent", "cancel"):
            if args.kind and args.kind != kind: continue
            runner = "SpeechHomeCancellationProbe" if kind == "cancel" else "SpeechHomeEntryProbe"
            probe_args = ["-e", "compatibility", str(compatibility).lower()]
            if kind == "startup": probe_args += ["-e", "startupTilt", "true"]
            if kind == "silent": probe_args += ["-e", "sessionReset", "true"]
            if kind != "cancel": probe_args += ["-e", "resetDelayMs", "0", "-e", "geometryOnly", str(not compatibility).lower()]
            text = adb("shell", "am", "instrument", "-w", *probe_args, f"{APP}/.speechprototype.{runner}")
            (out / f"{mode}-{kind}.txt").write_text(text, encoding="utf-8")
            remote = "speech-home-cancellation" if kind == "cancel" else "speech-home-entry-probe"
            path = out / f"{mode}-{kind}.json"
            adb("pull", f"/sdcard/Android/data/{APP}/files/{remote}/report.json", str(path))
            report = json.loads(path.read_text(encoding="utf-8"))
            print(json.dumps({"device": name, "mode": mode, "kind": kind,
                              "passed": report.get("passed"), "error": report.get("error"),
                              "cases": len(report.get("cases", []))}, ensure_ascii=False), flush=True)
            assert report.get("passed") is True, f"{name}/{mode}/{kind}: {report.get('error')}"


with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
    list(pool.map(run, args.devices))
