export type ControlMode = 'dpad' | 'stick' | 'swipe';

export interface Settings {
  control: ControlMode;
  sound: boolean;
}

const KEY = 'dig.settings.v2';

export const loadSettings = (storage: Pick<Storage, 'getItem'> | null): Settings => {
  const base: Settings = { control: 'stick', sound: true };
  try {
    const raw = storage?.getItem(KEY);
    if (raw) Object.assign(base, JSON.parse(raw));
  } catch {
    // 못 읽으면 기본값
  }
  if (!['dpad', 'stick', 'swipe'].includes(base.control)) base.control = 'stick';
  return base;
};

export const saveSettings = (storage: Pick<Storage, 'setItem'> | null, s: Settings): void => {
  try {
    storage?.setItem(KEY, JSON.stringify(s));
  } catch {
    // 저장 못 해도 이번 판에는 적용된다
  }
};

// 저장소 접근 자체가 막힌 환경(일부 내장 브라우저)에서도 게임은 돌아가야 한다
export const safeStorage = (): Storage | null => {
  try {
    return window.localStorage;
  } catch {
    return null;
  }
};
