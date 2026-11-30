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

# ── 방어구: 모양은 모든 인물이 같고, 색만 인물마다 다르다 ──
# 그림 글자(역할): a/A 인물 주색(밝음/어두움), s/S 인물 보조색, t/T 단계 금속(가죽→청동→강철→금→빛),
#                  o 인물 빛깔(최상급 장식), h 하이라이트
CLASS_PAL = {
    "silver": {"a": "3f6fc0", "A": "2a4a8a", "s": "e6ecf2", "S": "aab6c6", "o": "9fd8ff"},
    "glenn": {"a": "3f7a4a", "A": "24503a", "s": "a8743c", "S": "7a4f2a", "o": "b8f08a"},
    "lumina": {"a": "7a48b8", "A": "4a2a78", "s": "efe3c2", "S": "c9b48a", "o": "e0c8ff"},
}
TIER_TRIM = [("6b4a2e", "4a3220"), ("c08a4a", "8a5a2a"), ("c9d2dc", "8a96a6"), ("e8b64c", "b4842f"), ("fff1b8", "e8b64c")]
CUR = {"cls": "silver"}


def pal(trim):
    cp = CLASS_PAL[CUR["cls"]]
    t, T = TIER_TRIM[trim]
    d = {k: C(v) for k, v in cp.items()}
    d.update({"t": C(t), "T": C(T), "h": C("ffffff")})
    return d


