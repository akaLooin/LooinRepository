"""던전 생성기 (4장~17장, 권장 Lv10~75): python3 tools/gen_dungeons.py

책(세계) 5권을 더해 14개 던전을 만든다. 몬스터는 책마다 기존 몬스터를 바탕으로 한 변종 5종,
보스는 장마다 하나(기존 보스 3종의 행동을 바탕으로 이름·색·능력치를 바꾼 변종).

능력치는 '그 레벨의 평범한 플레이어'(권장 레벨, 그 레벨 장비 희귀+2)에 맞춰 정한다:
  기준 = 3장(권장 Lv7)에서 한 대 맞을 때 잃는 HP 비율과, 잡는 데 드는 타수.
  레벨이 오를수록 조금씩(레벨당 0.15%) 더 어렵게. (봇 측정으로 조정: 0.4%·5%는 Lv20부터 너무 어려웠다)
경험치는 권장 레벨에서 보통 클리어 2~3번이면 한 레벨이 오르도록.
"""
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
D = os.path.join(ROOT, "data")

# 권장 레벨별 '보통 플레이어'(가장 약한 루미나) 능력치 — autotest --lv N 의 출력
REF = {7: (2988, 295, 176), 10: (3849, 396, 248), 15: (5049, 507, 333), 20: (5911, 666, 412), 25: (6796, 785, 511),
       30: (7812, 897, 603), 35: (9435, 1040, 619), 40: (9842, 1134, 731), 45: (11258, 1229, 813), 50: (12995, 1443, 884),
       55: (14353, 1505, 939), 60: (15874, 1626, 974), 65: (15410, 1784, 1112), 70: (17872, 1899, 1177), 75: (20964, 2473, 1472)}
HIT_RATIO = 0.042      # 한 대에 최대 HP 의 약 4% (3장은 5%지만, 뒤 장은 몬스터 수가 많아 낮춘다)
MOB_ATK_BASE = 105.0   # 3장 몬스터 평균 기본 공격
MOB_HP_BASE = 715.0    # 3장 몬스터 평균 기본 HP
MOB_HP_CH3 = 1250.0    # 3장 몬스터 실제 HP (×1.75)
BOSS_HP_CH3 = 24000.0  # 3장 보스 HP

# 책마다 고유 몬스터·보스 (v0.20)
def MON(name, ai, look, tint, hp, atk, df, size, speed, fly=False, reach=24, exp=32, gold=12, **kw):
    d = {"name": name, "ai": ai, "look": look, "tint": tint, "hp": hp, "atk": atk, "def": df, "size": size, "speed": speed,
         "exp": exp, "gold": gold, "fly": fly, "reach": reach}
    d.update(kw)
    return d


def BOSS(name, look, color, patterns, p2, size, summon_kind, names=None, phase_text=None):
    d = {"name": name, "ai": "boss_x", "look": look, "color": color, "patterns": patterns, "p2": p2, "size": size,
         "hp": 20000, "atk": 120, "def": 45, "speed": 1.0, "exp": 600, "gold": 300, "fly": False, "reach": 44, "boss": True,
         "stagger": 1800, "_summon_kind": summon_kind}
    if names:
        d["names"] = names
    if phase_text:
        d["phase_text"] = phase_text
    return d


