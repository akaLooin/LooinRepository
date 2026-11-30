class_name MetaScreens
extends RefCounted
## 성장 화면: S02 등장인물, S12/S13 캐릭터·가방, S14 스킬, S15 강화, S16 상점, S17 펫, S18 미션.
## 모든 화면은 상태가 바뀌면 router.go(같은 화면, args) 로 다시 그린다.


static func _msg(box: Container, args: Dictionary) -> void:
	if args.get("msg", "") != "":
		var ok: bool = args.get("ok", true)
		box.add_child(UiKit.label(args["msg"], Tk.EXP if ok else Tk.DANGER, 12, true, true))


static func _wrap(l: Label, w: float) -> Label:
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.custom_minimum_size = Vector2(w, 0)
	return l


# ───────────────────────── S02 등장인물 선택 ─────────────────────────

## 등장인물 고르기 — 출시 순서대로 24칸 격자 + 오른쪽 상세 카드.
## 인물마다 개성이 달라 역할로 나누지 않는다. 빈 칸은 '합류 예정' 자리.
static func select(router: Node, args: Dictionary = {}) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var roster: Array = DataDB.tables.get("roster", {}).get("slots", [])
	var sel_no: int = int(args.get("sel", 0))
	if sel_no == 0:
		for r in roster:
			if String(r.get("cls", "")) == GameState.current_class:
				sel_no = int(r["no"])
	var sz: Vector2 = router.get_viewport().get_visible_rect().size
	# 머리: 뒤로 + 리본
	var bb := UiKit.button("", func(): router.go("town" if GameState.data["progress"].get("seen", {}).size() > 0 else "title"), false, "back")
	bb.position = Vector2(8, 6)
	s.add_child(bb)
	var joined := 0
	for r in roster:
		if String(r.get("cls", "")) != "":
			joined += 1
	var t := UiParts.ribbon_title("등장인물 · 합류 %d / %d" % [joined, roster.size()])
	t.position = Vector2(40, 6)
	t.size = Vector2(192, 20)
	s.add_child(t)
	# 격자 6×4 (출시 순서)
	var grid := GridContainer.new()
	grid.columns = 6
	grid.position = Vector2(10, 32)
	grid.add_theme_constant_override("h_separation", 3)
	grid.add_theme_constant_override("v_separation", 3)
	s.add_child(grid)
	var sel_row: Dictionary = {}
	var first: Button = null
	for r in roster:
		var no := int(r["no"])
		if no == sel_no:
			sel_row = r
		var cls: String = r.get("cls", "")
		var tex: Texture2D = _portrait_tex(cls) if cls != "" else null
		var tb := UiParts.icon_tile(tex, func(): router.go("select", {"sel": no}), no == sel_no, 34.0,
			Tk.GOLD.darkened(0.2) if cls != "" else Color("4a4258"), cls == "")
		tb.corner = ("Lv%d" % int(GameState.char_data(cls)["lv"])) if cls != "" else "%02d" % no
		if cls != "" and cls == GameState.current_class:
			tb.badge = "♥"
		grid.add_child(tb)
		if no == sel_no or first == null:
			first = tb
	if first:
		first.grab_focus.call_deferred()
	var hint := UiKit.label("합류한 순서대로 놓여요. 빈 칸은 앞으로 합류할 인물의 자리예요.", Tk.TEXT_DIM, 11)
	hint.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	hint.custom_minimum_size = Vector2(222, 0)
	hint.position = Vector2(10, 186)
	s.add_child(hint)
	# 상세 카드
	var card := UiKit.paper_panel()
	card.position = Vector2(244, 30)
	card.custom_minimum_size = Vector2(sz.x - 252, sz.y - 38)
	s.add_child(card)
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", 2)
	card.add_child(v)
	if sel_row.is_empty():
		v.add_child(UiKit.label("인물을 골라 주세요.", Tk.INK))
		return s
	var cls2: String = sel_row.get("cls", "")
	var head := HBoxContainer.new()
	head.add_theme_constant_override("separation", 6)
	v.add_child(head)
	head.add_child(UiParts.char_sprite(cls2 if cls2 != "" else "cls_silver", 1.75, 0, 0, cls2 == ""))
	var info := VBoxContainer.new()
	info.add_theme_constant_override("separation", 1)
	head.add_child(info)
	info.add_child(UiKit.label("No.%02d" % int(sel_row["no"]), Tk.LEATHER, 11))
	if cls2 != "":
		info.add_child(UiKit.label(String(Meta.class_title(cls2)), Tk.INK, 13, false, true))
		info.add_child(UiKit.label("「%s」 · Lv%d" % [sel_row.get("book", "?"), int(GameState.char_data(cls2)["lv"])], Tk.LEATHER, 11))
		var rw := HBoxContainer.new()
		rw.add_child(UiKit.label("난이도 ", Color("5a4a3a"), 11))
		var dfc := int(sel_row.get("difficulty", 1))
		rw.add_child(UiKit.label("★".repeat(dfc) + "☆".repeat(3 - dfc), Tk.GOLD.darkened(0.2), 11))
		info.add_child(rw)
		var tr := UiKit.label("개성: " + String(sel_row.get("trait", "")), Tk.DANGER.darkened(0.25), 11)
		tr.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		tr.custom_minimum_size = Vector2(sz.x - 372, 0)
		info.add_child(tr)
		var d := UiKit.label(String(sel_row.get("desc", "")), Tk.INK, 11)
		d.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		d.custom_minimum_size = Vector2(sz.x - 268, 0)
		v.add_child(d)
		var sp := Control.new()
		sp.size_flags_vertical = Control.SIZE_EXPAND_FILL
		v.add_child(sp)
		var cur := cls2 == GameState.current_class
		var go := UiKit.button("선택됨 — 책 지도로" if cur else "이 인물로 읽기", func():
			GameState.current_class = cls2
			GameState.save_game()
			router.go("town"), true, "map")
		go.custom_minimum_size = Vector2(0, 22)
		v.add_child(go)
	else:
		info.add_child(UiKit.label("???", Tk.INK, 13, false, true))
		info.add_child(UiKit.label("합류 예정", Tk.TEXT_DIM.darkened(0.3), 11))
		var d2 := UiKit.label("아직 비어 있는 책갈피예요. 인물 의뢰서가 도착하면 이 자리에 새 인물이 합류합니다.", Tk.INK, 11)
		d2.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		d2.custom_minimum_size = Vector2(sz.x - 268, 0)
		v.add_child(d2)
	return s


