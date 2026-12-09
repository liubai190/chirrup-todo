# -*- coding: utf-8 -*-
"""从矢量母版重新生成全部启动图标：屏幕描边加粗到 8（原 5），墨水屏版屏幕纯白。

母版几何 = 现版图标的几何（512 画布，机身 56..456 / 描边 10，屏幕 90,92..422,302 / 描边 5）。
已用 xxxhdpi 前景做过重建比对：把母版按 348/512 缩放居中到 432，与线上 PNG 平均绝对差 0.09，
说明这套参数就是现版的绘制参数，只改描边宽度不会挪动任何位置。

各资源的缩放系数取自现版 PNG 实测：
  foreground   内容 = 画布 × 0.80556（即 512 母版缩到 348，居中于 432）
  ic_launcher  内容 = 画布 × 1.15333（出血，四边溢出）
  round        内容 = 画布 × 1.17333，另加圆形裁切
"""
import os
from PIL import Image, ImageDraw

# 本脚本在 <仓库根>/tools/ 下，res 在上层的 app/src/main/res，不写死绝对路径
RES = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    "app", "src", "main", "res",
)
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}

BASE = 512
SS = 4
S = BASE * SS

BLACK = (16, 16, 16, 255)
WHITE = (255, 255, 255, 255)
GRAY = (233, 233, 233, 255)

# 校准依据（真机像素实测，1 母版单位 ≈ 0.227px）：
#   参考图标「相机」外框 4px、内侧机身框 4px，两者等粗。
#   用户在多档效果图中选定第 3 档 = 14（真机约 3.2px），内外两层同值。
BODY_STROKE = 14
SCREEN_STROKE = 14
BOX_X = 124          # 屏幕内元素随粗边框右移，避免被边框压住
LINE_X0 = 172


def u(v):
    return int(round(v * SS))


def build_master(screen_fill):
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # 机身
    d.rounded_rectangle([u(56), u(56), u(456), u(456)], radius=u(38),
                        fill=WHITE, outline=BLACK, width=u(BODY_STROKE))
    # 屏幕
    d.rounded_rectangle([u(90), u(92), u(422), u(302)], radius=u(12),
                        fill=screen_fill, outline=BLACK, width=u(SCREEN_STROKE))

    # 两行待办：空心方框 + 横线
    for top, end in [(128, 390), (196, 340)]:
        d.rounded_rectangle([u(BOX_X), u(top), u(BOX_X + 34), u(top + 34)],
                            radius=u(4), outline=BLACK, width=u(5))
        d.rounded_rectangle([u(LINE_X0), u(top + 12), u(end), u(top + 22)],
                            radius=u(4), fill=BLACK)

    # 左下喇叭孔：7 根高低竖条
    x = u(102)
    for h in [16, 34, 48, 24, 42, 30, 14]:
        d.rounded_rectangle([x, u(426) - u(h), x + u(14), u(426)], radius=u(7), fill=BLACK)
        x += u(24)

    # 右下圆钮 + 复位小孔
    cx, cy, r = u(386), u(390), u(36)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=WHITE, outline=BLACK, width=u(8))
    d.ellipse([u(324), u(386), u(332), u(394)], fill=BLACK)

    return img.resize((BASE, BASE), Image.LANCZOS)


def render(master, canvas, ratio, circular=False):
    """按 ratio 把 512 母版缩放后居中铺到 canvas×canvas；circular 时裁成圆

    旧版图标是出血的（内容比画布大，四边溢出），offset 会是负数，
    用 paste 能正确裁切，alpha_composite 不行。
    """
    size = int(round(canvas * ratio))
    content = master.resize((size, size), Image.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    off = (canvas - size) // 2
    out.paste(content, (off, off), content)
    if circular:
        mask = Image.new("L", (canvas, canvas), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, canvas - 1, canvas - 1], fill=255)
        out.putalpha(Image.composite(out.getchannel("A"), Image.new("L", (canvas, canvas), 0), mask))
    return out


if __name__ == "__main__":
    master_gray = build_master(GRAY)
    master_white = build_master(WHITE)

    for d, mult in DENSITIES.items():
        folder = os.path.join(RES, f"mipmap-{d}")
        fg = int(round(108 * mult))
        legacy = int(round(48 * mult))

        jobs = [
            ("ic_launcher_foreground", fg, 348 / 432, False),
            ("ic_launcher", legacy, 1.15333, False),
            ("ic_launcher_round", legacy, 1.17333, True),
        ]
        for base, canvas, ratio, circular in jobs:
            render(master_gray, canvas, ratio, circular).save(
                os.path.join(folder, f"{base}.png"), optimize=True)
            render(master_white, canvas, ratio, circular).save(
                os.path.join(folder, f"{base}_eink.png"), optimize=True)
        print(f"{d:8} canvas={legacy}/{fg} ok")
