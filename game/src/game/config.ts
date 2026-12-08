// 게임 전체 상수와 밸런스 공식. 수치는 전부 조정 대상(제안값)이다.

export const TILE = 52; // 타일 한 칸의 월드 픽셀
export const VIEW_H = 390; // 세로 기준 논리 높이 (가로 폭은 기기 비율에 따라 늘어난다)
export const WORLD_W = 40; // 광산 가로 칸 수
export const SURFACE_ROW = -1; // 지상(걸어 다니는 줄)
export const METERS_PER_ROW = 10;
export const STRATUM_ROWS = 50; // 500m마다 지층이 바뀐다
export const BASE_COL = Math.floor(WORLD_W / 2); // 기지·엘리베이터 위치

export type UpgradeId = 'drill' | 'oxygen' | 'cargo' | 'hull' | 'engine';

export const UPGRADES: { id: UpgradeId; name: string; desc: string; baseCost: number }[] = [
  { id: 'drill', name: '드릴', desc: '굴착 속도', baseCost: 150 },
  { id: 'oxygen', name: '산소통', desc: '땅속에서 버티는 시간', baseCost: 100 },
  { id: 'cargo', name: '화물칸', desc: '적재 칸 수', baseCost: 120 },
  { id: 'hull', name: '선체', desc: '최대 내구도', baseCost: 100 },
  { id: 'engine', name: '부스터', desc: '이동 · 상승 속도', baseCost: 200 },
];

export type Levels = Record<UpgradeId, number>;

export const upgradeCost = (id: UpgradeId, level: number): number => {
  const base = UPGRADES.find((u) => u.id === id)!.baseCost;
  return Math.round((base * Math.pow(1.6, level)) / 10) * 10;
};

export const maxOxygen = (l: Levels) => 150 + 60 * l.oxygen; // 지표 근처 기준 버티는 초
export const maxCargo = (l: Levels) => 8 + 4 * l.cargo;
export const maxHull = (l: Levels) => 50 + 25 * l.hull;
export const drillPower = (l: Levels) => 1 + 0.5 * l.drill;
// 부스터를 올리면 걷기와 부스터가 조금씩 빨라진다
export const speedScale = (l: Levels) => Math.min(1.6, 1 + 0.06 * l.engine);

export const stratumOf = (row: number) => Math.max(0, Math.floor(row / STRATUM_ROWS));
export const depthMeters = (row: number) => Math.max(0, row + 1) * METERS_PER_ROW;

export const soilHardness = (stratum: number) => 1 + 0.6 * stratum;
// 광물이 박힌 땅은 맨흙보다 단단하고, 귀한 광물일수록 더 단단하다
export const tileHardness = (tile: number) => (tile >= 0 ? ORES[tile].hard : 1);
export const digMs = (l: Levels, stratum: number, tile = -2) =>
  Math.max(90, (430 * soilHardness(stratum) * tileHardness(tile)) / drillPower(l));

// 산소: 땅속에 있는 동안 시간에 따라 줄어든다. 깊이 내려갈수록 빨리 준다.
export const oxygenPerSec = (row: number) => 1 + 0.003 * Math.max(0, row); // 10m 내려갈 때마다 조금씩 빨라진다
export const OXYGEN_REFILL = 45; // 지상·정거장에서 1초에 차는 양
export const CHOKE_DAMAGE = 10; // 산소가 떨어졌을 때 1초에 깎이는 선체

// ---------- 움직임 (픽셀/초 단위) ----------
export const WALK_SPEED = 150;
export const WALK_ACCEL = 900; // 땅 위에서의 가속
export const AIR_ACCEL = 520; // 공중에서 좌우로 움직이는 힘
export const GRAVITY = 820;
export const MAX_FALL = 700;
export const BOOST_SPEED = 185; // 부스터 최고 상승 속도
export const BOOST_ACCEL = 1500;
export const BODY_HALF_W = 15; // 몸통 충돌 크기 (가로 30, 세로 46)
export const BODY_HALF_H = 23;
export const SKY_LIMIT = -TILE * 4; // 이보다 높이는 못 올라간다

