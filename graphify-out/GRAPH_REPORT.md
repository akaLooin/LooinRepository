# Graph Report - LooinRepository  (2026-12-06)

## Corpus Check
- 41 files · ~22,337 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 5 file(s) not represented in the graph (top: (none) 4, .csv 1)

## Summary
- 399 nodes · 706 edges · 29 communities (23 shown, 6 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 19 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4e6b844a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- config.ts
- reviews.py
- MineScene
- imgdiff.py
- package.json
- textures.ts
- contrast.py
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

## God Nodes (most connected - your core abstractions)
1. `MineScene` - 27 edges
2. `GameState` - 21 edges
3. `Ui` - 12 edges
4. `replica-recon` - 12 edges
5. `compare()` - 10 edges
6. `stratumOf()` - 10 edges
7. `Recon map: {{app}} ({{platform}})` - 10 edges
8. `read_png()` - 9 edges
9. `load_reviews()` - 9 edges
10. `World` - 9 edges

## Surprising Connections (you probably didn't know these)
- `MineScene` --references--> `GameState`  [EXTRACTED]
  game/src/game/MineScene.ts → game/src/game/state.ts
- `MineScene` --references--> `Ui`  [EXTRACTED]
  game/src/game/MineScene.ts → game/src/ui/ui.ts
- `UiHandlers` --references--> `UpgradeId`  [EXTRACTED]
  game/src/ui/ui.ts → game/src/game/config.ts
- `MineScene` --references--> `World`  [EXTRACTED]
  game/src/game/MineScene.ts → game/src/game/world.ts
- `GameState` --references--> `Levels`  [EXTRACTED]
  game/src/game/state.ts → game/src/game/config.ts

## Import Cycles
- None detected.

## Communities (29 total, 6 thin omitted)

### Community 0 - "config.ts"
Cohesion: 0.07
Nodes (49): BASE_COL, Biome, biomeLabel(), biomeOf(), BIOMES, depthMeters(), digMs(), drillPower() (+41 more)

### Community 1 - "reviews.py"
Cohesion: 0.08
Nodes (31): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), combine(), load() (+23 more)

### Community 2 - "MineScene"
Cohesion: 0.12
Nodes (9): digFuel(), fuelEfficiency(), moveFuel(), moveMs(), cx(), cy(), MineScene, safeStorage() (+1 more)

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 4 - "package.json"
Cohesion: 0.09
Nodes (23): dependencies, phaser@^3.90.0, devDependencies, typescript@^7.0.2, vite@^8.4.1, vitest@^5.1.2, name, private (+15 more)

### Community 5 - "textures.ts"
Cohesion: 0.19
Nodes (13): TILE, addSvg(), BASE, BASE_H, BASE_W, GAS, gem(), loadTextures() (+5 more)

### Community 6 - "contrast.py"
Cohesion: 0.26
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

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

## Knowledge Gaps
- **6 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MineScene` connect `MineScene` to `config.ts`, `package.json`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Should `config.ts` be split into smaller, more focused modules?**
  _Cohesion score 0.07484909456740442 - nodes in this community are weakly interconnected._
- **Why does `phaser` connect `package.json` to `config.ts`, `textures.ts`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `reviews.py` be split into smaller, more focused modules?**
  _Cohesion score 0.0803633822501747 - nodes in this community are weakly interconnected._
- **Why does `GameState` connect `config.ts` to `MineScene`?**
  _High betweenness centrality (0.017) - this node is a cross-community bridge._
- **Should `MineScene` be split into smaller, more focused modules?**
  _Cohesion score 0.12233285917496443 - nodes in this community are weakly interconnected._
- **Should `imgdiff.py` be split into smaller, more focused modules?**
  _Cohesion score 0.11724137931034483 - nodes in this community are weakly interconnected._