BOOKS = [
    {"id": "book_2", "name": "모래시계 연대기", "pal": "sand", "mons": {
        "a": MON("모래 지렁이", "burrow", "sandworm", "d9b06a", 600, 110, 20, [12, 34], 1.0),
        "b": MON("쇠똥 풍뎅이", "hopper", "scarab", "3a5a6a", 650, 100, 26, [20, 12], 1.0),
        "c": MON("모래시계 포탑", "turret", "hourglass", "e8d2a0", 520, 95, 20, [14, 26], 0.0, reach=300),
        "d": MON("미라 사서", "melee", "mummy", "e0d6b8", 900, 110, 30, [12, 28], 0.7, reach=26),
        "e": MON("시간의 초침", "ranged", "clockhand", "b8864a", 520, 95, 18, [12, 24], 1.1, fly=True, reach=140)},
     "chapters": [
        (10, "모래가 흐르는 서문", "dune", BOSS("모래 제본사", "sand_golem", "d9a05a", ["swipe", "slam", "drops"], ["summon"], [44, 58], "a", {"drops": "모래 폭포"})),
        (15, "멈춘 시계탑", "clock", BOSS("시계탑 종지기", "clock_keeper", "e8b64c", ["timestop", "fan", "pillars"], ["charge"], [34, 64], "e", {"fan": "시곗바늘 탄막", "pillars": "톱니 기둥"})),
        (20, "사구 아래의 장서", "pyramid", BOSS("사구의 모래뱀", "sand_serpent", "e0c07a", ["teleport", "tide", "drops"], ["charge"], [40, 60], "a", {"teleport": "모래 속 기습", "tide": "모래 해일 — 점프!"})),
        (25, "시간을 먹는 방", "hourglass", BOSS("시간을 먹는 스핑크스", "sphinx", "3f6fc0", ["beam", "timestop", "charge", "quake"], ["meteor"], [52, 54], "c", {"beam": "눈빛 광선 — 점프!", "quake": "무너지는 석판"}))]},
    {"id": "book_3", "name": "심해 도감", "pal": "abyss", "mons": {
        "a": MON("해파리 잉크", "melee", "jelly", "8ad0f0", 700, 100, 20, [18, 20], 0.8, split="_mini"),
        "b": MON("날치 종이", "swimmer", "flyfish", "5a9ac8", 480, 95, 16, [18, 10], 1.2, fly=True, reach=140),
        "c": MON("산호 창병", "melee", "coral_spear", "d86a7a", 750, 110, 26, [12, 26], 0.9, reach=34),
        "d": MON("아귀 등불", "turret", "angler", "3a5a8a", 600, 100, 22, [20, 16], 0.0, reach=300),
        "e": MON("소라게 장서", "melee", "hermit", "c8a070", 800, 105, 34, [20, 20], 0.8, guard=0.75)},
     "chapters": [
        (30, "가라앉은 목차", "wave", BOSS("난파선 선장 유령", "captain", "6ab0d8", ["charge", "fan", "summon", "tide"], ["teleport"], [32, 60], "e", {"fan": "대포 사격", "tide": "물보라 — 점프!"})),
        (35, "산호 서가", "coral", BOSS("심연의 아귀", "angler_king", "fff1b8", ["vortex", "beam", "fan"], ["summon"], [48, 40], "b", {"vortex": "유혹의 등불 — 멀어지세요", "beam": "심해 섬광 — 점프!"})),
        (40, "빛이 닿지 않는 쪽", "shell", BOSS("산호 거인", "coral_giant", "d86a7a", ["pillars", "slam", "spin", "summon"], ["quake"], [40, 60], "c", {"pillars": "산호 가시"}))]},
    {"id": "book_4", "name": "잿빛 성채의 기사담", "pal": "ruin", "mons": {
        "a": MON("성채 방패병", "melee", "shieldman", "8a8aa0", 850, 105, 34, [14, 30], 0.7, guard=0.8),
        "b": MON("망령 기사", "phaser", "wraith_knight", "9aa3b8", 650, 115, 24, [12, 30], 0.9, reach=28),
        "c": MON("석궁 망령", "turret", "crossbow", "7a8090", 560, 100, 20, [12, 26], 0.0, reach=300),
        "d": MON("까마귀 문장", "ranged", "crow", "2a2830", 480, 95, 16, [16, 10], 1.2, fly=True, reach=140),
        "e": MON("굴러오는 갑옷", "charger", "armor_roll", "8a8a96", 900, 120, 30, [20, 18], 1.0, reach=160)},
     "chapters": [
        (45, "무너진 성문", "castle", BOSS("흑철 기사", "iron_knight", "c9d2dc", ["swipe", "charge", "teleport", "slam"], ["spin"], [26, 58], "a")),
        (50, "검은 종루", "tower", BOSS("검은 종루의 망령", "bell_ghost", "8a8aa0", ["drops", "pillars", "vortex"], ["fan"], [40, 56], "b", {"drops": "떨어지는 종"})),
        (55, "해자의 끝", "banner", BOSS("해자의 용", "moat_dragon", "e87a3a", ["beam", "tide", "meteor", "swipe"], ["fan"], [44, 56], "e", {"beam": "화염 숨결 — 점프!", "fan": "불씨 흩뿌리기"}))]},
    {"id": "book_5", "name": "별자리 서사시", "pal": "star", "mons": {
        "a": MON("유성 종이새", "bomber", "meteor_bird", "e8d26a", 500, 100, 18, [16, 10], 1.1, fly=True, reach=140),
        "b": MON("별먼지", "melee", "stardust", "9a8ae0", 700, 105, 22, [16, 16], 0.9, split="_mini"),
        "c": MON("별자리 궁수", "turret", "star_archer", "6ab0e8", 600, 95, 22, [12, 28], 0.0, reach=300, spread=3),
        "d": MON("성운", "healer", "nebula", "c87ae0", 600, 60, 20, [20, 20], 0.9, fly=True, reach=140),
        "e": MON("혜성", "charger", "comet", "e89a6a", 850, 120, 28, [18, 14], 1.1, reach=170)},
     "chapters": [
        (60, "황도를 걷는 쪽", "star", BOSS("황도의 수호자", "zodiac", "e8d26a", ["meteor", "beam", "quake", "teleport"], ["fan"], [32, 56], "c", {"quake": "별자리 기둥", "meteor": "떨어지는 별"})),
        (65, "천구의 종", "moon", BOSS("천구의 관측자", "orrery", "9ab0e8", ["timestop", "fan", "vortex", "summon"], ["meteor"], [40, 60], "b", {"vortex": "중력 우물 — 멀어지세요"})),
        (70, "은하의 여백", "comet", BOSS("은하의 고래", "star_whale", "8a7ae0", ["tide", "beam", "meteor", "vortex"], ["drops"], [60, 40], "a", {"tide": "은하 물결 — 점프!", "drops": "별비"}))]},
    {"id": "book_6", "name": "원전의 서고", "pal": "archive", "mons": {
        "a": MON("금서의 얼룩", "melee", "tome_blot", "c8a040", 750, 110, 24, [18, 16], 1.0, split="_mini"),
        "b": MON("서고의 집행자", "phaser", "executor", "e8b64c", 800, 125, 30, [12, 30], 0.9, reach=30),
        "c": MON("봉인된 두루마리", "charger", "sealed_scroll", "8a2a3a", 950, 125, 32, [24, 14], 1.0, reach=170),
        "d": MON("마지막 문장", "bomber", "last_line", "e8b64c", 560, 105, 20, [20, 8], 1.1, fly=True, reach=140),
        "e": MON("책장 골렘", "melee", "shelf_golem", "6b4a2e", 1100, 120, 40, [24, 36], 0.6, guard=0.7, reach=30)},
     "chapters": [
        (75, "원전 — 첫 문장의 방", "archive", BOSS("잊힌 장서관장", "librarian", "e8b64c", ["teleport", "pillars", "fan", "summon", "swipe"], ["timestop"], [30, 64], "b", {"pillars": "책장 기둥", "fan": "날아드는 책장"}))]},
]
FINAL_BOSS = BOSS("원전의 그림자", "shadow", "a070e0", ["meteor", "beam", "vortex", "tide", "teleport", "quake"], ["fan", "drops"], [36, 62], "d",
                  {"tide": "검은 잉크 해일 — 점프!"}, "원전의 그림자가 모든 이야기를 삼키려 한다!")

