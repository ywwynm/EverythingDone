"""归档启动姿态数值重放；不访问设备，也不修改应用代码。"""
import csv
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[5]
RAW = ROOT / "app/build/diagnostics/startup-layering"


def read(name):
    with (RAW / name).open(encoding="utf-8", newline="") as stream:
        return [
            {key: (value if key == "scene" else float(value)) for key, value in row.items()}
            for row in csv.DictReader(stream)
        ]


def summarize(rows):
    selected = {str(time): [next(row for row in rows if row["time_s"] == time)[key]
                           for key in ("center_span_dp", "max_span_dp", "pitch_lag_deg", "view_deg")]
                for time in (0.0, 0.3, 0.5, 0.8, 1.0, 2.0)}
    active = [row for row in rows if row["time_s"] >= 0]
    peak = max(active, key=lambda row: row["center_span_dp"])
    return {"samples": selected, "peak_center": [peak["time_s"], peak["center_span_dp"]],
            "center_range_dp": max(row["center_span_dp"] for row in active)
                               - min(row["center_span_dp"] for row in active)}


baseline = read("baseline.csv")
controlled = read("controlled.csv")
groups = {}
for row in controlled:
    key = f'{row["roll_input"]}/{row["pitch_input"]}/{row["scene"]}'
    groups.setdefault(key, []).append(row)
home = groups["0.0/30.0/home"]
controls = {}
for name in ("home_physics_280", "home_unexpanded", "dialog_neutral_seed"):
    other = groups[f"0.0/30.0/{name}"]
    controls[name] = max(abs(a["center_span_dp"] - b["center_span_dp"])
                         for a, b in zip(home, other))

result = {
    "date": "2026-10-25",
    "scope": "数值诊断：生产重力消费、模拟及 GL 顶点构造；未执行实际 View 生命周期、GPU 呈现或真机传感器",
    "units": "跨度为 GL 水面局部坐标系的 dp，时间从入场后消费真实姿态开始；不是绝对触摸延迟",
    "protocol": "固定姿态；120 Hz 推进 2 秒；CSV 每 50 ms 采样；所有场景无声音输入",
    "sample_columns": ["center_span_dp", "max_span_dp", "pitch_lag_deg", "view_deg"],
    "peak_center_columns": ["time_s", "center_span_dp"],
    "baseline": {name: summarize([row for row in baseline if row["scene"] == name])
                 for name in sorted({row["scene"] for row in baseline})},
    "control_conditions": "四种姿态 × 七种配置；关闭环境/漫游/主浪/方向谱 gain 并清除方向波包，保留真实倾斜物理；首页参考回弹场仍启用",
    "controlled": {key: summarize(rows) for key, rows in groups.items()},
    "pure_pitch_max_width_control_difference_dp": controls,
    "all_spread_is_070": all(abs(row["layer_spread"] - .7) < 1e-12 for row in baseline + controlled),
    "all_water_drive_is_zero": all(row["water_drive"] == 0 for row in baseline + controlled),
}
destination = Path(__file__).with_name("summary-2026-10-25.json")
destination.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(json.dumps({"summary": str(destination), "width_controls": controls,
                  "home_pitch": result["controlled"]["0.0/30.0/home"]["center_range_dp"],
                  "first_real_pitch": result["controlled"]["0.0/30.0/home_first_real"]["center_range_dp"]},
                 ensure_ascii=False))
