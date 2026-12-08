# Graph Report - LooinRepository  (2026-12-08)

## Corpus Check
- 108 files · ~72,882 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 20 file(s) not represented in the graph (top: (none) 6, .xml 5, .ttf 2)

## Summary
- 1475 nodes · 4147 edges · 117 communities (55 shown, 62 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 142 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `50a9dc8e`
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
- Task
- with
- akael_icon.py
- Markdown.kt
- replica-recon
- ProviderChainBrain.kt
- WorldFeaturesTest.kt
- ChatMode
- caddy
- Recon map: {{app}} ({{platform}})
- ProviderChainTest.kt
- replica-backend
- replica-build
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
- BrainSettingsStore
- Route
- AppSettings
- .maybeReachOut
- CLAUDE.md
- graphify-stop.sh
- bug-report.md
- test-plan.md
- .setup
- World
- .doWork
- Theme.kt
- json
- GrowthService
- Main.kt
- LooinApi
- FileService.kt
- Prompts
- oracle-cloud-init-short.sh
- Connector
- Repository.kt
- build.yml
- listing.py
- Test
- ImportService.kt
- Serializable
- argparse
- Config
- .claudeRequestCarriesImageAndDocumentBlocks
- AppController
- Notices.kt
- steps
- FileService
- WorldFeaturesTest
- JsonExtract
- Test
- 4단계 계획: 나만의 모델 만들기
- Folder
- Type
- ReadChannelContent
- MdBlock
- Insight
- Resident

## God Nodes (most connected - your core abstractions)
1. `Repository` - 130 edges
2. `LooinApi` - 66 edges
3. `World` - 65 edges
4. `BrainRequest` - 59 edges
5. `Brain` - 46 edges
6. `Space` - 40 edges
7. `AppController` - 38 edges
8. `Turn` - 36 edges
9. `App` - 35 edges
10. `Task` - 33 edges

## Surprising Connections (you probably didn't know these)
- `왜 이렇게 만들었나` --references--> `Brain`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/Brain.kt
- `세계의 구성 (0.5)` --references--> `FileService`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/service/FileService.kt
- `무료 두뇌 사슬 (`ProviderChainBrain`)` --references--> `ProviderChainBrain`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/ProviderChainBrain.kt
- `두뇌 계층 (`TieredBrain`)` --references--> `Task`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/Brain.kt
- `세계의 구성 (0.5)` --references--> `ExportSlimmer`  [INFERRED]
  docs/ARCHITECTURE.md → composeApp/src/jvmShared/kotlin/world/looin/app/ExportSlimmer.kt

## Import Cycles
- None detected.

## Communities (117 total, 62 thin omitted)

### Community 0 - ".stream"
Cohesion: 0.19
Nodes (9): 세계의 구성 (0.5), Looin World 의 학습과 성장, BrainRequest, Turn, ChatService, routerToTask(), MemoryService, Memory (+1 more)

### Community 1 - "reviews.py"
Cohesion: 0.20
Nodes (12): analyse(), FeedbackError, _host(), load_reviews(), load_themes(), main(), parse_date(), parse_rating() (+4 more)

### Community 2 - "Repository"
Cohesion: 0.05
Nodes (8): Db, newId(), now(), Repository, Scheduled, sha256(), Seed, Conversation

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 4 - "CommunityPulse.kt"
Cohesion: 0.26
Nodes (4): CommunityPulse, CommunityLifeTest, ScriptBrain, Random

### Community 5 - "Brain"
Cohesion: 0.20
Nodes (14): AI 수준에 대해 (솔직하게), 두뇌 계층 (`TieredBrain`), 무료 두뇌 사슬 (`ProviderChainBrain`), Brain, TieredBrain, ClaudeBrain, UsageLedger, OfflineBrain (+6 more)

### Community 6 - "WorldScreens.kt"
Cohesion: 0.08
Nodes (4): BrainSettingsScreen(), ClaudeLinkCard(), ConnectScreen(), ImportCard()

### Community 7 - "ChatScreens.kt"
Cohesion: 0.10
Nodes (16): PickedFile, AssistantMessage(), AttachmentChip(), brainLabel(), ChatScreen(), ChatShowcase(), Composer(), hideOpenMarks() (+8 more)

### Community 9 - "Task"
Cohesion: 0.07
Nodes (24): Effort, HIGH, LOW, MEDIUM, Task, CHAT, CHAT_BEST, CHAT_DEEP (+16 more)

### Community 10 - "with"
Cohesion: 0.22
Nodes (9): with, distribution, files, java-version, make_latest, name, path, prerelease (+1 more)

### Community 11 - "akael_icon.py"
Cohesion: 0.17
Nodes (12): beads(), circle_alpha(), compose(), monogram(), radial(), ring(), save_all(), soft() (+4 more)

### Community 12 - "Markdown.kt"
Cohesion: 0.12
Nodes (6): CommunityDoor(), CommunityFeed(), CommunityHubScreen(), DigestCard(), inlineMarkdown(), MarkdownText()

### Community 13 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 15 - "WorldFeaturesTest.kt"
Cohesion: 0.16
Nodes (4): SpaceType, COMMUNITY, COMPANY, FORUM

### Community 16 - "ChatMode"
Cohesion: 0.40
Nodes (5): ChatMode, AUTO, BEST, DEEP, FAST

### Community 17 - "caddy"
Cohesion: 0.11
Nodes (17): depends_on, environment, image, ports, restart, volumes, build, env_file (+9 more)

### Community 18 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 19 - "ProviderChainTest.kt"
Cohesion: 0.11
Nodes (6): ModelPicker, Provider, ProviderChainBrain, State, ThinkFilter, ProviderChainTest

### Community 20 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 21 - "replica-build"
Cohesion: 0.20
Nodes (9): Definition of done, per screen, Output, replica-build, Step 1: the shell, Step 2: the vertical slice, Step 3: screen by screen, Step 4: the build log, The rules (+1 more)

### Community 23 - "ClaudeBrain.kt"
Cohesion: 0.08
Nodes (3): ClaudeBudget, Price, UsageLedger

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
Cohesion: 0.26
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

### Community 37 - "Architecture: {{your app}} (a rebuild of {{app}}'s core features)"
Cohesion: 0.29
Nodes (6): API, Architecture: {{your app}} (a rebuild of {{app}}'s core features), Build order, Schema, Stack, The parts that bite

### Community 38 - "Looin World 아키텍처"
Cohesion: 0.08
Nodes (20): DEBIAN_FRONTEND, oracle-cloud-init.sh script, Looin World 아키텍처, 데이터 모델, 멀티 유저 확장 계획 (나중에), 왜 이렇게 만들었나, 한눈에 보기, 1) 서버 만들기 (Oracle 콘솔) (+12 more)

### Community 39 - "World"
Cohesion: 0.16
Nodes (7): BoardRoute, WorldSimService, Agent, Comment, Post, Space, TickResult

### Community 40 - "Deploy checklist: {{your app}}"
Cohesion: 0.33
Nodes (5): Deploy checklist: {{your app}}, Domain, Preflight (all must pass), Production, Watch

### Community 42 - "Common.kt"
Cohesion: 0.16
Nodes (8): AgentRow(), AkaelLogo(), Avatar(), label(), SectionTitle(), SplashScreen(), HomeScreen(), Stat()

### Community 43 - "Looin World 로드맵"
Cohesion: 0.20
Nodes (9): ✅ 0.5 — 아카엘다운 경험, ✅ 0.6 — 살아있는 커뮤니티, ✅ 0.7 — 다른 AI 에서 나를 가져오기, ✅ 0.8~0.9 — Claude 와 이어진, 스스로 움직이는 세계, ✅ 0단계 — 기반 (지금), 1단계 — 실제로 매일 쓰기, 2단계 — 깊이와 콘텐츠, 3단계 — 확장 (+1 more)

### Community 45 - "Route"
Cohesion: 0.09
Nodes (17): Route, BrainSettings, Chat, CommunityHub, Journals, NewAgent, Notifications, PostRoute (+9 more)

### Community 59 - "World"
Cohesion: 0.30
Nodes (6): phaseLabel(), ImportService, Fact, OwnerLine, ImportJob, World

### Community 69 - "json"
Cohesion: 0.28
Nodes (7): combine(), load(), main(), MatrixError, render(), score(), visual_scores()

### Community 74 - "LooinApi"
Cohesion: 0.11
Nodes (7): main(), LooinApi, LooinApiException, ConnectorInfo, Digest, Journal, VoteRequest

### Community 85 - "Repository.kt"
Cohesion: 0.14
Nodes (8): AgentKind, CHARACTER, CLONE, CORE, EMPLOYEE, Board, Meeting, MeetingTurn

### Community 86 - "build.yml"
Cohesion: 0.29
Nodes (6): name, on, push, workflow_dispatch, permissions, contents

### Community 87 - "listing.py"
Cohesion: 0.29
Nodes (6): has_emoji(), length(), lint(), main(), render(), words()

### Community 93 - "Serializable"
Cohesion: 0.10
Nodes (31): apiRoutes(), connectorInfo(), learnFrom(), NotFound, AddMemoryRequest, ApiError, AttachmentInfo, BrainSetting (+23 more)

### Community 95 - "argparse"
Cohesion: 0.36
Nodes (6): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep()

### Community 96 - "Config"
Cohesion: 0.21
Nodes (6): Config, ClaudeConfig, App, main(), module(), ApiTest

### Community 97 - ".claudeRequestCarriesImageAndDocumentBlocks"
Cohesion: 0.16
Nodes (4): ClaudeModels, FilesTest, CapturingBrain, UsageLedger

### Community 98 - "AppController"
Cohesion: 0.30
Nodes (16): App(), AppController, ChatHubScreen(), SectionCard(), timeAgo(), TopBar(), JournalCard(), JournalsScreen() (+8 more)

### Community 99 - "Notices.kt"
Cohesion: 0.31
Nodes (4): BellButton(), icon(), NoticeBanner(), NotificationsScreen()

### Community 100 - "steps"
Cohesion: 0.25
Nodes (8): runs-on, steps, jobs, build, if, name, run, uses

### Community 105 - "Test"
Cohesion: 0.30
Nodes (4): BrainUnavailable, ClaudeTierTest, Free, Premium

### Community 106 - "4단계 계획: 나만의 모델 만들기"
Cohesion: 0.40
Nodes (5): 4단계 계획: 나만의 모델 만들기, 더 나아가기, 데이터, 운영 — 솔직한 한계, 학습 (무료 GPU)

### Community 108 - "Type"
Cohesion: 0.40
Nodes (5): Type, DELTA, DONE, ERROR, START

### Community 110 - "MdBlock"
Cohesion: 0.21
Nodes (13): Phase, IDLE, STREAMING, THINKING, MdBlock, Bullet, Code, Heading (+5 more)

## Knowledge Gaps
- **54 isolated node(s):** `Paragraph`, `Rule`, `BrainSettings`, `CommunityHub`, `Journals` (+49 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 484 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **62 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `LooinApi` connect `LooinApi` to `InboxWorker.kt`, `WorldScreens.kt`, `Folder`, `ProviderChainBrain.kt`, `Insight`, `Repository.kt`, `Serializable`?**
  _High betweenness centrality (0.091) - this node is a cross-community bridge._
- **What connects `Paragraph`, `Rule`, `BrainSettings` to the rest of the system?**
  _54 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Repository` be split into smaller, more focused modules?**
  _Cohesion score 0.05045871559633028 - nodes in this community are weakly interconnected._
- **Why does `Repository` connect `Repository` to `.stream`, `Config`, `CommunityPulse.kt`, `FileService`, `World`, `Main.kt`, `Task`, `GrowthService`, `FileService.kt`, `.maybeReachOut`, `Repository.kt`, `World`, `ImportService.kt`?**
  _High betweenness centrality (0.078) - this node is a cross-community bridge._
- **Should `imgdiff.py` be split into smaller, more focused modules?**
  _Cohesion score 0.1206896551724138 - nodes in this community are weakly interconnected._
- **Why does `BrainRequest` connect `.stream` to `.claudeRequestCarriesImageAndDocumentBlocks`, `Brain`, `World`, `Task`, `Test`, `.maybeReachOut`, `WorldFeaturesTest.kt`, `ProviderChainTest.kt`, `.stream`, `ClaudeBrain.kt`, `Test`, `World`, `ImportService.kt`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Should `WorldScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08125 - nodes in this community are weakly interconnected._