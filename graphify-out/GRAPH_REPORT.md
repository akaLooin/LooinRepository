# Graph Report - LooinRepository  (2026-12-07)

## Corpus Check
- 73 files · ~45,432 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 18 file(s) not represented in the graph (top: .xml 10, (none) 3, .properties 2)

## Summary
- 1074 nodes · 2616 edges · 58 communities (32 shown, 26 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 64 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `39d54d47`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MemoViewModel
- reviews.py
- MemoDao
- imgdiff.py
- BackupManager
- Theme.kt
- BackupScreen.kt
- BlockEditor
- replica-recon
- Recon map: {{app}} ({{platform}})
- Attachments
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
- Sheet
- CLAUDE.md
- graphify-stop.sh
- bug-report.md
- test-plan.md
- BlockViews.kt
- parseBlocks
- MemoViewModel.kt
- EditorScreen.kt
- Pdf.kt
- BlockType
- DrawingScreen
- FolderDialogKind
- BackupTest.kt
- Exporter.kt
- .write
- Note
- TagsTest.kt
- descendantIds
- Db.kt
- NoteRepository
- .backup
- mutablestateof

## God Nodes (most connected - your core abstractions)
1. `MemoViewModel` - 63 edges
2. `BlockEditor` - 50 edges
3. `EditorScreen()` - 41 edges
4. `Note` - 38 edges
5. `Block` - 38 edges
6. `MemoDao` - 34 edges
7. `Text` - 32 edges
8. `NoteRepository` - 30 edges
9. `BlockType` - 29 edges
10. `HomeScreen()` - 27 edges

## Surprising Connections (you probably didn't know these)
- `TextBlock()` --calls--> `Text`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/BlockViews.kt → app/src/main/java/com/looin/memo/export/Exporter.kt
- `EditorScreen()` --calls--> `TextBlock()`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/ui/BlockViews.kt
- `EditorScreen()` --calls--> `TableBlock()`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/ui/BlockViews.kt
- `MediaBlock()` --calls--> `Text`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/BlockViews.kt → app/src/main/java/com/looin/memo/export/Exporter.kt
- `EditorScreen()` --calls--> `MediaBlock()`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/ui/BlockViews.kt

## Import Cycles
- None detected.

## Communities (58 total, 26 thin omitted)

### Community 0 - "MemoViewModel"
Cohesion: 0.05
Nodes (38): ExportFormat, Docx, Markdown, Pdf, Text, Xlsx, ExportRequest, MainActivity (+30 more)

### Community 1 - "reviews.py"
Cohesion: 0.06
Nodes (44): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), check(), colours() (+36 more)

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 4 - "BackupManager"
Cohesion: 0.13
Nodes (4): BackupManager, RestoreResult, BackupZip, BackupTest

### Community 6 - "Theme.kt"
Cohesion: 0.12
Nodes (3): formatWhen(), MemoTheme(), SaveStatus()

### Community 8 - "BlockEditor"
Cohesion: 0.09
Nodes (11): Block, parseLine(), BlockEditor, EditBlock, MediaBlock(), MenuItem(), SmallAction(), TableBlock() (+3 more)

### Community 9 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 10 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 12 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 13 - "replica-build"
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

### Community 24 - "Sheet"
Cohesion: 0.29
Nodes (7): Sheet, AddTag, ConfirmTrash, Export, Folder, Parent, Versions

### Community 34 - "BlockViews.kt"
Cohesion: 0.06
Nodes (6): ImageLoad, Loading, Missing, Ready, LinkHighlight, styleFor()

### Community 35 - "parseBlocks"
Cohesion: 0.05
Nodes (25): cleanName(), isSeparator(), isTableRow(), listNumbers(), parseBlocks(), plainLines(), serializeBlocks(), splitRow() (+17 more)

### Community 36 - "MemoViewModel.kt"
Cohesion: 0.11
Nodes (7): AutoBackup, MemoApp, Screen, Backup, Home, Trash, shareBackup()

### Community 39 - "BlockType"
Cohesion: 0.12
Nodes (15): BlockType, Bullet, Divider, File, H1, H2, H3, Image (+7 more)

### Community 40 - "DrawingScreen"
Cohesion: 0.09
Nodes (17): DrawingSession, distanceToSegment(), fitInk(), Ink, inkBounds(), InkJson, inkRefFor(), InkStroke (+9 more)

### Community 41 - "FolderDialogKind"
Cohesion: 0.40
Nodes (5): FolderDialogKind, Create, Delete, Rename, RenameTag

### Community 49 - "Note"
Cohesion: 0.18
Nodes (12): BackupData, BackupException, BackupJson, backupsToDelete(), MergePlan, planMerge(), sameState(), stamp() (+4 more)

### Community 51 - "TagsTest.kt"
Cohesion: 0.19
Nodes (9): clean(), extractTags(), hasTag(), isTagLine(), normalizeTag(), renameTagIn(), tagCounts(), tagQueryAt() (+1 more)

### Community 53 - "descendantIds"
Cohesion: 0.21
Nodes (7): ancestorIds(), childFolders(), descendantIds(), flattenFolders(), folderPath(), topLevel(), TreeTest

### Community 54 - "Db.kt"
Cohesion: 0.14
Nodes (3): MemoDb, NoteLink, NoteMeta

### Community 57 - "mutablestateof"
Cohesion: 0.29
Nodes (4): InkTool, Eraser, Highlighter, Pen

## Knowledge Gaps
- **33 isolated node(s):** `Home`, `Trash`, `Backup`, `Pen`, `Highlighter` (+28 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 305 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **26 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Note` connect `Note` to `MemoViewModel`, `MemoDao`, `parseBlocks`, `MemoViewModel.kt`, `EditorScreen.kt`, `BackupManager`, `BackupTest.kt`, `TagsTest.kt`, `descendantIds`, `Db.kt`, `.backup`?**
  _High betweenness centrality (0.099) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `EditorScreen()` (e.g. with `Text` and `MediaBlock()`) actually correct?**
  _`EditorScreen()` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Home`, `Trash`, `Backup` to the rest of the system?**
  _33 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MemoViewModel` be split into smaller, more focused modules?**
  _Cohesion score 0.05196717862402693 - nodes in this community are weakly interconnected._
- **Why does `MemoViewModel` connect `MemoViewModel` to `MemoViewModel.kt`, `EditorScreen.kt`, `EditorScreen.kt`, `BackupScreen.kt`, `BlockEditor`, `DrawingScreen`, `DrawingScreen.kt`, `TagsTest.kt`?**
  _High betweenness centrality (0.068) - this node is a cross-community bridge._
- **Should `reviews.py` be split into smaller, more focused modules?**
  _Cohesion score 0.055905220288781934 - nodes in this community are weakly interconnected._
- **Why does `BlockEditor` connect `BlockEditor` to `MemoViewModel`, `BlockViews.kt`, `TagsTest.kt`, `MemoViewModel.kt`?**
  _High betweenness centrality (0.054) - this node is a cross-community bridge._