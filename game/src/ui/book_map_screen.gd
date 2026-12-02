class_name BookMapScreen
extends Control
## S04/S05 책 지도: 펼친 책 위에 장(던전)들이 밀랍 인장 노드로 이어져 있다.
## 노드를 고르면 오른쪽 카드에 정보·난이도·입장 버튼. 오른쪽 가장자리 책갈피는 다른 책(추후 추가).

## 책(세계)마다 장(던전) 노드. data/books.json: [{ id, name, dungeons[], sketches[] }]
## 노드 위치는 장 수에 맞춰 지그재그로 자동 배치, ◀ ▶ 로 다른 책을 넘긴다.
var NODES := {}
var _books: Array = []
var book_i := 0

var router: Node
var sel := ""
var diff := "normal"
var _t := 0
var _book := Rect2()
var _card: VBoxContainer


func _init() -> void:
	set_anchors_preset(Control.PRESET_FULL_RECT)


func _ready() -> void:
	var sz := get_viewport_rect().size
	_book = Rect2(12, 52, sz.x - 190, sz.y - 102)
	_books = DataDB.tables.get("books", {}).get("books", [])
	if sel == "":
		for bk in _books:
			for did in bk["dungeons"]:
				if _unlocked(did):
					sel = did
	for i in range(_books.size()):
		if (_books[i]["dungeons"] as Array).has(sel):
			book_i = i
	var cur: Dictionary = _books[book_i]
	var ids: Array = cur["dungeons"]
	var n := ids.size()
	for i in range(n):
		var fx := 0.5 if n == 1 else 0.13 + 0.74 * float(i) / float(n - 1)
		var fy := 0.5 if n == 1 else (0.66 if i % 2 == 0 else 0.30)
		NODES[ids[i]] = [Vector2(fx, fy), String(cur["sketches"][i]) if i < (cur["sketches"] as Array).size() else "forest"]
	# 책 넘기기
	for dirv in [-1, 1]:
		var j: int = book_i + int(dirv)
		var ab := UiKit.button("◀" if dirv < 0 else "▶", func():
			Sfx.play("page", 0.0)
			router.go("map", { "sel": _books[j]["dungeons"][0], "difficulty": diff }))
		ab.custom_minimum_size = Vector2(18, 16)
		ab.position = Vector2(_book.position.x + 4 if dirv < 0 else _book.end.x - 24, _book.position.y + 3)
		ab.disabled = j < 0 or j >= _books.size() or not _unlocked(_books[j]["dungeons"][0])
		ab.focus_mode = Control.FOCUS_NONE
		add_child(ab)
	MainChrome.topbar(self, router)
	# 모드 탭: 모험(던전)만 열려 있고 나머지는 이후 업데이트
	var tabs_row := HBoxContainer.new()
	tabs_row.position = Vector2(12, 33)
	tabs_row.add_theme_constant_override("separation", 3)
	add_child(tabs_row)
	for m in [["모험", true], ["영웅 던전 (준비 중)", false], ["대전 (온라인 예정)", false]]:
		var mb := UiKit.button(m[0], func(): pass, m[1])
		mb.disabled = not m[1]
		mb.focus_mode = Control.FOCUS_NONE
		tabs_row.add_child(mb)
	for did in NODES:
		var p := _node_pos(did)
		var b := Button.new()
		b.flat = true
		b.position = p - Vector2(16, 16)
		b.size = Vector2(32, 32)
		b.focus_mode = Control.FOCUS_ALL
		b.add_theme_stylebox_override("focus", UiKit.tbox("btn_focus", 4, 2, Color(0, 0, 0, 0), Tk.GOLD))
		var id: String = did
		b.pressed.connect(func():
			Sfx.play("page", 0.0)
			router.go("map", { "sel": id, "difficulty": diff }))
		add_child(b)
	var card_panel := UiKit.paper_panel()
	card_panel.position = Vector2(sz.x - 172, 34)
	card_panel.custom_minimum_size = Vector2(166, sz.y - 76)
	add_child(card_panel)
	_card = VBoxContainer.new()
	_card.add_theme_constant_override("separation", 3)
	card_panel.add_child(_card)
	_fill_card()
	MainChrome.bottombar(self, router, "map")
	MainChrome.on_enter(self, router)


