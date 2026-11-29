shader_type canvas_item;
// 장비 외형: 시트의 지정 색(src)을 장비 색(dst)으로 바꿔 칠한다. 픽셀 아트라 정확한 색 비교면 충분하다.
uniform int n = 0;
uniform vec4 src[16];
uniform vec4 dst[16];

void fragment() {
	// COLOR 는 이미 (텍스처 × modulate). 원래 텍스처 색으로 비교하고, 바뀐 칸만 modulate 비율을 유지해 칠한다.
	vec4 c = texture(TEXTURE, UV);
	for (int i = 0; i < 16; i++) {
		if (i >= n) {
			break;
		}
		if (distance(c.rgb, src[i].rgb) < 0.02) {
			COLOR.rgb = dst[i].rgb * (COLOR.rgb / max(c.rgb, vec3(0.004)));
			break;
		}
	}
}
