# Graph Report - LooinRepository  (2026-12-02)

## Corpus Check
- 74 files · ~103,726 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 920 file(s) not represented in the graph (top: .import 808, .gd 50, .uid 50)
- WARNING: 920 of 1806 files seen (51%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 549 nodes · 777 edges · 44 communities (37 shown, 7 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 7 edges (avg confidence: 0.91)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `597bb07d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- 캐릭터 시트 — 루미나 (슬롯 3 · 마법사)
- imgdiff.py
- 데모 기획안 v0.2 — 가제 「테일즈토피아 RPG」
- contrast.py
- json
- replica-recon
- concept_field_battle.py
- Recon map: {{app}} ({{platform}})
- Recon map: 그랜드체이스 (PC 원작 / Classic) → 모바일 픽셀 리디자인 (Android 우선)
- replica-backend
- replica-build
- replica-brand
- replica-deploy
- replica-entrepreneur
- replica-test
- 캐릭터 슬롯 시트 — 원작 역할 → 테일즈토피아 등장인물
- replica-architect
- replica-design
- replica-diff
- replica-launch
- Architecture: {{your app}} (a rebuild of {{app}}'s core features)
- SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007
- Deploy checklist: {{your app}}
- 테일즈토피아 RPG (프로토타입 v0.1)
- CLAUDE.md
- graphify-stop.sh
- bug-report.md
- test-plan.md
- build-log.md
- Architecture: 테일즈토피아 RPG (그랜드체이스 PvE 코어 기능의 오리지널 재구성)
- 테일즈토피아 RPG — 캐릭터 제작 의뢰서
- gen_audio.py
- sys
- 아트 규격서 — 테일즈토피아 RPG
- 게임 진행 흐름 — 원작 방식 대응표
- 캐릭터 시트 — 실버 (슬롯 1 · 근접 입문형)
- Icon
- 캐릭터 시트 — 글렌 (슬롯 2 · 원거리 기동형)
- gen_glenn.py
- gen_lumina.py
- gen_tree_icons.py
- 던전 목록 (v0.20)
- gen_dungeons.py

## God Nodes (most connected - your core abstractions)
1. `데모 기획안 v0.2 — 가제 「테일즈토피아 RPG」` - 13 edges
2. `replica-recon` - 12 edges
3. `Icon` - 11 edges
4. `render_song()` - 11 edges
5. `compare()` - 10 edges
6. `sfx()` - 10 edges
7. `draw_gear()` - 10 edges
8. `캐릭터 시트 — 실버 (슬롯 1 · 근접 입문형)` - 10 edges
9. `Recon map: {{app}} ({{platform}})` - 10 edges
10. `Recon map: 그랜드체이스 (PC 원작 / Classic) → 모바일 픽셀 리디자인 (Android 우선)` - 10 edges

## Surprising Connections (you probably didn't know these)
- `4. 시스템 인터페이스 ("API")` --references--> `load()`  [INFERRED]
  replica/architecture.md → .claude/skills/replica-diff/parity.py
- `장비 레이어 (v0.13)` --references--> `compose()`  [INFERRED]
  replica/art-spec.md → game/tools/gear.py
- `장비 레이어 (v0.13)` --references--> `draw_gear()`  [INFERRED]
  replica/art-spec.md → game/tools/gear.py
- `장비 레이어 (v0.13)` --references--> `write_sheets()`  [INFERRED]
  replica/art-spec.md → game/tools/gear.py
- `frame()` --calls--> `compose()`  [EXTRACTED]
  game/tools/gen_lumina.py → game/tools/gear.py

## Import Cycles
- None detected.

## Communities (44 total, 7 thin omitted)

### Community 0 - "캐릭터 시트 — 루미나 (슬롯 3 · 마법사)"
Cohesion: 0.11
Nodes (17): 1차 「마법사」 — 트리 91노드, 2차 「마도사」 — 트리 75노드, 2차 전직 「마도사」 (v0.14, 2026-11-29), v0.12 확장 (2026-11-29), v0.17 직업마다 다른 기술 · 스킬 트리 (2026-11-30), 게임 설계 제안 (1차 「마법사」), 구현 메모, 마력 (+9 more)

### Community 1 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 2 - "데모 기획안 v0.2 — 가제 「테일즈토피아 RPG」"
Cohesion: 0.12
Nodes (16): 10. 개발 단계 (한 단계씩, 매 단계 승인 후 진행), 11. 데모 완료 기준, 12. 결정 사항 (2026-11-25), 1. 한 줄 요약, 2. 원작에서 가져올 것 vs 새로 만들 것, 3. 아트 컨셉 — 픽셀, 4. 세계관 — 테일즈토피아 (사용자 원작 환상학), 5. 데모 캐릭터 — 협의 중 (+8 more)

### Community 3 - "contrast.py"
Cohesion: 0.26
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

### Community 4 - "json"
Cohesion: 0.07
Nodes (31): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), combine(), load() (+23 more)

### Community 5 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 6 - "concept_field_battle.py"
Cohesion: 0.23
Nodes (12): blend_px(), book_platform(), C(), dither_grad(), frame(), ink_tree(), lerp(), puddle() (+4 more)

### Community 7 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 8 - "Recon map: 그랜드체이스 (PC 원작 / Classic) → 모바일 픽셀 리디자인 (Android 우선)"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: 그랜드체이스 (PC 원작 / Classic) → 모바일 픽셀 리디자인 (Android 우선), Screens (+2 more)

### Community 9 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 10 - "replica-build"
Cohesion: 0.20
Nodes (9): Definition of done, per screen, Output, replica-build, Step 1: the shell, Step 2: the vertical slice, Step 3: screen by screen, Step 4: the build log, The rules (+1 more)

### Community 11 - "replica-brand"
Cohesion: 0.22
Nodes (8): Output, replica-brand, Step 1: the name, Step 2: the checks, run, not assumed, Step 3: palette, Step 4: logo brief, Step 5: voice, Step 6: the sweep

### Community 12 - "replica-deploy"
Cohesion: 0.22
Nodes (8): Output, replica-deploy, Step 1: preflight, Step 2: production services, Step 3: host and domain, Step 4: watch it, Step 5: mobile, if there is an app, The rules

### Community 13 - "replica-entrepreneur"
Cohesion: 0.22
Nodes (8): Output, replica-entrepreneur, Step 1: collect, Step 2: rank, Step 3: three lists, Step 4: the fix plan, Step 5: the angle, The rules, which are not negotiable

### Community 14 - "replica-test"
Cohesion: 0.22
Nodes (8): Output, replica-test, Step 1: the plan, Step 2: automate what you can, Step 3: click through the rest, Step 4: report bugs, Step 5: fix loop, The rule

### Community 15 - "캐릭터 슬롯 시트 — 원작 역할 → 테일즈토피아 등장인물"
Cohesion: 0.50
Nodes (3): 슬롯 (원작 초기 출시 순서 기준, 역할만 요약), 캐릭터 슬롯 시트 — 원작 역할 → 테일즈토피아 등장인물, 확정 시트 (템플릿)

### Community 16 - "replica-architect"
Cohesion: 0.25
Nodes (7): Output, replica-architect, Step 1: the stack, Step 2: the schema, Step 3: the API, Step 4: the parts that bite, Step 5: build order

### Community 17 - "replica-design"
Cohesion: 0.25
Nodes (7): Output, replica-design, Step 1: measure, do not guess, Step 2: write the tokens, Step 3: component specs, Step 4: build the primitives, The rules

### Community 18 - "replica-diff"
Cohesion: 0.25
Nodes (7): Output, replica-diff, Step 1: feature parity, Step 2: layout diff, Step 3: behaviour diff, Step 4: the report, What parity means here

### Community 19 - "replica-launch"
Cohesion: 0.25
Nodes (7): Output, replica-launch, Step 1: landing page, Step 2: pricing, Step 3: store listing, Step 4: launch plan, The rules

### Community 20 - "Architecture: {{your app}} (a rebuild of {{app}}'s core features)"
Cohesion: 0.29
Nodes (6): API, Architecture: {{your app}} (a rebuild of {{app}}'s core features), Build order, Schema, Stack, The parts that bite

### Community 21 - "SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007"
Cohesion: 0.29
Nodes (6): DEFINITIONS, DISCLAIMER, PERMISSION & CONDITIONS, PREAMBLE, SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007, TERMINATION

### Community 22 - "Deploy checklist: {{your app}}"
Cohesion: 0.33
Nodes (5): Deploy checklist: {{your app}}, Domain, Preflight (all must pass), Production, Watch

### Community 23 - "테일즈토피아 RPG (프로토타입 v0.1)"
Cohesion: 0.33
Nodes (5): 구조, 빌드, 실행, 자동 검증, 테일즈토피아 RPG (프로토타입 v0.1)

### Community 30 - "Architecture: 테일즈토피아 RPG (그랜드체이스 PvE 코어 기능의 오리지널 재구성)"
Cohesion: 0.22
Nodes (8): 1. Stack, 2. 폴더 구조, 3. 데이터 구조 ("스키마"), 4. 시스템 인터페이스 ("API"), 5. 까다로운 부분 (The parts that bite), 6. Build order, Architecture: 테일즈토피아 RPG (그랜드체이스 PvE 코어 기능의 오리지널 재구성), 요약

### Community 31 - "테일즈토피아 RPG — 캐릭터 제작 의뢰서"
Cohesion: 0.20
Nodes (9): 1. 기본 정보  (필수), 2. 게임 속 역할  (필수: 하나 이상 체크), 3. 외형  (필수: 3개 이상), 4. 성격과 이야기  (선택), 5. 능력과 기술  (선택 — 비우면 제가 제안), 6. 전직 방향  (선택), 7. 원작과 겹치지 않게 — 확인  (필수), 8. 기타 요청 (+1 more)

### Community 32 - "gen_audio.py"
Cohesion: 0.27
Nodes (12): env(), f_of(), lowpass(), music(), noise(), render_song(), save(), sfx() (+4 more)

### Community 33 - "sys"
Cohesion: 0.08
Nodes (13): blob(), hero_down(), hero_frame(), stamp(), px(), sprite(), C(), draw() (+5 more)

### Community 34 - "아트 규격서 — 테일즈토피아 RPG"
Cohesion: 0.17
Nodes (11): 1. 공통 규칙, 2. 스프라이트 시트 구조, 3. 게임에 연결하기, 4. UI 그림, 5. 지금 들어 있는 시범 그림, 기술 모션 줄 (v0.18), 보스 (칸 96×96 ~ 160×160), 아트 규격서 — 테일즈토피아 RPG (+3 more)

### Community 35 - "게임 진행 흐름 — 원작 방식 대응표"
Cohesion: 0.33
Nodes (5): 게임 진행 흐름 — 원작 방식 대응표, 로비에서 할 수 있는 것 (성장·관리), 책 지도 (v0.19), 한 판의 흐름, 화면 이동도

### Community 36 - "캐릭터 시트 — 실버 (슬롯 1 · 근접 입문형)"
Cohesion: 0.12
Nodes (16): 1차 「기사」 — 트리 92노드, 2차 「수호자」 — 트리 75노드, 2차 전직 「수호자」 (v0.14, 2026-11-29), v0.12 확장 (2026-11-29), v0.17 직업마다 다른 기술 · 스킬 트리 (2026-11-30), 검술, 게임 설계 제안 (1차 직업 「기사」), 구현 메모 (+8 more)

### Community 37 - "Icon"
Cohesion: 0.16
Nodes (3): flake(), Icon, make()

### Community 38 - "캐릭터 시트 — 글렌 (슬롯 2 · 원거리 기동형)"
Cohesion: 0.11
Nodes (17): 1차 「사냥꾼」 — 트리 92노드, 2차 「대궁수」 — 트리 75노드, 2차 전직 「대궁수」 (v0.14, 2026-11-29), v0.12 확장 (2026-11-29), v0.17 직업마다 다른 기술 · 스킬 트리 (2026-11-30), 게임 설계 제안 (1차 「사냥꾼」), 구현 메모, 덫 (+9 more)

### Community 39 - "gen_glenn.py"
Cohesion: 0.08
Nodes (24): armour_look(), C(), compose(), draw_gear(), _look(), new_parts(), pal(), _stamp() (+16 more)

### Community 40 - "gen_lumina.py"
Cohesion: 0.27
Nodes (7): build_rows(), C(), down_frame(), frame(), staff(), stamp(), weapon_look()

### Community 41 - "gen_tree_icons.py"
Cohesion: 0.29
Nodes (11): badge(), base_for(), C(), draw(), hourglass(), load(), main(), orbs() (+3 more)

### Community 42 - "던전 목록 (v0.20)"
Cohesion: 0.25
Nodes (7): 던전 목록 (v0.20), 「모래시계 연대기」, 「별자리 서사시」, 「심해 도감」, 「얼룩진 동화책」, 「원전의 서고」, 「잿빛 성채의 기사담」

## Knowledge Gaps
- **7 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `장비 레이어 (v0.13)` connect `gen_glenn.py` to `아트 규격서 — 테일즈토피아 RPG`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `캐릭터 시트 — 루미나 (슬롯 3 · 마법사)` be split into smaller, more focused modules?**
  _Cohesion score 0.1111111111111111 - nodes in this community are weakly interconnected._
- **Why does `아트 규격서 — 테일즈토피아 RPG` connect `아트 규격서 — 테일즈토피아 RPG` to `gen_glenn.py`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._
- **Should `imgdiff.py` be split into smaller, more focused modules?**
  _Cohesion score 0.1206896551724138 - nodes in this community are weakly interconnected._
- **Why does `draw_gear()` connect `gen_glenn.py` to `gen_lumina.py`, `concept_field_battle.py`?**
  _High betweenness centrality (0.018) - this node is a cross-community bridge._
- **Should `데모 기획안 v0.2 — 가제 「테일즈토피아 RPG」` be split into smaller, more focused modules?**
  _Cohesion score 0.11764705882352941 - nodes in this community are weakly interconnected._
- **Should `json` be split into smaller, more focused modules?**
  _Cohesion score 0.07078039927404718 - nodes in this community are weakly interconnected._