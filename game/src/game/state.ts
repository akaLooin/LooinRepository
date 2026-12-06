import {
  FREE_FUEL_RATIO, FUEL_PRICE, REPAIR_PRICE, STRATUM_ROWS, UpgradeId, Levels,
  fuelEfficiency, maxCargo, maxFuel, maxHull, oreValue, stratumOf, upgradeCost,
} from './config';

export interface CargoItem {
  ore: number; // ORES 인덱스
  stratum: number; // 캔 지층 (값에 반영)
}

export interface SaveData {
  v: 1;
  seed: number;
  gold: number;
  levels: Levels;
  fuel: number;
  hull: number;
  cargo: CargoItem[];
  bestRow: number; // 가장 깊이 내려간 줄
  dug: number[];
}

const KEY = 'dig.save.v1';
const MAX_DUG_SAVED = 80000;

export interface ArrivalReport {
  sold: number; // 판매 수익
  soldCount: number;
  service: number; // 연료·수리 비용
}

export class GameState {
  seed = (Math.random() * 0x7fffffff) | 0;
  gold = 0;
  levels: Levels = { drill: 0, fuel: 0, cargo: 0, hull: 0, engine: 0 };
  fuel = 0;
  hull = 0;
  cargo: CargoItem[] = [];
  bestRow = -1;

  constructor() {
    this.fuel = maxFuel(this.levels);
    this.hull = maxHull(this.levels);
  }

  static load(storage: Pick<Storage, 'getItem'> | null): { state: GameState; dug: number[] } {
    const state = new GameState();
    let dug: number[] = [];
    try {
      const raw = storage?.getItem(KEY);
      if (raw) {
        const d = JSON.parse(raw) as SaveData;
        if (d.v === 1) {
          state.seed = d.seed;
          state.gold = d.gold;
          state.levels = { ...state.levels, ...d.levels };
          state.fuel = d.fuel;
          state.hull = d.hull;
          state.cargo = d.cargo ?? [];
          state.bestRow = d.bestRow ?? -1;
          dug = d.dug ?? [];
        }
      }
    } catch {
      // 저장이 깨졌으면 새로 시작한다
    }
    return { state, dug };
  }

  save(storage: Pick<Storage, 'setItem'> | null, dug: Iterable<number>): void {
    const all = Array.from(dug);
    const data: SaveData = {
      v: 1, seed: this.seed, gold: this.gold, levels: this.levels, fuel: this.fuel,
      hull: this.hull, cargo: this.cargo, bestRow: this.bestRow,
      dug: all.length > MAX_DUG_SAVED ? all.slice(all.length - MAX_DUG_SAVED) : all,
    };
    try {
      storage?.setItem(KEY, JSON.stringify(data));
    } catch {
      // 저장 공간이 없으면 조용히 넘어간다
    }
  }

  cargoValue(): number {
    return this.cargo.reduce((sum, c) => sum + oreValue(c.ore, c.stratum), 0);
  }

  cargoFull(): boolean {
    return this.cargo.length >= maxCargo(this.levels);
  }

  // 열린 엘리베이터 정거장(줄 번호). 0은 지상.
  checkpoints(): number[] {
    const out = [0];
    for (let row = STRATUM_ROWS; row <= this.bestRow; row += STRATUM_ROWS) out.push(row);
    return out;
  }

  // 지금 깊이에서 가장 가까운 위쪽 정거장까지 올라가는 연료
  returnCost(row: number): number {
    if (row < 0) return 0;
    const station = stratumOf(row) * STRATUM_ROWS;
    const reachable = station <= this.bestRow ? station : 0;
    const rows = row - reachable + (reachable === 0 ? 1 : 0);
    return rows * 0.25 * fuelEfficiency(this.levels);
  }

  // 지상 도착: 화물을 팔고, 살 수 있는 만큼 연료와 수리를 채운다
  arrive(): ArrivalReport {
    const sold = this.cargoValue();
    const soldCount = this.cargo.length;
    this.gold += sold;
    this.cargo = [];

    let service = 0;
    const needHull = maxHull(this.levels) - this.hull;
    const hullBuy = Math.min(needHull, Math.floor(this.gold / REPAIR_PRICE));
    this.hull += hullBuy;
    this.gold -= hullBuy * REPAIR_PRICE;
    service += hullBuy * REPAIR_PRICE;
    if (this.hull <= 0) this.hull = Math.ceil(maxHull(this.levels) * FREE_FUEL_RATIO);

    const needFuel = Math.ceil(maxFuel(this.levels) - this.fuel);
    const fuelBuy = Math.max(0, Math.min(needFuel, Math.floor(this.gold / FUEL_PRICE)));
    this.fuel = Math.min(maxFuel(this.levels), this.fuel + fuelBuy);
    this.gold -= fuelBuy * FUEL_PRICE;
    service += fuelBuy * FUEL_PRICE;
    const floor = maxFuel(this.levels) * FREE_FUEL_RATIO;
    if (this.fuel < floor) this.fuel = floor;

    return { sold, soldCount, service };
  }

  // 구조: 화물의 절반을 잃는다
  rescue(): number {
    const lost = Math.ceil(this.cargo.length / 2);
    this.cargo = this.cargo.slice(0, this.cargo.length - lost);
    this.fuel = Math.max(0, this.fuel);
    return lost;
  }

  canUpgrade(id: UpgradeId): boolean {
    return this.gold >= upgradeCost(id, this.levels[id]);
  }

  upgrade(id: UpgradeId): boolean {
    if (!this.canUpgrade(id)) return false;
    this.gold -= upgradeCost(id, this.levels[id]);
    const beforeFuel = maxFuel(this.levels);
    const beforeHull = maxHull(this.levels);
    this.levels[id] += 1;
    // 늘어난 만큼은 채워서 준다
    this.fuel += maxFuel(this.levels) - beforeFuel;
    this.hull += maxHull(this.levels) - beforeHull;
    return true;
  }
}