func _unlocked(did: String) -> bool:
	var d: Dictionary = DataDB.get_row("dungeons", did)
	return not d.has("unlock") or GameState.data["progress"]["cleared"].has(d["unlock"] + ":normal")


func _node_pos(did: String) -> Vector2:
	var f: Vector2 = NODES[did][0]
	return _book.position + Vector2(f.x * _book.size.x, f.y * _book.size.y)


func _fill_card() -> void:
	var d: Dictionary = DataDB.get_row("dungeons", sel)
	var ink := Tk.INK
	_card.add_child(UiKit.label("「%s」" % d["book"], Tk.LEATHER))
	var nm := UiKit.label(d["name"], ink)
	nm.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	nm.custom_minimum_size = Vector2(150, 0)
	_card.add_child(nm)
	var cd := GameState.char_data()
	var rec := int(d["rec_lv"])
	var pages := 0
	for _k in d["stages"]:
		pages += 1
	_card.add_child(UiKit.label("권장 Lv%d · 페이지 %d" % [rec, pages], Tk.DANGER.darkened(0.2) if int(cd["lv"]) < rec else Color("3f6a3a")))
	# 난이도
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 3)
	_card.add_child(row)
	for diff_id in d.get("difficulties", {}):
		var dd: Dictionary = d["difficulties"][diff_id]
		var open := Meta.difficulty_unlocked(sel, diff_id)
		var b := UiKit.button(dd["name"] if open else "%s (잠김)" % dd["name"], func(): router.go("map", { "sel": sel, "difficulty": diff_id }), diff_id == diff)
		b.disabled = not open
		b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		row.add_child(b)
	var recd: Dictionary = GameState.data["progress"]["cleared"].get("%s:%s" % [sel, diff], {})
	_card.add_child(UiKit.label("최고 기록: %s" % ("%s 랭크 · %.0f초" % [recd["best_rank"], recd["best_time"]] if not recd.is_empty() else "없음"), Color("5a4a3a")))
	# 얻을 수 있는 장비: 레벨대 + 등급 (일반~에픽)
	var lvs := {}
	for iid in Meta.drop_pool(sel, diff, GameState.current_class):
		lvs[int(Meta.item_def(iid)["lv"])] = true
	var lv_list: Array = lvs.keys()
	lv_list.sort()
	if not lv_list.is_empty():
		var lvt: PackedStringArray = []
		for l in lv_list:
			lvt.append("Lv%d" % int(l))
		var dl := UiKit.label("획득 가능: %s 장비 (일반~에픽)" % "·".join(lvt), Color("5a4a3a"))
		dl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		dl.custom_minimum_size = Vector2(150, 0)
		_card.add_child(dl)
	var sp := Control.new()
	sp.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_card.add_child(sp)
	var go := UiKit.button("대기실로 입장", func(): router.go("room", { "dungeon": sel, "difficulty": diff }), true, "map")
	go.custom_minimum_size = Vector2(0, 22)
	go.disabled = not _unlocked(sel) or not Meta.difficulty_unlocked(sel, diff)
	_card.add_child(go)
	go.grab_focus.call_deferred()


func _process(_d: float) -> void:
	_t += 1
	queue_redraw()


