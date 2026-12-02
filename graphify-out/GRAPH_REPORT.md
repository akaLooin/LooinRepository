# Graph Report - LooinRepository  (2026-12-02)

## Corpus Check
- 102 files · ~65,293 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 20 file(s) not represented in the graph (top: (none) 6, .xml 5, .ttf 2)

## Summary
- 1384 nodes · 3708 edges · 114 communities (51 shown, 63 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 114 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `97ff4da1`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .stream
- reviews.py
- Repository
- imgdiff.py
- .makeDigest
- Brain
- WorldScreens.kt
- ChatScreens.kt
- .chatStream
- with
- Markdown.kt
- replica-recon
- Routes.kt
- WorldFeaturesTest.kt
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
- Serializable
- AppSettings
- Architecture: {{your app}} (a rebuild of {{app}}'s core features)
- Looin World 아키텍처
- Space
- Deploy checklist: {{your app}}
- Settings.jvm.kt
- AppController
- Looin World 로드맵
- .query
- AppTour.kt
- AppSettings
- .exec
- CLAUDE.md
- graphify-stop.sh
- bug-report.md
- test-plan.md
- .doWork
- Theme.kt
- AgentKind
- World
- Main.kt
- LooinApi
- FileService.kt
- oracle-cloud-init-short.sh
- Phase
- ImportService.kt
- build.yml
- Common.kt
- Test
- ImportService
- .stream
- Prompts
- App
- ChatService.kt
- ClaudeTierTest
- BrainSettingsStore
- FileService
- MdBlock
- WorldFeaturesTest
- Db
- .setup
- 4단계 계획: 나만의 모델 만들기
- BrainSettingsView
- Type
- Board
- CreateAgentRequest
- ReadChannelContent

## God Nodes (most connected - your core abstractions)
1. `Repository` - 110 edges
2. `World` - 62 edges
3. `LooinApi` - 60 edges
4. `BrainRequest` - 53 edges
5. `Brain` - 42 edges
6. `Space` - 36 edges
7. `Turn` - 34 edges
8. `Task` - 32 edges
9. `AppController` - 31 edges
10. `App` - 31 edges

## Surprising Connections (you probably didn't know these)
- `왜 이렇게 만들었나` --references--> `Brain`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/Brain.kt
- `세계의 구성 (0.5)` --references--> `ExportSlimmer`  [INFERRED]
  docs/ARCHITECTURE.md → composeApp/src/jvmShared/kotlin/world/looin/app/ExportSlimmer.kt
- `두뇌 계층 (`TieredBrain`)` --references--> `Task`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/Brain.kt
- `두뇌 계층 (`TieredBrain`)` --references--> `TieredBrain`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/Brain.kt
- `무료 두뇌 사슬 (`ProviderChainBrain`)` --references--> `OfflineBrain`  [INFERRED]
  docs/ARCHITECTURE.md → server/src/main/kotlin/world/looin/server/ai/OfflineBrain.kt

## Import Cycles
- None detected.

## Communities (114 total, 63 thin omitted)

### Community 1 - "reviews.py"
Cohesion: 0.06
Nodes (40): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), check(), colours() (+32 more)

### Community 2 - "Repository"
Cohesion: 0.09
Nodes (3): Repository, sha256(), Seed

### Community 3 - "imgdiff.py"
Cohesion: 0.07
Nodes (29): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+21 more)

### Community 4 - ".makeDigest"
Cohesion: 0.25
Nodes (3): CommunityPulse, Random, Digest

### Community 5 - "Brain"
Cohesion: 0.20
Nodes (8): Brain, TieredBrain, ClaudeBrain, OfflineBrain, buildBrain(), SwitchableBrain, FakeBrain, BrainInfo

### Community 7 - "ChatScreens.kt"
Cohesion: 0.10
Nodes (16): PickedFile, AssistantMessage(), AttachmentChip(), brainLabel(), ChatScreen(), ChatShowcase(), Composer(), hideOpenMarks() (+8 more)

