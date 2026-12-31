#!/usr/bin/env python3
"""HWCar 应用图标生成：深蓝渐变的圆角方 + 白色投屏符号（屏幕 + 三道弧 + 圆点）。

按 HIG 的图标条款来：只有一个符号、没有文字、没有细线、图形占满视觉中心、留白均匀；
生成后用 4 倍超采样再缩，边缘才干净。各密度、自适应图标的前景/背景层一起出。
"""
from PIL import Image, ImageDraw

MASTER = 4096          # 4x 超采样，按 1024 的坐标画
UNIT = MASTER // 1024

TOP = (46, 124, 246)   # 渐变起点：亮蓝
BOTTOM = (10, 61, 194) # 渐变终点：深蓝
WHITE = (255, 255, 255, 255)


def gradient(size: int) -> Image.Image:
    img = Image.new("RGBA", (size, size))
    d = ImageDraw.Draw(img)
    for y in range(size):
        t = y / max(size - 1, 1)
        # 中间提一点亮，避免整块死板的线性渐变
        ease = t * t * (3 - 2 * t)
        color = tuple(int(TOP[i] + (BOTTOM[i] - TOP[i]) * ease) for i in range(3))
        d.line([(0, y), (size, y)], fill=color + (255,))
    return img


def glyph(size: int, scale: float = 1.0) -> Image.Image:
    """透明底上的白色投屏符号；[scale] 控制符号占画布的比例（自适应图标用 0.62 进安全区）。"""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    u = size / 1024.0 * scale
    off = (size - 1024 * u) / 2

    def p(x, y):
        return (off + x * u, off + y * u)

    # 屏幕：圆角矩形描边。描边宽度是符号高度的 1/8，缩到 48px 也不会糊成灰线。
    x0, y0, x1, y1, r, w = 240, 257, 860, 717, 80, 56
    d.rounded_rectangle([p(x0, y0), p(x1, y1)], radius=r * u, outline=WHITE, width=int(w * u))

    # 投屏的三道弧：圆心在屏幕内的左下角，向上右展开，全部留在屏幕里（和系统「投屏」符号同一套语言）
    cx, cy = x0 + w * 2, y1 - w * 2
    for radius in (80, 175, 270):
        box = [p(cx - radius, cy - radius), p(cx + radius, cy + radius)]
        d.arc(box, start=270, end=360, fill=WHITE, width=int(w * u))
    # 弧的起点（小圆点）：没有它三道弧像「Wi-Fi 信号」，有它才像「把画面投出去」
    dot = 44
    d.ellipse([p(cx - dot, cy - dot), p(cx + dot, cy + dot)], fill=WHITE)
    return img


def rounded_full(size: int) -> Image.Image:
    """108dp 的整块图标：渐变底 + 符号，四角按 22.37% 的圆角裁（老系统没自适应图标时用）。"""
    base = gradient(size)
    base.alpha_composite(glyph(size, 0.94))
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size - 1, size - 1], radius=int(size * 0.2237), fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(base, (0, 0), mask)
    return out


def circle(size: int) -> Image.Image:
    base = gradient(size)
    base.alpha_composite(glyph(size, 0.88))
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(base, (0, 0), mask)
    return out


def main():
    import os
    res = "app/src/main/res"
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    layers = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}

    master_full = rounded_full(MASTER).resize((1024, 1024), Image.LANCZOS)
    os.makedirs("icon-preview", exist_ok=True)
    master_full.save("icon-preview/icon-1024.png")

    for name, px in densities.items():
        folder = f"{res}/mipmap-{name}"
        os.makedirs(folder, exist_ok=True)
        rounded_full(MASTER).resize((px, px), Image.LANCZOS).save(f"{folder}/ic_launcher.png")
        rounded_full(MASTER).resize((px, px), Image.LANCZOS).save(f"{folder}/ic_launcher_round.png")

    for name, px in layers.items():
        folder = f"{res}/mipmap-{name}"
        os.makedirs(folder, exist_ok=True)
        # 自适应背景满幅（系统自己裁形状）；前景按安全区放，符号约占整层的 58%
        gradient(MASTER).resize((px, px), Image.LANCZOS).save(f"{folder}/ic_launcher_background.png")
        glyph(MASTER, 0.80).resize((px, px), Image.LANCZOS).save(f"{folder}/ic_launcher_foreground.png")

    # 预览用的两张图：整块图标、真实尺寸（48dp）
    master_full.resize((512, 512), Image.LANCZOS).save("icon-preview/icon-512.png")
    master_full.resize((48, 48), Image.LANCZOS).save("icon-preview/icon-48.png")
    print("icon ok")


if __name__ == "__main__":
    main()
