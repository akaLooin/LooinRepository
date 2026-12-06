# 굴착 게임 (가제) — 1단계 코어

Phaser 3 + TypeScript + Vite. 가로 화면 기준, 방향 패드(또는 키보드 방향키·WASD)로 조작한다.

## 들어 있는 것 (1단계)

- 타일 굴착, 연료, 화물칸, 선체(가스 폭발 피해), 지상 귀환과 자동 판매·정비
- 강화 5종: 드릴, 연료통, 화물칸, 선체, 엔진 (레벨 무제한)
- 끝없는 지층: 좌표 + 시드로 절차 생성, 500m마다 지층 변경, 8개 지층이 반복되며 점점 단단하고 값져진다
- 엘리베이터: 도달한 지층(500m 단위)에서 바로 시작
- 연료나 선체가 바닥나면 구조 (화물 절반 손실)
- 기기 내 저장 (localStorage)

아직 없는 것: 리그·랭킹(2단계), 환생·도감·시즌(3단계), 폭약·탐지기, 조작 방식 설정, 소리, 앱 포장(Capacitor).

## 실행

```bash
npm install
npm run dev      # 개발 서버
npm test         # 규칙·맵 생성 단위 테스트
npm run build    # dist/ 에 빌드
```

## 구조

- `src/game/config.ts` — 상수와 밸런스 공식 (수치 조정은 여기서)
- `src/game/world.ts` — 절차 생성과 캐낸 칸 기록
- `src/game/state.ts` — 골드, 강화, 화물, 저장, 도착·구조 처리
- `src/game/MineScene.ts` — Phaser 장면: 타일 그리기, 이동·굴착
- `src/game/textures.ts` — 코드 안 SVG 그림
- `src/ui/ui.ts`, `src/style.css` — HUD, 방향 패드, 기지 패널 (DOM)
