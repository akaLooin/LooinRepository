"""장비 표 생성기: python3 tools/gen_items.py  →  data/items.json

- 기본 장비: 레벨 1, 5, 10, ..., 70 (5레벨마다 한 단계, 15단계). 던전에서 자연스럽게 얻는다.
  같은 이름의 장비라도 얻을 때마다 등급이 정해진다: 일반(옵션 0) / 희귀(1) / 유니크(2) / 에픽(3).
  → 아이템 정의에는 등급이 없고, 가방 속 한 개 한 개(개체)가 등급과 옵션을 가진다.
- 테일즈 장비: 75레벨, 레전드 등급(옵션 4) 고정. 챌린지북 「증명 시험」 보상 상자에서만 나온다.
- 방어구(머리·상의·하의·장갑·신발)는 모든 인물 공용, 무기는 인물·직업 전용.
"""
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
TIER_LV = [1] + [5 * k for k in range(1, 15)]          # 1, 5, ..., 70
PREFIX = ["견습생의", "사서의", "제본사의", "서고지기의", "필경사의", "장서관의", "고문서의", "금박 장정의",
          "봉인 서고의", "별자리 도감의", "잊힌 연대기의", "차원 서가의", "금서(禁書)의", "원전(原典)의", "대도서관장의"]
ARMOR = [("hel", "helm", "투구"), ("top", "top", "갑옷"), ("bot", "bottom", "각반"), ("glv", "glove", "장갑"), ("sho", "shoe", "장화")]
WEAPON1 = [("wpn", "cls_silver", "검", None, 1.00), ("bow", "cls_glenn", "활", "bow", 1.03), ("staff", "cls_lumina", "지팡이", "staff", 1.06)]
WEAPON2 = [("gsw", "cls_silver", "방패검", "shield", 1.08), ("lbow", "cls_glenn", "장궁", "longbow", 1.11), ("book", "cls_lumina", "마도서", "book", 1.14)]


def armor_stats(slot, L):
    f = {
        "helm": {"def": 6 + 2.0 * L, "hp": 60 + 20 * L},
        "top": {"def": 12 + 3.4 * L, "hp": 100 + 30 * L},
        "bottom": {"def": 8 + 2.4 * L, "hp": 80 + 22 * L},
        "glove": {"atk": 5 + 2.0 * L},
        "shoe": {"def": 5 + 1.7 * L, "hp": 50 + 16 * L, "atk": 0.8 * L},
    }[slot]
    return {k: int(round(v)) for k, v in f.items() if round(v) > 0}


def weapon_atk(L, mul):
    return int(round((20 if L == 1 else 18 + 7.5 * L) * mul))


def price(L):
    return int(round(200 + L * L * 2.2 + L * 60, -1))


items = {}
for k, slot, noun in ARMOR:
    for i, L in enumerate(TIER_LV):
        items["eq_%s_%02d" % (k, i + 1)] = {"name": "%s %s" % (PREFIX[i], noun), "slot": slot, "lv": L,
                                            "stats": armor_stats(slot, L), "price": price(L)}
    tst = {kk: int(round(v * 1.25)) for kk, v in armor_stats(slot, 75).items()}
    items["eq_%s_tales" % k] = {"name": "테일즈 " + noun, "slot": slot, "lv": 75, "stats": tst, "price": 0,
                                "grade": "legend", "tales": True}
for k, cls, noun, icon, mul in WEAPON1:
    for i, L in enumerate(TIER_LV):
        d = {"name": "%s %s" % (PREFIX[i], noun), "slot": "weapon", "lv": L, "stats": {"atk": weapon_atk(L, mul)},
             "price": price(L), "class": cls}
        if icon:
            d["icon"] = icon
        items["eq_%s_%02d" % (k, i + 1)] = d
    d = {"name": "테일즈 " + noun, "slot": "weapon", "lv": 75, "stats": {"atk": int(weapon_atk(75, mul) * 1.25)}, "price": 0,
         "class": cls, "grade": "legend", "tales": True}
    if icon:
        d["icon"] = icon
    items["eq_%s_tales" % k] = d
for k, cls, noun, icon, mul in WEAPON2:
    for j, L in enumerate(TIER_LV[2:]):
        i = j + 2
        st = {"atk": weapon_atk(L, mul)}
        if cls == "cls_silver":
            st["def"] = int(round(10 + 0.9 * L))
        items["eq_%s_%02d" % (k, j + 1)] = {"name": "%s %s" % (PREFIX[i], noun), "slot": "weapon", "lv": L, "stats": st,
                                            "price": price(L), "class": cls, "job": 2, "icon": icon}
    st = {"atk": int(weapon_atk(75, mul) * 1.25)}
    if cls == "cls_silver":
        st["def"] = int(round((10 + 0.9 * 75) * 1.25))
    items["eq_%s_tales" % k] = {"name": "테일즈 " + noun, "slot": "weapon", "lv": 75, "stats": st, "price": 0, "class": cls,
                                "job": 2, "icon": icon, "grade": "legend", "tales": True}

with open(os.path.join(ROOT, "data", "items.json"), "w") as f:
    json.dump(items, f, ensure_ascii=False, indent=2)
print("items", len(items))
