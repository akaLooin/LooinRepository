"""장비 외형 레이어 (오리지널 픽셀). 인물 생성기(gen_silver/glenn/lumina)가 같이 쓴다.

인물 한 프레임은 부위별 칸 묶음(parts)으로 그린다:
  body(맨몸·기본 옷) / weapon / helm / top / bottom / shoe / glove
게임은 body 시트 위에 착용한 장비 레이어 시트를 차례로 겹친다.
장비마다 모양이 달라서, 바꿔 끼우면 실루엣이 바뀐다.

좌표 기준(인물 생성기와 같음): 머리 격자 (x, by) 13x9, 몸통 (x, by+9) 13x9, 다리 (x, by+18) 13x5.
"""
import math

from PIL import Image


def C(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


OL = C("1b1530")

# 장비 그림에 쓰는 글자 → 색
GP = {
    # 갈색 천/가죽
    "c": C("8a6a48"), "C": C("634a30"), "l": C("4a3324"), "b": C("e8b64c"),
    # 빨강(베레모·장정)
    "r": C("c8524a"), "R": C("8a2a3a"), "e": C("a83a44"),
    # 금
    "g": C("e8b64c"), "G": C("b4842f"), "y": C("fff1b8"),
    # 남색(금실 외투)
    "n": C("33406e"), "N": C("232c50"),
    # 강철
    "m": C("c9d2dc"), "M": C("8a96a6"), "k": C("5a6474"),
    # 깃털 장식
    "p": C("c8524a"), "P": C("e2574c"),
}

HELMS = {
    # 낡은 독서모: 챙이 앞으로 나온 부드러운 천 모자
    "eq_hel_01": (-1, [
        "....ccccc.....",
        "..ccccccccc...",
        ".cCCCCCCCCcc..",
        ".c........cccc",
    ]),
    # 사서의 베레모: 한쪽으로 기운 빨간 베레모 + 금 핀
    "eq_hel_02": (-2, [
        "....rrrr......",
        "..rrrrrrrr....",
        ".rrrrrrrgrrr..",
        "rrrrrrrrrrrrR.",
        ".RRRRRRRRRR...",
    ]),
    # 제본사의 투구: 깃털 장식 + 볼 가리개가 있는 강철 투구
    "eq_hel_03": (-4, [
        "...pP.........",
        "....pP........",
        "...mmmmmm.....",
        "..mMMMMMmmm...",
        ".mMmmmmmmmmm..",
        ".mmmmmmmmmmmm.",
        ".kmmkkkkkkmmk.",
        ".mm.......km..",
        ".mm...........",
        ".kk...........",
    ]),
}

TOPS = {
    # 견습 외투: 갈색 코트 + 단추 + 가죽 허리띠
    "eq_top_01": ([
        "..ccccccc....",
        ".cCccccccCc..",
        ".cccccbccCc..",
        ".cccccCcccc..",
        ".cccccbccc...",
        "..cccccccC...",
        "..cccccccC...",
        "..lllblll....",
        "..ccc..ccc...",
    ], "c"),
    # 금실 외투: 남색 코트, 가장자리 금실
    "eq_top_02": ([
        "..gnnnnnng...",
        ".gnNnnnnnNg..",
        ".nnnnngnnNn..",
        ".nnnnngnnnn..",
        ".nnnnngnnn...",
        "..nnnngnnN...",
        "..nnnngnnN...",
        "..ggggggg....",
        "..nng..gnn...",
    ], "n"),
    # 장정 갑옷: 진홍 가죽 갑옷 + 큰 금 견갑 + 책 걸쇠
    "eq_top_03": ([
        "GGGG...GGGG..",
        "GggGRRRGggG..",
        "GGGRrrrrGGG..",
        ".RRrrgrrrR...",
        ".RRrgggrrR...",
        "..RRrgrrR....",
        "..RRrrrrR....",
        "..GgggggG....",
        "..RRr..rRR...",
    ], "R"),
}

BOTTOMS = {
    "eq_bot_01": (C("c9b48a"), C("9c8460"), None),           # 천 바지
    "eq_bot_02": (C("8a5a3a"), C("5e3a24"), C("e8b64c")),    # 가죽 장정 바지 (금 무릎 징)
    "eq_bot_03": (C("3f6a5a"), C("2a4a3e"), C("aab6c6")),    # 종탑지기 각반 (강철 무릎받이)
}

SHOES = {
    "eq_sho_01": (C("5a3a28"), C("3e271c"), None),           # 서가 장화
    "eq_sho_02": (C("8a2a3a"), C("5e1a26"), C("e8b64c")),    # 책등 부츠 (금 코)
    "eq_sho_03": (C("3a7ab0"), C("24507a"), C("bfe3ff")),    # 물길 장화 (지느러미)
}

GLOVES = {
    "eq_glv_01": (C("4a4a5a"), C("1b1530"), None),           # 잉크 묻은 장갑
    "eq_glv_02": (C("5a8a4a"), C("3a5a30"), None),           # 필경사의 장갑
    "eq_glv_03": (C("e8b64c"), C("b4842f"), C("ffe680", 150)),  # 등불 장갑 (빛)
}

SLOT_OF = {}
for _d, _s in ((HELMS, "helm"), (TOPS, "top"), (BOTTOMS, "bottom"), (SHOES, "shoe"), (GLOVES, "glove")):
    for _k in _d:
        SLOT_OF[_k] = _s
SHARED_ITEMS = list(SLOT_OF)


def _stamp(cells, grid, ox, oy):
    for j, row in enumerate(grid):
        for i, ch in enumerate(row):
            if ch != "." and ch in GP:
                cells[(ox + i, oy + j)] = GP[ch]


def draw_gear(parts, gear, a):
    """a: 프레임 기준점 {x, by, legs(다리 격자), arm(팔 칸 목록), hand(손 칸)}"""
    x, by = a["x"], a["by"]
    if gear.get("helm") in HELMS:
        dy, grid = HELMS[gear["helm"]]
        _stamp(parts["helm"], grid, x - 1 + a.get("head_dx", 0), by + dy)
    if gear.get("top") in TOPS:
        grid, sleeve = TOPS[gear["top"]]
        _stamp(parts["top"], grid, x, by + 9)
        for p in a.get("arm", []):
            parts["top"][p] = GP[sleeve]
    legs = a.get("legs")
    if legs:
        if gear.get("bottom") in BOTTOMS:
            main, dark, acc = BOTTOMS[gear["bottom"]]
            for j in range(0, 3):
                for i, ch in enumerate(legs[j]):
                    if ch != ".":
                        parts["bottom"][(x + i, by + 18 + j)] = dark if ch.isupper() else main
            if acc:
                for i, ch in enumerate(legs[2]):
                    if ch != "." and (i == 0 or legs[2][i - 1] == "."):
                        parts["bottom"][(x + i, by + 20)] = acc
        if gear.get("shoe") in SHOES:
            main, dark, acc = SHOES[gear["shoe"]]
            for j in range(3, 5):
                if j >= len(legs):
                    continue
                for i, ch in enumerate(legs[j]):
                    if ch != ".":
                        parts["shoe"][(x + i, by + 18 + j)] = dark if j == 4 else main
            if acc:
                row = legs[4] if len(legs) > 4 else ""
                for i, ch in enumerate(row):
                    if ch != "." and (i + 1 >= len(row) or row[i + 1] == "."):
                        parts["shoe"][(x + i, by + 22)] = acc     # 발끝
                if gear["shoe"] == "eq_sho_03":
                    for i, ch in enumerate(legs[3]):
                        if ch != "." and (i == 0 or legs[3][i - 1] == "."):
                            parts["shoe"][(x + i - 1, by + 21)] = acc  # 지느러미
    if gear.get("glove") in GLOVES and a.get("hand"):
        main, dark, glow = GLOVES[gear["glove"]]
        hx, hy = a["hand"]
        parts["glove"][(hx, hy)] = main
        arm = a.get("arm", [])
        if arm:
            parts["glove"][arm[-1]] = dark if gear["glove"] != "eq_glv_01" else main
        if gear["glove"] == "eq_glv_01":
            parts["glove"][(hx, hy)] = C("2a2a3a")
        if glow:
            for d in range(0, 360, 45):
                p = (round(hx + math.cos(math.radians(d)) * 2), round(hy + math.sin(math.radians(d)) * 2))
                parts["glove"].setdefault(p, glow)


def new_parts():
    return {k: {} for k in ("body", "weapon", "helm", "top", "bottom", "shoe", "glove")}


def compose(parts, layer):
    """layer='body' 면 맨몸, 'full' 이면 전부, 그 밖에는 그 부위만. 외곽선은 그 레이어의 바깥쪽에만."""
    im = Image.new("RGBA", (48, 48), (0, 0, 0, 0))
    if layer == "full":
        cells = {}
        for k in ("body", "bottom", "shoe", "top", "weapon", "glove", "helm"):
            cells.update(parts[k])
        solid_other = set()
    else:
        cells = parts[layer]
        solid_other = set() if layer == "body" else {p for p, c in parts["body"].items() if c[3] == 255}
    for (cx, cy), c in list(cells.items()):
        if c[3] < 255:
            continue
        for ddx, ddy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (cx + ddx, cy + ddy)
            if n not in cells and n not in solid_other and 0 <= n[0] < 48 and 0 <= n[1] < 48:
                im.putpixel(n, OL)
    for (cx, cy), c in cells.items():
        if 0 <= cx < 48 and 0 <= cy < 48:
            im.putpixel((cx, cy), c)
    return im


def write_sheets(out_dir, cls_key, build_rows, set_mode, weapons, default_weapon):
    """build_rows(): [(키, [프레임 이미지...])] — set_mode(layer, gear) 뒤에 부르면 그 레이어로 그려진다.
    반환: (anims 행 정보, gear 경로 표)"""
    import os
    os.makedirs(os.path.join(out_dir, "gear"), exist_ok=True)

    def sheet_for(layer, gear):
        set_mode(layer, gear)
        rows = build_rows()
        cols = max(len(fr) for _, fr in rows)
        sh = Image.new("RGBA", (48 * cols, 48 * len(rows)), (0, 0, 0, 0))
        info = {}
        for r, (key, frames) in enumerate(rows):
            for c, fr in enumerate(frames):
                sh.paste(fr, (c * 48, r * 48), fr)
            info[key] = {"row": r, "frames": len(frames)}
        return sh, info

    base, info = sheet_for("body", {})
    base.save(os.path.join(out_dir, "hero_%s.png" % cls_key))
    gear_paths = {}
    for item in list(weapons) + SHARED_ITEMS:
        slot = "weapon" if item in weapons else SLOT_OF[item]
        sh, _ = sheet_for(slot, {slot: item})
        fn = "gear/%s_%s.png" % (cls_key, item)
        sh.save(os.path.join(out_dir, fn))
        gear_paths[item] = "res://assets/sprites/" + fn
    # 미리보기: 기본 무기 / 에픽 세트
    for name, g in (("common", {"weapon": default_weapon}), ("job2", {"weapon": weapons[3] if len(weapons) > 3 else weapons[-1], "top": "eq_top_02"}), ("job2epic", {"weapon": weapons[-1], "helm": "eq_hel_03", "top": "eq_top_03", "bottom": "eq_bot_03", "shoe": "eq_sho_03", "glove": "eq_glv_03"}), ("epic", {"weapon": weapons[2], "helm": "eq_hel_03", "top": "eq_top_03", "bottom": "eq_bot_03", "shoe": "eq_sho_03", "glove": "eq_glv_03"}),
                    ("rare", {"weapon": weapons[1], "helm": "eq_hel_02", "top": "eq_top_02", "bottom": "eq_bot_02", "shoe": "eq_sho_02", "glove": "eq_glv_02"})):
        sh, _ = sheet_for("full", g)
        sh.save(os.path.join(out_dir, "gear", "_preview_%s_%s.png" % (cls_key, name)))
    set_mode("body", {})
    return info, gear_paths
