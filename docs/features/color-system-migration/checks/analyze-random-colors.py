"""离线统计研究样本；依赖 NumPy、Matplotlib。原始二进制位于被 Git 忽略的 build 中。"""
import argparse
import json
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.font_manager import FontProperties
import numpy as np

NAMES = ["红", "橙", "黄", "绿", "青", "蓝", "紫／品红", "灰"]
COLORS = ["#e15b64", "#e99345", "#d1b742", "#52a769", "#4ca9af", "#577fd0", "#ac6ac7", "#8b8d93"]


def rgb(argb):
    return np.stack([(argb >> 16) & 255, (argb >> 8) & 255, argb & 255], axis=-1).astype(np.int16)


def hsl(channels):
    # 按 AndroidX ColorUtils.RGBToHSL 的公式采用 float32；不是 Android 渲染测量。
    values = channels.astype(np.float32) / np.float32(255)
    red, green, blue = values.T
    largest, smallest = values.max(axis=1), values.min(axis=1)
    delta = largest - smallest
    lightness = (largest + smallest) / np.float32(2)
    chromatic = delta != 0
    safe_delta = np.where(chromatic, delta, np.float32(1))
    hue = np.where(largest == red, ((green - blue) / safe_delta) % 6,
                   np.where(largest == green, (blue - red) / safe_delta + 2,
                            (red - green) / safe_delta + 4)) * np.float32(60)
    hue = np.where(chromatic, hue % np.float32(360), np.float32(0))
    divisor = 1 - np.abs(2 * lightness - 1)
    saturation = delta / np.where(chromatic, divisor, np.float32(1))
    return hue, saturation


def bucket(channels):
    hue, saturation = hsl(channels)
    category = np.select(
        [(hue < 15) | (hue >= 345), hue < 45, hue < 70, hue < 165, hue < 195, hue < 255],
        [0, 1, 2, 3, 4, 5], default=6)
    return np.where(saturation < np.float32(0.15), 7, category)


def oklch(channels):
    # 使用项目 FableSolColor 与 Oklab 原作者的同一组矩阵，先线性化 sRGB。
    v = channels / 255.0
    v = np.where(v <= 0.04045, v / 12.92, ((v + 0.055) / 1.055) ** 2.4)
    lms = np.cbrt(v @ np.array([
        [0.4122214708, 0.5363325363, 0.0514459929],
        [0.2119034982, 0.6806995451, 0.1073969566],
        [0.0883024619, 0.2817188376, 0.6299787005],
    ]).T)
    lab = lms @ np.array([
        [0.2104542553, 0.7936177850, -0.0040720468],
        [1.9779984951, -2.4285922050, 0.4505937099],
        [0.0259040371, 0.7827717662, -0.8086757660],
    ]).T
    return lab[:, 0], np.hypot(lab[:, 1], lab[:, 2]), np.degrees(np.arctan2(lab[:, 2], lab[:, 1])) % 360


def percentages(category, bins):
    return (np.bincount(category, minlength=bins) / len(category) * 100).tolist()


