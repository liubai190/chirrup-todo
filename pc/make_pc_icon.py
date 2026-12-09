# -*- coding: utf-8 -*-
"""电脑版（极雀待办 PC）专用图标。

跟手机端 icon_512.png 分开画，不再共用同一张：
手机端图标左下角是语音波峰波谷，电脑版界面上压根没有波形（喇叭孔是摆设、
录音反馈改成了麦克风孔绿点），所以电脑版图标照界面实况画成 1-2-2-1 孔阵。

基准 512、4x 超采样。孔阵参数按 C2：孔径 20、列距 45、左端 98、中线 y=390，
与右侧麦克风小孔（324~332, 386~394）、圆形按钮（中心 386,390）共线。

产出：icon_src_512.png / icon.png / icon.ico / tray_icon.png
     / public/tray_icon.png / public/app_icon.png
"""
import os
from PIL import Image, ImageDraw

BASE = 512
SS = 4
S = BASE * SS
OUT = os.path.dirname(os.path.abspath(__file__))

BLACK = (16, 16, 16, 255)
WHITE = (255, 255, 255, 255)
SCREEN_BG = (233, 233, 233, 255)

# 孔阵：4 列，从左到右 1-2-2-1
COUNTS = [1, 2, 2, 1]
HOLE_D = 20.0      # 孔径
STEP = 45.0        # 列距
LEFT = 98.0        # 孔阵左端
MID_Y = 390.0      # 中线，与麦克风小孔、圆钮中心一致


def u(v):
    return int(round(v * SS))


img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

# ---- 机身 ----
d.rounded_rectangle(
    [u(56), u(56), u(456), u(456)],
    radius=u(38),
    fill=WHITE,
    outline=BLACK,
    width=u(10),
)

# ---- 屏幕 ----
d.rounded_rectangle(
    [u(90), u(92), u(422), u(302)],
    radius=u(12),
    fill=SCREEN_BG,
    outline=BLACK,
    width=u(10),   # 与手机端一致：屏幕描边 = 机身描边 10
)

# ---- 屏内两行待办 ----
for top, line_end in [(128, 392), (196, 342)]:
    d.rounded_rectangle(
        [u(112), u(top), u(112 + 34), u(top + 34)],
        radius=u(4), outline=BLACK, width=u(5),
    )
    d.rounded_rectangle(
        [u(160), u(top + 12), u(line_end), u(top + 22)],
        radius=u(4), fill=BLACK,
    )

# ---- 喇叭孔阵：1-2-2-1，双孔列上下对称 ----
for i, n in enumerate(COUNTS):
    cx = LEFT + HOLE_D / 2 + i * STEP
    ys = [MID_Y] if n == 1 else [MID_Y - STEP / 2, MID_Y + STEP / 2]
    for y in ys:
        d.ellipse(
            [u(cx - HOLE_D / 2), u(y - HOLE_D / 2),
             u(cx + HOLE_D / 2), u(y + HOLE_D / 2)],
            fill=BLACK,
        )

# ---- 圆形语音按钮 ----
cx, cy, r = u(386), u(390), u(36)
d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=WHITE, outline=BLACK, width=u(8))

# ---- 麦克风 / 复位小孔 ----
d.ellipse([u(324), u(386), u(332), u(394)], fill=BLACK)

master = img.resize((BASE, BASE), Image.LANCZOS)
master.save(os.path.join(OUT, "icon_src_512.png"), "PNG")

# 窗口图标 / favicon
master.save(os.path.join(OUT, "icon.png"), "PNG")

# Windows 多尺寸 ico
SIZES = [(16, 16), (20, 20), (24, 24), (32, 32), (40, 40),
         (48, 48), (64, 64), (128, 128), (256, 256)]
master.save(os.path.join(OUT, "icon.ico"), format="ICO", sizes=SIZES)


def crop_transparent(image, size):
    """裁掉四周透明边再缩放——托盘槽位小，留边会让图标显得小一圈"""
    bbox = image.split()[-1].getbbox()
    content = image.crop(bbox) if bbox else image
    return content.resize((size, size), Image.LANCZOS)


tray = crop_transparent(master, 32)
tray.save(os.path.join(OUT, "tray_icon.png"), "PNG")
os.makedirs(os.path.join(OUT, "public"), exist_ok=True)
tray.save(os.path.join(OUT, "public", "tray_icon.png"), "PNG")

# 标题栏那颗小图标：CSS 显示 19px，出 3 倍图
crop_transparent(master, 96).save(os.path.join(OUT, "public", "app_icon.png"), "PNG")

# 小尺寸核对图
sheet = Image.new("RGBA", (260, 80), (245, 245, 245, 255))
x = 10
for sz in (48, 32, 24, 16):
    sheet.alpha_composite(master.resize((sz, sz), Image.LANCZOS), (x, 10))
    x += sz + 22
sheet.save(os.path.join(OUT, "icon_sizes.png"), "PNG")

print("icon.png", os.path.getsize(os.path.join(OUT, "icon.png")))
print("icon.ico", os.path.getsize(os.path.join(OUT, "icon.ico")))
print("tray", os.path.getsize(os.path.join(OUT, "tray_icon.png")))
