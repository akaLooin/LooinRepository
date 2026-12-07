import { ITEMS, MONSTERS } from './data';
import { Rng } from './rng';
import { Tile, type ItemKind, type Level, type MonsterKind, type Pos } from './types';

export const MAP_W = 48;
export const MAP_H = 32;

export interface Room {
  x: number;
  y: number;
  w: number;
  h: number;
}

export const idx = (lv: { w: number }, x: number, y: number) => y * lv.w + x;

export function inBounds(lv: Level, x: number, y: number): boolean {
  return x >= 0 && y >= 0 && x < lv.w && y < lv.h;
}

export function tileAt(lv: Level, x: number, y: number): Tile {
  return inBounds(lv, x, y) ? lv.tiles[idx(lv, x, y)] : Tile.Rock;
}

/** 걸어 들어갈 수 있는 칸인가(괴물·물건은 따로 본다) */
export function walkable(t: Tile): boolean {
  return t === Tile.Floor || t === Tile.Corridor || t === Tile.Door || t === Tile.Stairs || t === Tile.Trap || t === Tile.Water;
}

/** 시야를 가리는 칸인가 */
export function opaque(t: Tile): boolean {
  return t === Tile.Wall || t === Tile.Rock;
}

const center = (r: Room): Pos => ({ x: r.x + Math.floor(r.w / 2), y: r.y + Math.floor(r.h / 2) });

function overlaps(a: Room, b: Room): boolean {
  // 벽 바깥에 바위가 한 칸 이상 남도록 띄운다(벽 두 겹이 붙으면 문이 두 칸 연달아 생긴다)
  return a.x - 3 < b.x + b.w && a.x + a.w + 3 > b.x && a.y - 3 < b.y + b.h && a.y + a.h + 3 > b.y;
}

export interface Generated {
  level: Level;
  start: Pos;
  rooms: Room[];
}

/** 방과 복도로 이루어진 한 층을 만든다. 방 테두리는 벽, 복도가 벽을 뚫는 곳은 문. */
export function generateLevel(rng: Rng, depth: number, nextId: () => number): Generated {
  const w = MAP_W;
  const h = MAP_H;
  const level: Level = {
    w,
    h,
    depth,
    tiles: new Array(w * h).fill(Tile.Rock),
    seen: new Array(w * h).fill(false),
    hiddenTraps: [],
    monsters: [],
    items: []
  };
  const set = (x: number, y: number, t: Tile) => {
    level.tiles[idx(level, x, y)] = t;
  };

  // 1) 방 배치: 바깥 둘레(벽 포함)가 서로 겹치지 않게
  const rooms: Room[] = [];
  for (let tries = 0; tries < 300 && rooms.length < 10; tries++) {
    const rw = rng.int(5, 11);
    const rh = rng.int(4, 7);
    const r: Room = { x: rng.int(1, w - rw - 2), y: rng.int(1, h - rh - 2), w: rw, h: rh };
    if (rooms.some((o) => overlaps(r, o))) continue;
    rooms.push(r);
  }
  rooms.sort((a, b) => a.x - b.x);
  for (const r of rooms) {
    for (let y = r.y - 1; y <= r.y + r.h; y++)
      for (let x = r.x - 1; x <= r.x + r.w; x++) {
        const edge = y === r.y - 1 || y === r.y + r.h || x === r.x - 1 || x === r.x + r.w;
        set(x, y, edge ? Tile.Wall : Tile.Floor);
      }
  }

  // 2) 복도: 이웃한 방끼리 ㄱ자로 잇고, 몇 개는 고리로 한 번 더 잇는다
  const dig = (x: number, y: number) => {
    const t = tileAt(level, x, y);
    if (t === Tile.Rock) set(x, y, Tile.Corridor);
    else if (t === Tile.Wall) {
      // 모서리 벽은 문으로 만들지 않는다: 위아래나 좌우 중 한쪽이 방 안이어야 문
      const vert = walkable(tileAt(level, x, y - 1)) || walkable(tileAt(level, x, y + 1));
      const horz = walkable(tileAt(level, x - 1, y)) || walkable(tileAt(level, x + 1, y));
      set(x, y, vert || horz ? Tile.Door : Tile.Corridor);
    }
  };
  const connect = (a: Room, b: Room) => {
    const p = center(a);
    const q = center(b);
    let x = p.x;
    let y = p.y;
    const horizFirst = rng.chance(0.5);
    const stepX = () => {
      while (x !== q.x) {
        x += Math.sign(q.x - x);
        dig(x, y);
      }
    };
    const stepY = () => {
      while (y !== q.y) {
        y += Math.sign(q.y - y);
        dig(x, y);
      }
    };
    if (horizFirst) {
      stepX();
      stepY();
    } else {
      stepY();
      stepX();
    }
  };
  for (let i = 1; i < rooms.length; i++) connect(rooms[i - 1], rooms[i]);
  for (let i = 0; i < 2 && rooms.length > 3; i++) connect(rng.pick(rooms), rng.pick(rooms));
  fixDoors(level);

  // 3) 물웅덩이, 계단, 함정
  // 갈증 때문에 층마다 물웅덩이가 적어도 하나는 있어야 한다
  let pools = 0;
  rooms.forEach((r, i) => {
    const must = pools === 0 && i === rooms.length - 2;
    if (r.w >= 6 && r.h >= 4 && (must || rng.chance(0.25))) {
      const px = r.x + rng.int(1, r.w - 4);
      const py = r.y + rng.int(1, r.h - 3);
      const pw = rng.int(2, 3);
      for (let y = py; y < py + 2; y++) for (let x = px; x < px + pw; x++) set(x, y, Tile.Water);
      pools++;
    }
  });
  if (pools === 0) {
    const r = rooms.slice(1).sort((a, b) => b.w * b.h - a.w * a.h)[0] ?? rooms[0];
    set(r.x + 1, r.y + 1, Tile.Water);
    set(r.x + 2, r.y + 1, Tile.Water);
  }
  const startRoom = rooms[0];
  const stairsRoom = rooms[rooms.length - 1];
  const start = center(startRoom);
  set(start.x, start.y, Tile.Floor);
  const sp = center(stairsRoom);
  set(sp.x, sp.y, Tile.Stairs);

  const freeFloor = (room: Room): Pos | null => {
    for (let k = 0; k < 30; k++) {
      const x = rng.int(room.x, room.x + room.w - 1);
      const y = rng.int(room.y, room.y + room.h - 1);
      if (tileAt(level, x, y) !== Tile.Floor) continue;
      if (x === start.x && y === start.y) continue;
      if (level.monsters.some((m) => m.x === x && m.y === y)) continue;
      if (level.items.some((it) => it.x === x && it.y === y)) continue;
      return { x, y };
    }
    return null;
  };

  const trapCount = Math.min(1 + Math.floor(depth / 2), 6);
  for (let i = 0; i < trapCount; i++) {
    const p = freeFloor(rng.pick(rooms.slice(1)));
    if (p) level.hiddenTraps.push(idx(level, p.x, p.y));
  }

  // 4) 괴물: 첫 방은 비워 둔다
  const mCount = 3 + depth + rng.int(0, 2);
  for (let i = 0; i < mCount; i++) {
    const p = freeFloor(rng.pick(rooms.slice(1)));
    if (!p) continue;
    const kind = pickMonster(rng, depth);
    const def = MONSTERS[kind];
    const hp = def.hp + Math.floor(depth / 3);
    level.monsters.push({ id: nextId(), kind, x: p.x, y: p.y, hp, maxHp: hp, awake: rng.chance(0.2), stunnedUntil: 0 });
  }

  // 5) 물건
  const iCount = 5 + rng.int(0, 3);
  for (let i = 0; i < iCount; i++) {
    const p = freeFloor(rng.pick(rooms));
    if (!p) continue;
    const kind = pickItem(rng, depth);
    const qty = kind === 'gold' ? rng.int(5, 15) * depth + rng.int(0, 9) : 1;
    level.items.push({ x: p.x, y: p.y, item: { kind, qty } });
  }

  return { level, start, rooms };
}

