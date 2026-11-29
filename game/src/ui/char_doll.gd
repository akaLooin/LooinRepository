class_name CharDoll
extends Control
## 인물 한 프레임 + 착용 장비 레이어를 겹쳐 그리는 칸 (장비 인형·등장인물·열람실).

var sheet: Texture2D
var layers: Array = []
var region := Rect2(0, 0, 48, 48)
var anim_frames := 0      # 0 이면 정지, 아니면 첫 줄 프레임을 돌린다
var _t := 0


func _process(_d: float) -> void:
	if anim_frames > 0:
		_t += 1
		region.position.x = ((_t / 15) % anim_frames) * region.size.x
		queue_redraw()


func _draw() -> void:
	if sheet == null:
		return
	var s := floorf(minf(size.x / region.size.x, size.y / region.size.y) * 4.0) / 4.0
	s = maxf(s, 0.25)
	var dsz := region.size * s
	var r := Rect2((size - dsz) / 2.0, dsz)
	draw_texture_rect_region(sheet, r, region)
	for t in layers:
		draw_texture_rect_region(t, r, region)
