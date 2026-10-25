"""比较旧 RGB 抽样与生产 OKLCH 生成器的测试输出；不运行 Android 或连接设备。"""
import argparse
import importlib.util
import json
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.font_manager import FontProperties
import numpy as np

spec = importlib.util.spec_from_file_location("color_analysis", Path(__file__).with_name("analyze-random-colors.py"))
analysis = importlib.util.module_from_spec(spec)
spec.loader.exec_module(analysis)


def samples(path, count=-1):
    return np.fromfile(path, dtype=[("gradient", "u1"), ("start", ">u4"), ("end", ">u4")], count=count)


def pooled(runs):
    result = {"count": sum(row["count"] for row in runs)}
    gradient_counts = [round(row["gradient_percent"] * row["count"] / 100) for row in runs]
    pure_counts = [row["count"] - n for row, n in zip(runs, gradient_counts)]
    weights = {
        "pure_named_percent": pure_counts,
        "gradient_any_endpoint_named_percent": gradient_counts,
        "all_any_endpoint_named_percent": [row["count"] for row in runs],
        "both_consecutive_contain_green_percent": [row["count"] - 1 for row in runs],
    }
    for key, counts in weights.items():
        value = sum(np.array(row[key]) * n for row, n in zip(runs, counts)) / sum(counts)
        result[key] = value.tolist()
    result["gradient_percent"] = sum(gradient_counts) / result["count"] * 100
    result["family_counts"] = np.sum([row["family_counts"] for row in runs], axis=0).tolist()
    result["family_percent"] = (np.array(result["family_counts"]) / sum(result["family_counts"]) * 100).tolist()
    return result


def charts(before, after, output):
    fig, axes = plt.subplots(2, 1, figsize=(11.2, 7.4), layout="constrained")
    fig.suptitle("新建记事取色：旧 RGB 与 OKLCH 分层随机", fontsize=17, weight="bold")
    x = np.arange(8)
    ax = axes[0]
    for offset, values, label, alpha in [(-0.18, before["pure_named_percent"], "旧算法", 0.4),
                                        (0.18, after["pure_named_percent"], "新算法", 1)]:
        bars = ax.bar(x + offset, values, 0.36, color=analysis.COLORS, alpha=alpha, label=label)
        ax.bar_label(bars, fmt="%.1f", padding=3, fontsize=10)
    ax.set_xticks(x, analysis.NAMES)
    ax.set_ylim(0, 33)
    ax.set_ylabel("纯色背景比例（%）")
    ax.set_title("按既有 HSL 搜索分类对照；搜索分类规则保持不变", fontsize=12, loc="left")
    ax.legend(frameon=False)
    ax = axes[1]
    names = ["红", "橙", "黄", "绿", "青", "蓝", "紫", "粉／品红", "中性"]
    colors = ["#d24b50", "#d68b3c", "#bcb040", "#4d9f68", "#3e9999", "#477cc9", "#8b64c3", "#c65da0", "#929292"]
    bars = ax.bar(np.arange(9), after["family_percent"], color=colors, width=0.6)
    ax.bar_label(bars, fmt="%.2f", padding=3, fontsize=10)
    ax.set_xticks(np.arange(9), names)
    ax.set_ylim(0, 17)
    ax.set_ylabel("全部端点比例（%）")
    ax.set_title("新算法的 OKLCH 内部分层：纯色计一次，渐变两个端点各计一次", fontsize=12, loc="left")
    for ax in axes:
        ax.spines[["top", "right"]].set_visible(False)
        ax.grid(axis="y", alpha=0.15)
        ax.set_axisbelow(True)
    fig.text(0.01, -0.02, "旧算法 100 万次；新算法 3 个固定种子合计 6 万次。两种分类的角度和中性判定不同，不能逐项等同。", fontsize=10, color="#555555")
    fig.savefig(output / "distribution-comparison.png", dpi=150, bbox_inches="tight")
    plt.close(fig)


def swatches(before_path, after_path, output):
    fig, axes = plt.subplots(2, 1, figsize=(12, 7), layout="constrained")
    for ax, path, title in zip(axes, [before_path, after_path], ["旧算法：前 48 个背景", "新算法：前 48 个背景"]):
        data = samples(path, 48)
        canvas = np.ones((6 * 44, 8 * 108, 3))
        for index, row in enumerate(data):
            start = analysis.rgb(np.array([row["start"]]))[0] / 255.0
            end = analysis.rgb(np.array([row["end"]]))[0] / 255.0
            strip = start[None, :] + (end - start)[None, :] * np.linspace(0, 1, 100)[:, None]
            y, x = (index // 8) * 44, (index % 8) * 108
            canvas[y:y + 36, x:x + 100] = strip
        ax.imshow(canvas)
        ax.set_axis_off()
        ax.set_title(title, loc="left", fontsize=14)
    fig.text(0.01, -0.02, "固定种子 20261025，按生成顺序展示；渐变统一水平排列以比较取色，不模拟应用布局或渐变方向。", fontsize=10, color="#555555")
    fig.savefig(output / "swatches-comparison.png", dpi=150, bbox_inches="tight")
    plt.close(fig)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--before", type=Path, default=Path("build/random-color-distribution/none-20261025.bin"))
    parser.add_argument("--after", type=Path, default=Path("app/build/reports/random-backgrounds"))
    parser.add_argument("--output", type=Path, default=Path("docs/features/color-system-migration/checks/results-balanced-2026-10-25"))
    parser.add_argument("--font", default="C:/Windows/Fonts/msyh.ttc")
    args = parser.parse_args()
    plt.rcParams["font.family"] = FontProperties(fname=args.font).get_name()
    plt.rcParams["axes.unicode_minus"] = False
    before = analysis.analyze(args.before)
    paths = [args.after / f"oklch-{seed}.bin" for seed in [20261025, 42, 129]]
    runs = [analysis.analyze(path) for path in paths]
    after = pooled(runs)
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / "comparison.json").write_text(json.dumps({"before": before, "after": after, "runs": runs}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    charts(before, after, args.output)
    swatches(args.before, paths[0], args.output)
    print(json.dumps(after, ensure_ascii=True))


if __name__ == "__main__":
    main()