def armour_look(item_id):
    """방어구 아이템 → 그림 키. 15단계 = 모양 5가지 × 금속 3가지, 테일즈는 전용 모양."""
    if item_id.endswith("_tales"):
        return "A:5:4"
    k = int(item_id[-2:]) - 1
    f = min(4, k // 3)
    tr = min(4, (k % 3) + f // 2)
    return "A:%d:%d" % (f, tr)


def _look(key):
    _, f, tr = key.split(":")
    return int(f), int(tr)


# 머리 (단계 1~5): 천 모자 / 베레모 / 깃털 투구 / 날개 투구 / 관 투구
HELMS = [
    (-1, ["....aaaaa.....", "..aaaaaaaaa...", ".aTTTTTTTTaa..", ".a........aaaa"]),
    (-2, ["....aaaa......", "..aaaaaaaa....", ".aaaaaaatAaa..", "aaaaaaaaaaaaA.", ".AAAAAAAAAA..."]),
    (-4, ["...aA.........", "....aA........", "...tttttt.....", "..tTTTTTttt...", ".tTttttttttt..", ".tttttttttttt.",
          ".TttTTTTTTttT.", ".tt.......Tt..", ".tt...........", ".TT..........."]),
    (-4, ["......tt......", ".s...tttt...s.", "ss..tTTTTt..ss", "sss.tttttttsss", ".sstttttttttss", "..tttttttttt..",
          "..TttaaaaaTt..", "..tt......Tt..", "..tt.........."]),
    (-5, ["..t..t..t..t..", "..tt.tt.tt.tt.", "..tttttttttt..", "..thttotthtt..", ".tTTTTTTTTTTt.", ".tttttttttttt.",
          ".tTTaaaaaaTTt.", ".tt.......Ttt.", ".tt........t..", ".TT..........."]),
    # 테일즈: 펼친 책 문장이 달린 빛의 관
    (-6, ["....hhhhhh....", "...hoooooh....", "....hhhhh.....", "..tttttttttt..", ".tTaaaaaaaaTt.", ".tttttttttttt.",
          ".to.......ot..", ".tt........t..", ".T............"]),
]
# 상의 (단계 1~5): 코트 / 테두리 코트 / 견갑 갑옷 / 판금 + 망토 깃 / 빛나는 갑주  (+ 소매 역할)
TOPS = [
    (["..aaaaaaa....", ".aAaaaaaaAa..", ".aaaaataaAa..", ".aaaaaAaaaa..", ".aaaaataaa...", "..aaaaaaaA...",
      "..aaaaaaaA...", "..TTTtTTT....", "..aaa..aaa..."], "a"),
    (["..taaaaaat...", ".taAaaaaaAt..", ".aaaaataaAa..", ".aaaaataaaa..", ".aaaaataaa...", "..aaaataaA...",
      "..aaaataaA...", "..ttttttt....", "..aat..taa..."], "a"),
    (["tttt...tttt..", "tTTtaaatTTt..", "tttaaaaattt..", ".AAaasaaaA...", ".AAassSaaA...", "..AAasaaA....",
      "..AAaaaaA....", "..tTTTTTt....", "..AAa..aAA..."], "A"),
    (["sttts.sttts..", "tTTttatttTTt.", "ttttaaaatttt.", ".tTaataaaTt..", ".tTaatttaTt..", "..tTaataTt...",
      "..tTaaaaTt...", "..ttttttt....", "..tTt..tTt..."], "t"),
    (["httth.httth..", "tTTttoottTTt.", "ttthaaaahttt.", ".tTaaoaaaTt..", ".tTaooooaTt..", "..tTaoaaTt...",
      "..tTaaaaTt...", "..thtttht....", "..tTt..tTt..."], "t"),
    # 테일즈: 책 문장 갑주 + 빛 테두리
    (["ottto.ottto..", "tTTtaaaatTTt.", "tttahhhhattt.", ".tTaohhoaTt..", ".tTahooha.T..", "..tTahhaTt...",
      "..tTaaaaTt...", "..oooooo.....", "..tTo..oTt..."], "o"),
]
# 하의: (밝은 역할, 어두운 역할, 장식 역할, 장식 방식)
BOTTOMS = [("s", "S", None, None), ("a", "A", "t", "knee"), ("a", "A", "t", "band"), ("t", "T", "a", "stripe"), ("t", "T", "o", "knee"), ("a", "t", "o", "band")]
# 신발: (본색, 밑창, 장식 역할, 장식 방식)
SHOES = [("S", "A", None, None), ("A", "A", "t", "toe"), ("t", "T", "a", "fin"), ("t", "T", "a", "cuff"), ("t", "T", "o", "wing"), ("a", "t", "o", "wing")]
# 장갑: (손, 손목, 빛)
GLOVES = [("S", "S", False), ("a", "t", False), ("t", "A", False), ("t", "a", False), ("t", "o", True), ("o", "t", True)]

SLOT_OF = {}
SHARED_ITEMS = []
for _k, _s in (("hel", "helm"), ("top", "top"), ("bot", "bottom"), ("glv", "glove"), ("sho", "shoe")):
    for _t in range(15):
        _id = "eq_%s_%02d" % (_k, _t + 1)
        SLOT_OF[_id] = _s
        SHARED_ITEMS.append(_id)
    SLOT_OF["eq_%s_tales" % _k] = _s
    SHARED_ITEMS.append("eq_%s_tales" % _k)


def _stamp(cells, grid, ox, oy, P):
    for j, row in enumerate(grid):
        for i, ch in enumerate(row):
            if ch != "." and ch in P:
                cells[(ox + i, oy + j)] = P[ch]


def draw_gear(parts, gear, a):
    """a: 프레임 기준점 {x, by, legs(다리 격자), arm(팔 칸 목록), hand(손 칸)}"""
    x, by = a["x"], a["by"]
    if gear.get("helm"):
        t, tr = _look(gear["helm"])
        dy, grid = HELMS[t]
        _stamp(parts["helm"], grid, x - 1 + a.get("head_dx", 0), by + dy, pal(tr))
    if gear.get("top"):
        t, tr = _look(gear["top"])
        P = pal(tr)
        grid, sleeve = TOPS[t]
        _stamp(parts["top"], grid, x, by + 9, P)
        for p in a.get("arm", []):
            parts["top"][p] = P[sleeve]
    legs = a.get("legs")
    if legs:
        if gear.get("bottom"):
            t, tr = _look(gear["bottom"])
            P = pal(tr)
            lr, dr, acc, mode = BOTTOMS[t]
            for j in range(0, 3):
                for i, ch in enumerate(legs[j]):
                    if ch != ".":
                        parts["bottom"][(x + i, by + 18 + j)] = P[dr] if ch.isupper() else P[lr]
            if acc:
                row = 1 if mode == "stripe" else 2
                for i, ch in enumerate(legs[row]):
                    if ch == ".":
                        continue
                    first = i == 0 or legs[row][i - 1] == "."
                    if mode == "band" or first:
                        parts["bottom"][(x + i, by + 18 + row)] = P[acc]
        if gear.get("shoe"):
            t, tr = _look(gear["shoe"])
            P = pal(tr)
            main, sole, acc, mode = SHOES[t]
            for j in range(3, 5):
                if j >= len(legs):
                    continue
                for i, ch in enumerate(legs[j]):
                    if ch != ".":
                        parts["shoe"][(x + i, by + 18 + j)] = P[sole] if j == 4 else P[main]
            if acc:
                r3 = legs[3] if len(legs) > 3 else ""
                r4 = legs[4] if len(legs) > 4 else ""
                for i, ch in enumerate(r4):
                    if ch != "." and mode == "toe" and (i + 1 >= len(r4) or r4[i + 1] == "."):
                        parts["shoe"][(x + i, by + 22)] = P[acc]
                for i, ch in enumerate(r3):
                    if ch == ".":
                        continue
                    first = i == 0 or r3[i - 1] == "."
                    if mode == "cuff":
                        parts["shoe"][(x + i, by + 21)] = P[acc]
                    elif mode in ("fin", "wing") and first:
                        parts["shoe"][(x + i - 1, by + 21)] = P[acc]
                        if mode == "wing":
                            parts["shoe"][(x + i - 2, by + 20)] = P[acc]
                            parts["shoe"][(x + i - 1, by + 20)] = P["h"]
    if gear.get("glove") and a.get("hand"):
        t, tr = _look(gear["glove"])
        P = pal(tr)
        hand_r, cuff_r, glow = GLOVES[t]
        hx, hy = a["hand"]
        parts["glove"][(hx, hy)] = P[hand_r]
        arm = a.get("arm", [])
        if arm:
            parts["glove"][arm[-1]] = P[cuff_r]
        if glow:
            gc = P["o"][:3] + (140,)
            for d in range(0, 360, 45):
                p = (round(hx + math.cos(math.radians(d)) * 2), round(hy + math.sin(math.radians(d)) * 2))
                parts["glove"].setdefault(p, gc)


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


def write_sheets(out_dir, cls_key, build_rows, set_mode, weapons, default_weapon, weapon_look=None):
    """build_rows(): [(키, [프레임 이미지...])] — set_mode(layer, gear) 뒤에 부르면 그 레이어로 그려진다.
    gear 값은 그림 키(방어구 "A:모양:금속", 무기는 weapon_look(아이템) 이 돌려주는 모양 이름).
    같은 그림을 쓰는 아이템은 시트 하나를 같이 쓴다. 반환: (anims 행 정보, {아이템: 시트 경로})"""
    import os
    os.makedirs(os.path.join(out_dir, "gear"), exist_ok=True)
    CUR["cls"] = cls_key
    weapon_look = weapon_look or (lambda iid: iid)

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
    for old in os.listdir(os.path.join(out_dir, "gear")):
        if old.startswith(cls_key + "_") or old.startswith("_preview_" + cls_key):
            os.remove(os.path.join(out_dir, "gear", old))
    gear_paths, made = {}, {}
    for item in list(weapons) + SHARED_ITEMS:
        if item in weapons:
            slot, look = "weapon", weapon_look(item)
        else:
            slot, look = SLOT_OF[item], armour_look(item)
        key = slot + "|" + look
        if key not in made:
            sh, _ = sheet_for(slot, {slot: look})
            fn = "gear/%s_%s_%s.png" % (cls_key, slot, look.replace(":", "").replace("eq_", ""))
            sh.save(os.path.join(out_dir, fn))
            made[key] = "res://assets/sprites/" + fn
        gear_paths[item] = made[key]
    # 미리보기 (저장소 밖 tools/_preview): 모양 5가지 + 테일즈
    pv = os.path.join(os.path.dirname(os.path.abspath(__file__)), "_preview")
    os.makedirs(pv, exist_ok=True)
    for t in range(6):
        if t < 5:
            k = 3 * t + 3
            g = {"weapon": weapon_look(weapons[min(k, 15) - 1])}
            ids = {sl: "eq_%s_%02d" % (kk, k) for kk, sl in (("hel", "helm"), ("top", "top"), ("bot", "bottom"), ("glv", "glove"), ("sho", "shoe"))}
        else:
            g = {"weapon": weapon_look([w for w in weapons if w.endswith("_tales")][0])}
            ids = {sl: "eq_%s_tales" % kk for kk, sl in (("hel", "helm"), ("top", "top"), ("bot", "bottom"), ("glv", "glove"), ("sho", "shoe"))}
        for sl, iid in ids.items():
            g[sl] = armour_look(iid)
        sh, _ = sheet_for("full", g)
        sh.save(os.path.join(pv, "%s_t%d.png" % (cls_key, t + 1)))
    set_mode("body", {})
    print("  %s: %d gear sheets for %d items" % (cls_key, len(made), len(gear_paths)))
    return info, gear_paths
