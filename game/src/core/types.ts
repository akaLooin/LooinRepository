// 게임 상태는 모두 평범한 JSON 객체로 둔다. 그래야 저장·불러오기, 나중에 서버로 보내기가 쉽다.

export enum Tile {
  Rock = 0,
  Floor = 1,
  Wall = 2,
  Corridor = 3,
  Door = 4,
  Water = 5,
  Stairs = 6,
  Trap = 7
}

export interface Pos {
  x: number;
  y: number;
}

export type MonsterKind = 'rat' | 'goblin' | 'bat' | 'goblinWarrior' | 'skeleton' | 'goblinShaman' | 'skeletonKnight';

export interface Monster extends Pos {
  id: number;
  kind: MonsterKind;
  hp: number;
  maxHp: number;
  awake: boolean;
  /** 이 턴 수까지 움직이지 못한다(전투 함성 등) */
  stunnedUntil: number;
}

export type ItemKind =
  | 'gold'
  | 'potionHeal'
  | 'potionMana'
  | 'potionCure'
  | 'bread'
  | 'meat'
  | 'torch'
  | 'scrollTeleport'
  | 'scrollMap'
  | 'scrollFire'
  | 'dagger'
  | 'longsword'
  | 'axe'
  | 'leather'
  | 'chain'
  | 'plate';

export interface Item {
  kind: ItemKind;
  qty: number;
}

export interface FloorItem extends Pos {
  item: Item;
}

export type SkillId = 'dash' | 'spin' | 'shield' | 'shout' | 'firstAid' | 'execute';

export type LogKind = 'sys' | 'hit' | 'hurt' | 'good' | 'item' | 'crit';

export interface LogLine {
  t: string;
  k: LogKind;
  turn: number;
}

export interface Player extends Pos {
  name: string;
  hp: number;
  maxHp: number;
  mp: number;
  maxMp: number;
  level: number;
  xp: number;
  baseAtk: number;
  baseDef: number;
  /** 0~1000. 0이 되면 굶주려 체력이 깎인다 */
  hunger: number;
  /** 0~1000. 물을 마시면 다시 찬다 */
  thirst: number;
  gold: number;
  inv: Item[];
  weapon: ItemKind | null;
  armor: ItemKind | null;
  shieldUntil: number;
  torchUntil: number;
  poison: number;
  cooldowns: Partial<Record<SkillId, number>>;
}

export interface Level {
  w: number;
  h: number;
  depth: number;
  tiles: Tile[];
  seen: boolean[];
  /** 아직 밟지 않아 숨어 있는 함정 */
  hiddenTraps: number[];
  monsters: Monster[];
  items: FloorItem[];
}

export interface RunStats {
  kills: number;
  goldFound: number;
  maxDepth: number;
  xpGained: number;
}

export interface GameState {
  version: 1;
  seed: number;
  rngState: number;
  mode: 'solo';
  turn: number;
  nextId: number;
  player: Player;
  level: Level;
  log: LogLine[];
  stats: RunStats;
  /** 아직 읽지 않은 두루마리의 이름(이번 원정에서만 쓰는 가짜 이름) */
  scrollNames: Partial<Record<ItemKind, string>>;
  known: ItemKind[];
  dead: null | { cause: string; depth: number; turn: number };
}