## 전직 — 1~4차 직업 카드 + 선택한 직업의 설명·조건·전직/교체 버튼
static func jobs(router: Node, args: Dictionary = {}) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var cls := GameState.current_class
	var js: Array = Meta.jobs(cls)
	var cur := Meta.job(cls)
	var sel: int = int(args.get("sel", 0))
	if sel == 0:
		sel = cur
		for j in range(2, js.size() + 1):
			if Meta.job_ready(cls, j):
				sel = j
	var sz: Vector2 = router.get_viewport().get_visible_rect().size
	var bb := UiKit.button("", func(): router.go("town"), false, "back")
	bb.position = Vector2(8, 6)
	s.add_child(bb)
	var t := UiParts.ribbon_title("전직 — %s" % String(DataDB.get_row("classes", cls)["name"]).split(" · ")[0])
	t.position = Vector2(40, 6)
	t.size = Vector2(170, 20)
	s.add_child(t)
	var msg: String = args.get("msg", "")
	if msg != "":
		var ml := UiKit.label(msg, Tk.GOLD, 12, true, true)
		ml.position = Vector2(220, 8)
		s.add_child(ml)
	# 직업 카드 4장
	var row := HBoxContainer.new()
	row.position = Vector2(8, 30)
	row.add_theme_constant_override("separation", 4)
	s.add_child(row)
	var cw := (sz.x - 16 - 12) / 4.0
	var sheet_tex: Texture2D = null
	var spd: Dictionary = DataDB.tables.get("sprites", {}).get(cls, {})
	if ResourceLoader.exists(spd.get("sheet", "")):
		sheet_tex = load(spd["sheet"])
	for j in range(1, js.size() + 1):
		var jd: Dictionary = js[j - 1]
		var soon: bool = jd.get("soon", false)
		var open := Meta.job_open(cls, j)
		var card := Button.new()
		card.custom_minimum_size = Vector2(cw, 128)
		card.focus_mode = Control.FOCUS_ALL
		var bgc := "panel_paper" if j == sel else "panel_dark"
		card.add_theme_stylebox_override("normal", UiKit.tbox(bgc, 6, 4))
		card.add_theme_stylebox_override("hover", UiKit.tbox(bgc, 6, 4))
		card.add_theme_stylebox_override("pressed", UiKit.tbox(bgc, 6, 4))
		card.add_theme_stylebox_override("disabled", UiKit.tbox(bgc, 6, 4))
		card.add_theme_stylebox_override("focus", UiKit.tbox("btn_focus", 4, 2, Color(0, 0, 0, 0), Tk.GOLD))
		var jj := j
		card.pressed.connect(func(): Sfx.play("click", 0.0))
		card.pressed.connect(func(): router.go("jobs", {"sel": jj}))
		row.add_child(card)
		var v := VBoxContainer.new()
		v.set_anchors_preset(Control.PRESET_FULL_RECT)
		v.mouse_filter = Control.MOUSE_FILTER_IGNORE
		v.alignment = BoxContainer.ALIGNMENT_CENTER
		v.add_theme_constant_override("separation", 0)
		card.add_child(v)
		var ink := Tk.INK if j == sel else Tk.PAPER
		var tl := UiKit.label("%d차" % j, Tk.LEATHER if j == sel else Tk.GOLD, 11)
		tl.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		tl.mouse_filter = Control.MOUSE_FILTER_IGNORE
		v.add_child(tl)
		var doll := CharDoll.new()
		doll.custom_minimum_size = Vector2(72, 72)
		doll.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
		doll.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
		doll.mouse_filter = Control.MOUSE_FILTER_IGNORE
		doll.sheet = sheet_tex
		if not soon:
			doll.layers = Look.layers_for(cls, {}, j)
		if soon or not open:
			doll.modulate = Color(0.05, 0.04, 0.09, 0.9) if soon else Color(0.55, 0.5, 0.6, 1)
		v.add_child(doll)
		var nl := UiKit.label("???" if soon else String(jd["name"]), ink, 13, false, true)
		nl.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		nl.mouse_filter = Control.MOUSE_FILTER_IGNORE
		v.add_child(nl)
		var state := "준비 중"
		var scol := Tk.TEXT_DIM
		if j == cur:
			state = "현재 직업"
			scol = Color("3f6a3a") if j == sel else Tk.EXP
		elif open:
			state = "바꿀 수 있음"
			scol = Tk.MP
		elif Meta.job_ready(cls, j):
			state = "전직 가능!"
			scol = Tk.DANGER
		elif not soon:
			state = "조건 미달"
		var sl := UiKit.label(state, scol, 11)
		sl.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		sl.mouse_filter = Control.MOUSE_FILTER_IGNORE
		v.add_child(sl)
		if j == sel:
			card.grab_focus.call_deferred()
	# 선택한 직업 설명
	var jd2: Dictionary = js[sel - 1]
	var panel := UiKit.paper_panel()
	panel.position = Vector2(8, 162)
	panel.custom_minimum_size = Vector2(sz.x - 16, sz.y - 168)
	s.add_child(panel)
	var h := HBoxContainer.new()
	h.add_theme_constant_override("separation", 10)
	panel.add_child(h)
	var lv := VBoxContainer.new()
	lv.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	lv.add_theme_constant_override("separation", 1)
	h.add_child(lv)
	if jd2.get("soon", false):
		lv.add_child(UiKit.label("%d차 「%s」" % [sel, jd2["name"]], Tk.INK, 13, false, true))
		lv.add_child(UiKit.label("다음 전직은 준비 중이에요. 이야기와 함께 열릴 예정입니다.", Color("5a4a3a"), 11))
		return s
	lv.add_child(UiKit.label("%d차 「%s」 · 무기: %s" % [sel, jd2["name"], jd2.get("weapon", "")], Tk.INK, 13, false, true))
	var dl := UiKit.label(String(jd2.get("desc", "")), Color("4a3a2a"), 11)
	dl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	dl.custom_minimum_size = Vector2(sz.x - 180, 0)
	lv.add_child(dl)
	lv.add_child(UiKit.label("연 직업은 가방에서 그 직업의 무기를 들면 바로 그 직업으로 싸워요. 스킬 트리·SP 는 직업마다 따로.", Color("5a4a3a"), 11))
	var rv := VBoxContainer.new()
	rv.custom_minimum_size = Vector2(130, 0)
	rv.add_theme_constant_override("separation", 2)
	h.add_child(rv)
	if sel > 1 and not Meta.job_open(cls, sel):
		rv.add_child(UiKit.label("전직 조건", Tk.LEATHER, 11))
		for c in Meta.job_conditions(cls, sel):
			rv.add_child(UiKit.label(("✓ " if c[1] else "· ") + String(c[0]), Color("3f6a3a") if c[1] else Tk.DANGER.darkened(0.2), 11))
	var btn_text := "현재 직업"
	if sel != cur:
		btn_text = "이 직업으로 바꾸기" if Meta.job_open(cls, sel) else "전직하기"
	var go := UiKit.button(btn_text, func():
		var err := Meta.change_job(cls, sel)
		if err == "":
			Sfx.play("fanfare", 0.0)
			GameState.save_game()
			router.go("jobs", {"sel": sel, "msg": "「%s」(으)로 전직했어요!" % jd2["name"] if btn_text == "전직하기" else "「%s」(으)로 바꿨어요" % jd2["name"]})
		else:
			router.go("jobs", {"sel": sel, "msg": err}), true, "star")
	go.disabled = sel == cur or not (Meta.job_open(cls, sel) or Meta.job_ready(cls, sel))
	go.custom_minimum_size = Vector2(0, 22)
	rv.add_child(go)
	return s


