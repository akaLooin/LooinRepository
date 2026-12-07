# Graph Report - LooinRepository  (2026-12-07)

## Corpus Check
- 50 files · ~36,847 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 6 file(s) not represented in the graph (top: (none) 4, .csv 1, .properties 1)

## Summary
- 507 nodes · 1134 edges · 30 communities (25 shown, 5 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 34 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `6114c4db`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- app.ts
- reviews.py
- Game
- App
- imgdiff.py
- Tile
- package.json
- sprites.ts
- replica-recon
- compilerOptions
- Recon map: {{app}} ({{platform}})
- replica-backend
- replica-build
- save.ts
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

## God Nodes (most connected - your core abstractions)
1. `Game` - 56 edges
2. `App` - 38 edges
3. `idx()` - 24 edges
4. `tileAt()` - 21 edges
5. `play()` - 20 edges
6. `generateLevel()` - 18 edges
7. `Tile` - 18 edges
8. `Pos` - 16 edges
9. `MapView` - 16 edges
10. `Monster` - 15 edges

## Surprising Connections (you probably didn't know these)
- `play()` --calls--> `newGame()`  [EXTRACTED]
  game/sim/bot.ts → game/src/core/game.ts
- `play()` --calls--> `idx()`  [EXTRACTED]
  game/sim/bot.ts → game/src/core/map.ts
- `Game` --references--> `Rng`  [EXTRACTED]
  game/src/core/game.ts → game/src/core/rng.ts
- `App` --references--> `Game`  [EXTRACTED]
  game/src/ui/app.ts → game/src/core/game.ts
- `MapView` --references--> `Game`  [EXTRACTED]
  game/src/ui/render.ts → game/src/core/game.ts

## Import Cycles
- None detected.

## Communities (30 total, 5 thin omitted)

### Community 0 - "app.ts"
Cohesion: 0.06
Nodes (70): frontier(), stepTo(), ItemDef, ITEMS, ItemUse, MonsterDef, MONSTERS, SCROLL_FAKE_NAMES (+62 more)

### Community 1 - "reviews.py"
Cohesion: 0.06
Nodes (40): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), check(), colours() (+32 more)

### Community 2 - "Game"
Cohesion: 0.13
Nodes (7): nearestTile(), play(), dist(), Game, GameState, Item, Monster

### Community 3 - "App"
Cohesion: 0.15
Nodes (9): saveRun(), App, plan(), step(), esc(), fmt(), icon(), use() (+1 more)

### Community 4 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 5 - "Tile"
Cohesion: 0.13
Nodes (11): Tile, Corridor, Door, Floor, Rock, Stairs, Trap, Wall (+3 more)

### Community 6 - "package.json"
Cohesion: 0.13
Nodes (16): devDependencies, typescript@^5.6.3, vite@^6.0.3, vitest@^2.1.8, name, private, scripts, build (+8 more)

### Community 7 - "sprites.ts"
Cohesion: 0.17
Nodes (10): boot(), ICON_SVG, PIXEL_SVG, cache, GRIDS, loadSprites(), SOURCES, sprite() (+2 more)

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

### Community 13 - "save.ts"
Cohesion: 0.33
Nodes (9): Hero, defaultMeta(), loadMeta(), loadRun(), Meta, RunRecord, saveMeta(), storage() (+1 more)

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

## Knowledge Gaps
- **8 isolated node(s):** `Rock`, `Floor`, `Wall`, `Corridor`, `Door` (+3 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 213 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **5 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Game` connect `Game` to `app.ts`, `App`, `Tile`?**
  _High betweenness centrality (0.065) - this node is a cross-community bridge._
- **Are the 11 inferred relationships involving `play()` (e.g. with `.descend()` and `.drink()`) actually correct?**
  _`play()` has 11 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Rock`, `Floor`, `Wall` to the rest of the system?**
  _8 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `app.ts` be split into smaller, more focused modules?**
  _Cohesion score 0.06129426129426129 - nodes in this community are weakly interconnected._
- **Why does `App` connect `App` to `app.ts`, `Game`, `Tile`, `sprites.ts`, `save.ts`?**
  _High betweenness centrality (0.040) - this node is a cross-community bridge._
- **Should `reviews.py` be split into smaller, more focused modules?**
  _Cohesion score 0.0642243328810493 - nodes in this community are weakly interconnected._
- **Why does `vitest` connect `package.json` to `app.ts`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._