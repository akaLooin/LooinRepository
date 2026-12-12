# Graph Report - LooinRepository  (2026-12-12)

## Corpus Check
- 113 files · ~207,905 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: (none) 10, .xml 10, .csv 2)

## Summary
- 1882 nodes · 5318 edges · 107 communities (82 shown, 25 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 121 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `30ba3c13`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- actions.ts
- reviews.py
- worship.ts
- game/package.json
- server/package.json
- imgdiff.py
- progress.test.ts
- world.ts
- replica-recon
- ExampleInstrumentedTest.java
- Recon map: {{app}} ({{platform}})
- 정찰 지도: Legends of Idleon (Android 우선, 이후 iOS/PC)
- compilerOptions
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
- CLAUDE.md
- MainActivity.java
- graphify-stop.sh
- bug-report.md
- test-plan.md
- Game
- Live
- 구현 기록
- components.md
- progress.ts
- main.ts
- ui/minigames.ts
- GameScene
- scripts
- breeding.ts
- live.ts
- sprites.ts
- SqlStore
- compilerOptions
- game.ts
- Net
- worldmap.ts
- Paint
- mannequin.ts
- state.ts
- data.ts
- tasks.ts
- core.test.ts
- Looin Idle (가제)
- countItem
- World
- obols.ts
- scene.ts
- forge.ts
- companions.ts
- UI
- contrast.py
- stamps.ts
- alchemy.ts
- .refresh
- json
- sync.ts
- upgrade.ts
- listing.py
- post.ts
- dependencies
- argparse
- build.ts
- app.ts
- BonusKey
- core/minigames.ts
- boot
- .panelHtml
- original.test.ts
- 설계: Looin Idle (방치형 횡스크롤 RPG, 1월드부터 단계 확장)
- gear.ts
- traps.ts
- server-rules.test.ts
- api.test.ts
- haveMat
- Music
- .onClick
- design-page.ts
- 백엔드 (Looin Idle 서버)
- ui.ts
- deserialize
- Account
- shrines.ts
- baseClass
- tasks.test.ts
- Store
- moved-guard.sh

## God Nodes (most connected - your core abstractions)
1. `applyAction()` - 144 edges
2. `World` - 56 edges
3. `Account` - 55 edges
4. `Game` - 49 edges
5. `UI` - 45 edges
6. `countItem()` - 44 edges
7. `Character` - 39 edges
8. `deserialize()` - 39 edges
9. `derive()` - 37 edges
10. `newAccount()` - 34 edges

## Surprising Connections (you probably didn't know these)
- `권한 모델 (이 게임에서 가장 중요한 결정)` --references--> `computeAfk()`  [INFERRED]
  replica/architecture.md → game/src/core/afk.ts
- `구조` --references--> `computeAfk()`  [INFERRED]
  replica/backend.md → game/src/core/afk.ts
- `장비 겉모습 (game/src/render/gear.ts)` --references--> `remoteGear()`  [INFERRED]
  replica/design/art-spec.md → game/src/render/gear.ts
- `색` --references--> `lineOf()`  [INFERRED]
  replica/design/art-spec.md → game/src/render/sprites.ts
- `색` --references--> `ramp()`  [INFERRED]
  replica/design/art-spec.md → game/src/render/sprites.ts

## Import Cycles
- 2-file cycle: `game/src/core/alchemy.ts -> game/src/core/state.ts -> game/src/core/alchemy.ts`
- 2-file cycle: `game/src/core/arcade.ts -> game/src/core/state.ts -> game/src/core/arcade.ts`
- 2-file cycle: `game/src/core/breeding.ts -> game/src/core/state.ts -> game/src/core/breeding.ts`
- 2-file cycle: `game/src/core/build.ts -> game/src/core/state.ts -> game/src/core/build.ts`
- 2-file cycle: `game/src/core/companions.ts -> game/src/core/state.ts -> game/src/core/companions.ts`
- 2-file cycle: `game/src/core/cooking.ts -> game/src/core/state.ts -> game/src/core/cooking.ts`
- 2-file cycle: `game/src/core/forge.ts -> game/src/core/state.ts -> game/src/core/forge.ts`
- 2-file cycle: `game/src/core/lab.ts -> game/src/core/state.ts -> game/src/core/lab.ts`
- 2-file cycle: `game/src/core/minigames.ts -> game/src/core/state.ts -> game/src/core/minigames.ts`
- 2-file cycle: `game/src/core/post.ts -> game/src/core/state.ts -> game/src/core/post.ts`
- 2-file cycle: `game/src/core/progress.ts -> game/src/core/state.ts -> game/src/core/progress.ts`
- 2-file cycle: `game/src/core/shrines.ts -> game/src/core/state.ts -> game/src/core/shrines.ts`
- 2-file cycle: `game/src/core/stamps.ts -> game/src/core/state.ts -> game/src/core/stamps.ts`
- 2-file cycle: `game/src/core/state.ts -> game/src/core/worship.ts -> game/src/core/state.ts`
- 2-file cycle: `game/src/core/state.ts -> game/src/core/traps.ts -> game/src/core/state.ts`
- 3-file cycle: `game/src/core/arcade.ts -> game/src/core/state.ts -> game/src/core/progress.ts -> game/src/core/arcade.ts`
- 3-file cycle: `game/src/core/arcade.ts -> game/src/core/companions.ts -> game/src/core/state.ts -> game/src/core/arcade.ts`
- 3-file cycle: `game/src/core/post.ts -> game/src/core/state.ts -> game/src/core/progress.ts -> game/src/core/post.ts`
- 3-file cycle: `game/src/core/companions.ts -> game/src/core/state.ts -> game/src/core/post.ts -> game/src/core/companions.ts`
- 3-file cycle: `game/src/core/progress.ts -> game/src/core/traps.ts -> game/src/core/state.ts -> game/src/core/progress.ts`

## Communities (107 total, 25 thin omitted)

### Community 0 - "actions.ts"
Cohesion: 0.08
Nodes (60): applyAction(), fail(), ok(), res(), arcadeSettle(), poppySettle(), shootBall(), upPoppy() (+52 more)

### Community 1 - "reviews.py"
Cohesion: 0.20
Nodes (12): analyse(), FeedbackError, _host(), load_reviews(), load_themes(), main(), parse_date(), parse_rating() (+4 more)

### Community 2 - "worship.ts"
Cohesion: 0.13
Nodes (25): classSkillMult(), trapYield(), boltEvery(), chargeCap(), chargeNow(), chargeRate(), finishWorship(), lvOf() (+17 more)

### Community 3 - "game/package.json"
Cohesion: 0.07
Nodes (32): author, dependencies, @capacitor/android@^7.6.10, @capacitor/core@^7.6.10, galmuri@^2.40.3, phaser@^3.90.0, description, devDependencies (+24 more)

### Community 4 - "server/package.json"
Cohesion: 0.10
Nodes (26): @electric-sql/pglite, tsx, @types/node, @types/pg, @types/ws, ws, author, description (+18 more)

### Community 5 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 6 - "progress.test.ts"
Cohesion: 0.06
Nodes (40): LIQUIDS, VIAL_COST, COOK, Cook, CookAcc, hashStr(), Kitchen, kitchenSpeed() (+32 more)

### Community 7 - "world.ts"
Cohesion: 0.08
Nodes (25): BaseClass, CARD_BOSS_CHANCE, CLEAVE_RANGE, CRYSTAL_CHANCE, MapDef, MonsterDef, NodeDef, NOVA_RADIUS (+17 more)

### Community 8 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 10 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 11 - "정찰 지도: Legends of Idleon (Android 우선, 이후 iOS/PC)"
Cohesion: 0.12
Nodes (15): 구성 요소, 규모, 기능 표, 범위 밖 (복제할 수 없거나 해서는 안 되는 것), 새로 추가한 기능 행 (features.csv), 정찰 지도: Legends of Idleon (Android 우선, 이후 iOS/PC), 조작·UI 동작 (확인됨), 추가 정찰 (2026-11-17): 실제 플레이 방식과 UI (+7 more)

### Community 12 - "compilerOptions"
Cohesion: 0.18
Nodes (10): compilerOptions, lib, module, moduleResolution, noEmit, skipLibCheck, strict, target (+2 more)

### Community 13 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 14 - "replica-build"
Cohesion: 0.20
Nodes (9): Definition of done, per screen, Output, replica-build, Step 1: the shell, Step 2: the vertical slice, Step 3: screen by screen, Step 4: the build log, The rules (+1 more)

### Community 15 - "replica-brand"
Cohesion: 0.22
Nodes (8): Output, replica-brand, Step 1: the name, Step 2: the checks, run, not assumed, Step 3: palette, Step 4: logo brief, Step 5: voice, Step 6: the sweep

### Community 16 - "replica-deploy"
Cohesion: 0.22
Nodes (8): Output, replica-deploy, Step 1: preflight, Step 2: production services, Step 3: host and domain, Step 4: watch it, Step 5: mobile, if there is an app, The rules

### Community 17 - "replica-entrepreneur"
Cohesion: 0.22
Nodes (8): Output, replica-entrepreneur, Step 1: collect, Step 2: rank, Step 3: three lists, Step 4: the fix plan, Step 5: the angle, The rules, which are not negotiable

### Community 18 - "replica-test"
Cohesion: 0.22
Nodes (8): Output, replica-test, Step 1: the plan, Step 2: automate what you can, Step 3: click through the rest, Step 4: report bugs, Step 5: fix loop, The rule

### Community 19 - "replica-architect"
Cohesion: 0.25
Nodes (7): Output, replica-architect, Step 1: the stack, Step 2: the schema, Step 3: the API, Step 4: the parts that bite, Step 5: build order

### Community 20 - "replica-design"
Cohesion: 0.25
Nodes (7): Output, replica-design, Step 1: measure, do not guess, Step 2: write the tokens, Step 3: component specs, Step 4: build the primitives, The rules

### Community 21 - "replica-diff"
Cohesion: 0.25
Nodes (7): Output, replica-diff, Step 1: feature parity, Step 2: layout diff, Step 3: behaviour diff, Step 4: the report, What parity means here

### Community 22 - "replica-launch"
Cohesion: 0.25
Nodes (7): Output, replica-launch, Step 1: landing page, Step 2: pricing, Step 3: store listing, Step 4: launch plan, The rules

### Community 23 - "Architecture: {{your app}} (a rebuild of {{app}}'s core features)"
Cohesion: 0.29
Nodes (6): API, Architecture: {{your app}} (a rebuild of {{app}}'s core features), Build order, Schema, Stack, The parts that bite

### Community 24 - "Deploy checklist: {{your app}}"
Cohesion: 0.33
Nodes (5): Deploy checklist: {{your app}}, Domain, Preflight (all must pass), Production, Watch

### Community 26 - "CLAUDE.md"
Cohesion: 0.50
Nodes (3): graphify, ⚠️ 이 앱은 새 저장소로 옮겨졌어요, 코드 지도 (graphify) — 한국어 요청

### Community 43 - "progress.ts"
Cohesion: 0.07
Nodes (43): arcadeBonus(), poppyBonus(), breedBonus(), atomBonus(), buildBonus(), owlValue(), petValue(), cookBonus() (+35 more)

### Community 44 - "main.ts"
Cohesion: 0.16
Nodes (9): Sfx, DORIAN, MAJOR, MINOR, PENTA, Song, songFor(), SONGS (+1 more)

### Community 45 - "ui/minigames.ts"
Cohesion: 0.11
Nodes (14): canvases, C, chargeGame(), dartsGame(), Game, makeGame(), PlayKind, PlayResult (+6 more)

### Community 46 - "GameScene"
Cohesion: 0.11
Nodes (8): WorldEvent, CharRig, ensureTextures(), GameScene, label(), MobView, NodeView, buildLook()

### Community 47 - "scripts"
Cohesion: 0.33
Nodes (6): scripts, dev, migrate, start, test, typecheck

### Community 48 - "breeding.ts"
Cohesion: 0.09
Nodes (44): ARENA_COOLDOWN, ARENA_TEAM, arenaPower(), arenaWave(), BAcc, BPet, breedLevel(), breedSettle() (+36 more)

### Community 49 - "live.ts"
Cohesion: 0.13
Nodes (13): ChatLine, cleanText(), colour, Gear, GearMsg, itemId, Join, Msg (+5 more)

### Community 50 - "sprites.ts"
Cohesion: 0.13
Nodes (23): TALENTS, ROOT_X, ART, C, frameDefs, grid(), HI, hslToHex() (+15 more)

### Community 51 - "SqlStore"
Cohesion: 0.22
Nodes (3): Sql, SqlStore, toRow()

### Community 52 - "compilerOptions"
Cohesion: 0.18
Nodes (10): compilerOptions, lib, module, moduleResolution, noEmit, skipLibCheck, strict, target (+2 more)

### Community 53 - "game.ts"
Cohesion: 0.13
Nodes (19): Action, ActionResult, AfkReport, ClassId, SkillKey, PostState, StarDef, Character (+11 more)

### Community 55 - "worldmap.ts"
Cohesion: 0.17
Nodes (18): arch(), blob(), deco(), FILL, flower(), house(), MapRegion, peak() (+10 more)

### Community 56 - "Paint"
Cohesion: 0.33
Nodes (11): bigEye(), buildAll(), buildIcons(), buildItems(), buildMonsters(), buildObjects(), buildTheme(), buildWeapons() (+3 more)

### Community 57 - "mannequin.ts"
Cohesion: 0.09
Nodes (32): Anchors, bake(), bakeClip(), BakedClip, BASE, BASE_PX, BIG, cache (+24 more)

### Community 58 - "state.ts"
Cohesion: 0.06
Nodes (37): AFK_BASE, ANVIL, ATTACK_BARS, ATTACK_SLOTS, BIRTH_SIGNS, BOSS_TIERS, CARDS, FOOD_SLOTS (+29 more)

### Community 59 - "data.ts"
Cohesion: 0.02
Nodes (90): accClassSkillMult(), AchieveDef, ALCHEMIST_QUESTS, ArenaDef, ASTRO_QUESTS, BribeDef, CARAVAN_QUESTS, CARD_MAX_TIER (+82 more)

### Community 60 - "tasks.ts"
Cohesion: 0.08
Nodes (25): DEEP_MAPS, WORLDS, shopLeft(), best(), BOSSES, buyMerit(), Daily, DAILY_COUNT (+17 more)

### Community 61 - "core.test.ts"
Cohesion: 0.15
Nodes (28): AfkRates, afkRates(), computeAfk(), settle(), AFK_MIN_SECONDS, GatherSkill, isHealFood(), MAPS (+20 more)

### Community 62 - "Looin Idle (가제)"
Cohesion: 0.22
Nodes (8): Looin Idle (가제), 구조, 다음 단계(제안), 멀티 전환을 위한 설계, 서버, 실행, 현재 들어간 것, SaveBackend

### Community 63 - "countItem"
Cohesion: 0.16
Nodes (27): depositShards(), placeObol(), offerStatue(), useSculptTools(), collectStamp(), stampsOpen(), upgradeStamp(), addItem() (+19 more)

### Community 64 - "World"
Cohesion: 0.20
Nodes (3): Derived, clamp(), World

### Community 65 - "obols.ts"
Cohesion: 0.12
Nodes (16): FAMILY_OBOL_SLOTS, OBOL, OBOL_SHAPES, OBOL_THEMES, OBOL_TIERS, ObolDef, obolItems(), obolName() (+8 more)

### Community 66 - "scene.ts"
Cohesion: 0.09
Nodes (22): CLASS_LEVEL, CLASS_NPCS, FACILITY_NAMES, NPCS, SMASH_RANGE, lookOf(), DROP_LIFE, HURT_TIME (+14 more)

### Community 67 - "forge.ts"
Cohesion: 0.18
Nodes (22): FORGE, SMELTS, buyForge(), emptySlot(), forgeBonus(), forgeCap(), forgeCollect(), forgeLoad() (+14 more)

### Community 68 - "companions.ts"
Cohesion: 0.12
Nodes (23): Owl, owlCost(), owlPerHour(), petFreeReady(), petOwned(), petPlus(), plusPet(), pullPet() (+15 more)

### Community 70 - "contrast.py"
Cohesion: 0.26
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

### Community 71 - "stamps.ts"
Cohesion: 0.19
Nodes (13): BribeEff, BRIBES, STAMP_GROW, STAMP_LV, StampDef, StampEff, STAMPS, STAMP_BY_ID (+5 more)

### Community 72 - "alchemy.ts"
Cohesion: 0.06
Nodes (51): ADJ, AlchAcc, alchBonus(), alchSettle(), assignAlch(), B(), bigSlots(), brewNeed() (+43 more)

### Community 73 - ".refresh"
Cohesion: 0.20
Nodes (8): arenaWaves(), StatKey, charSlots(), familyLevel(), dur(), esc(), tabs(), ui()

### Community 74 - "json"
Cohesion: 0.28
Nodes (7): combine(), load(), main(), MatrixError, render(), score(), visual_scores()

### Community 75 - "sync.ts"
Cohesion: 0.12
Nodes (24): CARD_BY_ID, CARD_CHANCE, CARD_UNOWNED_MULT, crystalOf(), crystals, MINIBOSSES, NODE_CARD_CHANCE, NODES (+16 more)

### Community 76 - "upgrade.ts"
Cohesion: 0.33
Nodes (6): EquipSlot, ItemStats, SLOT_NAMES, STONE_BY_ID, upSlotsOf(), upLeft()

### Community 77 - "listing.py"
Cohesion: 0.29
Nodes (6): has_emoji(), length(), lint(), main(), render(), words()

### Community 78 - "post.ts"
Cohesion: 0.12
Nodes (18): BOX_BY_ID, boxCost(), BoxDef, BOXES, boxValue(), COMPANIES, CompanyDef, CompanyKind (+10 more)

### Community 79 - "dependencies"
Cohesion: 0.17
Nodes (12): fastify, @fastify/cors, @fastify/websocket, jose, zod, dependencies, fastify@^5.12.8, @fastify/cors@^11.4.3 (+4 more)

### Community 80 - "argparse"
Cohesion: 0.36
Nodes (6): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep()

### Community 81 - "build.ts"
Cohesion: 0.07
Nodes (48): ATOM_MAX, atomCost(), ATOMS, bookHours(), BUILD, BUILD_MAP, BUILDING, BUILDINGS (+40 more)

### Community 82 - "app.ts"
Cohesion: 0.13
Nodes (17): HAIR_STYLES, deleteCharacter(), serialize(), acceptSync(), SyncAccount, ActionSchema, buildApp(), sync() (+9 more)

### Community 83 - "BonusKey"
Cohesion: 0.12
Nodes (16): BubbleDef, SigilDef, VialDef, ArcadeBonus, PoppyUp, SpeciesDef, AtomDef, BuildingDef (+8 more)

### Community 84 - "core/minigames.ts"
Cohesion: 0.18
Nodes (15): BLESS, BlessKey, buyMiniUp(), finishGame(), GameKind, gameReward(), GAMES, hourKey() (+7 more)

### Community 86 - ".panelHtml"
Cohesion: 0.15
Nodes (22): gateTo(), orderReward(), streakNow(), achCount(), canTeleportTo(), gateChecks(), mapQuota(), mapUnlocked() (+14 more)

### Community 87 - "original.test.ts"
Cohesion: 0.07
Nodes (39): SIGILS, BREED, RARITY_MULT, chefMult(), MEALS, recipeChance(), AFK_MAX_SECONDS, ARENAS (+31 more)

### Community 89 - "설계: Looin Idle (방치형 횡스크롤 RPG, 1월드부터 단계 확장)"
Cohesion: 0.22
Nodes (8): API, 구현 순서, 권한 모델 (이 게임에서 가장 중요한 결정), 설계: Looin Idle (방치형 횡스크롤 RPG, 1월드부터 단계 확장), 스키마, 스택, 조심할 부분, 클라이언트 구조 변경 (참고 화면 기준)

### Community 90 - "gear.ts"
Cohesion: 0.09
Nodes (23): CLASSES, ITEMS, GEAR, GearDef, GearOn, GOLD, MOSS, paintGear() (+15 more)

### Community 91 - "traps.ts"
Cohesion: 0.18
Nodes (11): CRITTER, SHINY_BONUS, SHINY_CHANCE, shinyLevel(), TRAP_BOX, TRAP_BOXES, TRAP_TIMES, TrapBoxDef (+3 more)

### Community 92 - "server-rules.test.ts"
Cohesion: 0.17
Nodes (8): arenaOf(), bossDefAt(), Rng, dmgTaken(), clone(), look, play(), setup()

### Community 93 - "api.test.ts"
Cohesion: 0.13
Nodes (10): pg, dir, pool, app, AccountRow, MemoryStore, migrate(), Row (+2 more)

### Community 94 - "haveMat"
Cohesion: 0.24
Nodes (12): upVial(), buildCost(), buildSlots(), startBuild(), hash(), deliver(), postRefresh(), buildShrine() (+4 more)

### Community 96 - ".onClick"
Cohesion: 0.23
Nodes (12): classLine(), classTier(), isHiddenLine(), maxTierOf(), talentTab(), anyTalentFree(), learnTalent(), switchTalentPreset() (+4 more)

### Community 97 - "design-page.ts"
Cohesion: 0.20
Nodes (6): bar, colors, menu, ART, FILL, pixelIcon()

### Community 98 - "백엔드 (Looin Idle 서버)"
Cohesion: 0.22
Nodes (8): API, 구조, 배포 (사용자가 할 일), 백엔드 (Looin Idle 서버), 보안 점검표, 설계에서 바꾼 점 (architecture.md 대비), 아직 없는 것, 환경 변수

### Community 99 - "ui.ts"
Cohesion: 0.10
Nodes (19): questGoalText(), boxLock(), openBoxes(), ALCH_LABEL, cardName(), compareLine(), JOSA, morph() (+11 more)

### Community 100 - "deserialize"
Cohesion: 0.16
Nodes (21): newAlch(), newBreed(), newBuild(), newOwl(), newForge(), newLab(), legacyTotemSouls(), newMini() (+13 more)

### Community 101 - "Account"
Cohesion: 0.12
Nodes (17): Alch, ARC, ARCADE, Arcade, newArcade(), newPoppy(), POPPY, Poppy (+9 more)

### Community 102 - "shrines.ts"
Cohesion: 0.18
Nodes (11): TOWNS, charsOn(), newShrines(), SHRINE, SHRINE_MAX, ShrineDef, shrineNeed(), shrineRate() (+3 more)

### Community 103 - "baseClass"
Cohesion: 0.25
Nodes (4): baseClass(), healPct(), smashMult(), statInfo()

### Community 104 - "tasks.test.ts"
Cohesion: 0.25
Nodes (6): RECIPES, SHOP, STORAGE_SIZE, TASK_BY_ID, look, setup()

## Knowledge Gaps
- **25 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `World` connect `World` to `scene.ts`, `Game`, `baseClass`, `world.ts`, `progress.test.ts`, `GameScene`, `api.test.ts`, `game.ts`, `server-rules.test.ts`, `core.test.ts`?**
  _High betweenness centrality (0.038) - this node is a cross-community bridge._
- **Should `actions.ts` be split into smaller, more focused modules?**
  _Cohesion score 0.07562136435748282 - nodes in this community are weakly interconnected._
- **Why does `phaser` connect `game/package.json` to `scene.ts`, `main.ts`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._
- **Should `worship.ts` be split into smaller, more focused modules?**
  _Cohesion score 0.12923076923076923 - nodes in this community are weakly interconnected._
- **Why does `Game` connect `Game` to `World`, `scene.ts`, `ui.ts`, `deserialize`, `Account`, `Live`, `main.ts`, `GameScene`, `game.ts`, `boot`, `Net`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Should `game/package.json` be split into smaller, more focused modules?**
  _Cohesion score 0.07308377896613191 - nodes in this community are weakly interconnected._
- **Should `server/package.json` be split into smaller, more focused modules?**
  _Cohesion score 0.09686609686609686 - nodes in this community are weakly interconnected._