## 챌린지북 — 하루 한 번 「증명 시험」 → 테일즈 장비 상자 → 75레벨 테일즈(레전드) 장비
static func challenge(router: Node, args: Dictionary = {}) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var cls := GameState.current_class
	var sz: Vector2 = router.get_viewport().get_visible_rect().size
	var bb := UiKit.button("", func(): router.go("town"), false, "back")
	bb.position = Vector2(8, 6)
	s.add_child(bb)
	var t := UiParts.ribbon_title("챌린지북")
	t.position = Vector2(40, 6)
	t.size = Vector2(150, 20)
	s.add_child(t)
	var msg: String = args.get("msg", "")
	if msg != "":
		var ml := UiKit.label(msg, Tk.GOLD, 12, true, true)
		ml.position = Vector2(200, 8)
		s.add_child(ml)
	var w := (sz.x - 24) / 2.0
	# 왼쪽: 증명 시험
	var lp := UiKit.paper_panel()
	lp.position = Vector2(8, 30)
	lp.custom_minimum_size = Vector2(w, sz.y - 38)
	s.add_child(lp)
	var lv := VBoxContainer.new()
	lv.add_theme_constant_override("separation", 3)
	lp.add_child(lv)
	lv.add_child(UiKit.label("증명 시험 — 하루 한 번", Tk.INK, 13, false, true))
	var d1 := UiKit.label("이야기의 문지기들과 세 장의 수호자를 연달아 쓰러뜨려 테일즈의 자격을 증명하세요. 클리어하면 「테일즈 장비 상자」를 하나 얻어요.", Color("4a3a2a"), 11)
	d1.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	d1.custom_minimum_size = Vector2(w - 16, 0)
	lv.add_child(d1)
	lv.add_child(UiKit.label("입장: Lv%d 이상 · 매일 0시에 다시 열림" % Meta.TRIAL_LV, Tk.LEATHER, 11))
	var why := Meta.trial_can_enter(cls)
	var state := "오늘 도전 가능!" if why == "" else why
	lv.add_child(UiKit.label(state, Color("3f6a3a") if why == "" else Tk.DANGER.darkened(0.2), 12, false, true))
	var sp := Control.new()
	sp.size_flags_vertical = Control.SIZE_EXPAND_FILL
	lv.add_child(sp)
	var go := UiKit.button("증명 시험 도전", func(): router.go("room", { "dungeon": Meta.TRIAL_ID, "difficulty": "normal" }), true, "star")
	go.disabled = why != ""
	go.custom_minimum_size = Vector2(0, 22)
	lv.add_child(go)
	# 오른쪽: 테일즈 장비 상자
	var rp := UiKit.paper_panel()
	rp.position = Vector2(16 + w, 30)
	rp.custom_minimum_size = Vector2(w, sz.y - 38)
	s.add_child(rp)
	var rv := VBoxContainer.new()
	rv.add_theme_constant_override("separation", 3)
	rp.add_child(rv)
	var boxes := int(GameState.data["account"].get("tales_boxes", 0))
	rv.add_child(UiKit.label("테일즈 장비 상자 ×%d" % boxes, Color("c05a1a"), 13, false, true))
	var d2 := UiKit.label("열면 75레벨 「테일즈」 장비(레전드 등급, 추가 옵션 4개) 중 하나가 무작위로 나와요. 방어구 5종 + 지금 인물·직업의 테일즈 무기.", Color("4a3a2a"), 11)
	d2.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	d2.custom_minimum_size = Vector2(w - 16, 0)
	rv.add_child(d2)
	var got: String = args.get("got", "")
	if got != "":
		var it := Meta.find(got)
		if not it.is_empty():
			var gh := HBoxContainer.new()
			gh.add_theme_constant_override("separation", 6)
			rv.add_child(gh)
			gh.add_child(UiParts.item_tile(it, func(): router.go("equip", { "sel": got }), true, 34.0))
			var gv := VBoxContainer.new()
			gh.add_child(gv)
			gv.add_child(UiKit.label(Meta.item_label(it), UiParts.GRADE_COL["legend"].darkened(0.3), 12, false, true))
			var ot: PackedStringArray = []
			for o in it.get("opts", []):
				ot.append(Meta.opt_text(o))
			var ol := UiKit.label(" · ".join(ot), Color("5a4a3a"), 11)
			ol.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
			ol.custom_minimum_size = Vector2(w - 60, 0)
			gv.add_child(ol)
	var sp2 := Control.new()
	sp2.size_flags_vertical = Control.SIZE_EXPAND_FILL
	rv.add_child(sp2)
	var ob := UiKit.button("상자 열기", func():
		var uid := Meta.open_tales_box(cls)
		GameState.save_game()
		if uid != "":
			Sfx.play("fanfare", 0.0)
			router.go("challenge", { "got": uid, "msg": "테일즈 장비를 얻었어요!" })
		else:
			router.go("challenge", { "msg": "열 상자가 없어요" }), true, "bag")
	ob.disabled = boxes <= 0
	ob.custom_minimum_size = Vector2(0, 22)
	rv.add_child(ob)
	return s


