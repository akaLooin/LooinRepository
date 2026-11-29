class_name Look
extends RefCounted
## 장비 외형: 인물 시트(맨몸) 위에 착용한 장비의 레이어 시트를 겹쳐 그린다.
## 장비마다 모양이 다른 그림이라(투구·베레모·견갑·장궁·별 지팡이…) 바꿔 끼우면 실루엣이 바뀐다.
## 레이어 시트는 tools/gen_<인물>.py 가 같은 칸 배치로 만들고, sprites.json 의 gear 에 경로가 있다.

## 겹치는 순서 (아래 → 위)
const ORDER := ["bottom", "shoe", "top", "weapon", "glove", "helm"]
static var _tex := {}


static func _load(path: String) -> Texture2D:
	if not _tex.has(path):
		_tex[path] = load(path) if ResourceLoader.exists(path) else null
	return _tex[path]


## equip: {부위: 아이템 사전} — 비우면 지금 장비 기준. 무기가 없으면 기본 무기를 든다.
static func layers_for(cls: String, equip: Dictionary, job: int = -1) -> Array:
	var spd: Dictionary = DataDB.tables.get("sprites", {}).get(cls, {})
	var paths: Dictionary = spd.get("gear", {})
	var out: Array = []
	for slot in ORDER:
		var it: Dictionary = equip.get(slot, {})
		var iid: String = it.get("item", "")
		if iid == "" and slot == "weapon":
			iid = spd.get("default_weapons", {}).get(str(Meta.job(cls) if job < 0 else job), spd.get("default_weapon", ""))
		if iid != "" and paths.has(iid):
			var t := _load(paths[iid])
			if t:
				out.append(t)
	return out


static func layers(cls: String) -> Array:
	var eq := {}
	for slot in ORDER:
		var it := Meta.equipped(cls, slot)
		if not it.is_empty():
			eq[slot] = it
	return layers_for(cls, eq)