def analyze(path):
    data = np.fromfile(path, dtype=[("gradient", "u1"), ("start", ">u4"), ("end", ">u4")])
    metadata = json.loads(path.with_suffix(".json").read_text())
    assert len(data) == metadata["count"]
    gradient = data["gradient"].astype(bool)
    start, end = rgb(data["start"]), rgb(data["end"])
    representative = np.where(gradient[:, None], (start + end) // 2, start)
    a, b, rep = bucket(start), bucket(end), bucket(representative)
    pure = start[~gradient]
    h, s = hsl(pure)
    _, c, oh = oklch(pure)
    # C < 0.02 仅为本次诊断中剔除近中性色的阈值，不是生产策略或普适感知阈值。
    chromatic = c >= 0.02
    contains_green = (a == 3) | (b == 3)
    metadata.update({
        "gradient_percent": float(gradient.mean() * 100),
        "pure_rgb_mean": pure.mean(axis=0).tolist(),
        "pure_hsl_six_equal_sectors_percent": percentages((h[s > 0] // 60).astype(int), 6),
        "pure_named_percent": percentages(a[~gradient], 8),
        "gradient_representative_named_percent": percentages(rep[gradient], 8),
        "all_representative_named_percent": percentages(rep, 8),
        "gradient_any_endpoint_named_percent": [float(((a[gradient] == i) | (b[gradient] == i)).mean() * 100) for i in range(8)],
        "all_any_endpoint_named_percent": [float(((a == i) | (b == i)).mean() * 100) for i in range(8)],
        "pure_oklch_30_degree_sectors_percent": percentages((oh[chromatic] // 30).astype(int), 12),
        "pure_oklch_excluded_neutral_percent": float((~chromatic).mean() * 100),
        "both_consecutive_contain_green_percent": float((contains_green[1:] & contains_green[:-1]).mean() * 100),
    })
    return metadata


def plot(results, output, font):
    if font:
        plt.rcParams["font.family"] = FontProperties(fname=font).get_name()
    plt.rcParams["axes.unicode_minus"] = False
    baseline = results[0]
    fig, axes = plt.subplots(2, 1, figsize=(11.2, 7.8), layout="constrained")
    fig.suptitle("随机 RGB 没有单独偏向绿色通道，但各色系出现率并不相等", fontsize=17, weight="bold")
    x = np.arange(8)
    width = 0.34
    ax = axes[0]
    for shift, key, label, alpha in [(-width/2, "pure_named_percent", "纯色背景", 1),
                                    (width/2, "gradient_any_endpoint_named_percent", "渐变至少一个端点属于此色系", 0.5)]:
        bars = ax.bar(x + shift, baseline[key], width, label=label, color=COLORS, alpha=alpha)
        ax.bar_label(bars, fmt="%.1f", padding=3, fontsize=10)
    ax.set_xticks(x, NAMES)
    ax.set_ylim(0, 54)
    ax.set_ylabel("背景比例（%）")
    ax.set_title("按项目现有搜索分类统计：绿 95°，紫／品红 90°；红、橙各 30°", fontsize=12, loc="left")
    ax.legend(loc="upper left", frameon=False, fontsize=10)
    ax.text(0, -0.18, "渐变可同时属于两个色系，因此右侧各色柱的比例不相加为 100%。", transform=ax.transAxes, fontsize=10, color="#555555")
    ax = axes[1]
    values = baseline["pure_hsl_six_equal_sectors_percent"]
    bars = ax.bar(np.arange(6), values, color="#6c83a5", width=0.6)
    ax.bar_label(bars, fmt="%.2f", padding=3, fontsize=11)
    ax.axhline(100/6, linestyle="--", color="#555555", linewidth=1)
    ax.set_xticks(np.arange(6), ["0–60°", "60–120°", "120–180°", "180–240°", "240–300°", "300–360°"])
    ax.set_ylim(0, 23)
    ax.set_ylabel("纯色样本比例（%）")
    ax.set_title("对照：HSL 色相切成六个等宽区间，各区间均接近 1/6", fontsize=12, loc="left")
    for ax in axes:
        ax.spines[["top", "right"]].set_visible(False)
        ax.grid(axis="y", alpha=0.15)
        ax.set_axisbelow(True)
    fig.text(0.01, -0.02, "固定种子 20261025，100 万次背景抽样；原始抽样场景，不含列表避色。统计不等同于屏幕面积或个人视觉分类。", fontsize=10, color="#555555")
    fig.savefig(output, dpi=150, bbox_inches="tight")
    plt.close(fig)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("samples", nargs="+", type=Path)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--font")
    args = parser.parse_args()
    # 基本转换检查，防止调研脚本把通道顺序或色系索引写反。
    swatches = np.array([[255, 0, 0], [255, 128, 0], [255, 255, 0], [0, 255, 0],
                         [0, 255, 255], [0, 0, 255], [255, 0, 255], [128, 128, 128]])
    assert bucket(swatches).tolist() == list(range(8))
    assert np.allclose(oklch(swatches[[0, 3, 5]])[2], [29.2339, 142.4953, 264.0520], atol=0.001)
    results = [analyze(path) for path in args.samples]
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / "distribution.json").write_text(json.dumps({"names": NAMES, "results": results}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    plot(results, args.output / "distribution.png", args.font)
    for result in results:
        print(json.dumps(result, ensure_ascii=True))


if __name__ == "__main__":
    main()
