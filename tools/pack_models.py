"""Pack the CC0 monster and player models used by the game into game/models.js.

Each source .gltf (Quaternius "Ultimate Monsters", CC0) carries every animation of its pack.
The species models (one look per dimension and role, plus bosses) come from the same pack.
This keeps only the clips the game plays, drops the unused binary data, and writes the result as
JavaScript (window.MODELS) so the page and the Android app can load it with a plain <script> tag.

usage: python3 tools/pack_models.py <folder with the source .gltf files>
"""
import base64, io, json, sys
from pathlib import Path

# game kind -> (source file, {role: clip name})
PICK = {
    'moss':  ('GreenSpikyBlob', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Bite_Front', 'hit': 'HitRecieve', 'death': 'Death'}),
    'fluff': ('Mushnub', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Bite_Front', 'hit': 'HitRecieve', 'death': 'Death'}),
    'wing':  ('Armabee', {'idle': 'Flying_Idle', 'move': 'Fast_Flying', 'attack': 'Headbutt', 'hit': 'HitReact', 'death': 'Death'}),
    'shell': ('Yeti', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death'}),
    'boss':  ('Mushnub_Evolved', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Bite_Front', 'hit': 'HitRecieve', 'death': 'Death', 'slam': 'Jump'}),
    # one look per species and dimension (same pack); flyers play their flying clips, the rest walk
    'pink':   ('PinkBlob', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Bite_Front', 'hit': 'HitRecieve', 'death': 'Death'}),
    'frog':   ('Frog', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death'}),
    'cact':   ('Cactoro', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Bite_Front', 'hit': 'HitRecieve', 'death': 'Death'}),
    'dino':   ('Dino', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death'}),
    'bunny':  ('Bunny', {'idle': 'Idle', 'move': 'Run', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death'}),
    'monk':   ('Monkroose', {'idle': 'Idle', 'move': 'Walk', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death'}),
    'squid':  ('Squidle', {'idle': 'Flying_Idle', 'move': 'Fast_Flying', 'attack': 'Headbutt', 'hit': 'HitReact', 'death': 'Death'}),
    'whirl':  ('Hywirl', {'idle': 'Flying_Idle', 'move': 'Fast_Flying', 'attack': 'Headbutt', 'hit': 'HitReact', 'death': 'Death'}),
    'glub':   ('Glub', {'idle': 'Flying_Idle', 'move': 'Fast_Flying', 'attack': 'Headbutt', 'hit': 'HitReact', 'death': 'Death'}),
    'golem':  ('Goleling', {'idle': 'Flying_Idle', 'move': 'Fast_Flying', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death'}),
    'golem2': ('Goleling_Evolved', {'idle': 'Flying_Idle', 'move': 'Fast_Flying', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death'}),
    # guardians of the second and third dimensions
    'alpa':   ('Alpaking', {'idle': 'Flying_Idle', 'move': 'Fast_Flying', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death', 'slam': 'Headbutt'}),
    'dragon': ('Dragon', {'idle': 'Flying_Idle', 'move': 'Fast_Flying', 'attack': 'Punch', 'hit': 'HitReact', 'death': 'Death', 'slam': 'Headbutt'}),
    # player characters (Quaternius "RPG Characters", CC0). Both share one rig, so the heroine plays the
    # hero's clips and gets a copy of his sword instead of her bow.
    'hero_m': ('Warrior', {'idle': 'Idle_Weapon', 'move': 'Run_Weapon', 'walk': 'Walk', 'attack': 'Sword_Attack', 'attack2': 'Sword_Attack2',
                           'hit': 'RecieveHit', 'death': 'Death', 'roll': 'Roll',
                           'pickup': 'PickUp', 'punch': 'Punch'}),   # pose sources for the jump and throw
    'hero_f': ('Ranger', {}),
    'npc':    ('Rogue', {}),   # the guide; borrows the hero's clips too
}
DROP = {'Ranger_Bow', 'Rogue_Dagger'}   # nodes whose mesh is left out


def shrink(data: bytes, img: dict) -> bytes:
    """Large textures are cut to 512 px JPEG: on a phone screen the characters are never bigger than that."""
    if len(data) < 60000: return data
    from PIL import Image
    im = Image.open(io.BytesIO(data)).convert('RGB')
    if max(im.size) > 512: im = im.resize((512, 512 * im.size[1] // im.size[0]), Image.LANCZOS)
    buf = io.BytesIO(); im.save(buf, 'JPEG', quality=88); img['mimeType'] = 'image/jpeg'
    return buf.getvalue()


def pack(src: Path, keep: set) -> dict:
    g = json.loads(src.read_text())
    blob = base64.b64decode(g['buffers'][0]['uri'].split(',', 1)[1])
    g['animations'] = [a for a in g.get('animations', []) if a['name'] in keep]
    for n in g['nodes']:
        if n.get('name') in DROP: n.pop('mesh', None)
    # keep only meshes some node still shows
    mesh_used = sorted({n['mesh'] for n in g['nodes'] if 'mesh' in n})
    mmap = {o: i for i, o in enumerate(mesh_used)}
    g['meshes'] = [g['meshes'][i] for i in mesh_used]
    for n in g['nodes']:
        if 'mesh' in n: n['mesh'] = mmap[n['mesh']]
    # every accessor still referenced
    used = set()
    for m in g['meshes']:
        for p in m['primitives']:
            used.update(p['attributes'].values())
            if 'indices' in p: used.add(p['indices'])
            for t in p.get('targets', []): used.update(t.values())
    for s in g.get('skins', []):
        if 'inverseBindMatrices' in s: used.add(s['inverseBindMatrices'])
    for a in g['animations']:
        for s in a['samplers']: used.update((s['input'], s['output']))
    views = {g['accessors'][i]['bufferView'] for i in used if 'bufferView' in g['accessors'][i]}
    # images still used by a material
    tex_used = set()
    for m in g.get('materials', []):
        for k in ('pbrMetallicRoughness',):
            t = m.get(k, {}).get('baseColorTexture')
            if t: tex_used.add(g['textures'][t['index']]['source'])
    views.update(img['bufferView'] for i, img in enumerate(g.get('images', [])) if 'bufferView' in img and i in tex_used)
    # rebuild the buffer with only those views, and renumber everything
    out, vmap, new_views = bytearray(), {}, []
    img_views = {img['bufferView']: img for img in g.get('images', []) if 'bufferView' in img}
    for i in sorted(views):
        v = dict(g['bufferViews'][i]); data = blob[v.get('byteOffset', 0): v.get('byteOffset', 0) + v['byteLength']]
        if i in img_views: data = shrink(data, img_views[i]); v['byteLength'] = len(data)
        while len(out) % 4: out.append(0)
        v['byteOffset'] = len(out); v['buffer'] = 0; out += data
        vmap[i] = len(new_views); new_views.append(v)
    amap, new_acc = {}, []
    for i in sorted(used):
        a = dict(g['accessors'][i])
        if 'bufferView' in a: a['bufferView'] = vmap[a['bufferView']]
        amap[i] = len(new_acc); new_acc.append(a)
    for m in g['meshes']:
        for p in m['primitives']:
            p['attributes'] = {k: amap[v] for k, v in p['attributes'].items()}
            if 'indices' in p: p['indices'] = amap[p['indices']]
            p['targets'] = [{k: amap[v] for k, v in t.items()} for t in p.get('targets', [])] or None
            if p['targets'] is None: del p['targets']
    for s in g.get('skins', []):
        if 'inverseBindMatrices' in s: s['inverseBindMatrices'] = amap[s['inverseBindMatrices']]
    for a in g['animations']:
        for s in a['samplers']: s['input'] = amap[s['input']]; s['output'] = amap[s['output']]
    for img in g.get('images', []):
        if 'bufferView' in img: img['bufferView'] = vmap.get(img['bufferView'], 0)
    g['accessors'], g['bufferViews'] = new_acc, new_views
    g['buffers'] = [{'byteLength': len(out), 'uri': 'data:application/octet-stream;base64,' + base64.b64encode(bytes(out)).decode()}]
    g.pop('extras', None)
    return g


def main():
    src = Path(sys.argv[1])
    models = {}
    for kind, (name, roles) in PICK.items():
        g = pack(src / (name + '.gltf'), set(roles.values()))
        models[kind] = {'source': name, 'roles': roles, 'gltf': g}
        print(f'{kind:6} {name:16} {len(json.dumps(g)) // 1024:5} KB')
    out = Path(__file__).resolve().parent.parent / 'game' / 'models.js'
    out.write_text('// Models by Quaternius (CC0 1.0, https://quaternius.com): "Ultimate Monsters" and "RPG Characters". Generated by tools/pack_models.py.\n'
                   'window.MODELS = ' + json.dumps(models, separators=(',', ':')) + ';\n')
    print(out, out.stat().st_size // 1024, 'KB')


if __name__ == '__main__':
    main()
