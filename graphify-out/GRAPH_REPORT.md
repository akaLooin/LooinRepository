# Graph Report - LooinRepository  (2026-12-07)

## Corpus Check
- 105 files · ~67,290 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 20 file(s) not represented in the graph (top: (none) 6, .xml 5, .ttf 2)

## Summary
- 1418 nodes · 3858 edges · 114 communities (51 shown, 63 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 126 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `7c9bea72`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .stream
- reviews.py
- Repository
- imgdiff.py
- CommunityPulse.kt
- Brain
- WorldScreens.kt
- ChatScreens.kt
- with
- akael_icon.py
- Markdown.kt
- replica-recon
- Mcp.kt
- Route
- caddy
- Recon map: {{app}} ({{platform}})
- ProviderChainBrain
- replica-backend
- replica-build
- Task
- ClaudeBrain.kt
- FilePicker.android.kt
- MainActivity.kt
- replica-brand
- replica-deploy
- replica-entrepreneur
- replica-test
- replica-architect
- replica-design
- replica-diff
- replica-launch
- contrast.py
- AppSettings
- Architecture: {{your app}} (a rebuild of {{app}}'s core features)
- Looin World 아키텍처
- World
- Deploy checklist: {{your app}}
- Settings.jvm.kt
- Common.kt
- Looin World 로드맵
- .query
- AppTour.kt
- AppSettings
- AppController
- CLAUDE.md
- graphify-stop.sh
- bug-report.md
- test-plan.md
- .doWork
- Theme.kt
- json
- World
- LooinApi
- FileService.kt
- oracle-cloud-init-short.sh
- Connector
- build.yml
- listing.py
- Test
- ImportService
- App
- argparse
- App
- ChatMode
- steps
- BrainSettingsStore
- FileService
- .claudeRequestCarriesImageAndDocumentBlocks
- WorldFeaturesTest
- Db
- JsonExtract
- 4단계 계획: 나만의 모델 만들기
- UsageLedger
- Type
- Folder

## God Nodes (most connected - your core abstractions)
1. `Repository` - 113 edges
2. `World` - 64 edges
3. `LooinApi` - 62 edges
4. `BrainRequest` - 55 edges
5. `Brain` - 44 edges
6. `App` - 36 edges
7. `Space` - 36 edges
8. `Turn` - 34 edges
9. `AppController` - 33 edges
10. `Task` - 32 edges

## Surprising Connections (you probably didn't know these)
- `왜 이렇게 만들었나` --references--> `Brain`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/Brain.kt
- `세계의 구성 (0.5)` --references--> `Connector`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/Mcp.kt
- `세계의 구성 (0.5)` --references--> `learnFrom()`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/Routes.kt
- `두뇌 계층 (`TieredBrain`)` --references--> `TieredBrain`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/Brain.kt
- `무료 두뇌 사슬 (`ProviderChainBrain`)` --references--> `OfflineBrain`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/OfflineBrain.kt

## Import Cycles
- None detected.

## Communities (114 total, 63 thin omitted)

### Community 1 - "reviews.py"
Cohesion: 0.20
Nodes (12): analyse(), FeedbackError, _host(), load_reviews(), load_themes(), main(), parse_date(), parse_rating() (+4 more)

### Community 2 - "Repository"
Cohesion: 0.11
Nodes (6): newId(), now(), Repository, Scheduled, sha256(), Seed

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 4 - "CommunityPulse.kt"
Cohesion: 0.20
Nodes (4): CommunityPulse, CommunityLifeTest, ScriptBrain, Random

### Community 5 - "Brain"
Cohesion: 0.18
Nodes (11): Brain, BrainUnavailable, TieredBrain, OfflineBrain, buildBrain(), SwitchableBrain, FakeBrain, ClaudeTierTest (+3 more)

### Community 6 - "WorldScreens.kt"
Cohesion: 0.09
Nodes (6): BrainSettingsScreen(), ConnectScreen(), BellButton(), icon(), NoticeBanner(), NotificationsScreen()

### Community 7 - "ChatScreens.kt"
Cohesion: 0.09
Nodes (21): PickedFile, AssistantMessage(), AttachmentChip(), brainLabel(), ChatScreen(), ChatShowcase(), Composer(), hideOpenMarks() (+13 more)

### Community 10 - "with"
Cohesion: 0.22
Nodes (9): with, distribution, files, java-version, make_latest, name, path, prerelease (+1 more)

### Community 11 - "akael_icon.py"
Cohesion: 0.17
Nodes (12): beads(), circle_alpha(), compose(), monogram(), radial(), ring(), save_all(), soft() (+4 more)

### Community 13 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 16 - "Route"
Cohesion: 0.25
Nodes (8): Route, BrainSettings, Chat, CommunityHub, NewAgent, Notifications, PostRoute, SpaceRoute

### Community 17 - "caddy"
Cohesion: 0.11
Nodes (17): depends_on, environment, image, ports, restart, volumes, build, env_file (+9 more)

### Community 18 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 19 - "ProviderChainBrain"
Cohesion: 0.09
Nodes (15): MdBlock, Bullet, Code, Heading, Numbered, Paragraph, Quote, Rule (+7 more)

### Community 20 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 21 - "replica-build"
Cohesion: 0.20
Nodes (9): Definition of done, per screen, Output, replica-build, Step 1: the shell, Step 2: the vertical slice, Step 3: screen by screen, Step 4: the build log, The rules (+1 more)

### Community 22 - "Task"
Cohesion: 0.06
Nodes (24): AI 수준에 대해 (솔직하게), 두뇌 계층 (`TieredBrain`), 무료 두뇌 사슬 (`ProviderChainBrain`), Effort, HIGH, LOW, MEDIUM, Task (+16 more)

### Community 23 - "ClaudeBrain.kt"
Cohesion: 0.07
Nodes (6): ClaudeBrain, ClaudeBudget, ClaudeModels, Price, UsageLedger, UsageLedger

### Community 24 - "FilePicker.android.kt"
Cohesion: 0.07
Nodes (9): rememberFilePicker(), rememberLargeFilePicker(), LargeFile, rememberFilePicker(), rememberLargeFilePicker(), rememberFilePicker(), rememberLargeFilePicker(), ExportSlimmer (+1 more)

### Community 26 - "replica-brand"
Cohesion: 0.22
Nodes (8): Output, replica-brand, Step 1: the name, Step 2: the checks, run, not assumed, Step 3: palette, Step 4: logo brief, Step 5: voice, Step 6: the sweep

### Community 27 - "replica-deploy"
Cohesion: 0.22
Nodes (8): Output, replica-deploy, Step 1: preflight, Step 2: production services, Step 3: host and domain, Step 4: watch it, Step 5: mobile, if there is an app, The rules

### Community 28 - "replica-entrepreneur"
Cohesion: 0.22
Nodes (8): Output, replica-entrepreneur, Step 1: collect, Step 2: rank, Step 3: three lists, Step 4: the fix plan, Step 5: the angle, The rules, which are not negotiable

### Community 29 - "replica-test"
Cohesion: 0.22
Nodes (8): Output, replica-test, Step 1: the plan, Step 2: automate what you can, Step 3: click through the rest, Step 4: report bugs, Step 5: fix loop, The rule

### Community 30 - "replica-architect"
Cohesion: 0.25
Nodes (7): Output, replica-architect, Step 1: the stack, Step 2: the schema, Step 3: the API, Step 4: the parts that bite, Step 5: build order

### Community 31 - "replica-design"
Cohesion: 0.25
Nodes (7): Output, replica-design, Step 1: measure, do not guess, Step 2: write the tokens, Step 3: component specs, Step 4: build the primitives, The rules

### Community 32 - "replica-diff"
Cohesion: 0.25
Nodes (7): Output, replica-diff, Step 1: feature parity, Step 2: layout diff, Step 3: behaviour diff, Step 4: the report, What parity means here

### Community 33 - "replica-launch"
Cohesion: 0.25
Nodes (7): Output, replica-launch, Step 1: landing page, Step 2: pricing, Step 3: store listing, Step 4: launch plan, The rules

### Community 34 - "contrast.py"
Cohesion: 0.23
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

### Community 37 - "Architecture: {{your app}} (a rebuild of {{app}}'s core features)"
Cohesion: 0.29
Nodes (6): API, Architecture: {{your app}} (a rebuild of {{app}}'s core features), Build order, Schema, Stack, The parts that bite

### Community 38 - "Looin World 아키텍처"
Cohesion: 0.08
Nodes (20): DEBIAN_FRONTEND, oracle-cloud-init.sh script, Looin World 아키텍처, 데이터 모델, 멀티 유저 확장 계획 (나중에), 왜 이렇게 만들었나, 한눈에 보기, 1) 서버 만들기 (Oracle 콘솔) (+12 more)

### Community 39 - "World"
Cohesion: 0.06
Nodes (46): BoardRoute, Prompts, WorldSimService, AddMemoryRequest, Agent, AgentKind, CHARACTER, CLONE (+38 more)

### Community 40 - "Deploy checklist: {{your app}}"
Cohesion: 0.33
Nodes (5): Deploy checklist: {{your app}}, Domain, Preflight (all must pass), Production, Watch

### Community 42 - "Common.kt"
Cohesion: 0.10
Nodes (15): ChatHubScreen(), ClaudeLinkCard(), AgentRow(), AkaelLogo(), Avatar(), label(), SectionCard(), SectionTitle() (+7 more)

### Community 43 - "Looin World 로드맵"
Cohesion: 0.22
Nodes (8): ✅ 0.5 — 아카엘다운 경험, ✅ 0.6 — 살아있는 커뮤니티, ✅ 0.7 — 다른 AI 에서 나를 가져오기, ✅ 0단계 — 기반 (지금), 1단계 — 실제로 매일 쓰기, 2단계 — 깊이와 콘텐츠, 3단계 — 확장, Looin World 로드맵

### Community 45 - "AppTour.kt"
Cohesion: 0.13
Nodes (8): Tab, Chat, Home, Me, World, main(), Providers, Preset

### Community 47 - "AppController"
Cohesion: 0.31
Nodes (11): App(), AppController, TopBar(), CommunityDoor(), CommunityFeed(), CommunityHubScreen(), DigestCard(), NewAgentScreen() (+3 more)

### Community 68 - "Theme.kt"
Cohesion: 0.25
Nodes (3): AkaelColors, LooinTheme(), main()

### Community 69 - "json"
Cohesion: 0.28
Nodes (7): combine(), load(), main(), MatrixError, render(), score(), visual_scores()

### Community 71 - "World"
Cohesion: 0.15
Nodes (9): 세계의 구성 (0.5), Looin World 의 학습과 성장, Turn, ChatService, routerToTask(), GrowthService, MemoryService, Memory (+1 more)

### Community 74 - "LooinApi"
Cohesion: 0.10
Nodes (7): main(), LooinApi, ReadChannelContent, LooinApiException, ConnectorInfo, CreateFolderRequest, VoteRequest

### Community 86 - "build.yml"
Cohesion: 0.29
Nodes (6): name, on, push, workflow_dispatch, permissions, contents

### Community 87 - "listing.py"
Cohesion: 0.33
Nodes (6): has_emoji(), length(), lint(), main(), render(), words()

### Community 88 - "Test"
Cohesion: 0.30
Nodes (4): ConnectorTest, Quiet, ImportTest, ScriptBrain

### Community 92 - "ImportService"
Cohesion: 0.29
Nodes (4): ImportService, Fact, OwnerLine, ImportJob

### Community 93 - "App"
Cohesion: 0.31
Nodes (8): App, decodeToken(), module(), mcpRoutes(), apiRoutes(), connectorInfo(), learnFrom(), NotFound

### Community 95 - "argparse"
Cohesion: 0.36
Nodes (6): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep()

### Community 96 - "App"
Cohesion: 0.26
Nodes (4): Config, ClaudeConfig, main(), ApiTest

### Community 97 - "ChatMode"
Cohesion: 0.40
Nodes (5): ChatMode, AUTO, BEST, DEEP, FAST

### Community 99 - "steps"
Cohesion: 0.25
Nodes (8): runs-on, steps, jobs, build, if, name, run, uses

### Community 106 - "4단계 계획: 나만의 모델 만들기"
Cohesion: 0.40
Nodes (5): 4단계 계획: 나만의 모델 만들기, 더 나아가기, 데이터, 운영 — 솔직한 한계, 학습 (무료 GPU)

### Community 108 - "Type"
Cohesion: 0.19
Nodes (9): Phase, IDLE, STREAMING, THINKING, Type, DELTA, DONE, ERROR (+1 more)

## Knowledge Gaps
- **51 isolated node(s):** `CORE`, `CLONE`, `CHARACTER`, `EMPLOYEE`, `COMMUNITY` (+46 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 483 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **63 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `LooinApi` connect `LooinApi` to `InboxWorker.kt`, `.doWork`, `WorldScreens.kt`, `ProviderChainBrain.kt`?**
  _High betweenness centrality (0.110) - this node is a cross-community bridge._
- **What connects `CORE`, `CLONE`, `CHARACTER` to the rest of the system?**
  _51 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Repository` be split into smaller, more focused modules?**
  _Cohesion score 0.10784313725490197 - nodes in this community are weakly interconnected._
- **Why does `Repository` connect `Repository` to `CommunityPulse.kt`, `FileService`, `World`, `Db`, `World`, `Main.kt`, `FileService.kt`, `.query`, `Folder`, `ProviderChainBrain.kt`, `.one`, `ImportService.kt`, `Task`, `ImportService`, `App`?**
  _High betweenness centrality (0.076) - this node is a cross-community bridge._
- **Should `imgdiff.py` be split into smaller, more focused modules?**
  _Cohesion score 0.1206896551724138 - nodes in this community are weakly interconnected._
- **Why does `ChatRole` connect `ChatScreens.kt` to `CommunityPulse.kt`, `Brain`, `World`, `World`, `ProviderChainBrain.kt`, `WorldFeaturesTest.kt`, `ProviderChainBrain`, `ImportService.kt`, `Task`, `ClaudeBrain.kt`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Should `WorldScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.09054325955734406 - nodes in this community are weakly interconnected._