# Graph Report - LooinRepository  (2026-12-07)

## Corpus Check
- 79 files · ~55,699 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 18 file(s) not represented in the graph (top: .xml 6, (none) 5, .properties 3)

## Summary
- 982 nodes · 2377 edges · 84 communities (40 shown, 44 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 167 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9d4333b6`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- app.ts
- reviews.py
- Game
- App
- imgdiff.py
- types.ts
- package.json
- Game
- replica-recon
- compilerOptions
- Recon map: {{app}} ({{platform}})
- replica-backend
- replica-build
- replica-brand
- replica-deploy
- replica-entrepreneur
- replica-test
- replica-architect
- replica-design
- replica-diff
- replica-launch
- Architecture: {{your app}} (a rebuild of {{app}}'s core features)
- Deploy checklist: {{your app}}
- 차원의 도서관 · 던전 원정 (게임 v0.1)
- CLAUDE.md
- graphify-stop.sh
- bug-report.md
- test-plan.md
- Sprites.kt
- ItemKind
- map.ts
- Common.kt
- GameScreen.kt
- Txt
- ScreenshotTest.kt
- MapView.kt
- AppState
- AppState.kt
- LobbyScreen
- ItemUse
- Meta
- play
- MapGen.kt
- MainActivity.kt
- Rng
- Screen
- 차원의 던전 (안드로이드 앱)
- SpriteData

## God Nodes (most connected - your core abstractions)
1. `Game` - 63 edges
2. `AppState` - 56 edges
3. `Game` - 56 edges
4. `App` - 38 edges
5. `Txt()` - 36 edges
6. `ItemKind` - 26 edges
7. `idx()` - 24 edges
8. `Press()` - 23 edges
9. `tileAt()` - 21 edges
10. `play()` - 20 edges

## Surprising Connections (you probably didn't know these)
- `canStep()` --calls--> `walkable()`  [INFERRED]
  android/app/src/main/java/com/looin/dungeon/core/Path.kt → android/app/src/main/java/com/looin/dungeon/core/MapGen.kt
- `AppRoot()` --calls--> `DeathScreen()`  [INFERRED]
  android/app/src/main/java/com/looin/dungeon/ui/AppRoot.kt → android/app/src/main/java/com/looin/dungeon/ui/DeathScreen.kt
- `AppRoot()` --calls--> `GameScreen()`  [INFERRED]
  android/app/src/main/java/com/looin/dungeon/ui/AppRoot.kt → android/app/src/main/java/com/looin/dungeon/ui/GameScreen.kt
- `AppRoot()` --calls--> `Txt()`  [INFERRED]
  android/app/src/main/java/com/looin/dungeon/ui/AppRoot.kt → android/app/src/main/java/com/looin/dungeon/ui/Theme.kt
- `DeathScreen()` --calls--> `Press()`  [INFERRED]
  android/app/src/main/java/com/looin/dungeon/ui/DeathScreen.kt → android/app/src/main/java/com/looin/dungeon/ui/Common.kt

## Import Cycles
- None detected.

## Communities (84 total, 44 thin omitted)

### Community 0 - "app.ts"
Cohesion: 0.11
Nodes (32): ItemDef, ITEMS, ItemUse, MonsterDef, MONSTERS, SCROLL_FAKE_NAMES, SCROLLS, SKILL_ORDER (+24 more)

### Community 1 - "reviews.py"
Cohesion: 0.06
Nodes (40): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), check(), colours() (+32 more)

### Community 2 - "Game"
Cohesion: 0.13
Nodes (6): Game, GameState, Item, ItemKind, Monster, SkillId

### Community 3 - "App"
Cohesion: 0.07
Nodes (23): saveRun(), boot(), ago(), App, plan(), step(), causeText(), esc() (+15 more)

### Community 4 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 5 - "types.ts"
Cohesion: 0.10
Nodes (21): FloorItem, LogKind, MonsterKind, Player, Pos, RunStats, Tile, Corridor (+13 more)

### Community 6 - "package.json"
Cohesion: 0.13
Nodes (16): devDependencies, typescript@^5.6.3, vite@^6.0.3, vitest@^2.1.8, name, private, scripts, build (+8 more)

### Community 7 - "Game"
Cohesion: 0.06
Nodes (40): castLine(), computeFov(), dist(), Fx, Game, Hero, LevelStats, newGame() (+32 more)

### Community 8 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 9 - "compilerOptions"
Cohesion: 0.15
Nodes (12): compilerOptions, isolatedModules, lib, module, moduleResolution, noUnusedLocals, noUnusedParameters, skipLibCheck (+4 more)

### Community 10 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 11 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 12 - "replica-build"
Cohesion: 0.20
Nodes (9): Definition of done, per screen, Output, replica-build, Step 1: the shell, Step 2: the vertical slice, Step 3: screen by screen, Step 4: the build log, The rules (+1 more)

### Community 14 - "replica-brand"
Cohesion: 0.22
Nodes (8): Output, replica-brand, Step 1: the name, Step 2: the checks, run, not assumed, Step 3: palette, Step 4: logo brief, Step 5: voice, Step 6: the sweep

### Community 15 - "replica-deploy"
Cohesion: 0.22
Nodes (8): Output, replica-deploy, Step 1: preflight, Step 2: production services, Step 3: host and domain, Step 4: watch it, Step 5: mobile, if there is an app, The rules

### Community 16 - "replica-entrepreneur"
Cohesion: 0.22
Nodes (8): Output, replica-entrepreneur, Step 1: collect, Step 2: rank, Step 3: three lists, Step 4: the fix plan, Step 5: the angle, The rules, which are not negotiable

### Community 17 - "replica-test"
Cohesion: 0.22
Nodes (8): Output, replica-test, Step 1: the plan, Step 2: automate what you can, Step 3: click through the rest, Step 4: report bugs, Step 5: fix loop, The rule

### Community 18 - "replica-architect"
Cohesion: 0.25
Nodes (7): Output, replica-architect, Step 1: the stack, Step 2: the schema, Step 3: the API, Step 4: the parts that bite, Step 5: build order

### Community 19 - "replica-design"
Cohesion: 0.25
Nodes (7): Output, replica-design, Step 1: measure, do not guess, Step 2: write the tokens, Step 3: component specs, Step 4: build the primitives, The rules

### Community 20 - "replica-diff"
Cohesion: 0.25
Nodes (7): Output, replica-diff, Step 1: feature parity, Step 2: layout diff, Step 3: behaviour diff, Step 4: the report, What parity means here

### Community 21 - "replica-launch"
Cohesion: 0.25
Nodes (7): Output, replica-launch, Step 1: landing page, Step 2: pricing, Step 3: store listing, Step 4: launch plan, The rules

### Community 22 - "Architecture: {{your app}} (a rebuild of {{app}}'s core features)"
Cohesion: 0.29
Nodes (6): API, Architecture: {{your app}} (a rebuild of {{app}}'s core features), Build order, Schema, Stack, The parts that bite

### Community 23 - "Deploy checklist: {{your app}}"
Cohesion: 0.33
Nodes (5): Deploy checklist: {{your app}}, Domain, Preflight (all must pass), Production, Watch

### Community 24 - "차원의 도서관 · 던전 원정 (게임 v0.1)"
Cohesion: 0.33
Nodes (5): 구조, 실행, 조작(키보드), 지금 되는 것, 차원의 도서관 · 던전 원정 (게임 v0.1)

### Community 30 - "Sprites.kt"
Cohesion: 0.09
Nodes (11): LibraryScene(), shelf(), drawBook(), drawSprite(), grayDim(), hueRotate(), Ico, LineIcon() (+3 more)

### Community 31 - "ItemKind"
Cohesion: 0.07
Nodes (26): ItemKind, AXE, BREAD, CHAIN, DAGGER, GOLD, LEATHER, LONGSWORD (+18 more)

### Community 32 - "map.ts"
Cohesion: 0.16
Nodes (27): castLine(), computeFov(), center(), fixDoors(), Generated, generateLevel(), connect(), stepX() (+19 more)

### Community 33 - "Common.kt"
Cohesion: 0.14
Nodes (6): Avatar(), Bar(), CloseButton(), panel(), Press(), MenuItem()

### Community 34 - "GameScreen.kt"
Cohesion: 0.20
Nodes (14): BagSheet(), Chips(), desaturate(), GameScreen(), GoldButton(), HudTop(), LogSheet(), MapBox() (+6 more)

### Community 35 - "Txt"
Cohesion: 0.14
Nodes (10): causeText(), DeathScreen(), KeepLose(), LastLog(), Stat(), LogLine(), C, logColor() (+2 more)

### Community 37 - "MapView.kt"
Cohesion: 0.13
Nodes (3): Glyphs, MapView(), pixelTile()

### Community 38 - "AppState"
Cohesion: 0.32
Nodes (4): AppState, ActCluster(), Dpad(), SkillPanel()

### Community 39 - "AppState.kt"
Cohesion: 0.12
Nodes (4): Pos, Tile, inBoundsSafe(), LiveFx

### Community 40 - "LobbyScreen"
Cohesion: 0.21
Nodes (12): xpForLevel(), AppRoot(), Tag(), LobbyScreen(), ModeCard(), NavBar(), StartButton(), ago() (+4 more)

### Community 41 - "ItemUse"
Cohesion: 0.15
Nodes (11): ItemDef, ItemUse, DRINK, EAT, LIGHT, NONE, READ, WEAR (+3 more)

### Community 42 - "Meta"
Cohesion: 0.27
Nodes (5): Best, Meta, RunRecord, settleRun(), Store

### Community 43 - "play"
Cohesion: 0.38
Nodes (6): frontier(), nearestTile(), play(), stepTo(), dist(), findPath()

### Community 44 - "MapGen.kt"
Cohesion: 0.36
Nodes (8): Generated, idx(), inBounds(), overlaps(), Room, set(), tileAt(), walkable()

### Community 48 - "Screen"
Cohesion: 0.40
Nodes (5): Screen, DEATH, GAME, LOBBY, RECORDS

### Community 50 - "차원의 던전 (안드로이드 앱)"
Cohesion: 0.50
Nodes (3): 빌드, 차원의 던전 (안드로이드 앱), 화면 확인(에뮬레이터 없이)

## Knowledge Gaps
- **54 isolated node(s):** `DRINK`, `EAT`, `LIGHT`, `READ`, `WIELD` (+49 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 362 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **44 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Game` connect `Game` to `GameScreen.kt`, `Txt`, `MapView.kt`, `AppState`, `AppState.kt`, `LobbyScreen.kt`, `.afterAction`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._
- **Are the 28 inferred relationships involving `Txt()` (e.g. with `AppRoot()` and `Avatar()`) actually correct?**
  _`Txt()` has 28 INFERRED edges - model-reasoned connections that need verification._
- **What connects `DRINK`, `EAT`, `LIGHT` to the rest of the system?**
  _54 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `app.ts` be split into smaller, more focused modules?**
  _Cohesion score 0.10853658536585366 - nodes in this community are weakly interconnected._
- **Why does `AppState` connect `AppState` to `GameScreen.kt`, `Txt`, `ScreenshotTest.kt`, `MapView.kt`, `Game`, `LobbyScreen`, `AppState.kt`, `Meta`, `MainActivity.kt`, `.afterAction`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Should `reviews.py` be split into smaller, more focused modules?**
  _Cohesion score 0.0642243328810493 - nodes in this community are weakly interconnected._
- **Why does `RunRecord` connect `Meta` to `Txt`, `AppState`, `AppState.kt`, `LobbyScreen`, `LobbyScreen.kt`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._