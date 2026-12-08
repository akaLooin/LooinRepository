# Graph Report - LooinRepository  (2026-12-08)

## Corpus Check
- 82 files · ~55,202 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 18 file(s) not represented in the graph (top: .xml 10, (none) 3, .properties 2)

## Summary
- 1271 nodes · 3279 edges · 76 communities (47 shown, 29 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 94 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `156fe38c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- EditorScreen
- reviews.py
- MemoDao
- imgdiff.py
- BackupManager
- Theme.kt
- EditorScreen.kt
- BlockEditor
- replica-recon
- Recon map: {{app}} ({{platform}})
- BlockType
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
- TagsTest.kt
- contrast.py
- Pdf.kt
- MainActivity.kt
- InkStroke
- FolderDialogKind
- json
- listing.py
- MemoApp
- InkTest.kt
- ExportTest
- Motion.kt
- plainLines
- argparse
- app-icon-gen.py
- NoteRepository
- Note
- BackupTest.kt
- BackupManager.kt
- VersionSheet
- BlankNoteTest.kt
- TextPrefs
- MemoViewModel
- Folder
- NoteVersion
- Text
- Attachments.kt
- .flush
- .newNote
- BackupScreen
- .write
- color
- Xlsx
- DatabaseTest
- DrawingScreen
- Discard

## God Nodes (most connected - your core abstractions)
1. `BlockEditor` - 69 edges
2. `MemoViewModel` - 68 edges
3. `EditorScreen()` - 47 edges
4. `Block` - 42 edges
5. `Note` - 40 edges
6. `MemoDao` - 37 edges
7. `Text` - 35 edges
8. `NoteRepository` - 34 edges
9. `BlockType` - 30 edges
10. `InkStroke` - 29 edges

## Surprising Connections (you probably didn't know these)
- `AttachmentImage()` --calls--> `Image`  [INFERRED]
  app/src/main/java/com/looin/memo/ui/BlockViews.kt → app/src/main/java/com/looin/memo/data/Blocks.kt
- `hasAttachments()` --references--> `Block`  [EXTRACTED]
  app/src/main/java/com/looin/memo/export/ExportText.kt → app/src/main/java/com/looin/memo/data/Blocks.kt
- `parseLine()` --calls--> `parseStyled()`  [INFERRED]
  app/src/main/java/com/looin/memo/data/Blocks.kt → app/src/main/java/com/looin/memo/data/Spans.kt
- `parseBlocks()` --calls--> `styledText()`  [INFERRED]
  app/src/main/java/com/looin/memo/data/Blocks.kt → app/src/main/java/com/looin/memo/data/Spans.kt
- `isBlankNote()` --calls--> `parseBlocks()`  [INFERRED]
  app/src/main/java/com/looin/memo/data/NoteText.kt → app/src/main/java/com/looin/memo/data/Blocks.kt

## Import Cycles
- None detected.

## Communities (76 total, 29 thin omitted)

### Community 0 - "EditorScreen"
Cohesion: 0.17
Nodes (13): Notice, AddTagDialog(), Crumb(), EditorScreen(), ExportSheet(), FolderChoice(), FolderDialog(), FontSheet() (+5 more)

### Community 1 - "reviews.py"
Cohesion: 0.20
Nodes (12): analyse(), FeedbackError, _host(), load_reviews(), load_themes(), main(), parse_date(), parse_rating() (+4 more)

### Community 2 - "MemoDao"
Cohesion: 0.10
Nodes (3): MemoDao, NoteLink, NoteMeta

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 8 - "BlockEditor"
Cohesion: 0.05
Nodes (29): extractLinks(), applySize(), escape(), escapePlain(), normalizeSpans(), parseStyled(), remapSpans(), shiftSpans() (+21 more)

### Community 9 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 10 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 11 - "BlockType"
Cohesion: 0.13
Nodes (12): BlockType, Bullet, Divider, File, H1, H2, H3, Numbered (+4 more)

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
Cohesion: 0.25
Nodes (8): Sheet, AddTag, ConfirmTrash, Export, Folder, Font, Parent, Versions

### Community 34 - "BlockViews.kt"
Cohesion: 0.06
Nodes (3): fitSizes(), styleFor(), thinCursor()

### Community 35 - "parseBlocks"
Cohesion: 0.21
Nodes (12): Block, cleanName(), isSeparator(), isTableRow(), listNumbers(), parseBlocks(), parseLine(), parseMarks() (+4 more)

### Community 36 - "TagsTest.kt"
Cohesion: 0.18
Nodes (9): clean(), extractTags(), hasTag(), isTagLine(), normalizeTag(), renameTagIn(), tagCounts(), tagQueryAt() (+1 more)

### Community 37 - "contrast.py"
Cohesion: 0.26
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

### Community 39 - "MainActivity.kt"
Cohesion: 0.08
Nodes (4): InkTool, Eraser, Highlighter, Pen

### Community 40 - "InkStroke"
Cohesion: 0.06
Nodes (22): DrawingSession, distanceToSegment(), fitInk(), Ink, inkBounds(), InkJson, inkRefFor(), inkSamples() (+14 more)

### Community 41 - "FolderDialogKind"
Cohesion: 0.40
Nodes (5): FolderDialogKind, Create, Delete, Rename, RenameTag

### Community 43 - "json"
Cohesion: 0.28
Nodes (7): combine(), load(), main(), MatrixError, render(), score(), visual_scores()

### Community 44 - "listing.py"
Cohesion: 0.33
Nodes (6): has_emoji(), length(), lint(), main(), render(), words()

### Community 51 - "plainLines"
Cohesion: 0.22
Nodes (8): cellText(), plainLines(), matches(), preview(), hasAttachments(), safeFileName(), toMarkdown(), toPlainText()

### Community 53 - "argparse"
Cohesion: 0.36
Nodes (6): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep()

### Community 54 - "app-icon-gen.py"
Cohesion: 0.32
Nodes (4): full(), svg_items(), vd(), vd_items()

### Community 55 - "NoteRepository"
Cohesion: 0.11
Nodes (3): NoteRepository, isBlankNote(), descendantIds()

### Community 56 - "Note"
Cohesion: 0.24
Nodes (9): BackupData, backupsToDelete(), MergePlan, planMerge(), sameState(), stamp(), versionKey(), Note (+1 more)

### Community 57 - "BackupTest.kt"
Cohesion: 0.12
Nodes (5): BackupException, BackupJson, BackupContents, BackupZip, BackupTest

### Community 58 - "BackupManager.kt"
Cohesion: 0.09
Nodes (3): AutoBackup, RestoreResult, shareBackup()

### Community 59 - "VersionSheet"
Cohesion: 0.33
Nodes (3): stripSpans(), VersionSheet(), formatWhen()

### Community 61 - "TextPrefs"
Cohesion: 0.15
Nodes (10): LineSpacing, Normal, Tight, Wide, NoteFont, Default, Mono, Serif (+2 more)

### Community 63 - "Folder"
Cohesion: 0.28
Nodes (7): Folder, ancestorIds(), childFolders(), flattenFolders(), folderPath(), topLevel(), TreeTest

### Community 65 - "Text"
Cohesion: 0.31
Nodes (12): Text, Crumb(), HomeScreen(), NameDialog(), NewNoteButton(), NoteRow(), Pill(), SearchField() (+4 more)

### Community 66 - "Attachments.kt"
Cohesion: 0.07
Nodes (15): isSafeRef(), Attachments, Image, Exporter, ExportFormat, Docx, Markdown, Pdf (+7 more)

### Community 68 - ".newNote"
Cohesion: 0.22
Nodes (6): depth(), Screen, Backup, Editor, Home, Trash

### Community 69 - "BackupScreen"
Cohesion: 0.25
Nodes (8): BackupScreen(), Card(), PrimaryButton(), RestoreSource, FromAuto, FromUri, SecondaryButton(), sizeText()

### Community 72 - "Xlsx"
Cohesion: 0.31
Nodes (3): entry(), xml(), Xlsx

### Community 74 - "DrawingScreen"
Cohesion: 0.36
Nodes (5): DrawingScreen(), object@L146, ToolPill(), BarIcon(), TopBar()

### Community 75 - "Discard"
Cohesion: 0.40
Nodes (4): Discard, Deleted, Kept, Trashed

## Knowledge Gaps
- **43 isolated node(s):** `Paragraph`, `H1`, `H2`, `H3`, `Bullet` (+38 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 340 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **29 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MemoViewModel` connect `MemoViewModel` to `EditorScreen`, `Text`, `Attachments.kt`, `.flush`, `TagsTest.kt`, `BackupManager`, `.newNote`, `EditorScreen.kt`, `BlockEditor`, `BackupScreen`, `DrawingScreen`, `EditorScreen.kt`, `InkTest.kt`, `DrawingScreen.kt`, `BackupManager.kt`, `VersionSheet`, `TextPrefs`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._
- **Are the 9 inferred relationships involving `EditorScreen()` (e.g. with `Text` and `MediaBlock()`) actually correct?**
  _`EditorScreen()` has 9 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Paragraph`, `H1`, `H2` to the rest of the system?**
  _43 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MemoDao` be split into smaller, more focused modules?**
  _Cohesion score 0.09581646423751687 - nodes in this community are weakly interconnected._
- **Why does `Note` connect `Note` to `NoteVersion`, `EditorScreen`, `MemoDao`, `Text`, `TagsTest.kt`, `.newNote`, `EditorScreen.kt`, `BlockEditor`, `InkTest.kt`, `BackupTest.kt`, `BackupManager.kt`, `MemoViewModel`, `Folder`?**
  _High betweenness centrality (0.066) - this node is a cross-community bridge._
- **Should `imgdiff.py` be split into smaller, more focused modules?**
  _Cohesion score 0.11724137931034483 - nodes in this community are weakly interconnected._
- **Why does `BlockEditor` connect `BlockEditor` to `BackupManager.kt`, `TagsTest.kt`, `BlockViews.kt`, `MemoViewModel`?**
  _High betweenness centrality (0.063) - this node is a cross-community bridge._