## 연습실 — 인물·직업을 마음대로 골라 보고, 스킬 트리를 SP 무제한으로 찍어 보고, 허수아비에게 기술을 써 본다.
## 들어오면 세이브를 복사해 두고(GameState.begin_sandbox), 나가면 되돌린다. 여기서 바꾼 건 저장되지 않는다.
static func practice(router: Node, args: Dictionary = {}) -> MenuScreen:
	GameState.begin_sandbox()
	var s := MenuScreen.new()
	s.router = router
	var cls := GameState.current_class
	var sz: Vector2 = router.get_viewport().get_visible_rect().size
	var bb := UiKit.button("", func():
		GameState.end_sandbox()
		router.go("town"), false, "back")
	bb.position = Vector2(8, 6)
	s.add_child(bb)
	var t := UiParts.ribbon_title("연습실")
	t.position = Vector2(40, 6)
	t.size = Vector2(120, 20)
	s.add_child(t)
	var note := UiKit.label("여기서 바꾼 것은 저장되지 않아요", Tk.TEXT_DIM, 11)
	note.position = Vector2(168, 9)
	s.add_child(note)
	var msg: String = args.get("msg", "")
	if msg != "":
		var ml := UiKit.label(msg, Tk.GOLD, 11, true, true)
		ml.position = Vector2(sz.x - 200, 9)
		s.add_child(ml)
	# 왼쪽: 인물 · 직업 · 설정
	var lp := UiKit.panel()
	lp.position = Vector2(8, 30)
	lp.custom_minimum_size = Vector2(176, sz.y - 38)
	s.add_child(lp)
	var lv := VBoxContainer.new()
	lv.add_theme_constant_override("separation", 3)
	lp.add_child(lv)
	lv.add_child(UiKit.label("인물", Tk.GOLD, 11))
	var crow := HBoxContainer.new()
	crow.add_theme_constant_override("separation", 2)
	lv.add_child(crow)
	for r in DataDB.tables.get("roster", {}).get("slots", []):
		var c2: String = r.get("cls", "")
		if c2 == "":
			continue
		var cb := UiKit.button(String(DataDB.get_row("classes", c2)["name"]).split(" · ")[0], func():
			GameState.current_class = c2
			GameState.char_data(c2)
			router.go("practice"), c2 == cls)
		cb.custom_minimum_size = Vector2(0, 18)
		crow.add_child(cb)
	lv.add_child(UiKit.label("직업 (조건 없이 골라 보기)", Tk.GOLD, 11))
	var jrow := HBoxContainer.new()
	jrow.add_theme_constant_override("separation", 2)
	lv.add_child(jrow)
	var js: Array = Meta.jobs(cls)
	for j in range(1, js.size() + 1):
		var jj := j
		var soon: bool = js[j - 1].get("soon", false)
		var jb := UiKit.button("%d차" % j if soon else String(js[j - 1]["name"]), func():
			var w := Meta.change_job(cls, jj)
			router.go("practice", { "msg": w if w != "" else "「%s」(으)로 바꿨어요" % js[jj - 1]["name"] }), j == Meta.job(cls))
		jb.disabled = soon
		jb.custom_minimum_size = Vector2(0, 18)
		jrow.add_child(jb)
	lv.add_child(UiKit.button("스킬 트리 자유 편집", func(): router.go("skills", { "job": Meta.job(GameState.current_class) }), false, "skill"))
	var po: Dictionary = GameState.practice_opts
	lv.add_child(UiKit.button("무적: %s" % ("켬" if po["god"] else "끔"), func():
		po["god"] = not po["god"]
		router.go("practice")))
	lv.add_child(UiKit.button("MP 무한: %s" % ("켬" if po["inf_mp"] else "끔"), func():
		po["inf_mp"] = not po["inf_mp"]
		router.go("practice")))
	var sp := Control.new()
	sp.size_flags_vertical = Control.SIZE_EXPAND_FILL
	lv.add_child(sp)
	var go := UiKit.button("허수아비 마당에서 연습", func(): router.go("dungeon", { "dungeon": "dgn_practice" }), true, "star")
	go.custom_minimum_size = Vector2(0, 22)
	lv.add_child(go)
	go.grab_focus.call_deferred()
	# 오른쪽: 지금 직업의 기본 기술 커맨드 전부
	var rp := UiKit.paper_panel()
	rp.position = Vector2(sz.x - 8 - (sz.x - 200), 30)
	rp.custom_minimum_size = Vector2(sz.x - 200, sz.y - 38)
	s.add_child(rp)
	var scroll := ScrollContainer.new()
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	scroll.custom_minimum_size = Vector2(sz.x - 216, sz.y - 54)
	rp.add_child(scroll)
	var rv := VBoxContainer.new()
	rv.add_theme_constant_override("separation", 1)
	rv.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	scroll.add_child(rv)
	var j0 := Meta.job(cls)
	var head := HBoxContainer.new()
	head.add_theme_constant_override("separation", 6)
	rv.add_child(head)
	head.add_child(UiParts.char_sprite(cls, 1.0))
	var hv := VBoxContainer.new()
	head.add_child(hv)
	hv.add_child(UiKit.label("%s — 기술 커맨드" % Meta.class_title(cls), Tk.INK, 13, false, true))
	var sub := UiKit.label("무기: %s · V 「%s」 · 꾹 「%s」" % [js[j0 - 1].get("weapon", ""), Meta.class_row(cls).get("tech", {}).get("name", "-"), Meta.class_row(cls).get("hold", {}).get("name", "-")], Tk.LEATHER, 11)
	sub.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	sub.custom_minimum_size = Vector2(sz.x - 290, 0)
	hv.add_child(sub)
	for c in js[j0 - 1].get("commands", []):
		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 6)
		var k := UiKit.label(String(c[0]), Tk.RIBBON.darkened(0.2), 11, false, true)
		k.custom_minimum_size = Vector2(86, 0)
		row.add_child(k)
		var d := UiKit.label(String(c[1]), Tk.INK, 11)
		d.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		d.custom_minimum_size = Vector2(sz.x - 320, 0)
		row.add_child(d)
		rv.add_child(row)
	var lo := Meta.loadout(cls)
	var names: PackedStringArray = []
	for sid in lo:
		names.append(String(DataDB.get_row("skills", sid)["name"]))
	rv.add_child(UiKit.label("장착 필살기: " + " / ".join(names), Color("5a4a3a"), 11))
	return s


static func _portrait_tex(cls: String) -> Texture2D:
	var spd: Dictionary = DataDB.tables.get("sprites", {}).get(cls, {})
	if not spd.has("portrait") or not ResourceLoader.exists(spd["portrait"]):
		return null
	var at := AtlasTexture.new()
	at.atlas = load(spd["portrait"])
	at.region = Rect2(3, 1, 26, 26)
	return at


# ───────────────────────── S12/S13 캐릭터 · 가방 ─────────────────────────

