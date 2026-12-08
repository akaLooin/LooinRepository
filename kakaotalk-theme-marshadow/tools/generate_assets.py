#!/usr/bin/env python3
"""마샤도(그림자) 카카오톡 테마의 이미지 리소스를 만든다.

사용법: python3 generate_assets.py <my-images 폴더> <출력 res 폴더>

my-images 폴더에 아래 파일이 있으면 그 그림을 쓰고, 없으면 기본 그래픽을 그린다.
  splash.png|jpg   테마 앱을 열 때 보이는 화면 (세로 그림 권장, 최소 1440x2560)
  profile.png|jpg  프로필 사진이 없는 친구에게 보일 기본 프로필 (정사각형 권장, 최소 320x320)
  icon.png|jpg     휴대폰 홈 화면에 보일 테마 앱 아이콘 (정사각형)
"""
import math
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont, ImageOps

# ── 팔레트 ────────────────────────────────────────────────
NIGHT = (14, 15, 18)
BG = (18, 19, 23)
CHAT_BG = (22, 24, 28)
SMOKE = (27, 29, 34)
SMOKE2 = (38, 41, 48)
RIM = (58, 62, 71)
MUTED = (94, 99, 108)
TEXT = (236, 238, 242)
SOUL = (124, 242, 164)       # 포인트 초록
SOUL_DEEP = (79, 212, 135)
SOUL_LIGHT = (214, 255, 228)
SHADOW_GREEN = (31, 58, 44)

SS = 4  # 슈퍼샘플링 배율

FONT_DIR = Path("/usr/share/fonts")


def font(size, bold=True):
    for name in (["Inter-Bold.otf", "DejaVuSans-Bold.ttf"] if bold else ["Inter-Medium.otf", "DejaVuSans.ttf"]):
        hits = list(FONT_DIR.rglob(name))
        if hits:
            return ImageFont.truetype(str(hits[0]), size)
    return ImageFont.load_default()


def rgba(c, a=255):
    return (c[0], c[1], c[2], a)


def canvas(w, h, color=(0, 0, 0, 0)):
    return Image.new("RGBA", (w * SS, h * SS), color)


def down(im, w, h):
    return im.resize((w, h), Image.LANCZOS)


def glow(layer, radius, strength=1.0):
    """layer의 블러 사본을 아래에 깐다."""
    g = layer.filter(ImageFilter.GaussianBlur(radius))
    if strength != 1.0:
        a = g.getchannel("A").point(lambda v: min(255, int(v * strength)))
        g.putalpha(a)
    out = Image.new("RGBA", layer.size, (0, 0, 0, 0))
    out.alpha_composite(g)
    out.alpha_composite(layer)
    return out


# ── 영혼 불꽃(위스프) ────────────────────────────────────
def wisp_points(cx, cy, size, curl=0.35, angle=0.0, n=160):
    """아래가 둥글고 위가 휘어 올라가는 불꽃 모양."""
    pts = []
    for i in range(n):
        t = 2 * math.pi * i / n
        x = math.sin(t) * (math.sin(t / 2) ** 2.2) * 0.62
        y = -math.cos(t)
        # 위쪽(끝)으로 갈수록 옆으로 휘게
        k = max(0.0, -y)
        x += curl * k ** 2.4
        x, y = x * size, y * size * 1.05
        ca, sa = math.cos(angle), math.sin(angle)
        pts.append((cx + x * ca - y * sa, cy + x * sa + y * ca))
    return pts


def draw_wisp(im, cx, cy, size, curl=0.35, angle=0.0, glow_r=None, core=True):
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.polygon(wisp_points(cx, cy, size, curl, angle), fill=rgba(SOUL_DEEP))
    d.polygon(wisp_points(cx + size * 0.04, cy + size * 0.16, size * 0.74, curl * 1.1, angle), fill=rgba(SOUL))
    if core:
        d.polygon(wisp_points(cx + size * 0.06, cy + size * 0.36, size * 0.42, curl * 1.2, angle), fill=rgba(SOUL_LIGHT))
    if glow_r:
        layer = glow(layer, glow_r, 1.4)
    im.alpha_composite(layer)