### Community 10 - "with"
Cohesion: 0.14
Nodes (14): steps, if, name, run, uses, with, distribution, files (+6 more)

### Community 13 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 14 - "Routes.kt"
Cohesion: 0.09
Nodes (8): apiRoutes(), learnFrom(), AddMemoryRequest, CreateCommentRequest, CreatePostRequest, ImportTextRequest, PostDetail, UpdateConversationRequest

### Community 15 - "WorldFeaturesTest.kt"
Cohesion: 0.16
Nodes (3): ChatRole, ASSISTANT, USER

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
Cohesion: 0.15
Nodes (6): ModelPicker, Provider, ProviderChainBrain, State, ThinkFilter, ProviderChainTest

### Community 20 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 21 - "replica-build"
Cohesion: 0.20
Nodes (9): Definition of done, per screen, Output, replica-build, Step 1: the shell, Step 2: the vertical slice, Step 3: screen by screen, Step 4: the build log, The rules (+1 more)

### Community 22 - "Task"
Cohesion: 0.08
Nodes (21): Effort, HIGH, LOW, MEDIUM, Task, CHAT, CHAT_BEST, CHAT_DEEP (+13 more)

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

### Community 34 - "Serializable"
Cohesion: 0.13
Nodes (19): ApiError, AttachmentInfo, ChatMessage, ChatStreamEvent, Inbox, Meeting, MeetingRequest, MeetingTurn (+11 more)