static func equip(router: Node, args: Dictionary) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var cls := GameState.current_class
	var cd := GameState.char_data(cls)
	var filt: String = args.get("slot", "")
	var sel: String = args.get("sel", "")
	var re := func(extra: Dictionary): router.go("equip", extra)
	var cols := s.make_split("캐릭터 · 가방", "", func(): router.go("town"), 196)
	var left: VBoxContainer = cols[0]
	var right: VBoxContainer = cols[1]
	var st := GameState.stats()

	# 왼쪽: 장비 인형 (가운데 캐릭터, 양옆에 부위 칸)
	var name_l := UiKit.label("%s  Lv%d" % [Meta.class_title(cls), cd["lv"]], Tk.GOLD, 13, true, true)
	left.add_child(name_l)
	var doll := HBoxContainer.new()
	doll.add_theme_constant_override("separation", 4)
	doll.alignment = BoxContainer.ALIGNMENT_CENTER
	left.add_child(doll)
	var lcol := VBoxContainer.new()
	var rcol := VBoxContainer.new()
	for c in [lcol, rcol]:
		c.add_theme_constant_override("separation", 4)
		c.alignment = BoxContainer.ALIGNMENT_CENTER
	doll.add_child(lcol)
	var pic := UiParts.char_sprite(cls, 2.5)
	doll.add_child(pic)
	doll.add_child(rcol)
	for i in range(Meta.SLOTS.size()):
		var slot: String = Meta.SLOTS[i]
		var it := Meta.equipped(cls, slot)
		var tile: Button
		if it.is_empty():
			tile = UiParts.icon_tile(UiKit.tex("item_%s_common" % slot), func(): re.call({ "slot": slot }), filt == slot, 32.0, Color("4a4258"), true)
		else:
			var uid: String = it["uid"]
			tile = UiParts.item_tile(it, func(): re.call({ "slot": slot, "sel": uid }), filt == slot or sel == uid, 32.0)
		tile.tooltip_text = Meta.SLOT_NAMES[slot]
		(lcol if i < 3 else rcol).add_child(tile)
	# 능력치 표
	var stg := UiParts.grid(2, 2)
	left.add_child(stg)
	for pair in [["HP", str(st["hp"])], ["공격", str(st["atk"])], ["방어", str(st["def"])], ["치명", "%d%%" % int(st["crit"] * 100)]]:
		var l := UiKit.label("%s  %s" % pair, Tk.PAPER, 12)
		l.custom_minimum_size = Vector2(88, 0)
		stg.add_child(l)
	_msg(left, args)

	# 오른쪽: 필터 탭 + 가방 칸 + 선택 아이템 카드
	var tabs := HBoxContainer.new()
	tabs.add_theme_constant_override("separation", 2)
	right.add_child(tabs)
	for e in [["전체", ""], ["무기", "weapon"], ["머리", "helm"], ["상의", "top"], ["하의", "bottom"], ["장갑", "glove"], ["신발", "shoe"]]:
		var key: String = e[1]
		var tb := UiKit.button(e[0], func(): re.call({ "slot": key }), filt == key)
		tb.custom_minimum_size = Vector2(0, 16)
		tabs.add_child(tb)
	var g := UiParts.grid(7, 3)
	right.add_child(g)
	var count := 0
	for it in Meta.inv():
		var d := Meta.item_def(it["item"])
		if filt != "" and d["slot"] != filt:
			continue
		count += 1
		var uid: String = it["uid"]
		g.add_child(UiParts.item_tile(it, func(): re.call({ "slot": filt, "sel": uid }), uid == sel, 30.0))
	for i in range(maxi(0, 14 - count)):
		g.add_child(UiParts.icon_tile(null, func(): pass, false, 30.0, Color("3a3348"), true))
	var it_sel := Meta.find(sel)
	if not it_sel.is_empty():
		var card := UiKit.paper_panel()
		right.add_child(card)
		var cv := VBoxContainer.new()
		cv.add_theme_constant_override("separation", 1)
		card.add_child(cv)
		var d := Meta.item_def(it_sel["item"])
		var head := HBoxContainer.new()
		head.add_theme_constant_override("separation", 6)
		cv.add_child(head)
		head.add_child(UiParts.item_tile(it_sel, func(): pass, false, 34.0))
		var hv := VBoxContainer.new()
		hv.add_theme_constant_override("separation", 0)
		head.add_child(hv)
		hv.add_child(UiKit.label(Meta.item_label(it_sel), UiParts.GRADE_COL[Meta.item_grade(it_sel)].darkened(0.35), 13, false, true))
		hv.add_child(UiKit.label("%s · 착용 Lv%d · 판매 %dG" % [Meta.SLOT_NAMES[d["slot"]], d["lv"], Meta.sell_price(it_sel)], Color("5a4a3a"), 11))
		var ist := Meta.item_stats(it_sel)
		var base_only := it_sel.duplicate()
		base_only["opts"] = []
		cv.add_child(UiKit.label(Meta.stat_text(Meta.item_stats(base_only)), Tk.INK, 12))
		var ops: Array = it_sel.get("opts", [])
		if not ops.is_empty():
			var ot: PackedStringArray = []
			for o in ops:
				ot.append(Meta.opt_text(o))
			var ol := UiKit.label("추가 옵션: " + " · ".join(ot), UiParts.GRADE_COL[Meta.item_grade(it_sel)].darkened(0.45), 11)
			ol.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
			ol.custom_minimum_size = Vector2(220, 0)
			cv.add_child(ol)
		var owner := Meta.equipped_by(sel)
		if owner == "":
			var cur := Meta.equipped(cls, d["slot"])
			var old_st := Meta.item_stats(cur) if not cur.is_empty() else {}
			cv.add_child(UiKit.label("착용 시: " + UiParts.compare_text(ist, old_st), UiParts.compare_color(ist, old_st).darkened(0.35), 12, false, true))
		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 3)
		cv.add_child(row)
		if owner == cls:
			row.add_child(UiKit.button("해제", func():
				Meta.unequip(cls, d["slot"])
				GameState.save_game()
				re.call({ "slot": filt, "sel": sel })))
		else:
			row.add_child(UiKit.button("장착", func():
				var why := Meta.equip(cls, sel)
				GameState.save_game()
				Sfx.play("coin" if why == "" else "hurt", 0.0)
				re.call({ "slot": filt, "sel": sel, "msg": why if why != "" else "장착했습니다", "ok": why == "" }), true))
			row.add_child(UiKit.button("판매", func():
				var why := Meta.sell(sel)
				GameState.save_game()
				Sfx.play("coin", 0.0)
				re.call({ "slot": filt, "msg": why if why != "" else "판매했습니다", "ok": why == "" })))
		row.add_child(UiKit.button("강화하러", func(): router.go("enhance", { "sel": sel })))
	elif count == 0:
		right.add_child(UiKit.label("이 부위의 장비가 없어요. 던전에서 얻거나 매점에서 사세요.", Tk.TEXT_DIM))
	else:
		right.add_child(UiKit.label("칸을 누르면 자세히 볼 수 있어요. E = 착용 중", Tk.TEXT_DIM, 11))
	return s


# ───────────────────────── S14 스킬 트리 ─────────────────────────

