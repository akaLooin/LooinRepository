import { describe, expect, it } from 'vitest';
import { FREE_REPAIR_RATIO, ORES, STRATUM_ROWS, WORLD_W, SAFE_LANDING, digMs, fallDamage, maxCargo, maxHull, maxOxygen, oreValue, upgradeCost } from '../src/game/config';
import { GameState } from '../src/game/state';
import { AIR, ROCK, SOIL, World, generate, pickOre } from '../src/game/world';

describe('world', () => {
  it('같은 시드와 좌표는 항상 같은 타일', () => {
    for (let y = 0; y < 200; y += 7) for (let x = 0; x < WORLD_W; x++) expect(generate(42, x, y)).toBe(generate(42, x, y));
  });
  it('지상은 비어 있고 첫 줄은 흙, 바깥은 암반', () => {
    expect(generate(1, 5, -1)).toBe(AIR);
    for (let x = 0; x < WORLD_W; x++) expect(generate(1, x, 0)).toBe(SOIL);
    expect(generate(1, -1, 10)).toBe(ROCK);
    expect(generate(1, WORLD_W, 10)).toBe(ROCK);
  });
  it('지층에 맞는 광물만 나온다 (아주 깊은 곳 포함)', () => {
    for (const s of [0, 1, 3, 7, 40]) for (let r = 0; r < 1; r += 0.05) expect(ORES[pickOre(s, r)].minStratum).toBeLessThanOrEqual(s);
    let ores = 0;
    for (let y = 5000; y < 5050; y++) for (let x = 0; x < WORLD_W; x++) if (generate(9, x, y) >= 0) ores++;
    expect(ores).toBeGreaterThan(50);
  });
  it('캐면 빈칸이 되고 원래 타일을 돌려준다', () => {
    const w = new World(7);
    const before = w.get(3, 4);
    expect(w.dig(3, 4)).toBe(before);
    expect(w.get(3, 4)).toBe(AIR);
  });
});

describe('state', () => {
  it('도착하면 화물을 팔고 산소를 가득 채운다', () => {
    const s = new GameState();
    s.cargo = [{ ore: 0, stratum: 0 }, { ore: 1, stratum: 0 }];
    s.oxygen = 10;
    const r = s.arrive();
    expect(r.sold).toBe(oreValue(0, 0) + oreValue(1, 0));
    expect(s.cargo.length).toBe(0);
    expect(s.gold).toBe(r.sold - r.service);
    expect(s.oxygen).toBe(maxOxygen(s.levels));
  });
  it('돈이 없어도 선체는 최소한 고쳐 준다', () => {
    const s = new GameState();
    s.hull = 0;
    s.arrive();
    expect(s.hull).toBe(Math.ceil(maxHull(s.levels) * FREE_REPAIR_RATIO));
  });
  it('광물이 박힌 땅은 맨흙보다 오래 걸리고, 드릴을 올리면 빨라진다', () => {
    const s = new GameState();
    const soil = digMs(s.levels, 0);
    expect(digMs(s.levels, 0, 0)).toBeGreaterThan(soil);
    expect(digMs(s.levels, 0, ORES.length - 1)).toBeGreaterThan(digMs(s.levels, 0, 0));
    expect(digMs({ ...s.levels, drill: 3 }, 0, 0)).toBeLessThan(digMs(s.levels, 0, 0));
  });
  it('예전 저장의 연료통 레벨은 산소통으로 넘어온다', () => {
    const raw = JSON.stringify({ v: 1, seed: 1, gold: 0, levels: { drill: 0, fuel: 2, cargo: 0, hull: 0, engine: 0 }, fuel: 5, hull: 50, cargo: [], dug: [] });
    const { state } = GameState.load({ getItem: () => raw });
    expect(state.levels.oxygen).toBe(2);
    expect(state.oxygen).toBe(maxOxygen(state.levels));
  });
  it('구조되면 화물 절반을 잃는다', () => {
    const s = new GameState();
    s.cargo = Array.from({ length: 5 }, () => ({ ore: 0, stratum: 0 }));
    expect(s.rescue()).toBe(3);
    expect(s.cargo.length).toBe(2);
  });
  it('강화는 돈이 있을 때만, 레벨마다 비싸진다', () => {
    const s = new GameState();
    expect(s.upgrade('cargo')).toBe(false);
    s.gold = upgradeCost('cargo', 0);
    const cap = maxCargo(s.levels);
    expect(s.upgrade('cargo')).toBe(true);
    expect(s.gold).toBe(0);
    expect(maxCargo(s.levels)).toBeGreaterThan(cap);
    expect(upgradeCost('cargo', 1)).toBeGreaterThan(upgradeCost('cargo', 0));
  });
  it('엘리베이터는 도달한 지층까지만 열리고, 올라갈 산소는 정거장 기준으로 잰다', () => {
    const s = new GameState();
    expect(s.checkpoints()).toEqual([0]);
    expect(s.climbOxygen(20, 9)).toBeGreaterThan(0);
    s.bestRow = STRATUM_ROWS * 2 + 3;
    expect(s.checkpoints()).toEqual([0, STRATUM_ROWS, STRATUM_ROWS * 2]);
    expect(s.stationAbove(STRATUM_ROWS * 2 + 3)).toBe(STRATUM_ROWS * 2);
    expect(s.climbOxygen(20, STRATUM_ROWS * 2 + 3)).toBeLessThan(s.climbOxygen(20, STRATUM_ROWS - 1));
    expect(s.climbOxygen(20, -1)).toBe(0);
  });
  it('살살 내려앉으면 안 다치고, 빠르게 떨어질수록 더 다친다', () => {
    expect(fallDamage(SAFE_LANDING)).toBe(0);
    expect(fallDamage(SAFE_LANDING + 50)).toBeGreaterThan(0);
    expect(fallDamage(700)).toBeGreaterThan(fallDamage(600));
  });
  it('아이템은 돈이 있을 때만 산다', () => {
    const s = new GameState();
    expect(s.buyItem('bomb')).toBe(false);
    s.gold = 80;
    expect(s.buyItem('bomb')).toBe(true);
    expect(s.items.bomb).toBe(2);
    expect(s.gold).toBe(0);
  });
  it('저장하고 다시 불러온다', () => {
    const mem = new Map<string, string>();
    const storage = { getItem: (k: string) => mem.get(k) ?? null, setItem: (k: string, v: string) => void mem.set(k, v) };
    const s = new GameState();
    s.gold = 777; s.levels.drill = 3; s.bestRow = 60;
    s.save(storage, [1, 2, 3]);
    const { state, dug } = GameState.load(storage);
    expect(state.gold).toBe(777);
    expect(state.levels.drill).toBe(3);
    expect(state.seed).toBe(s.seed);
    expect(dug).toEqual([1, 2, 3]);
  });
});
