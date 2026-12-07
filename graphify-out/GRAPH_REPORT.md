# Graph Report - LooinRepository  (2026-12-07)

## Corpus Check
- 43 files · ~29,671 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 5 file(s) not represented in the graph (top: (none) 4, .csv 1)

## Summary
- 494 nodes · 992 edges · 31 communities (25 shown, 6 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 52 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `25cd8509`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- config.ts
- reviews.py
- MineScene
- imgdiff.py
- package.json
- MineScene.ts
- Ui
- replica-recon
- Recon map: {{app}} ({{platform}})
- replica-backend
- replica-build
- compilerOptions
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
- 굴착 게임 (가제) — 1단계 코어
- CLAUDE.md
- graphify-stop.sh
- bug-report.md
- test-plan.md
- main.ts
- settings.ts

## God Nodes (most connected - your core abstractions)
1. `MineScene` - 45 edges
2. `GameState` - 25 edges
3. `loadTextures()` - 24 edges
4. `Ui` - 19 edges
5. `cx()` - 13 edges
6. `stratumOf()` - 12 edges
7. `replica-recon` - 12 edges
8. `cy()` - 10 edges
9. `ItemId` - 10 edges
10. `World` - 10 edges

## Surprising Connections (you probably didn't know these)
- `MineScene` --references--> `Settings`  [EXTRACTED]
  game/src/game/MineScene.ts → game/src/game/settings.ts
- `MineScene` --references--> `GameState`  [EXTRACTED]
  game/src/game/MineScene.ts → game/src/game/state.ts
- `MineScene` --references--> `Pose`  [EXTRACTED]
  game/src/game/MineScene.ts → game/src/game/textures.ts
- `MineScene` --references--> `Ui`  [EXTRACTED]
  game/src/game/MineScene.ts → game/src/ui/ui.ts
- `UiHandlers` --references--> `UpgradeId`  [EXTRACTED]
  game/src/ui/ui.ts → game/src/game/config.ts

## Import Cycles
- None detected.

## Communities (31 total, 6 thin omitted)

### Community 0 - "config.ts"
Cohesion: 0.05
Nodes (65): AIR_ACCEL, BASE_COL, Biome, biomeLabel(), BIOMES, BODY_HALF_H, BODY_HALF_W, BOOST_ACCEL (+57 more)

### Community 1 - "reviews.py"
Cohesion: 0.06
Nodes (40): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), check(), colours() (+32 more)

### Community 2 - "MineScene"
Cohesion: 0.12
Nodes (9): Sfx, biomeOf(), cx(), cy(), darken(), MineScene, put(), standY() (+1 more)

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 4 - "package.json"
Cohesion: 0.12
Nodes (18): dependencies, phaser@^3.90.0, devDependencies, typescript@^7.0.2, vite@^8.4.1, vitest@^5.1.2, name, private (+10 more)

### Community 5 - "MineScene.ts"
Cohesion: 0.07
Nodes (50): SfxName, TILE, approach(), SIDES, TileView, addSvg(), BASE, BASE_H (+42 more)

### Community 6 - "Ui"
Cohesion: 0.20
Nodes (3): ArrivalReport, fmt(), Ui

### Community 7 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 8 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 9 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 10 - "replica-build"
Cohesion: 0.20
Nodes (9): Definition of done, per screen, Output, replica-build, Step 1: the shell, Step 2: the vertical slice, Step 3: screen by screen, Step 4: the build log, The rules (+1 more)

### Community 11 - "compilerOptions"
Cohesion: 0.20
Nodes (9): compilerOptions, lib, module, moduleResolution, noUnusedLocals, skipLibCheck, strict, target (+1 more)

### Community 12 - "replica-brand"
Cohesion: 0.22
Nodes (8): Output, replica-brand, Step 1: the name, Step 2: the checks, run, not assumed, Step 3: palette, Step 4: logo brief, Step 5: voice, Step 6: the sweep

### Community 13 - "replica-deploy"
Cohesion: 0.22
Nodes (8): Output, replica-deploy, Step 1: preflight, Step 2: production services, Step 3: host and domain, Step 4: watch it, Step 5: mobile, if there is an app, The rules

### Community 14 - "replica-entrepreneur"
Cohesion: 0.22
Nodes (8): Output, replica-entrepreneur, Step 1: collect, Step 2: rank, Step 3: three lists, Step 4: the fix plan, Step 5: the angle, The rules, which are not negotiable

### Community 15 - "replica-test"
Cohesion: 0.22
Nodes (8): Output, replica-test, Step 1: the plan, Step 2: automate what you can, Step 3: click through the rest, Step 4: report bugs, Step 5: fix loop, The rule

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

### Community 21 - "Deploy checklist: {{your app}}"
Cohesion: 0.33
Nodes (5): Deploy checklist: {{your app}}, Domain, Preflight (all must pass), Production, Watch

### Community 22 - "굴착 게임 (가제) — 1단계 코어"
Cohesion: 0.40
Nodes (4): 구조, 굴착 게임 (가제) — 1단계 코어, 들어 있는 것 (1단계), 실행

### Community 29 - "main.ts"
Cohesion: 0.40
Nodes (4): dpr(), first, game, size()

### Community 30 - "settings.ts"
Cohesion: 0.32
Nodes (6): ControlMode, loadSettings(), safeStorage(), saveSettings(), Settings, UiHandlers

## Knowledge Gaps
- **6 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MineScene` connect `MineScene` to `config.ts`, `MineScene.ts`, `Ui`, `main.ts`, `settings.ts`?**
  _High betweenness centrality (0.041) - this node is a cross-community bridge._
- **Are the 9 inferred relationships involving `loadTextures()` (e.g. with `drawEdge()` and `drawFlame()`) actually correct?**
  _`loadTextures()` has 9 INFERRED edges - model-reasoned connections that need verification._
- **Should `config.ts` be split into smaller, more focused modules?**
  _Cohesion score 0.050837496326770495 - nodes in this community are weakly interconnected._
- **Why does `phaser` connect `MineScene.ts` to `package.json`, `main.ts`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Should `reviews.py` be split into smaller, more focused modules?**
  _Cohesion score 0.0642243328810493 - nodes in this community are weakly interconnected._
- **Why does `Ui` connect `Ui` to `config.ts`, `MineScene`, `MineScene.ts`?**
  _High betweenness centrality (0.024) - this node is a cross-community bridge._
- **Should `MineScene` be split into smaller, more focused modules?**
  _Cohesion score 0.12121212121212122 - nodes in this community are weakly interconnected._