/** 복도가 벽을 따라 지나가며 생긴 이상한 문을 정리: 양쪽이 막힌 문만 남긴다 */
function fixDoors(level: Level) {
  for (let y = 0; y < level.h; y++)
    for (let x = 0; x < level.w; x++) {
      if (tileAt(level, x, y) !== Tile.Door) continue;
      const wallsLR = opaque(tileAt(level, x - 1, y)) && opaque(tileAt(level, x + 1, y));
      const wallsUD = opaque(tileAt(level, x, y - 1)) && opaque(tileAt(level, x, y + 1));
      if (!wallsLR && !wallsUD) level.tiles[idx(level, x, y)] = Tile.Floor;
      // 문 바로 옆이 또 문이면 뒤쪽 것은 복도로
      else if (tileAt(level, x - 1, y) === Tile.Door || tileAt(level, x, y - 1) === Tile.Door) level.tiles[idx(level, x, y)] = Tile.Corridor;
    }
}

function weighted<T extends string>(rng: Rng, entries: [T, number][]): T {
  const total = entries.reduce((s, [, w]) => s + w, 0);
  let r = rng.next() * total;
  for (const [k, w] of entries) {
    r -= w;
    if (r < 0) return k;
  }
  return entries[entries.length - 1][0];
}

export function pickMonster(rng: Rng, depth: number): MonsterKind {
  const list = (Object.keys(MONSTERS) as MonsterKind[])
    .filter((k) => MONSTERS[k].minDepth <= depth && MONSTERS[k].maxDepth >= depth)
    .map((k) => [k, MONSTERS[k].weight] as [MonsterKind, number]);
  return weighted(rng, list);
}

export function pickItem(rng: Rng, depth: number): ItemKind {
  const list = (Object.keys(ITEMS) as ItemKind[])
    .filter((k) => ITEMS[k].minDepth <= depth)
    .map((k) => [k, ITEMS[k].weight] as [ItemKind, number]);
  return weighted(rng, list);
}