# ── 탭 아이콘 ────────────────────────────────────────────
def icon_canvas():
    return canvas(114, 114)


def tab_icon(kind, focused):
    im = icon_canvas()
    d = ImageDraw.Draw(im)
    s = SS
    col = rgba(SOUL) if focused else rgba(MUTED)
    w = 6 * s  # 선 두께
    c = 57 * s

    if kind == "friends":
        d.ellipse((c - 15 * s, 24 * s, c + 15 * s, 54 * s), outline=col, width=w)
        d.arc((c - 30 * s, 62 * s, c + 30 * s, 122 * s), 180, 360, fill=col, width=w)
        d.line((c - 30 * s + w // 2, 92 * s, c + 30 * s - w // 2, 92 * s), fill=col, width=w)
    elif kind == "chats":
        d.ellipse((24 * s, 26 * s, 90 * s, 84 * s), outline=col, width=w)
        d.polygon([(36 * s, 72 * s), (30 * s, 92 * s), (52 * s, 80 * s)], fill=col)
        for x in (43, 57, 71):
            d.ellipse(((x - 4) * s, 51 * s, (x + 4) * s, 59 * s), fill=col)
    elif kind == "openchat":
        d.rounded_rectangle((22 * s, 26 * s, 78 * s, 70 * s), radius=16 * s, outline=col, width=w)
        d.polygon([(32 * s, 64 * s), (30 * s, 82 * s), (48 * s, 68 * s)], fill=col)
        d.arc((50 * s, 44 * s, 96 * s, 88 * s), 300, 140, fill=col, width=w)
    elif kind == "find":
        d.ellipse((26 * s, 26 * s, 76 * s, 76 * s), outline=col, width=w)
        d.line((70 * s, 70 * s, 90 * s, 90 * s), fill=col, width=w + 2 * s)
    elif kind == "shopping":
        d.rounded_rectangle((26 * s, 42 * s, 88 * s, 92 * s), radius=10 * s, outline=col, width=w)
        d.arc((40 * s, 22 * s, 74 * s, 60 * s), 180, 360, fill=col, width=w)
    elif kind == "more":
        for x in (33, 57, 81):
            d.ellipse(((x - 6) * s, 51 * s, (x + 6) * s, 63 * s), fill=col)
    elif kind == "call":
        d.rounded_rectangle((36 * s, 20 * s, 78 * s, 94 * s), radius=12 * s, outline=col, width=w)
        d.line((50 * s, 82 * s, 64 * s, 82 * s), fill=col, width=w)
    elif kind == "game":
        d.rounded_rectangle((18 * s, 34 * s, 96 * s, 82 * s), radius=24 * s, outline=col, width=w)
        d.line((34 * s, 58 * s, 50 * s, 58 * s), fill=col, width=w)
        d.line((42 * s, 50 * s, 42 * s, 66 * s), fill=col, width=w)
        d.ellipse((64 * s, 47 * s, 74 * s, 57 * s), fill=col)
        d.ellipse((72 * s, 59 * s, 82 * s, 69 * s), fill=col)
    elif kind == "piccoma":
        d.line((57 * s, 34 * s, 57 * s, 90 * s), fill=col, width=w)
        d.polygon([(57 * s, 34 * s), (22 * s, 26 * s), (22 * s, 82 * s), (57 * s, 90 * s)], outline=col, width=w)
        d.polygon([(57 * s, 34 * s), (92 * s, 26 * s), (92 * s, 82 * s), (57 * s, 90 * s)], outline=col, width=w)

    if focused:
        im = glow(im, 5 * s, 0.9)
        # 선택된 탭 위에 작은 영혼 불꽃
        draw_wisp(im, 94 * s, 16 * s, 7 * s, curl=0.4, core=False)
    return down(im, 114, 114)


TABS = ["friends", "chats", "openchat", "find", "shopping", "more", "call", "game", "piccoma"]


# ── 말풍선 9-patch ───────────────────────────────────────
def bubble(me):
    W, H = 124, 114  # 9-patch 테두리를 뺀 크기
    s = SS
    # 모양 마스크: 둥근 사각형 + 꼬리 쪽(보낸 쪽은 오른쪽 위, 받은 쪽은 왼쪽 위) 모서리만 덜 둥글게
    mask = Image.new("L", (W * s, H * s), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle((4 * s, 4 * s, (W - 4) * s, (H - 4) * s), radius=34 * s, fill=255)
    if me:
        md.rounded_rectangle(((W - 60) * s, 4 * s, (W - 4) * s, 50 * s), radius=8 * s, fill=255)
    else:
        md.rounded_rectangle((4 * s, 4 * s, 60 * s, 50 * s), radius=8 * s, fill=255)
    inner = mask.filter(ImageFilter.MinFilter(2 * s + 1))
    rim_mask = ImageChops.subtract(mask, inner)

    fill = rgba(SHADOW_GREEN) if me else rgba(SMOKE2)
    rim = rgba(SOUL, 190) if me else rgba(RIM)
    im = Image.new("RGBA", mask.size, (0, 0, 0, 0))
    if me:  # 은은한 초록 빛 번짐
        g = Image.new("RGBA", mask.size, rgba(SOUL, 0))
        g.putalpha(rim_mask.filter(ImageFilter.GaussianBlur(3 * s)).point(lambda v: int(v * 0.8)))
        im.alpha_composite(g)
    im.paste(Image.new("RGBA", mask.size, fill), (0, 0), mask)
    im.paste(Image.new("RGBA", mask.size, rim), (0, 0), rim_mask)
    if me:  # 꼬리 모서리 근처 작은 불꽃 (늘어나지 않는 구역)
        draw_wisp(im, (W - 16) * s, 20 * s, 6 * s, curl=0.5, core=False)
    body = down(im, W, H)

    out = Image.new("RGBA", (W + 2, H + 2), (0, 0, 0, 0))
    out.alpha_composite(body, (1, 1))
    p = out.load()
    black = (0, 0, 0, 255)
    for x in range(20, 107):        # 위: 가로로 늘어나는 구역 / 아래: 글자 영역
        p[x, 0] = black
        p[x, H + 1] = black
    for y in range(35, 81):         # 왼쪽: 세로로 늘어나는 구역 / 오른쪽: 글자 영역
        p[0, y] = black
        p[W + 1, y] = black
    return out


# ── 잠금화면 비밀번호 점 ─────────────────────────────────
def passcode(i, checked):
    im = canvas(132, 132)
    s = SS
    c = 66 * s
    if checked:
        draw_wisp(im, c, c + 6 * s, 30 * s, curl=0.25 + 0.12 * (i % 2), angle=(i - 1.5) * 0.12, glow_r=6 * s)
    else:
        d = ImageDraw.Draw(im)
        d.ellipse((c - 16 * s, c - 16 * s, c + 16 * s, c + 16 * s), outline=rgba(MUTED), width=4 * s)
    return down(im, 132, 132)


# ── 친구 추가 버튼 ───────────────────────────────────────
def add_friend(pressed):
    im = canvas(126, 102)
    d = ImageDraw.Draw(im)
    s = SS
    d.rounded_rectangle((3 * s, 3 * s, 123 * s, 99 * s), radius=22 * s,
                        fill=rgba(SHADOW_GREEN if pressed else SMOKE), outline=rgba(SOUL, 140 if pressed else 70), width=2 * s)
    col = rgba(SOUL)
    d.ellipse((42 * s, 24 * s, 62 * s, 44 * s), outline=col, width=5 * s)
    d.arc((30 * s, 52 * s, 74 * s, 96 * s), 180, 360, fill=col, width=5 * s)
    d.line((34 * s, 74 * s, 70 * s, 74 * s), fill=col, width=5 * s)
    d.line((84 * s, 44 * s, 84 * s, 64 * s), fill=col, width=5 * s)
    d.line((74 * s, 54 * s, 94 * s, 54 * s), fill=col, width=5 * s)
    return down(im, 126, 102)


# ── 배경 연기 ────────────────────────────────────────────
def smoke_background(w, h, seed=7):
    import random
    rnd = random.Random(seed)
    base = Image.new("RGBA", (w, h), rgba(NIGHT))
    # 아래에서 올라오는 초록 기운
    g = Image.new("L", (w, h), 0)
    gd = ImageDraw.Draw(g)
    gd.ellipse((-w * 0.3, h * 0.55, w * 1.3, h * 1.5), fill=90)
    g = g.filter(ImageFilter.GaussianBlur(min(w, h) * 0.18))
    base.paste(Image.new("RGBA", (w, h), rgba(SHADOW_GREEN)), (0, 0), g)
    # 연기 덩어리
    sm = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sm)
    m = min(w, h)
    for _ in range(40):
        r = rnd.uniform(0.08, 0.28) * m
        x, y = rnd.uniform(-0.1, 1.1) * w, rnd.uniform(0.0, 1.1) * h
        sd.ellipse((x - r, y - r * 0.6, x + r, y + r * 0.6), fill=rgba(SMOKE2, rnd.randint(25, 60)))
    base.alpha_composite(sm.filter(ImageFilter.GaussianBlur(m * 0.05)))
    # 떠다니는 작은 불꽃들
    fx = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for _ in range(14):
        size = rnd.uniform(0.012, 0.035) * m
        draw_wisp(fx, rnd.uniform(0.05, 0.95) * w, rnd.uniform(0.1, 0.9) * h, size,
                  curl=rnd.uniform(0.2, 0.6), angle=rnd.uniform(-0.4, 0.4), core=False)
    fx.putalpha(fx.getchannel("A").point(lambda v: int(v * 0.55)))
    base.alpha_composite(glow(fx, m * 0.012, 1.2))
    return base


def default_splash(w, h):
    im = smoke_background(w, h)
    m = min(w, h)
    portrait = h >= w
    cx = w / 2
    cy = h * (0.40 if portrait else 0.42)
    # 큰 영혼 불꽃
    big = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw_wisp(big, cx, cy, m * 0.20, curl=0.38, glow_r=m * 0.03)
    im.alpha_composite(big)
    d = ImageDraw.Draw(im)
    t1 = "MARSHADOW"
    f1 = font(int(m * 0.085))
    tw = d.textlength(t1, font=f1)
    ty = cy + m * 0.30
    d.text((cx - tw / 2, ty), t1, font=f1, fill=rgba(TEXT))
    t2 = "SHADOW THEME  ·  KAKAOTALK"
    f2 = font(int(m * 0.028), bold=False)
    tw2 = d.textlength(t2, font=f2)
    d.text((cx - tw2 / 2, ty + m * 0.115), t2, font=f2, fill=rgba(SOUL))
    return im


def fit_user_splash(src, w, h):
    im = ImageOps.fit(src.convert("RGBA"), (w, h), Image.LANCZOS, centering=(0.5, 0.4))
    # 아래쪽 "테마 적용하기" 버튼이 잘 보이도록 어둡게
    shade = Image.new("L", (1, 256))
    for y in range(256):
        shade.putpixel((0, y), int(max(0, (y - 150) / 106) ** 1.5 * 200))
    shade = shade.resize((w, h))
    im.paste(Image.new("RGBA", (w, h), rgba(NIGHT)), (0, 0), shade)
    return im


def default_profile(size):
    im = canvas(size, size)
    s = SS * size / 240
    d = ImageDraw.Draw(im)
    W = size * SS
    for y in range(W):  # 세로 그라데이션
        t = y / W
        c = tuple(int(SMOKE2[i] * (1 - t) + BG[i] * t) for i in range(3))
        d.line((0, y, W, y), fill=rgba(c))
    # 그림자 사람 실루엣
    sil = (8, 9, 11, 255)
    d.ellipse((84 * s, 62 * s, 156 * s, 134 * s), fill=sil)
    d.ellipse((40 * s, 140 * s, 200 * s, 300 * s), fill=sil)
    # 머리 위 영혼 불꽃
    draw_wisp(im, 120 * s, 44 * s, 22 * s, curl=0.45, glow_r=6 * s)
    # 눈
    d = ImageDraw.Draw(im)
    for ex in (106, 134):
        d.ellipse(((ex - 5) * s, 96 * s, (ex + 5) * s, 104 * s), fill=rgba(SOUL))
    return down(im, size, size)


def default_icon(size):
    im = canvas(size, size)
    W = size * SS
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, W - 1, W - 1), fill=rgba(BG), outline=rgba(SOUL, 120), width=int(W * 0.02))
    draw_wisp(im, W / 2, W * 0.53, W * 0.27, curl=0.4, glow_r=W * 0.03)
    return down(im, size, size)


