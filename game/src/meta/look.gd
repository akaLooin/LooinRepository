class_name Look
extends RefCounted
## 장비에 따른 외형: 부위별 '물들일 색'(sprites.json 의 dye)을 장비의 look 색으로 바꾸는 셰이더 재질을 만든다.
## 장비에 look 이 없으면(일반 등급 등) 원래 색 그대로.

const SHADER := preload("res://assets/shaders/dye.gdshader")
static var _cache := {}


## 부위별 (원래 색 → 장비 색) 목록
static func swaps(cls: String, equip: Dictionary) -> Array:
	var dye: Dictionary = DataDB.tables.get("sprites", {}).get(cls, {}).get("dye", {})
	var out: Array = []
	for slot in dye:
		var it: Dictionary = equip.get(slot, {})
		if it.is_empty():
			continue
		var look: String = Meta.item_def(it["item"]).get("look", "")
		if look == "":
			continue
		var tint := Color(look)
		var cols: Array = dye[slot]
		var ref_v := maxf(Color(cols[0]).v, 0.01)
		for h in cols:
			var sc := Color(h)
			var v := clampf(sc.v * tint.v / ref_v, 0.0, 1.0)
			out.append([sc, Color.from_hsv(tint.h, tint.s, v)])
	return out


## 지금 장비한 것 기준 재질 (바꿀 게 없으면 null)
static func material(cls: String) -> ShaderMaterial:
	var eq := {}
	for slot in ["weapon", "helm", "top", "bottom", "glove", "shoe"]:
		var it := Meta.equipped(cls, slot)
		if not it.is_empty():
			eq[slot] = it
	return material_for(cls, eq)


static func material_for(cls: String, equip: Dictionary) -> ShaderMaterial:
	var sw := swaps(cls, equip)
	if sw.is_empty():
		return null
	var key := cls + str(sw)
	if _cache.has(key):
		return _cache[key]
	var m := ShaderMaterial.new()
	m.shader = SHADER
	var src := PackedVector4Array()
	var dst := PackedVector4Array()
	for i in range(16):
		var p: Array = sw[i] if i < sw.size() else [Color.BLACK, Color.BLACK]
		var a: Color = p[0]
		var b: Color = p[1]
		src.append(Vector4(a.r, a.g, a.b, 1))
		dst.append(Vector4(b.r, b.g, b.b, 1))
	m.set_shader_parameter("n", mini(sw.size(), 16))
	m.set_shader_parameter("src", src)
	m.set_shader_parameter("dst", dst)
	_cache[key] = m
	return m
