class_name DangerLayer
extends Node2D
## 보스 공격 예고 영역을 바닥·공간에 빨갛게 깜빡이며 그린다 (캐릭터 뒤쪽 레이어).

var run: Node
var _t := 0


func _process(_d: float) -> void:
	_t += 1
	queue_redraw()


func _draw() -> void:
	var b: Boss = run.boss()
	if b == null:
		return
	var zones: Array = b.danger_zones()
	if zones.is_empty():
		return
	var k := 0.45 + 0.35 * sin(_t * 0.5)
	for z in zones:
		if z.has("rect"):
			var r: Rect2 = z["rect"]
			draw_rect(r, Color(1.0, 0.15, 0.2, 0.18 + 0.15 * k))
			draw_rect(r, Color(1.0, 0.3, 0.3, 0.6 + 0.3 * k), false, 1.5)
			for x in range(int(r.position.x) + 6, int(r.end.x) - 4, 14):
				draw_line(Vector2(x, r.end.y - 1), Vector2(x + 6, r.end.y - 7), Color(1, 0.4, 0.4, 0.5 * k), 1.0)
		elif z.has("circle"):
			var c: Vector2 = z["circle"]
			var rr: float = z["r"]
			draw_circle(c, rr, Color(1.0, 0.15, 0.2, 0.12 + 0.1 * k))
			draw_arc(c, rr, 0, TAU, 48, Color(1.0, 0.3, 0.3, 0.6 + 0.3 * k), 1.5)
