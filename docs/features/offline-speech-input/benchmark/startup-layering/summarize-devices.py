"""压缩真实首页窗口报告；保留摘要哈希和首样本时序，不把探针帧率当成产品帧率。"""
import hashlib
import json
import argparse
from pathlib import Path

ROOT = Path(__file__).resolve().parents[5]
SOURCE = ROOT / "build/offline-speech-home/startup-pose-20261025"
DEST = Path(__file__).with_name("device-validation.json")
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--source", type=Path, default=SOURCE)
parser.add_argument("--output", type=Path, default=DEST)
args = parser.parse_args()
SOURCE = args.source.resolve()
rows = []
for device in ("samsung", "meizu", "oneplus"):
    for path in sorted((SOURCE / device).glob("*-*.json")):
        raw = path.read_bytes()
        report = json.loads(raw)
        entry = {"device": device, "report": str(path.relative_to(ROOT)).replace("\\", "/"),
                 "sha256": hashlib.sha256(raw).hexdigest(), "passed": report.get("passed"), "cases": []}
        for case in report.get("cases", []):
            sample = {key: case[key] for key in ("name", "passed", "error", "firstBufferMs", "startsSilent",
                      "firstBufferBeforeRise", "foregroundInWaterBuffer", "renderedTilt", "renderedPitch",
                      "sensorReleased", "orientationRestored") if key in case}
            frames = case.get("frames", [])
            if report.get("startupTilt"):
                for flag in ("poseHasInput", "poseInitialized"):
                    frame = next((f for f in frames if f.get(flag)), None)
                    sample[f"{flag}Ms"] = frame.get("elapsedMs") if frame else None
                poses = [f for f in frames if f.get("poseConsumed")]
                sample["maxAbsolutePitchLagDegrees"] = max((abs(f["pitchLag"]) for f in poses), default=None)
                sample["maxAbsoluteRollLagDegrees"] = max((abs(f["rollLag"]) for f in poses), default=None)
            entry["cases"].append(sample)
        rows.append(entry)
result = {"date": "2026-10-25", "scope": "三星、魅族、一加及魅族强制兼容路径；不是卓易通目标实测",
          "unavailable": "OPPO 平板 192.168.100.162:39565 超时，未计入通过",
          "timing": "Instrumentation 场景开始到有效缓冲／姿态；不是长按手势识别时间或性能对照",
          "reports": rows}
args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(json.dumps({"reports": len(rows), "passed": all(r["passed"] for r in rows),
                  "cases": sum(len(r["cases"]) for r in rows)}, ensure_ascii=False))
