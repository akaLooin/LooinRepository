import { describe, expect, it } from 'vitest';
import { MONSTERS } from './data';
import { computeFov } from './fov';
import { Game, newGame } from './game';
import { generateLevel, idx, tileAt, walkable } from './map';
import { findPath } from './path';
import { Rng } from './rng';
import { Tile } from './types';
import { defaultMeta, settleRun } from './save';

const hero = { name: '테스트', level: 1, xp: 0 };

describe('던전 생성', () => {
  it('어느 씨앗에서든 시작 칸에서 계단까지 걸어갈 수 있다', () => {
    for (let seed = 1; seed <= 200; seed++) {
      let id = 1;
      const g = generateLevel(new Rng(seed), 1 + (seed % 9), () => id++);
      const lv = g.level;
      const stairs = lv.tiles.indexOf(Tile.Stairs);
      expect(stairs).toBeGreaterThanOrEqual(0);
      const path = findPath(lv, g.start, { x: stairs % lv.w, y: Math.floor(stairs / lv.w) });
      expect(path, `seed ${seed}`).not.toBeNull();
      expect(lv.tiles.includes(Tile.Water), `seed ${seed} 물웅덩이`).toBe(true);
    }
  });

  it('괴물과 물건은 걸을 수 있는 칸에만 놓인다', () => {
    let id = 1;
    const { level } = generateLevel(new Rng(7), 5, () => id++);
    for (const m of level.monsters) expect(walkable(tileAt(level, m.x, m.y))).toBe(true);
    for (const it of level.items) expect(walkable(tileAt(level, it.x, it.y))).toBe(true);
  });

  it('같은 씨앗이면 같은 층이 나온다', () => {
    const a = generateLevel(new Rng(42), 3, () => 1).level.tiles.join('');
    const b = generateLevel(new Rng(42), 3, () => 1).level.tiles.join('');
    expect(a).toBe(b);
  });
});

describe('시야', () => {
  it('벽 너머는 보이지 않는다', () => {
    // 가운데 세로 벽으로 나뉜 작은 방: 왼쪽에 서면 오른쪽은 안 보여야 한다
    const rows = ['#########', '#...#...#', '#...#...#', '#...#...#', '#########'];
    const w = rows[0].length;
    const h = rows.length;
    const tiles = rows.join('').split('').map((c) => (c === '#' ? Tile.Wall : Tile.Floor));
    const level = { w, h, depth: 1, tiles, seen: tiles.map(() => false), hiddenTraps: [], monsters: [], items: [] };
    const vis = computeFov(level, 2, 2, 8);
    expect(vis.has(idx(level, 3, 2))).toBe(true);
    expect(vis.has(idx(level, 4, 2))).toBe(true);
    expect(vis.has(idx(level, 6, 2))).toBe(false);
    expect(vis.has(idx(level, 7, 1))).toBe(false);
  });
});

describe('턴 진행', () => {
  it('움직이면 턴이 1 흐르고 허기가 준다', () => {
    const s = newGame(11, hero);
    const g = new Game(s);
    const before = s.player.hunger;
    g.wait();
    expect(s.turn).toBe(1);
    expect(s.player.hunger).toBe(before - 1);
  });

  it('옆의 괴물을 때려 쓰러뜨리면 경험치와 처치 수가 오른다', () => {
    const s = newGame(5, hero);
    const g = new Game(s);
    const p = s.player;
    // 시작 칸 바로 오른쪽에 약한 쥐를 놓는다
    const spot = [
      [1, 0],
      [-1, 0],
      [0, 1],
      [0, -1]
    ].find(([dx, dy]) => walkable(tileAt(s.level, p.x + dx, p.y + dy)))!;
    s.level.monsters = [{ id: 999, kind: 'rat', x: p.x + spot[0], y: p.y + spot[1], hp: 1, maxHp: 4, awake: true, stunnedUntil: 0 }];
    for (let i = 0; i < 10 && s.level.monsters.length; i++) g.move(spot[0], spot[1]);
    expect(s.level.monsters.length).toBe(0);
    expect(s.stats.kills).toBe(1);
    expect(s.stats.xpGained).toBe(MONSTERS.rat.xp);
  });

  it('체력이 0이 되면 쓰러지고 기록이 남는다', () => {
    const s = newGame(9, hero);
    const g = new Game(s);
    s.player.hp = 1;
    s.player.hunger = 0;
    for (let i = 0; i < 10 && !s.dead; i++) g.wait();
    expect(s.dead?.cause).toBe('굶주림');
    const meta = defaultMeta();
    s.player.gold = 101;
    const rec = settleRun(meta, s);
    expect(rec.goldKept).toBe(50);
    expect(meta.bank).toBe(50);
    expect(meta.runs[0].no).toBe(1);
  });

  it('치유 물약을 마시면 체력이 오르고 하나가 줄어든다', () => {
    const s = newGame(13, hero);
    const g = new Game(s);
    s.player.hp = 5;
    const i = s.player.inv.findIndex((it) => it.kind === 'potionHeal');
    g.useItem(i);
    expect(s.player.hp).toBeGreaterThan(5);
    expect(s.player.inv.find((it) => it.kind === 'potionHeal')?.qty).toBe(1);
  });

  it('저장한 상태를 다시 불러와도 같은 결과가 나온다', () => {
    const s = newGame(21, hero);
    const copy = JSON.parse(JSON.stringify(s));
    const a = new Game(s);
    const b = new Game(copy);
    for (let i = 0; i < 30; i++) {
      a.wait();
      b.wait();
    }
    expect(JSON.stringify(a.state)).toBe(JSON.stringify(b.state));
  });
});

import { eul, iga } from './josa';
describe('조사', () => {
  it('받침에 따라 을/를, 이/가가 바뀐다', () => {
    expect(eul('고블린')).toBe('고블린을');
    expect(eul('거대 쥐')).toBe('거대 쥐를');
    expect(iga('해골 기사')).toBe('해골 기사가');
    expect(iga('동굴 박쥐')).toBe('동굴 박쥐가');
    expect(iga('고블린 전사')).toBe('고블린 전사가');
    expect(eul('횃불')).toBe('횃불을');
  });
});
