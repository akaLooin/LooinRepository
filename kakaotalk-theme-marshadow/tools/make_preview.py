#!/usr/bin/env python3
"""README용 미리보기 이미지 (친구 목록 + 채팅방 모형)."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

res = Path(sys.argv[1]); out = sys.argv[2]
X = res / "drawable-xxhdpi"
KO = "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc"
f = lambda n: ImageFont.truetype(KO, n)
W, H = 540, 1080

def ninepatch(path, w, h):
    im = Image.open(path).convert("RGBA"); iw, ih = im.size
    body = im.crop((1, 1, iw - 1, ih - 1)); bw, bh = body.size
    x0, x1, y0, y1 = 19, 106, 34, 80  # 늘어나는 구역 (테두리 제외 좌표)
    xs = [(0, x0), (x0, x1), (x1, bw)]; ys = [(0, y0), (y0, y1), (y1, bh)]
    tw = [x0, w - x0 - (bw - x1), bw - x1]; th = [y0, h - y0 - (bh - y1), bh - y1]
    outi = Image.new("RGBA", (w, h)); oy = 0
    for j, (a, b) in enumerate(ys):
        ox = 0
        for i, (c, d) in enumerate(xs):
            outi.paste(body.crop((c, a, d, b)).resize((max(1, tw[i]), max(1, th[j]))), (ox, oy)); ox += tw[i]
        oy += th[j]
    return outi

def tabbar(img, sel):
    d = ImageDraw.Draw(img); d.rectangle((0, H - 120, W, H), fill="#0E0F12")
    tabs = ["friends", "chats", "openchat", "shopping", "more"]
    for i, t in enumerate(tabs):
        n = f"theme_maintab_ico_{t}_{'focused_' if t == sel else ''}image.png"
        ic = Image.open(X / n).convert("RGBA").resize((76, 76))
        img.alpha_composite(ic, (int(W / 5 * (i + .5)) - 38, H - 102))

# 친구 목록
a = Image.new("RGBA", (W, H), "#121317"); d = ImageDraw.Draw(a)
d.text((32, 48), "친구", font=f(40), fill="#ECEEF2")
prof = Image.open(X / "theme_profile_01_image.png").convert("RGBA")
def sq(im, n):
    im = im.resize((n, n)); m = Image.new("L", (n, n), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, n - 1, n - 1), radius=int(n * .38), fill=255); im.putalpha(m); return im
a.alpha_composite(sq(prof, 110), (32, 130)); d.text((165, 160), "나", font=f(32), fill="#ECEEF2")
d.text((165, 202), "그림자 속에 숨어 있어요", font=f(24), fill="#7D828C")
d.text((32, 290), "친구 3", font=f(24), fill="#7CF2A4")
names = [("루인", "오늘도 그림자 수련"), ("지우", "피카피카"), ("세레나", "")]
for i, (n, st) in enumerate(names):
    y = 340 + i * 120
    if i == 1: d.rectangle((0, y - 14, W, y + 104), fill="#1F3A2C")
    a.alpha_composite(sq(prof, 90), (32, y)); d.text((150, y + 14 + (14 if not st else 0)), n, font=f(30), fill="#7CF2A4" if i == 1 else "#ECEEF2")
    if st: d.text((150, y + 54), st, font=f(22), fill="#7D828C")
tabbar(a, "friends")

# 채팅방
b = Image.new("RGBA", (W, H), "#16181C"); d = ImageDraw.Draw(b)
d.rectangle((0, 0, W, 110), fill="#16181C"); d.text((32, 40), "<  루인", font=f(34), fill="#ECEEF2")
def msg(y, text, me):
    ft = f(28); tw = int(d.textlength(text, font=ft)); bw, bh = tw + 46, 80
    x = W - 32 - bw if me else 140
    bub = ninepatch(X / f"theme_chatroom_bubble_{'me' if me else 'you'}_01_image.9.png", bw * 1, bh)
    b.alpha_composite(bub, (x, y)); d.text((x + 23, y + 22), text, font=ft, fill="#EAFFF1" if me else "#E6E7EA")
    if me: d.text((x - 26, y + 46), "1", font=f(20), fill="#7CF2A4")
    else: b.alpha_composite(sq(prof, 80), (40, y - 4))
msg(150, "마샤도 테마 만들었어", True)
msg(260, "오 그림자 느낌 좋다", False)
msg(360, "초록 불꽃 포인트!", False)
msg(470, "말풍선도 불꽃이야 🔥".replace(" 🔥", ""), True)
d.rounded_rectangle((20, H - 100, W - 110, H - 30), radius=34, fill="#1B1D22")
d.text((50, H - 82), "메시지 입력", font=f(26), fill="#7D828C")
d.ellipse((W - 92, H - 100, W - 22, H - 30), fill="#7CF2A4"); d.text((W - 72, H - 84), "↑", font=f(34), fill="#0E0F12")

# 스플래시
from PIL import ImageOps
s = ImageOps.fit(Image.open(X / "theme_splash_image.png").convert("RGBA"), (W, H))

g = 24
canvas = Image.new("RGBA", (W * 3 + g * 4, H + g * 2), "#0A0A0C")
for i, im in enumerate([s, a, b]):
    canvas.alpha_composite(im, (g + i * (W + g), g))
canvas.convert("RGB").save(out, optimize=True)