static func skills(router: Node, args: Dictionary) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var cls := GameState.current_class
	# 직업마다 트리가 따로: 보고 있는 직업(vj)의 트리를 편집한다
	var vj: int = int(args.get("job", Meta.job(cls)))
	var tree_id: String = Meta.tree_id(cls, vj)
	var tree: Dictionary = DataDB.get_row("skill_tree", tree_id)
	var nodes: Dictionary = tree["nodes"]
	var tab: String = args.get("tab", "mp")
	var sel: String = args.get("sel", "")
	if sel == "" or nodes.get(sel, {}).get("tab", "") != tab:
		for sid in nodes:
			if nodes[sid]["tab"] == tab:
				sel = sid
				break
	var go := func(extra: Dictionary):
		var a2 := { "tab": tab, "sel": sel, "job": vj }
		a2.merge(extra, true)
		router.go("skills", a2)
	var title := "스킬 트리 — 연습 (SP 무제한)" if GameState.sandbox else "스킬 트리"
	var cols := s.make_split(title, "", func(): router.go("practice" if GameState.sandbox else "town"), 236)
	var left: VBoxContainer = cols[0]
	var right: VBoxContainer = cols[1]
	# 직업 트리 고르기 (연 직업만, 연습실에서는 전부)
	var jrow := HBoxContainer.new()
	jrow.add_theme_constant_override("separation", 2)
	var js: Array = Meta.jobs(cls)
	var shown := 0
	for j in range(1, js.size() + 1):
		if js[j - 1].get("soon", false) or not (Meta.job_open(cls, j) or GameState.sandbox):
			continue
		var jj := j
		var jb := UiKit.button("%d차 %s%s" % [j, js[j - 1]["name"], " ★" if j == Meta.job(cls) else ""], func(): router.go("skills", { "job": jj }), j == vj)
		jb.custom_minimum_size = Vector2(0, 16)
		jrow.add_child(jb)
		shown += 1
	if shown > 1:
		left.add_child(jrow)
	# 탭 (많으면 두 줄)
	var tabs := HFlowContainer.new()
	tabs.add_theme_constant_override("h_separation", 2)
	tabs.add_theme_constant_override("v_separation", 2)
	left.add_child(tabs)
	for tb in tree["tabs"]:
		var key: String = tb[0]
		var learned := 0
		for sid in nodes:
			if nodes[sid]["tab"] == key and Meta.skill_lv(cls, sid) > 0:
				learned += 1
		var b := UiKit.button("%s %d" % [tb[1], learned], func(): router.go("skills", { "tab": key, "job": vj }), key == tab)
		b.custom_minimum_size = Vector2(0, 16)
		tabs.add_child(b)
	# 트리 그림
	var canvas := SkillTreeCanvas.new()
	canvas.cls = cls
	canvas.tab = tab
	canvas.nodes = nodes
	canvas.columns = tree.get("tab_cols", {}).get(tab, [])
	var max_row := 0
	for sid in nodes:
		if nodes[sid]["tab"] == tab:
			max_row = maxi(max_row, int(nodes[sid]["pos"][1]))
	canvas.custom_minimum_size = Vector2(220, maxf(196.0, canvas.node_pos([0, max_row]).y + 26.0))
	# 줄이 많으면 위아래로 밀어서 본다
	var scroll := ScrollContainer.new()
	scroll.custom_minimum_size = Vector2(228, 158 if shown > 1 else 176)
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	left.add_child(scroll)
	scroll.add_child(canvas)
	var lo := Meta.loadout(cls, vj)
	for sid in nodes:
		var n: Dictionary = nodes[sid]
		if n["tab"] != tab:
			continue
		var lv := Meta.skill_lv(cls, sid)
		var frame: Color = Tk.MP if n["kind"] == "active" else (Tk.RIBBON if n["kind"] == "combo" else Tk.GOLD)
		var tile := UiParts.icon_tile(UiKit.tex("skill_" + sid), func(): go.call({ "sel": sid }), sid == sel, 36.0,
			frame, lv == 0 and Meta.can_learn(cls, sid, vj) != "")
		tile.pips = lv
		tile.pips_max = int(n["max"])
		if n["kind"] == "active" and lo.has(sid):
			tile.badge = "E"
		tile.position = canvas.node_pos(n["pos"]) - Vector2(18, 18)
		canvas.add_child(tile)
		if sid == sel:
			scroll.ensure_control_visible.call_deferred(tile)

	# 오른쪽 위: SP + 필살기 장착 칸
	var top := HBoxContainer.new()
	top.add_theme_constant_override("separation", 4)
	right.add_child(top)
	top.add_child(UiKit.label("남은 SP", Tk.TEXT_DIM))
	top.add_child(UiKit.label("%d" % Meta.sp_left(cls, vj), Tk.GOLD, 16, true, true))
	top.add_child(UiKit.label("/ %d" % Meta.sp_total(cls), Tk.TEXT_DIM))
	var sp := Control.new()
	sp.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	top.add_child(sp)
	top.add_child(UiKit.label("장착", Tk.TEXT_DIM, 11))
	for i in range(3):
		var sid: String = lo[i]
		var t := UiParts.icon_tile(UiKit.tex("skill_" + sid), func(): router.go("skills", { "tab": "mp", "sel": sid, "job": vj }), false, 26.0,
			Color("b8323f"), Meta.skill_lv(cls, sid) == 0)
		t.corner = str(i + 1)
		top.add_child(t)
	# 선택한 노드 카드
	var n: Dictionary = nodes.get(sel, {})
	if not n.is_empty():
		var card := UiKit.paper_panel()
		right.add_child(card)
		var cv := VBoxContainer.new()
		cv.add_theme_constant_override("separation", 2)
		card.add_child(cv)
		var head := HBoxContainer.new()
		head.add_theme_constant_override("separation", 6)
		cv.add_child(head)
		var lv := Meta.skill_lv(cls, sel)
		var frame: Color = Tk.MP if n["kind"] == "active" else (Tk.RIBBON if n["kind"] == "combo" else Tk.GOLD)
		head.add_child(UiParts.icon_tile(UiKit.tex("skill_" + sel), func(): pass, false, 38.0, frame))
		var hv := VBoxContainer.new()
		hv.add_theme_constant_override("separation", 0)
		head.add_child(hv)
		hv.add_child(UiKit.label(n["name"], Tk.INK, 15, false, true))
		var kind_txt := ""
		match n["kind"]:
			"active":
				kind_txt = "필살기 · MP %d칸" % int(DataDB.get_row("skills", sel)["mp_cost"])
			"combo":
				kind_txt = "검술 동작"
			_:
				kind_txt = "패시브"
		hv.add_child(UiKit.label("%s · Lv %d / %d · SP %d" % [kind_txt, lv, n["max"], int(n.get("cost", 1))], Tk.LEATHER, 11))
		cv.add_child(_wrap(UiKit.label(n["desc"], Tk.INK, 12), 210))
		if n["kind"] == "active" and int(n["max"]) > 1:
			cv.add_child(UiKit.label("레벨당 피해 +12%%  (지금 +%d%%)" % (12 * maxi(0, lv - 1)), Color("5a4a3a"), 11))
		var why := Meta.can_learn(cls, sel, vj)
		var pre_names: PackedStringArray = []
		for x in n["pre"]:
			pre_names.append(nodes[x]["name"])
		var req := "Lv%d" % int(n["req_lv"])
		if not pre_names.is_empty():
			req += " · " + ", ".join(pre_names)
		cv.add_child(UiKit.label("조건: %s — %s" % [req, "배울 수 있어요" if why == "" else why], Color("3f6a3a") if why == "" else Tk.RIBBON.darkened(0.2), 11))
		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 4)
		cv.add_child(row)
		var b := UiKit.button("배우기" if lv == 0 else "레벨 올리기", func():
			var w := Meta.learn(cls, sel, vj)
			GameState.save_game()
			Sfx.play("skill" if w == "" else "hurt", 0.0)
			go.call({ "msg": w if w != "" else "%s Lv%d" % [n["name"], Meta.skill_lv(cls, sel)], "ok": w == "" }), true)
		b.disabled = why != ""
		row.add_child(b)
		if n["kind"] == "active":
			var tier := int(DataDB.get_row("skills", sel)["tier"])
			var on: bool = lo[tier - 1] == sel
			var eb := UiKit.button("장착됨 (MP %d칸)" % tier if on else "MP %d칸에 장착" % tier, func():
				var w := Meta.equip_skill(cls, sel)
				GameState.save_game()
				Sfx.play("coin" if w == "" else "hurt", 0.0)
				go.call({ "msg": w if w != "" else "MP %d칸에 「%s」 장착" % [tier, n["name"]], "ok": w == "" }))
			eb.disabled = on or lv == 0
			row.add_child(eb)
	_msg(right, args)
	var bottom := HBoxContainer.new()
	bottom.add_theme_constant_override("separation", 4)
	right.add_child(bottom)
	bottom.add_child(UiKit.button("이 트리 초기화", func():
		Meta.reset_skills(cls, vj)
		GameState.save_game()
		router.go("skills", { "tab": tab, "job": vj, "msg": "SP를 모두 돌려받았어요" })))
	if GameState.sandbox:
		bottom.add_child(UiKit.button("전부 최대로", func():
			for sid2 in nodes:
				GameState.char_data(cls)["skills"][sid2] = int(nodes[sid2]["max"])
			router.go("skills", { "tab": tab, "job": vj, "msg": "연습: 모든 노드를 최대로 배웠어요" })))
	var learned_n := 0
	for sid3 in nodes:
		if Meta.skill_lv(cls, sid3) > 0:
			learned_n += 1
	bottom.add_child(UiKit.label("배운 노드 %d / %d" % [learned_n, nodes.size()], Tk.TEXT_DIM, 11))
	return s


# ───────────────────────── S15 강화 — 제본실 ─────────────────────────

