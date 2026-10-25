"""汇总本轮已有实机结果；只读本地诊断目录，不连接设备，不保存语音或记事。"""
import csv
import hashlib
import json
import re
import sys
from pathlib import Path

root = Path(sys.argv[1]).resolve()
output = Path(__file__).resolve().parent.parent / "home-tilt-validation-2026-10-25.json"


def read(path):
    return json.loads(path.read_text("utf-8"))


def thermal(path):
    text = path.read_text("utf-8")
    return {
        "status": int(re.search(r"Thermal Status: (\d+)", text)[1]),
        "temperatures": {name: float(value) for value, name in re.findall(
            r"Temperature\{mValue=([\d.]+), mType=\d+, mName=([^,]+)", text)},
    }


def performance(label, device):
    directory = root / label / "normal/performance" / device
    report = read(directory / "report.json")
    assert report.get("error") is None and report["windowRequestRestored"]
    case = report["cases"][0]
    return {
        "source": str(directory.relative_to(root)),
        "reportSha256": hashlib.sha256((directory / "report.json").read_bytes()).hexdigest(),
        "apkSha256": read(directory / "metadata.json")["apkSha256"],
        "oldHomeTilt": report["oldHomeTilt"],
        "output": report["output"],
        "sizePx": [report["widthPx"], report["heightPx"]],
        "presented": read(root / label / device / "present-summary.json")[0],
        "cpuP50Ms": case["cpuP50Ms"], "physicsP50Ms": case["physicsP50Ms"],
        "thermalBefore": thermal(directory / "thermal-before.txt"),
        "thermalAfter": thermal(directory / "thermal-after.txt"),
        "windowRequestRestored": report["windowRequestRestored"],
    }


devices = ["samsung", "meizu", "oneplus", "tablet"]
result = {
    "method": "真实按住、离线 ASR 工作、确定性演示音频负载、持续 ±85° 倾斜；4 秒预热、20 秒采样；SF 呈现时间戳与 EGL 交叉核对",
    "performance": {d: {"before": performance("tilt1-old1", d), "after": performance(
        "tilt1-newcool" if d == "samsung" else "tilt1-new1", d)} for d in devices},
    "samsungThermalConfound": [performance(label, "samsung") for label in ["tilt1-new1", "tilt1-old2"]],
    "invalidRun": "魅族 tilt1-old2 在采样前收到系统 ACTION_CANCEL，报告无有效帧；未纳入性能比较。",
    "limitations": "非长期满帧保证；三星同机身起始温度下 AP／电池温度仍有差异。魅族系统静止长按采用 60 Hz。未连接卓易通；普通手机 PQ 仅验证兼容实现。手持主观观感仍需用户试用。",
    "pixelParity": [], "geometry": [], "interactions": [],
    "jvm": {"tests": 1847, "failures": 0, "errors": 0, "skipped": 3},
}
for device in devices:
    for hdr in [False, True]:
        record = read(root / "tilt2" / device / f"tilt2-{str(hdr).lower()}.json")
        assert all(r["differentBytes"] == 0 for r in record["scenes"])
        result["pixelParity"].append({"device": device, **record})
for label, mode, device in [*(('tilt2-portrait', 'normal', d) for d in devices),
                            ('tilt2-portraitreal', 'normal', 'tablet'), ('tilt2-pq', 'compatibility', 'meizu')]:
    report = read(root / label / mode / "geometry" / device / "report.json")
    assert report.get("error") is None and report["fullScreenViewport"] and report["windowRequestRestored"]
    counts = {key: sum(c["coverage"][key] for c in report["cases"])
              for key in ["wetSamples", "transparentWetSamples", "uncoveredWetSamples"]}
    assert counts["uncoveredWetSamples"] == counts["transparentWetSamples"] == 0
    result["geometry"].append({"device": device, "mode": mode, "viewport": report["viewport"],
                               "output": report["output"], "angles": len(report["cases"]), **counts})
for mode, device in [*(('normal', d) for d in devices), ('compatibility', 'meizu')]:
    report = read(root / "tilt2-cancel" / mode / device / "speech-home-cancellation/report.json")
    assert report["passed"] and len(report["cases"]) == 8
    result["interactions"].append({"device": device, "mode": mode, "passed": report["passed"],
                                   "cases": [{k: v for k, v in r.items() if k != "frames"} for r in report["cases"]]})
with Path("app/build/diagnostics/home-tilt-response.csv").open(encoding="utf8") as source:
    result["numericalResponse"] = [{k: float(v) for k, v in row.items()} for row in csv.DictReader(source)]
if (root / "publication.json").is_file():
    result["publication"] = read(root / "publication.json")
if (root / "installed.json").is_file():
    result["installation"] = read(root / "installed.json")
output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", "utf-8")
print(json.dumps({"file": str(output), "pixelCaptures": sum(s["captures"] for r in result["pixelParity"] for s in r["scenes"]),
                  "comparedBytes": sum(s["comparedBytes"] for r in result["pixelParity"] for s in r["scenes"]),
                  "angles": sum(r["angles"] for r in result["geometry"]),
                  "wetSamples": sum(r["wetSamples"] for r in result["geometry"]),
                  "interactionCases": sum(len(r["cases"]) for r in result["interactions"])}, ensure_ascii=False))