LAYOUTS = [
    [[0, 238, None, 40, "solid"], [160, 186, 120, 6, "oneway"], [360, 146, 120, 6, "oneway"], [600, 186, 120, 6, "oneway"]],
    [[0, 238, None, 40, "solid"], [120, 190, 90, 6, "oneway"], [300, 150, 100, 6, "oneway"], [500, 110, 100, 6, "oneway"], [700, 160, 120, 6, "oneway"]],
    [[0, 238, None, 40, "solid"], [220, 170, 140, 6, "oneway"], [480, 130, 120, 6, "oneway"], [700, 180, 100, 6, "oneway"]],
]


def ref(L):
    return REF[L]


def main():
    M = json.load(open(os.path.join(D, "monsters.json")))
    DG = json.load(open(os.path.join(D, "dungeons.json")))
    for k in [k for k in DG if k.startswith("dgn_") and k[4:].isdigit() and int(k[4:]) >= 4]:
        del DG[k]
    for k in [k for k in list(M) if k.startswith("mon_b") or k.startswith("boss_c")]:
        del M[k]
    hp7, atk7, def7 = REF[7]
    books_out = [{"id": "book_1", "name": "얼룩진 동화책", "dungeons": ["dgn_01", "dgn_02", "dgn_03"],
                  "sketches": ["forest", "bell", "lighthouse"]}]
    ch = 3
    prev = "dgn_03"
    for bi, bk in enumerate(BOOKS):
        bno = bi + 2
        mids = {}
        for kind, mm in bk["mons"].items():
            mid = "mon_b%d_%s" % (bno, kind)
            mm = dict(mm)
            if mm.get("split") == "_mini":
                mini = dict(mm)
                mini.update({"name": mm["name"] + " 조각", "look": mm["look"] + "_mini", "hp": int(mm["hp"] * 0.35),
                             "atk": int(mm["atk"] * 0.7), "size": [11, 10], "exp": 8, "gold": 3, "speed": mm["speed"] * 1.3})
                mini.pop("split")
                M[mid + "_mini"] = mini
                mm["split"] = mid + "_mini"
            M[mid] = mm
            mids[kind] = mid
        book = {"id": bk["id"], "name": bk["name"], "dungeons": [], "sketches": []}
        for ci, (L, title, sketch, bdef) in enumerate(bk["chapters"]):
            ch += 1
            did = "dgn_%02d" % ch
            hp, atk, df = ref(L)
            d = 1.0 + 0.0015 * (L - 7)
            sc_atk = round((HIT_RATIO * d * hp + 0.5 * df) / MOB_ATK_BASE, 2)
            sc_hp = round(MOB_HP_CH3 * (atk / atk7) * d * 0.85 / MOB_HP_BASE, 2)
            boss_id = "boss_c%d" % ch
            bm = dict(bdef)
            bm["summon"] = mids[bm.pop("_summon_kind")]
            bm["hp"] = int(BOSS_HP_CH3 * (atk / atk7) * d * 0.65)   # 패턴이 많은 새 보스는 HP 를 줄인다 (봇 측정)
            bm["stagger"] = int(1800 * (atk / atk7) * 0.5)
            bname = bm["name"]
            M[boss_id] = bm
            # 장이 뒤일수록 강한 몬스터를 더 섞는다
            easy = [mids["a"], mids["b"], mids["c"]]
            hard = [mids["d"], mids["e"], mids["c"]]
            pal = bk["pal"]
            st = {}
            pre = "stg_%02d_" % ch

            def plats(li, w):
                return [[p[0], p[1], w if p[2] is None else p[2], p[3], p[4]] for p in LAYOUTS[li]]

            def waves(n_waves, pool, n, w, seed):
                out = []
                for wv in range(n_waves):
                    row = []
                    healers = 0
                    for i in range(n + wv):
                        mid = pool[(i + wv + seed) % len(pool)]
                        if M[mid]["ai"] == "healer":
                            healers += 1
                            if healers > 1:   # 치유 몬스터는 웨이브당 하나
                                mid = pool[(i + wv + seed + 1) % len(pool)]
                        fly = M[mid]["fly"]
                        x = 220 + ((i * 137 + wv * 91 + seed * 53) % (w - 320))
                        row.append([mid, x, 110 if fly else 238])
                    out.append(row)
                return out
            n0 = 3 + ci // 2
            st[pre + "1"] = {"title": "1쪽 · %s" % title, "width": 920, "palette": pal, "platforms": plats(0, 920), "spawn": [40, 238],
                             "waves": waves(2, easy, n0, 920, ch), "next": [[pre + "2", 880, 238]]}
            st[pre + "2"] = {"title": "2쪽 · %s" % title, "width": 980, "palette": pal, "platforms": plats(1, 980) + [[860, 150, 120, 6, "oneway"]], "spawn": [40, 238],
                             "waves": waves(3, easy + hard, n0, 980, ch + 1), "next": [[pre + "3a", 940, 238], [pre + "3b", 920, 150]]}
            st[pre + "3a"] = {"title": "3쪽 · 아랫길", "width": 860, "palette": pal, "platforms": plats(2, 860), "spawn": [40, 238],
                              "waves": waves(2, hard, n0, 860, ch + 2), "next": [[pre + "boss", 820, 238]]}
            st[pre + "3b"] = {"title": "3쪽 · 윗길", "width": 860, "palette": pal, "platforms": plats(1, 860), "spawn": [40, 238],
                              "waves": waves(2, [mids["b"], mids["e"], mids["a"]], n0, 860, ch + 3), "next": [[pre + "boss", 820, 238]]}
            bwaves = [[[boss_id, 380, 238]]]
            if ch == 17:
                fin = "boss_c17b"
                fm = dict(FINAL_BOSS)
                fm["summon"] = mids[fm.pop("_summon_kind")]
                fm["hp"] = int(bm["hp"] * 0.6)
                fm["stagger"] = bm["stagger"]
                M[fin] = fm
                bwaves.append([[fin, 320, 238]])
            st[pre + "boss"] = {"title": "마지막 쪽 · %s" % bname, "width": 640, "palette": pal + "_boss",
                                "platforms": [[0, 238, 640, 40, "solid"], [80, 170, 110, 6, "oneway"], [450, 170, 110, 6, "oneway"], [260, 120, 120, 6, "oneway"]],
                                "spawn": [60, 238], "waves": bwaves, "next": []}
            # 경험치: 권장 레벨에서 보통 클리어 2~3번에 한 레벨
            base_exp = sum(M[m[0]]["exp"] for s in (pre + "1", pre + "2", pre + "3a") for wv in st[s]["waves"] for m in wv) + sum(M[w[0][0]]["exp"] for w in bwaves)
            want = (60 + 25 * L * L) / 2.5
            DG[did] = {"book": bk["name"], "name": "%d장 — %s" % (ch, title), "rec_lv": L, "first_stage": pre + "1", "time_par": 300,
                       "unlock": prev, "drops": {"rolls": 2, "chance": 0.6},
                       "difficulties": {"normal": {"name": "보통", "hp": 1.0, "atk": 1.0, "reward": 1.0},
                                        "hard": {"name": "어려움", "hp": 1.7, "atk": 1.5, "reward": 1.6, "drop_rolls": 3, "unlock": "normal", "drop_lv": 5}},
                       "scale": {"atk": sc_atk, "hp": sc_hp, "boss_hp": 1.0},
                       "exp_mul": round(want / max(1, base_exp), 2), "gold_mul": round(1.0 + L / 8.0, 2),
                       "stages": st}
            book["dungeons"].append(did)
            book["sketches"].append(sketch)
            prev = did
        books_out.append(book)
    json.dump(M, open(os.path.join(D, "monsters.json"), "w"), ensure_ascii=False, indent=2)
    json.dump(DG, open(os.path.join(D, "dungeons.json"), "w"), ensure_ascii=False, indent=2)
    json.dump({"books": books_out}, open(os.path.join(D, "books.json"), "w"), ensure_ascii=False, indent=2)
    for b in books_out:
        print(b["name"], [(x, DG[x]["rec_lv"], DG[x].get("scale"), DG[x].get("exp_mul")) for x in b["dungeons"]])


main()