static func enhance(router: Node, args: Dictionary) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var sel: String = args.get("sel", "")
	var cols := s.make_split("강화 — 제본실", "", func(): router.go("town"), 220)
	var left: VBoxContainer = cols[0]
	var right: VBoxContainer = cols[1]
	var forge := ForgeView.new()
	forge.clip_contents = true
	forge.custom_minimum_size = Vector2(204, 96)
	left.add_child(forge)
	var it := Meta.find(sel)
	forge.item = it
	forge.result = args.get("result", "")
	if it.is_empty():
		left.add_child(_wrap(UiKit.label("오른쪽 가방에서 강화할 장비를 고르세요.\n강화 1단계마다 능력치 +%d%%. 실패해도 강화 수치는 떨어지지 않아요." % int(Meta.ENH_BONUS * 100), Tk.TEXT_DIM, 11), 200))
	else:
		left.add_child(UiKit.label(Meta.item_label(it), UiParts.GRADE_COL[Meta.item_grade(it)], 13, true, true))
		if int(it["enh"]) >= Meta.ENH_MAX:
			left.add_child(UiKit.label("최대 강화(+%d)에 도달했어요!" % Meta.ENH_MAX, Tk.GOLD, 12, true))
		else:
			var c := Meta.enhance_cost(it)
			var nxt := it.duplicate()
			nxt["enh"] = int(it["enh"]) + 1
			left.add_child(UiKit.label("+%d → +%d   %s" % [it["enh"], nxt["enh"], UiParts.compare_text(Meta.item_stats(nxt), Meta.item_stats(it))], Tk.EXP, 12))
			var rate_row := HBoxContainer.new()
			rate_row.add_theme_constant_override("separation", 4)
			left.add_child(rate_row)
			rate_row.add_child(UiKit.label("성공 %d%%" % int(float(c["rate"]) * 100), Tk.PAPER, 12))
			rate_row.add_child(UiParts.bar(float(c["rate"]), 1.0, Tk.EXP if float(c["rate"]) >= 0.7 else Tk.GOLD, 110, 8))
			var cost := HBoxContainer.new()
			cost.add_theme_constant_override("separation", 8)
			left.add_child(cost)
			var acc: Dictionary = GameState.data["account"]
			var g := UiKit.currency("gold", int(c["gold"]))
			var p := UiKit.currency("page", int(c["pages"]))
			if int(acc["gold"]) < int(c["gold"]):
				(g.get_child(1) as Label).add_theme_color_override("font_color", Tk.DANGER)
			if int(acc["pages"]) < int(c["pages"]):
				(p.get_child(1) as Label).add_theme_color_override("font_color", Tk.DANGER)
			cost.add_child(UiKit.label("필요", Tk.TEXT_DIM, 11))
			cost.add_child(g)
			cost.add_child(p)
			var b := UiKit.button("두드린다!", func():
				if forge.busy:
					return
				var rng := RandomNumberGenerator.new()
				rng.randomize()
				var r := Meta.try_enhance(sel, rng)
				GameState.save_game()
				if r != "success" and r != "fail":
					router.go("enhance", { "sel": sel, "msg": r, "ok": false })
					return
				forge.play(r, func(): router.go("enhance", { "sel": sel, "result": r,
					"msg": "성공! +%d 이 되었어요" % int(Meta.find(sel)["enh"]) if r == "success" else "실패… 재료만 사라졌어요", "ok": r == "success" })), true)
			b.custom_minimum_size = Vector2(0, 24)
			left.add_child(b)
	_msg(left, args)
	right.add_child(UiKit.label("가방", Tk.GOLD, 12, true, true))
	var grid := UiParts.grid(6, 3)
	right.add_child(grid)
	for i in Meta.inv():
		var uid: String = i["uid"]
		grid.add_child(UiParts.item_tile(i, func(): router.go("enhance", { "sel": uid }), uid == sel, 30.0))
	return s


# ───────────────────────── S16 상점 — 열람실 매점 ─────────────────────────

const SHOP_LINES := [
	"어서 오게, 단장! 오늘도 좋은 물건이 들어왔지.",
	"포션은 넉넉히 챙겨 가게. 책 속은 늘 위험하니까.",
	"쓰지 않는 장비는 내가 사 주지. 값은 후하게 쳐줌세.",
	"페이지 조각은 제본대에서 쓸모가 많다네.",
]


static func shop(router: Node, args: Dictionary) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var tab: String = args.get("tab", "buy")
	var sel := int(args.get("sel", -1))
	var sel_uid: String = args.get("uid", "")
	var cols := s.make_split("열람실 매점", "", func(): router.go("town"), 150)
	var left: VBoxContainer = cols[0]
	var right: VBoxContainer = cols[1]
	# 왼쪽: 매점 주인 (오리지널 NPC: 두더지 제본사 「모루」)
	var keeper := Shopkeeper.new()
	keeper.custom_minimum_size = Vector2(134, 80)
	left.add_child(keeper)
	var bubble := UiKit.paper_panel()
	left.add_child(bubble)
	bubble.add_child(_wrap(UiKit.label(args.get("msg", SHOP_LINES[randi() % SHOP_LINES.size()]), Tk.INK, 11), 124))
	var acc: Dictionary = GameState.data["account"]
	var have := HBoxContainer.new()
	have.add_theme_constant_override("separation", 6)
	left.add_child(have)
	have.add_child(UiKit.currency("potion", int(acc["potions"])))
	have.add_child(UiKit.currency("revive", int(acc["revives"])))
	# 오른쪽: 탭 + 칸
	var tabs := HBoxContainer.new()
	tabs.add_theme_constant_override("separation", 3)
	right.add_child(tabs)
	tabs.add_child(UiKit.button("사기", func(): router.go("shop", { "tab": "buy" }), tab == "buy"))
	tabs.add_child(UiKit.button("팔기", func(): router.go("shop", { "tab": "sell" }), tab == "sell"))
	var g := UiParts.grid(6, 3)
	right.add_child(g)
	if tab == "buy":
		for i in range(Meta.SHOP.size()):
			var e: Dictionary = Meta.SHOP[i]
			var idx := i
			var tile: Button
			if e["kind"] == "item":
				tile = UiParts.item_tile({ "item": e["item"], "enh": 0 }, func(): router.go("shop", { "tab": "buy", "sel": idx }), i == sel, 32.0)
			else:
				tile = UiParts.icon_tile(UiKit.icon(e["kind"]), func(): router.go("shop", { "tab": "buy", "sel": idx }), i == sel, 32.0, Tk.GOLD)
			tile.corner = "%dG" % Meta.shop_price(e)
			g.add_child(tile)
		if sel >= 0:
			var e: Dictionary = Meta.SHOP[sel]
			var card := UiKit.paper_panel()
			right.add_child(card)
			var cv := VBoxContainer.new()
			card.add_child(cv)
			cv.add_child(UiKit.label(Meta.shop_name(e), Tk.INK, 13, false, true))
			if e["kind"] == "item":
				var ist := Meta.item_stats({ "item": e["item"], "enh": 0 })
				var cur := Meta.equipped(GameState.current_class, Meta.item_def(e["item"])["slot"])
				cv.add_child(UiKit.label(Meta.stat_text(ist), Tk.INK, 12))
				cv.add_child(UiKit.label("착용 시: " + UiParts.compare_text(ist, Meta.item_stats(cur) if not cur.is_empty() else {}), Color("5a4a3a"), 11))
			else:
				cv.add_child(UiKit.label({ "potion": "전투 중 HP 30% 회복", "revive": "쓰러졌을 때 그 자리에서 부활", "page": "강화 재료" }.get(e["kind"], ""), Color("5a4a3a"), 12))
			var price := Meta.shop_price(e)
			var b := UiKit.button("%dG에 사기" % price, func():
				var why := Meta.buy(e)
				GameState.save_game()
				Sfx.play("coin" if why == "" else "hurt", 0.0)
				router.go("shop", { "tab": "buy", "sel": sel, "msg": "고맙네! 잘 쓰게." if why == "" else "음… " + why }), true)
			b.disabled = int(acc["gold"]) < price
			cv.add_child(b)
	else:
		var n := 0
		for it in Meta.inv():
			if Meta.equipped_by(it["uid"]) != "":
				continue
			n += 1
			var uid: String = it["uid"]
			var tile := UiParts.item_tile(it, func(): router.go("shop", { "tab": "sell", "uid": uid }), uid == sel_uid, 32.0)
			tile.corner = "%dG" % Meta.sell_price(it)
			g.add_child(tile)
		if n == 0:
			right.add_child(UiKit.label("팔 수 있는 장비가 없어요 (착용 중인 장비는 팔 수 없어요).", Tk.TEXT_DIM, 11))
		var it_sel := Meta.find(sel_uid)
		if not it_sel.is_empty():
			var b := UiKit.button("%s — %dG에 팔기" % [Meta.item_label(it_sel), Meta.sell_price(it_sel)], func():
				var why := Meta.sell(sel_uid)
				GameState.save_game()
				Sfx.play("coin", 0.0)
				router.go("shop", { "tab": "sell", "msg": "좋은 물건이군, 잘 받았네!" if why == "" else why }), true)
			right.add_child(b)
	return s


