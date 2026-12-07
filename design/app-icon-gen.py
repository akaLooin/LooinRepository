import sys
GREEN='#00FF7F'
# (kind, attrs) kind: fill / stroke ; group = (translate, rotate, items)
SHEET='M37,29h28a6,6 0 0 1 6,6v38a6,6 0 0 1 -6,6h-28a6,6 0 0 1 -6,-6v-38a6,6 0 0 1 6,-6z'
SHADOW='M37,31.5h28a6,6 0 0 1 6,6v38a6,6 0 0 1 -6,6h-28a6,6 0 0 1 -6,-6v-38a6,6 0 0 1 6,-6z'
LINES='M38,41H64M38,49H64M38,57H57'
INK='M38,67q3,-4 6,0t6,0'
PEN=[('fill','M10,-5H35a3,3 0 0 1 3,3v4a3,3 0 0 1 -3,3H10z','#1A1A1A'),
     ('fill','M10,-5h4v10h-4z',GREEN),
     ('fill','M0,0L10,-5V5Z','#C9CFCB'),
     ('fill','M0,0L3.6,-1.8V1.8Z','#111111')]
PEN_POS=(51,67,-45)
def color_fg():
    return [('fill',SHADOW,'#00C865'),('fill',SHEET,'#FFFFFF'),('stroke',LINES,'#D5DBD6',3.2),('stroke',INK,'#111111',3),('group',PEN_POS,PEN)]
def mono():
    k='#000000'
    return [('stroke',SHEET,k,3.4),('stroke',LINES,k,3.2),('stroke',INK,k,3),('group',PEN_POS,[(a,b,k) for a,b,_ in PEN[:1]]+[('fill','M0,0L10,-5V5Z',k)])]
def svg_items(items):
    out=[]
    for it in items:
        if it[0]=='fill': out.append(f'<path d="{it[1]}" fill="{it[2]}"/>')
        elif it[0]=='stroke': out.append(f'<path d="{it[1]}" fill="none" stroke="{it[2]}" stroke-width="{it[3]}" stroke-linecap="round" stroke-linejoin="round"/>')
        else:
            x,y,r=it[1]; out.append(f'<g transform="translate({x},{y}) rotate({r})">'+''.join(svg_items(it[2]))+'</g>')
    return out
def vd_items(items,ind='    '):
    out=[]
    for it in items:
        if it[0]=='fill': out.append(f'{ind}<path android:fillColor="{it[2]}" android:pathData="{it[1]}" />')
        elif it[0]=='stroke': out.append(f'{ind}<path android:strokeColor="{it[2]}" android:strokeWidth="{it[3]}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{it[1]}" />')
        else:
            x,y,r=it[1]; out.append(f'{ind}<group android:translateX="{x}" android:translateY="{y}" android:rotation="{r}">'); out+=vd_items(it[2],ind+'    '); out.append(f'{ind}</group>')
    return out
def vd(items):
    return '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="108dp" android:height="108dp"\n    android:viewportWidth="108" android:viewportHeight="108">\n'+'\n'.join(vd_items(items))+'\n</vector>\n'
res=sys.argv[1]
open(res+'/drawable/ic_launcher_fg.xml','w').write('<!-- 페네노트 아이콘: 노트 위에서 글씨를 쓰는 펜. 108dp 캔버스, 가운데 66dp 안에 그린다. -->\n'+vd(color_fg()))
open(res+'/drawable/ic_launcher_mono.xml','w').write('<!-- 테마 아이콘(Android 13+)용 한 가지 색 버전 -->\n'+vd(mono()))
# 미리보기
def full(items,bg=True): return (f'<rect width="108" height="108" fill="{GREEN}"/>' if bg else '')+''.join(svg_items(items))
shapes={'circle':'<circle cx="54" cy="54" r="36"/>','squircle':'<rect x="18" y="18" width="72" height="72" rx="20"/>','square':'<rect x="18" y="18" width="72" height="72" rx="8"/>'}
cells=[]
for name,clip in shapes.items():
    cells.append(f'<svg viewBox="18 18 72 72" width="220" height="220"><defs><clipPath id="c{name}">{clip}</clipPath></defs><g clip-path="url(#c{name})">{full(color_fg())}</g></svg>')
mono_cell=f'<svg viewBox="18 18 72 72" width="220" height="220"><defs><clipPath id="cm"><circle cx="54" cy="54" r="36"/></clipPath></defs><g clip-path="url(#cm)"><rect width="108" height="108" fill="#E3F2E8"/><g style="opacity:1" fill="#1B5E3A">{"".join(svg_items(mono())).replace("#000000","#1B5E3A")}</g></g></svg>'
small=f'<svg viewBox="18 18 72 72" width="48" height="48"><defs><clipPath id="s"><circle cx="54" cy="54" r="36"/></clipPath></defs><g clip-path="url(#s)">{full(color_fg())}</g></svg>'
big=f'<svg viewBox="0 0 108 108" width="440" height="440">{full(color_fg())}<circle cx="54" cy="54" r="33" fill="none" stroke="#ff3366" stroke-dasharray="2 2" stroke-width="0.4"/></svg>'
html=f'''<html><body style="margin:0;background:#F7F7F5;font-family:sans-serif;padding:28px;width:1000px">
<div style="display:flex;gap:28px;align-items:flex-end">{''.join(f'<div style="text-align:center">{c}<div style="color:#5f5f5f;margin-top:8px">{n}</div></div>' for c,n in zip(cells+[mono_cell],['원형','둥근 사각','사각','테마 아이콘']))}</div>
<div style="display:flex;gap:36px;margin-top:36px;align-items:center"><div>{big}<div style="color:#5f5f5f">전체 캔버스 (점선 = 잘리지 않는 안전 영역)</div></div>
<div style="background:#2a2a2a;padding:24px;border-radius:16px;text-align:center">{small}<div style="color:#fff;font-size:12px;margin-top:6px">페네노트</div></div></div>
</body></html>'''
open('preview.html','w').write(html)
