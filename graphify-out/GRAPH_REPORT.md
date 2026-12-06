# Graph Report - LooinRepository  (2026-12-06)

## Corpus Check
- 52 files · ~30,893 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 16 file(s) not represented in the graph (top: .xml 7, (none) 3, .properties 2)

## Summary
- 717 nodes · 1465 edges · 43 communities (24 shown, 19 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 18 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3d9eab8f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MemoViewModel
- reviews.py
- Note
- imgdiff.py
- DatabaseTest.kt
- Theme.kt
- NoteTextTest.kt
- BlockEditor
- replica-recon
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
- Sheet
- CLAUDE.md
- graphify-stop.sh
- bug-report.md
- test-plan.md
- BlockViews.kt
- BlockType
- MemoViewModel.kt
- Attachments
- AttachmentImage
- FolderDialogKind

## God Nodes (most connected - your core abstractions)
1. `BlockEditor` - 43 edges
2. `MemoViewModel` - 38 edges
3. `EditorScreen()` - 31 edges
4. `MemoDao` - 26 edges
5. `BlockType` - 23 edges
6. `Block` - 23 edges
7. `NoteRepository` - 22 edges
8. `Note` - 21 edges
9. `HomeScreen()` - 21 edges
10. `BlockEditorTest` - 18 edges

## Surprising Connections (you probably didn't know these)
- `EditorScreen()` --calls--> `MediaBlock()`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/ui/BlockViews.kt
- `EditorScreen()` --calls--> `TableBlock()`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/ui/BlockViews.kt
- `EditorScreen()` --calls--> `TextBlock()`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/ui/BlockViews.kt
- `EditorScreen()` --calls--> `SaveStatus()`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/ui/Theme.kt
- `AttachmentImage()` --calls--> `Image`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/BlockViews.kt → app/src/main/java/com/looin/memo/data/Blocks.kt

## Import Cycles
- None detected.

## Communities (43 total, 19 thin omitted)

### Community 0 - "MemoViewModel"
Cohesion: 0.07
Nodes (25): MainActivity, MemoViewModel, Notice, Screen, Editor, Home, Trash, Crumb() (+17 more)

### Community 1 - "reviews.py"
Cohesion: 0.06
Nodes (40): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), check(), colours() (+32 more)

### Community 2 - "Note"
Cohesion: 0.05
Nodes (14): Folder, MemoDao, MemoDb, Note, NoteLink, NoteVersion, NoteRepository, ancestorIds() (+6 more)

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 7 - "NoteTextTest.kt"
Cohesion: 0.24
Nodes (5): backlinksTo(), extractLinks(), matches(), preview(), NoteTextTest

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
Cohesion: 0.40
Nodes (5): Sheet, ConfirmTrash, Folder, Parent, Versions

### Community 35 - "BlockType"
Cohesion: 0.11
Nodes (23): BlockType, Bullet, Divider, File, H1, H2, H3, Numbered (+15 more)

### Community 40 - "AttachmentImage"
Cohesion: 0.25
Nodes (6): Image, AttachmentImage(), ImageLoad, Loading, Missing, Ready

### Community 41 - "FolderDialogKind"
Cohesion: 0.50
Nodes (4): FolderDialogKind, Create, Delete, Rename

## Knowledge Gaps
- **22 isolated node(s):** `Home`, `Trash`, `Folder`, `Parent`, `Versions` (+17 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 270 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **19 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `BlockEditor` connect `BlockEditor` to `MemoViewModel`, `BlockViews.kt`, `BlockEditor.kt`, `MemoViewModel.kt`?**
  _High betweenness centrality (0.062) - this node is a cross-community bridge._
- **Are the 5 inferred relationships involving `EditorScreen()` (e.g. with `MediaBlock()` and `TableBlock()`) actually correct?**
  _`EditorScreen()` has 5 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Home`, `Trash`, `Folder` to the rest of the system?**
  _22 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MemoViewModel` be split into smaller, more focused modules?**
  _Cohesion score 0.06746031746031746 - nodes in this community are weakly interconnected._
- **Why does `Note` connect `Note` to `MemoViewModel`, `EditorScreen.kt`, `MemoViewModel.kt`, `NoteTextTest.kt`?**
  _High betweenness centrality (0.054) - this node is a cross-community bridge._
- **Should `reviews.py` be split into smaller, more focused modules?**
  _Cohesion score 0.0642243328810493 - nodes in this community are weakly interconnected._
- **Why does `MemoViewModel` connect `MemoViewModel` to `BlockEditor`, `EditorScreen.kt`, `MemoViewModel.kt`?**
  _High betweenness centrality (0.051) - this node is a cross-community bridge._