def find_user(folder, stem):
    for ext in ("png", "jpg", "jpeg", "webp"):
        for p in (folder / f"{stem}.{ext}", folder / f"{stem}.{ext.upper()}"):
            if p.exists():
                return Image.open(p)
    return None


def main():
    mine = Path(sys.argv[1])
    out = Path(sys.argv[2])
    if out.exists():
        shutil.rmtree(out)

    def save(img, folder, name):
        p = out / folder
        p.mkdir(parents=True, exist_ok=True)
        img.save(p / name, optimize=True)

    # 탭 아이콘
    for t in TABS:
        for folder in ("drawable-xxhdpi", "drawable-sw600dp"):
            save(tab_icon(t, False), folder, f"theme_maintab_ico_{t}_image.png")
            save(tab_icon(t, True), folder, f"theme_maintab_ico_{t}_focused_image.png")

    save(bubble(True), "drawable-xxhdpi", "theme_chatroom_bubble_me_01_image.9.png")
    save(bubble(False), "drawable-xxhdpi", "theme_chatroom_bubble_you_01_image.9.png")

    for i in range(4):
        save(passcode(i, False), "drawable-xxhdpi", f"theme_passcode_0{i + 1}_image.png")
        save(passcode(i, True), "drawable-xxhdpi", f"theme_passcode_0{i + 1}_checked_image.png")

    save(add_friend(False), "drawable-xxhdpi", "theme_find_add_friend_button_image.png")
    save(add_friend(True), "drawable-xxhdpi", "theme_find_add_friend_button_pressed_image.png")

    # 기본 프로필
    user_profile = find_user(mine, "profile")
    if user_profile:
        prof = lambda n: ImageOps.fit(user_profile.convert("RGBA"), (n, n), Image.LANCZOS)
        print("my-images/profile 사용")
    else:
        prof = default_profile
    save(prof(240), "drawable-xxhdpi", "theme_profile_01_image.png")
    save(prof(320), "drawable-nodpi", "theme_profile_01_image_full.png")

    # 스플래시
    user_splash = find_user(mine, "splash")
    if user_splash:
        print("my-images/splash 사용")
    make = (lambda w, h: fit_user_splash(user_splash, w, h)) if user_splash else default_splash
    for folder, (w, h) in {
        "drawable-xhdpi": (720, 1280),
        "drawable-xxhdpi": (1440, 2560),
        "drawable-sw600dp": (1440, 2560),
        "drawable-land-xhdpi": (1280, 720),
        "drawable-land-xxhdpi": (2560, 1440),
        "drawable-sw600dp-land": (2560, 1440),
    }.items():
        save(make(w, h).convert("RGB"), folder, "theme_splash_image.png")

    # 앱 아이콘
    user_icon = find_user(mine, "icon")
    if user_icon:
        print("my-images/icon 사용")
    for folder, n in {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96,
                      "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}.items():
        if user_icon:
            ic = ImageOps.fit(user_icon.convert("RGBA"), (n, n), Image.LANCZOS)
            mask = Image.new("L", (n * SS, n * SS), 0)
            ImageDraw.Draw(mask).ellipse((0, 0, n * SS - 1, n * SS - 1), fill=255)
            ic.putalpha(mask.resize((n, n), Image.LANCZOS))
        else:
            ic = default_icon(n)
        save(ic, folder, "ic_launcher.png")

    print(f"이미지 생성 완료 → {out}")


if __name__ == "__main__":
    main()