func _draw() -> void:
	var sz := get_viewport_rect().size
	# 책상
	draw_rect(Rect2(Vector2.ZERO, sz), Color("3e271c"))
	for i in range(0, int(sz.y), 12):
		draw_rect(Rect2(0, i, sz.x, 1), Color("4a3024"))
	# 펼친 책: 가죽 표지 + 양쪽 페이지 + 가운데 접힘
	var b := _book
	draw_rect(b.grow(5), Tk.INK)
	draw_rect(b.grow(4), Tk.LEATHER)
	draw_rect(b.grow(4).grow_individual(0, 0, 0, -b.size.y - 4 + 2), Color("a8624a"))
	draw_rect(b, Tk.PAPER)
	for k in range(3):
		draw_rect(Rect2(b.position.x - 1 - k, b.position.y + 2 + k, 1, b.size.y - 4 - k * 2), Tk.PAPER_DIM)
		draw_rect(Rect2(b.end.x + k, b.position.y + 2 + k, 1, b.size.y - 4 - k * 2), Tk.PAPER_DIM)
	var mid := b.position.x + b.size.x / 2.0
	for k in range(6):
		draw_rect(Rect2(mid - 3 + k, b.position.y, 1, b.size.y), Tk.PAPER.darkened(0.04 * (3 - absf(k - 2.5))))
	# 페이지의 흐린 글줄
	for y in range(int(b.position.y) + 10, int(b.end.y) - 6, 9):
		draw_rect(Rect2(b.position.x + 8, y, b.size.x / 2.0 - 20 - (y * 7) % 23, 1), Color(Tk.PAPER_DIM, 0.45))
		draw_rect(Rect2(mid + 10, y, b.size.x / 2.0 - 22 - (y * 11) % 19, 1), Color(Tk.PAPER_DIM, 0.45))
	# 노드 사이 잉크 점선 길
	var ids := NODES.keys()
	for i in range(ids.size() - 1):
		var a := _node_pos(ids[i])
		var c := _node_pos(ids[i + 1])
		var open := _unlocked(ids[i + 1])
		var n := int(a.distance_to(c) / 5.0)
		for k in range(n):
			if k % 2 == 0:
				var p := a.lerp(c, float(k) / n) + Vector2(0, sin(float(k) / n * PI) * -10.0)
				draw_rect(Rect2(p, Vector2(2, 2)), Color(Tk.INK, 0.8) if open else Color(Tk.INK, 0.25))
	# 삽화 + 인장 노드
	for did in NODES:
		var p := _node_pos(did)
		_draw_sketch(NODES[did][1], p + Vector2(-26, -30))
		var open := _unlocked(did)
		var cleared: Dictionary = GameState.data["progress"]["cleared"].get(did + ":normal", {})
		var seal := Tk.RIBBON if open else Color("6b6478")
		if did == sel:
			draw_circle(p, 17 + sin(_t * 0.15), Color(Tk.GOLD, 0.35))
		for k in range(10):
			var a := TAU * k / 10.0
			draw_circle(p + Vector2(cos(a), sin(a)) * 11.0, 3, seal)
		draw_circle(p, 11, seal)
		draw_circle(p, 8, seal.darkened(0.25))
		var num := String(DataDB.get_row("dungeons", did)["name"]).split(" — ")[0]
		UiKit.text(self, p + Vector2(0, 4), num, Tk.PAPER, 11, true, Color(0, 0, 0, 0))
		if not open:
			var lk := UiKit.icon("lock")
			if lk:
				draw_texture(lk, p + Vector2(6, -18))
		elif not cleared.is_empty():
			# 랭크 도장
			draw_circle(p + Vector2(14, -12), 7, Color(Tk.INK, 0.15))
			draw_arc(p + Vector2(14, -12), 7, 0, TAU, 16, Color("b23a3a"), 1.5)
			UiKit.text(self, p + Vector2(14, -8), cleared["best_rank"], Color("b23a3a"), 11, true, Color(0, 0, 0, 0))
	# 책 제목 + 오른쪽 가장자리 책갈피 (책마다 하나, 지금 책은 빨강)
	var bk: Dictionary = _books[book_i]
	UiKit.text(self, Vector2(mid, b.position.y + 26), "「%s」  %d / %d권" % [bk["name"], book_i + 1, _books.size()], Tk.LEATHER, 11, true, Color(0, 0, 0, 0))
	for i in range(_books.size()):
		var y := b.position.y + 6 + i * 14
		var opened := _unlocked(_books[i]["dungeons"][0])
		var col := Tk.RIBBON if i == book_i else (Color("8a7a5a") if opened else Color("4a4258"))
		draw_rect(Rect2(b.end.x + 4, y, 6, 12), col)


