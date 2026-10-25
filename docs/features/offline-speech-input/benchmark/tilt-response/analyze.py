"""汇总真实 Kotlin 曲面重放；依赖项目既有 everythingdone 环境中的 NumPy。"""
import csv
import json
from pathlib import Path

import numpy as np


ROOT = Path(__file__).resolve().parents[5]
RAW = ROOT / "app/build/diagnostics"
OUT = Path(__file__).with_name("summary-2026-10-25.json")


def fit(rows, key):
    t = np.array([float(row["time_s"]) for row in rows])
    y = np.array([float(row[key]) for row in rows])
    w = 2 * np.pi * .4
    basis = np.column_stack([np.sin(w * t), np.cos(w * t), np.ones(len(t))])
    coef = np.linalg.lstsq(basis, y, rcond=None)[0]
    return {
        "amplitude_deg": round(float(np.hypot(*coef[:2])), 6),
        "phase_lag_ms": round(float(-np.arctan2(coef[1], coef[0]) / w * 1000), 6),
        "residual_rms_deg": round(float(np.sqrt(np.mean((y - basis @ coef) ** 2))), 6),
    }


def main():
    with (RAW / "tilt-replay.csv").open(encoding="utf-8") as source:
        rows = list(csv.DictReader(source))
    groups = {}
    for row in rows:
        if float(row["time_s"]) >= 4:
            groups.setdefault((row["scene"], int(row["fps"])), []).append(row)
    result = {
        "说明": "2026-10-25 JVM 数值诊断；特定周期的相位差，不是实机端到端延迟，也不是修复验收。",
        "生产代码基线": "1728f31826dee88764b76ad555c5f8a481f56bcf",
        "input": {"sensor_hz": 50, "roll_amplitude_deg": 30, "pitch_amplitude_deg": 20,
                  "frequency_hz": .4, "duration_s": 9, "fit_from_s": 4,
                  "chord_world_x_dp": [-100, 100], "ambient_and_audio_waves": False},
        "scenarios": [],
        "inertia_max_delta_deg": {},
        "render_rate_max_delta_deg": {},
    }
    metrics = ["effective_front_deg", "pitch_eff_deg", "rendered_front_deg",
               "rendered_back_deg", "lag_plane_front_deg"]
    for (scene, fps), group in sorted(groups.items()):
        result["scenarios"].append({"scene": scene, "fps": fps, "samples": len(group),
                                    "fit": {key: fit(group, key) for key in metrics}})
        reference = groups[("dialog", fps)]
        for key in ("effective_front_deg", "pitch_eff_deg", "lag_plane_front_deg"):
            delta = max(abs(float(x[key]) - float(y[key])) for x, y in zip(group, reference))
            result["inertia_max_delta_deg"][key] = max(delta, result["inertia_max_delta_deg"].get(key, 0))
    for scene in sorted({name for name, _ in groups}):
        low = groups[(scene, 60)]
        high = groups[(scene, 120)][::2]
        assert len(low) == len(high)
        result["render_rate_max_delta_deg"][scene] = {
            key: round(max(abs(float(x[key]) - float(y[key])) for x, y in zip(low, high)), 6)
            for key in metrics
        }
    assert all(value == 0 for value in result["inertia_max_delta_deg"].values())
    OUT.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"已生成 {OUT}")
    for scenario in result["scenarios"]:
        front = scenario["fit"]["rendered_front_deg"]
        print(scenario["scene"], scenario["fps"], front)


if __name__ == "__main__":
    main()