// 추락 피해: 이 속도보다 빠르게 바닥에 닿으면 선체가 상한다 (대략 4칸 이상 낙하)
export const SAFE_LANDING = 560;
export const fallDamage = (speed: number) => (speed <= SAFE_LANDING ? 0 : Math.ceil((speed - SAFE_LANDING) * 0.1) + 1);
export const gasDamage = (stratum: number) => 20 + 8 * stratum;

export const REPAIR_PRICE = 1; // 내구도 1당 골드
export const FREE_REPAIR_RATIO = 0.5; // 돈이 없어도 선체를 이만큼은 고쳐 준다

export interface Biome {
  name: string;
  soil: number; // 흙 타일 색 (틴트)
}

// 8개 지층이 한 바퀴. 그 뒤로는 같은 순서로 다시 나오며 더 단단하고 값지다.
export const BIOMES: Biome[] = [
  { name: '겉흙층', soil: 0xb88a5a },
  { name: '붉은 점토대', soil: 0xa8623f },
  { name: '사암층', soil: 0xbfa070 },
  { name: '화산암대', soil: 0x6e4a45 },
  { name: '수정 동굴', soil: 0x6c5f96 },
  { name: '얼음층', soil: 0x7aa7b8 },
  { name: '심부 암반', soil: 0x5f6b58 },
  { name: '용암 지대', soil: 0x8f3b2a },
];

export const biomeOf = (stratum: number): Biome => BIOMES[stratum % BIOMES.length];
export const biomeLabel = (stratum: number): string => {
  const lap = Math.floor(stratum / BIOMES.length);
  return `${stratum + 1}지층 · ${biomeOf(stratum).name}${lap > 0 ? ` ${lap + 1}회차` : ''}`;
};

export interface Ore {
  id: string;
  name: string;
  minStratum: number;
  value: number;
  hard: number; // 맨흙 대비 굴착 시간 배수
  light: string;
  dark: string;
}

export const ORES: Ore[] = [
  { id: 'coal', name: '석탄', minStratum: 0, value: 15, hard: 1.3, light: '#4d5a62', dark: '#232c31' },
  { id: 'copper', name: '구리', minStratum: 0, value: 30, hard: 1.5, light: '#f6a67c', dark: '#e5532d' },
  { id: 'iron', name: '철', minStratum: 1, value: 55, hard: 1.8, light: '#d5dde2', dark: '#8fa0aa' },
  { id: 'silver', name: '은', minStratum: 1, value: 90, hard: 2.0, light: '#ffffff', dark: '#c3ccd6' },
  { id: 'gold', name: '금', minStratum: 2, value: 150, hard: 2.3, light: '#ffe08a', dark: '#f2b632' },
  { id: 'emerald', name: '에메랄드', minStratum: 3, value: 260, hard: 2.7, light: '#b5f0dc', dark: '#5fd0b0' },
  { id: 'ruby', name: '루비', minStratum: 4, value: 420, hard: 3.1, light: '#ff9db0', dark: '#d92f55' },
  { id: 'diamond', name: '다이아몬드', minStratum: 5, value: 700, hard: 3.6, light: '#f2fbff', dark: '#9fdcf5' },
];

// 같은 광물도 깊은 지층에서 캐면 더 비싸다. 끝없이 내려갈 이유.
export const oreValue = (oreIndex: number, stratum: number): number => {
  const ore = ORES[oreIndex];
  const extra = Math.max(0, stratum - ore.minStratum);
  return Math.round(ore.value * Math.pow(1.12, extra));
};

export type ItemId = 'bomb' | 'scanner';

export const ITEMS: { id: ItemId; name: string; desc: string; price: number }[] = [
  { id: 'bomb', name: '폭약', desc: '주변 8칸을 부순다. 바위는 폭약으로만 깨진다', price: 80 },
  { id: 'scanner', name: '탐지기', desc: '숨은 가스 주머니를 찾아낸다', price: 60 },
];

export const SCAN_RADIUS = 7; // 탐지기 반경(칸)
