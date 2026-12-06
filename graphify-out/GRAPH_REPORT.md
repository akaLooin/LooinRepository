# Graph Report - LooinRepository  (2026-12-06)

## Corpus Check
- 42 files · ~22,343 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 14 file(s) not represented in the graph (top: .xml 6, (none) 3, .properties 2)

## Summary
- 468 nodes · 779 edges · 34 communities (21 shown, 13 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 7 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b95ec9b2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MemoViewModel
- reviews.py
- Note
- imgdiff.py
- Theme.kt
- NoteTextTest.kt
- contrast.py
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

## God Nodes (most connected - your core abstractions)
1. `MemoViewModel` - 30 edges
2. `Note` - 19 edges
3. `EditorScreen()` - 19 edges
4. `MemoDao` - 18 edges
5. `NoteRepository` - 17 edges
6. `HomeScreen()` - 14 edges
7. `replica-recon` - 12 edges
8. `NoteVersion` - 11 edges
9. `compare()` - 10 edges
10. `MemoDb` - 10 edges

## Surprising Connections (you probably didn't know these)
- `EditorScreen()` --calls--> `SaveStatus()`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/ui/Theme.kt
- `MemoApp` --calls--> `NoteRepository`  [EXTRACTED]
  app/src/main/java/com/looin/memo/MemoViewModel.kt → app/src/main/java/com/looin/memo/data/NoteRepository.kt
- `backlinksTo()` --references--> `Note`  [EXTRACTED]
  app/src/main/java/com/looin/memo/data/NoteText.kt → app/src/main/java/com/looin/memo/data/Db.kt
- `NoteRow()` --references--> `Note`  [EXTRACTED]
  app/src/main/java/com/looin/memo/ui/HomeScreen.kt → app/src/main/java/com/looin/memo/data/Db.kt
- `EditorScreen()` --calls--> `extractLinks()`  [EXTRACTED]
  app/src/main/java/com/looin/memo/ui/EditorScreen.kt → app/src/main/java/com/looin/memo/data/NoteText.kt

## Import Cycles
- None detected.

## Communities (34 total, 13 thin omitted)

### Community 0 - "MemoViewModel"
Cohesion: 0.05
Nodes (22): MainActivity, MemoApp, MemoViewModel, Screen, Editor, Home, Trash, EditorScreen() (+14 more)

### Community 1 - "reviews.py"
Cohesion: 0.08
Nodes (31): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep(), combine(), load() (+23 more)

### Community 2 - "Note"
Cohesion: 0.08
Nodes (6): Folder, MemoDao, MemoDb, Note, NoteVersion, NoteRepository

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 7 - "NoteTextTest.kt"
Cohesion: 0.20
Nodes (5): backlinksTo(), extractLinks(), matches(), preview(), NoteTextTest

### Community 8 - "contrast.py"
Cohesion: 0.26
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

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
Cohesion: 0.50
Nodes (4): Sheet, ConfirmTrash, Folder, Versions

## Knowledge Gaps
- **5 isolated node(s):** `Home`, `Trash`, `Folder`, `Versions`, `ConfirmTrash`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 216 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **13 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Note` connect `Note` to `MemoViewModel`, `HomeScreen.kt`, `EditorScreen.kt`, `NoteTextTest.kt`?**
  _High betweenness centrality (0.066) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `EditorScreen()` (e.g. with `NoteRow()` and `SaveStatus()`) actually correct?**
  _`EditorScreen()` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Home`, `Trash`, `Folder` to the rest of the system?**
  _5 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MemoViewModel` be split into smaller, more focused modules?**
  _Cohesion score 0.052313883299798795 - nodes in this community are weakly interconnected._
- **Why does `MemoViewModel` connect `MemoViewModel` to `HomeScreen.kt`, `EditorScreen.kt`?**
  _High betweenness centrality (0.045) - this node is a cross-community bridge._
- **Should `reviews.py` be split into smaller, more focused modules?**
  _Cohesion score 0.0803633822501747 - nodes in this community are weakly interconnected._
- **Why does `NoteRepository` connect `Note` to `MemoViewModel`, `NoteRepository.kt`?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._