### Community 37 - "Architecture: {{your app}} (a rebuild of {{app}}'s core features)"
Cohesion: 0.29
Nodes (6): API, Architecture: {{your app}} (a rebuild of {{app}}'s core features), Build order, Schema, Stack, The parts that bite

### Community 38 - "Looin World 아키텍처"
Cohesion: 0.07
Nodes (23): DEBIAN_FRONTEND, oracle-cloud-init.sh script, AI 수준에 대해 (솔직하게), Looin World 아키텍처, 데이터 모델, 두뇌 계층 (`TieredBrain`), 멀티 유저 확장 계획 (나중에), 무료 두뇌 사슬 (`ProviderChainBrain`) (+15 more)

### Community 39 - "Space"
Cohesion: 0.15
Nodes (7): BoardRoute, WorldSimService, Agent, Comment, Post, Space, TickResult

### Community 40 - "Deploy checklist: {{your app}}"
Cohesion: 0.33
Nodes (5): Deploy checklist: {{your app}}, Domain, Preflight (all must pass), Production, Watch

### Community 42 - "AppController"
Cohesion: 0.15
Nodes (25): App(), AppController, BrainSettingsScreen(), ChatHubScreen(), AgentRow(), AkaelLogo(), Avatar(), label() (+17 more)

### Community 43 - "Looin World 로드맵"
Cohesion: 0.22
Nodes (8): ✅ 0.5 — 아카엘다운 경험, ✅ 0.6 — 살아있는 커뮤니티, ✅ 0.7 — 다른 AI 에서 나를 가져오기, ✅ 0단계 — 기반 (지금), 1단계 — 실제로 매일 쓰기, 2단계 — 깊이와 콘텐츠, 3단계 — 확장, Looin World 로드맵

### Community 45 - "AppTour.kt"
Cohesion: 0.13
Nodes (8): Tab, Chat, Home, Me, World, main(), Providers, Preset

### Community 47 - ".exec"
Cohesion: 0.21
Nodes (3): newId(), now(), Scheduled

### Community 69 - "AgentKind"
Cohesion: 0.40
Nodes (5): AgentKind, CHARACTER, CLONE, CORE, EMPLOYEE

### Community 71 - "World"
Cohesion: 0.18
Nodes (8): 세계의 구성 (0.5), Looin World 의 학습과 성장, Turn, GrowthService, MemoryService, StoryService, Memory, World

### Community 74 - "LooinApi"
Cohesion: 0.14
Nodes (6): main(), LooinApi, CreateFolderRequest, GrowthStatus, Insight, VoteRequest

### Community 79 - "Phase"
Cohesion: 0.50
Nodes (4): Phase, IDLE, STREAMING, THINKING

### Community 86 - "build.yml"
Cohesion: 0.20
Nodes (9): runs-on, jobs, build, name, on, push, workflow_dispatch, permissions (+1 more)

### Community 87 - "Common.kt"
Cohesion: 0.15
Nodes (4): BellButton(), icon(), NoticeBanner(), NotificationsScreen()

### Community 88 - "Test"
Cohesion: 0.25
Nodes (4): FilesTest, CapturingBrain, ImportTest, ScriptBrain

### Community 92 - "ImportService"
Cohesion: 0.29
Nodes (5): phaseLabel(), ImportService, Fact, OwnerLine, ImportJob

### Community 93 - ".stream"
Cohesion: 0.19
Nodes (4): ClaudeBudget, Price, UsageLedger, UsageLedger

### Community 96 - "App"
Cohesion: 0.24
Nodes (6): Config, ClaudeConfig, App, main(), module(), ApiTest

### Community 97 - "ChatService.kt"
Cohesion: 0.19
Nodes (9): ChatService, NotFound, routerToTask(), ChatMode, AUTO, BEST, DEEP, FAST (+1 more)

### Community 99 - "ClaudeTierTest"
Cohesion: 0.35
Nodes (4): BrainUnavailable, ClaudeTierTest, Free, Premium

### Community 102 - "MdBlock"
Cohesion: 0.36
Nodes (9): MdBlock, Bullet, Code, Heading, Numbered, Paragraph, Quote, Rule (+1 more)

### Community 106 - "4단계 계획: 나만의 모델 만들기"
Cohesion: 0.40
Nodes (5): 4단계 계획: 나만의 모델 만들기, 더 나아가기, 데이터, 운영 — 솔직한 한계, 학습 (무료 GPU)

### Community 107 - "BrainSettingsView"
Cohesion: 0.40
Nodes (3): BrainSetting, BrainSettingsUpdate, BrainSettingsView

### Community 108 - "Type"
Cohesion: 0.40
Nodes (5): Type, DELTA, DONE, ERROR, START

## Knowledge Gaps
- **51 isolated node(s):** `BrainSettings`, `CommunityHub`, `NewAgent`, `Notifications`, `PostRoute` (+46 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 488 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **63 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Repository` connect `Repository` to `App`, `ChatService.kt`, `Serializable`, `.makeDigest`, `FileService`, `Space`, `Db`, `World`, `Main.kt`, `FileService.kt`, `.query`, `ProviderChainBrain.kt`, `.exec`, `ImportService.kt`, `Task`, `ImportService`?**
  _High betweenness centrality (0.075) - this node is a cross-community bridge._
- **What connects `BrainSettings`, `CommunityHub`, `NewAgent` to the rest of the system?**
  _51 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `reviews.py` be split into smaller, more focused modules?**
  _Cohesion score 0.0642243328810493 - nodes in this community are weakly interconnected._
- **Why does `LooinApi` connect `LooinApi` to `InboxWorker.kt`, `Serializable`, `WorldScreens.kt`, `.chatStream`, `ProviderChainBrain.kt`, `BrainSettingsView`, `Board`, `Routes.kt`, `CreateAgentRequest`?**
  _High betweenness centrality (0.068) - this node is a cross-community bridge._
- **Should `Repository` be split into smaller, more focused modules?**
  _Cohesion score 0.09102564102564102 - nodes in this community are weakly interconnected._
- **Why does `ChatRole` connect `WorldFeaturesTest.kt` to `ChatService.kt`, `Serializable`, `.makeDigest`, `Brain`, `World`, `ChatScreens.kt`, `ProviderChainBrain.kt`, `Space`, `FileService.kt`, `.exec`, `ImportService.kt`, `Task`, `ClaudeBrain.kt`?**
  _High betweenness centrality (0.045) - this node is a cross-community bridge._
- **Should `imgdiff.py` be split into smaller, more focused modules?**
  _Cohesion score 0.07058823529411765 - nodes in this community are weakly interconnected._