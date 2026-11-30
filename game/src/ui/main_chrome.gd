class_name MainChrome
extends RefCounted
## 메인 화면 공통 틀: 위쪽 인물 정보·재화, 아래쪽 메뉴 바. 메인(책 지도)과 열람실이 함께 쓴다.

const MENU := [
	["char", "캐릭터", "equip"], ["skill", "스킬", "skills"], ["job", "전직", "jobs"], ["challenge", "챌린지", "challenge"], ["practice", "연습실", "practice"], ["enhance", "강화", "enhance"], ["shop", "상점", "shop"],
	["pet", "펫", "pets"], ["mission", "미션", "missions"], ["star", "인물", "select"], ["page", "열람실", "lounge"], ["options", "옵션", "options"],
]


static func topbar(host: Control, router: Node) -> void:
	var sz := host.get_viewport_rect().size
	var bg := ColorRect.new()
	bg.color = Color(Tk.INK, 0.88)
	bg.position = Vector2.ZERO
	bg.size = Vector2(sz.x, 30)
	bg.mouse_filter = Control.MOUSE_FILTER_IGNORE
	host.add_child(bg)
	var line := ColorRect.new()
	line.color = Tk.GOLD.darkened(0.3)
	line.position = Vector2(0, 30)
	line.size = Vector2(sz.x, 1)
	host.add_child(line)
	var spd: Dictionary = DataDB.tables.get("sprites", {}).get(GameState.current_class, {})
	if spd.has("portrait") and ResourceLoader.exists(spd["portrait"]):
		var frame := Panel.new()
		frame.position = Vector2(4, 3)
		frame.size = Vector2(26, 26)
		frame.add_theme_stylebox_override("panel", UiKit.box(Color("3f2b4f"), Tk.GOLD.darkened(0.25), 0))
		host.add_child(frame)
		var at := AtlasTexture.new()
		at.atlas = load(spd["portrait"])
		at.region = Rect2(3, 1, 26, 26)
		var tr := TextureRect.new()
		tr.texture = at
		tr.position = Vector2(4, 3)
		tr.size = Vector2(26, 26)
		tr.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
		tr.mouse_filter = Control.MOUSE_FILTER_IGNORE
		host.add_child(tr)
	var cd := GameState.char_data()
	var col := VBoxContainer.new()
	col.position = Vector2(34, 1)
	col.add_theme_constant_override("separation", -2)
	host.add_child(col)
	col.add_child(UiKit.label("%s  Lv%d" % [Meta.class_title(GameState.current_class), cd["lv"]], Tk.PAPER, 12, true, true))
	var exp_row := HBoxContainer.new()
	exp_row.add_theme_constant_override("separation", 4)
	col.add_child(exp_row)
	exp_row.add_child(UiParts.bar(float(cd["exp"]), float(GameState.exp_to_next(int(cd["lv"]))), Tk.EXP, 70, 5))
	var sp := Meta.sp_left(GameState.current_class)
	if sp > 0:
		exp_row.add_child(UiKit.label("SP %d" % sp, Tk.GOLD, 10, true))
	var acc: Dictionary = GameState.data["account"]
	var cur := HBoxContainer.new()
	cur.add_theme_constant_override("separation", 8)
	cur.position = Vector2(sz.x - 200, 6)
	host.add_child(cur)
	for e in [["gold", "gold"], ["page", "pages"], ["potion", "potions"], ["revive", "revives"]]:
		cur.add_child(UiKit.currency(e[0], int(acc[e[1]])))


static func bottombar(host: Control, router: Node, here: String, action: Button = null) -> void:
	var sz := host.get_viewport_rect().size
	var bg := ColorRect.new()
	bg.color = Color(Tk.INK, 0.92)
	bg.position = Vector2(0, sz.y - 38)
	bg.size = Vector2(sz.x, 38)
	bg.mouse_filter = Control.MOUSE_FILTER_IGNORE
	host.add_child(bg)
	var line := ColorRect.new()
	line.color = Tk.GOLD.darkened(0.3)
	line.position = Vector2(0, sz.y - 39)
	line.size = Vector2(sz.x, 1)
	host.add_child(line)
	var bar := HBoxContainer.new()
	bar.add_theme_constant_override("separation", 0)
	bar.position = Vector2(4, sz.y - 36)
	host.add_child(bar)
	var mcount := Meta.claimable_count()
	for e in MENU:
		var target: String = e[2]
		if target == here:
			continue
		var badge := mcount if target == "missions" else (Meta.sp_left(GameState.current_class) if target == "skills" else 0)
		if target == "jobs" and Meta.any_job_ready(GameState.current_class):
			badge = 1
		if target == "challenge":
			badge = int(GameState.data["account"].get("tales_boxes", 0))
			if Meta.trial_can_enter(GameState.current_class) == "":
				badge += 1
		bar.add_child(UiKit.icon_button(e[0], e[1], func(): router.go(target), badge))
	if action:
		action.custom_minimum_size = Vector2(84, 28)
		action.position = Vector2(sz.x - 90, sz.y - 34)
		host.add_child(action)


## 메인에 들어올 때: 스토리 대화(처음/장 첫 클리어) → 없으면 출석 보상
static func on_enter(host: Control, router: Node) -> void:
	var dlg := DialogBox.show_once(host, "intro")
	if dlg != null:
		return
	for did in DataDB.tables["dungeons"]:
		var dd: Dictionary = DataDB.tables["dungeons"][did]
		if GameState.data["progress"]["cleared"].has(did + ":normal") and dd.has("dialogs"):
			if DialogBox.show_once(host, dd["dialogs"]["after_first_clear"]) != null:
				return
	_attendance(host, router)


static func _attendance(host: Control, router: Node) -> void:
	var at: Dictionary = GameState.data["progress"]["attend"]
	var today := Time.get_date_string_from_system()
	if at["last"] == today:
		return
	at["last"] = today
	at["count"] = int(at["count"]) + 1
	var acc: Dictionary = GameState.data["account"]
	var bonus := int(at["count"]) % 7 == 0
	acc["gold"] = int(acc["gold"]) + 100
	acc["pages"] = int(acc["pages"]) + 1
	if bonus:
		acc["revives"] = int(acc["revives"]) + 1
	GameState.save_game()
	Sfx.play("coin", 0.0)
	var p := UiKit.paper_panel()
	p.position = Vector2(host.get_viewport_rect().size.x / 2.0 - 100, 70)
	p.custom_minimum_size = Vector2(200, 0)
	host.add_child(p)
	var v := VBoxContainer.new()
	p.add_child(v)
	v.add_child(UiKit.label("출석 %d일째!" % int(at["count"]), Tk.LEATHER, 13, false, true))
	v.add_child(UiKit.label("골드 100 · 페이지 조각 1%s" % (" · 부활 책갈피 1" if bonus else ""), Tk.INK))
	v.add_child(UiKit.label("7일째마다 부활 책갈피를 더 받아요.", Color("5a4a3a"), 11))
	var ok := UiKit.button("받았어요", func(): p.queue_free(), true)
	v.add_child(ok)
	ok.grab_focus.call_deferred()