# ───────────────────────── S17 펫 ─────────────────────────

static func pets(router: Node, args: Dictionary) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var cls := GameState.current_class
	var cur: String = GameState.char_data(cls)["pet"]
	var owned: Array = GameState.data["account"]["pets"]
	var sel: String = args.get("sel", cur if cur != "" else (owned[0] if not owned.is_empty() else ""))
	var cols := s.make_split("펫 — 동행 바구니", "", func(): router.go("town"), 200)
	var left: VBoxContainer = cols[0]
	var right: VBoxContainer = cols[1]
	var view := PetView.new()
	view.clip_contents = true
	view.pet_id = sel
	view.custom_minimum_size = Vector2(184, 110)
	left.add_child(view)
	if sel != "":
		var p: Dictionary = DataDB.get_row("pets", sel)
		left.add_child(UiKit.label(p["name"] + ("  · 동행 중" if sel == cur else ""), Tk.GOLD, 14, true, true))
		left.add_child(_wrap(UiKit.label(p["desc"], Tk.PAPER, 12), 184))
		left.add_child(UiKit.label("자동 공격: %.1f초마다 종잇조각 (공격력의 %d%%)" % [float(p["interval"]) / 60.0, int(float(p["mul"]) * 100)], Tk.TEXT_DIM, 11))
		left.add_child(UiKit.button("동행 해제" if sel == cur else "동행시키기", func():
			Meta.equip_pet(cls, "" if sel == cur else sel)
			GameState.save_game()
			Sfx.play("coin", 0.0)
			router.go("pets", { "sel": sel }), sel != cur))
	else:
		left.add_child(_wrap(UiKit.label("아직 함께하는 펫이 없어요.\n「얼룩진 동화책」 1장을 처음 정화하면 만날 수 있어요.", Tk.TEXT_DIM, 12), 184))
	_msg(left, args)
	right.add_child(UiKit.label("모은 펫 %d / 4" % owned.size(), Tk.GOLD, 12, true, true))
	var g := UiParts.grid(4, 4)
	right.add_child(g)
	for pid in DataDB.tables["pets"]:
		var has: bool = owned.has(pid)
		var t := UiParts.icon_tile(UiKit.icon("pet"), func(): router.go("pets", { "sel": pid }), pid == sel, 40.0, Tk.EXP if has else Color("4a4258"), not has)
		if pid == cur:
			t.badge = "E"
		g.add_child(t)
	for i in range(maxi(0, 4 - DataDB.tables["pets"].size())):
		var t := UiParts.icon_tile(UiKit.icon("lock"), func(): pass, false, 40.0, Color("3a3348"), true)
		g.add_child(t)
	right.add_child(UiKit.label("다른 책에서 새 펫을 만날 수 있어요.", Tk.TEXT_DIM, 11))
	return s


# ───────────────────────── S18 미션 — 열람 일지 ─────────────────────────

static func missions(router: Node, args: Dictionary) -> MenuScreen:
	var s := MenuScreen.new()
	s.router = router
	var root := MarginContainer.new()
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	for side in ["left", "right", "top", "bottom"]:
		root.add_theme_constant_override("margin_" + side, 6)
	s.add_child(root)
	var col := VBoxContainer.new()
	col.add_theme_constant_override("separation", 4)
	root.add_child(col)
	var head := HBoxContainer.new()
	col.add_child(head)
	head.add_child(UiKit.button("", func(): router.go("town"), false, "back"))
	var rt := UiParts.ribbon_title("열람 일지 — 미션")
	rt.custom_minimum_size = Vector2(150, 20)
	head.add_child(rt)
	var sp := Control.new()
	sp.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	head.add_child(sp)
	head.add_child(UiKit.label("받을 보상 %d개" % Meta.claimable_count(), Tk.GOLD, 12, true, true))
	var page := UiKit.paper_panel()
	page.size_flags_vertical = Control.SIZE_EXPAND_FILL
	col.add_child(page)
	var scroll := ScrollContainer.new()
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	page.add_child(scroll)
	var list := VBoxContainer.new()
	list.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	list.add_theme_constant_override("separation", 4)
	scroll.add_child(list)
	_msg(list, args)
	# 받을 수 있는 것 → 진행 중 → 완료 순
	var ids: Array = DataDB.tables["missions"].keys()
	var order := { "done": 0, "open": 1, "claimed": 2 }
	ids.sort_custom(func(a, b): return order[Meta.mission_state(a)] < order[Meta.mission_state(b)])
	for mid in ids:
		var m: Dictionary = DataDB.tables["missions"][mid]
		var st := Meta.mission_state(mid)
		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 6)
		list.add_child(row)
		var stamp := MissionStamp.new()
		stamp.state = st
		stamp.custom_minimum_size = Vector2(22, 22)
		row.add_child(stamp)
		var info := VBoxContainer.new()
		info.add_theme_constant_override("separation", 0)
		info.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		row.add_child(info)
		info.add_child(UiKit.label(m["name"], Tk.INK if st != "claimed" else Color("8a7a6a"), 13, false, true))
		var sub := HBoxContainer.new()
		sub.add_theme_constant_override("separation", 6)
		info.add_child(sub)
		sub.add_child(UiKit.label(m["desc"], Color("5a4a3a"), 11))
		var pr := Meta.mission_progress(mid)
		sub.add_child(UiParts.bar(float(pr[0]), float(pr[1]), Color("3f6a3a"), 60, 6))
		sub.add_child(UiKit.label("%d/%d" % pr, Color("5a4a3a"), 10))
		var rw := HBoxContainer.new()
		rw.add_theme_constant_override("separation", 4)
		row.add_child(rw)
		var r: Dictionary = m["reward"]
		for k in r:
			var cur := UiKit.currency({ "gold": "gold", "pages": "page", "potions": "potion", "revives": "revive" }.get(k, "star"), int(r[k]))
			(cur.get_child(1) as Label).add_theme_color_override("font_color", Tk.INK)
			rw.add_child(cur)
		var b := UiKit.button({ "open": "진행 중", "done": "받기!", "claimed": "완료" }[st], func():
			var why := Meta.claim_mission(mid)
			GameState.save_game()
			Sfx.play("fanfare" if why == "" else "hurt", 0.0)
			router.go("missions", { "msg": why if why != "" else "「%s」 보상을 받았어요" % m["name"], "ok": why == "" }), st == "done")
		b.custom_minimum_size = Vector2(52, 20)
		b.disabled = st != "done"
		row.add_child(b)
	return s