func _draw_sketch(kind: String, o: Vector2) -> void:
	var ink := Color(Tk.INK, 0.55)
	var faint := Color(Tk.INK, 0.3)
	match kind:
		"dune", "pyramid":
			draw_colored_polygon(PackedVector2Array([Vector2(o.x, o.y + 16), Vector2(o.x + 12, o.y + (-2 if kind == "pyramid" else 6)), Vector2(o.x + 24, o.y + 16)]), faint)
			draw_line(Vector2(o.x - 2, o.y + 16), Vector2(o.x + 26, o.y + 16), ink, 1.0)
		"hourglass", "clock":
			draw_circle(Vector2(o.x + 11, o.y + 6), 8, faint)
			draw_line(Vector2(o.x + 11, o.y + 6), Vector2(o.x + 11, o.y), ink, 1.0)
			draw_line(Vector2(o.x + 11, o.y + 6), Vector2(o.x + 15, o.y + 8), ink, 1.0)
		"wave", "shell", "coral":
			for k in range(3):
				draw_arc(Vector2(o.x + 4 + k * 8, o.y + 12), 4, PI, TAU, 8, ink, 1.0)
			if kind == "coral":
				draw_line(Vector2(o.x + 10, o.y + 12), Vector2(o.x + 10, o.y - 2), Color("b23a3a", 0.6), 2.0)
		"castle", "tower", "banner":
			draw_rect(Rect2(o.x + 4, o.y, 14, 16), faint)
			for k in range(3):
				draw_rect(Rect2(o.x + 4 + k * 5, o.y - 3, 3, 3), ink)
			if kind == "banner":
				draw_rect(Rect2(o.x + 20, o.y - 6, 6, 4), Color(Tk.RIBBON, 0.7))
		"star", "moon", "comet":
			draw_circle(Vector2(o.x + 12, o.y + 6), 5, Color(Tk.GOLD, 0.6))
			if kind == "comet":
				draw_line(Vector2(o.x + 12, o.y + 6), Vector2(o.x - 4, o.y + 14), Color(Tk.GOLD, 0.5), 2.0)
			for k in range(3):
				draw_rect(Rect2(o.x + k * 10, o.y - 4 + k * 3, 2, 2), ink)
		"archive":
			for k in range(5):
				draw_rect(Rect2(o.x + k * 5, o.y + (k % 2) * 2, 4, 16 - (k % 2) * 2), Color(Tk.GOLD, 0.45) if k == 2 else faint)
		"forest":
			for k in range(3):
				var x := o.x + k * 9.0
				draw_rect(Rect2(x + 3, o.y + 10, 1, 6), ink)
				draw_colored_polygon(PackedVector2Array([Vector2(x, o.y + 11), Vector2(x + 3.5, o.y + k % 2), Vector2(x + 7, o.y + 11)]), Color(Tk.INK, 0.35))
		"bell":
			draw_rect(Rect2(o.x + 6, o.y - 4, 10, 20), Color(Tk.INK, 0.3))
			draw_colored_polygon(PackedVector2Array([Vector2(o.x + 4, o.y - 4), Vector2(o.x + 11, o.y - 12), Vector2(o.x + 18, o.y - 4)]), ink)
			draw_rect(Rect2(o.x + 9, o.y + 1, 4, 4), ink)
		"lighthouse":
			draw_colored_polygon(PackedVector2Array([Vector2(o.x + 6, o.y + 16), Vector2(o.x + 9, o.y - 6), Vector2(o.x + 13, o.y - 6), Vector2(o.x + 16, o.y + 16)]), Color(Tk.INK, 0.3))
			draw_rect(Rect2(o.x + 8, o.y - 10, 6, 4), Color(Tk.GOLD, 0.8))
			for k in range(3):
				draw_rect(Rect2(o.x - 2 + k * 9, o.y + 18, 6, 1), ink)
