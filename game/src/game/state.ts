import {
  BASE_COL, FREE_FUEL_RATIO, FUEL_PRICE, ITEMS, ItemId, REPAIR_PRICE, STRATUM_ROWS, UpgradeId, Levels,
  maxCargo, moveFuel, maxFuel, maxHull, oreValue, stratumOf, upgradeCost,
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
  items?: Record<ItemId, number>;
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
  items: Record<ItemId, number> = { bomb: 1, scanner: 1 }; // 처음에 하나씩 준다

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
          state.items = { ...state.items, ...d.items };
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
      hull: this.hull, cargo: this.cargo, bestRow: this.bestRow, items: this.items,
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

  // 지금 줄보다 위에 있는 가장 가까운 엘리베이터 정거장 (없으면 0 = 지상)
  stationAbove(row: number): number {
    const station = stratumOf(row) * STRATUM_ROWS;
    return station <= this.bestRow ? station : 0;
  }

  // 정거장(또는 지상)까지 걸어 올라가는 데 드는 연료 어림값. 연료 경고에 쓴다.
  climbFuel(col: number, row: number): number {
    if (row < 0) return 0;
    const station = this.stationAbove(row);
    const steps = station === 0 ? row + 1 : row - station + Math.abs(col - BASE_COL);
    return steps * moveFuel(this.levels);
  }

  buyItem(id: ItemId): boolean {
    const price = ITEMS.find((i) => i.id === id)!.price;
    if (this.gold < price) return false;
    this.gold -= price;
    this.items[id] += 1;
    return true;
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
