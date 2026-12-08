# Graph Report - LooinRepository  (2026-12-08)

## Corpus Check
- 85 files · ~58,132 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 18 file(s) not represented in the graph (top: .xml 10, (none) 3, .properties 2)

## Summary
- 1357 nodes · 3482 edges · 80 communities (48 shown, 32 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 84 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `21ba5e29`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MemoViewModel
- reviews.py
- Note
- imgdiff.py
- BackupManager
- extractLinks
- Theme.kt
- EditorScreen.kt
- SizeSpan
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
- ScreenshotTest.kt
- ExportTest
- DrawingScreen.kt
- SlashCommand
- listNumbers
- argparse
- app-icon-gen.py
- NoteRepository
- BlockEditor
- .read
- BackupManager.kt
- Block
- BackupTest.kt
- TextPrefs.kt
- AutoBackup
- SpansTest.kt
- Test
- Text
- Attachments
- SpansTest
- Screen
- BackupScreen.kt
- .write
- color
- Xlsx
- DatabaseTest
- BackupZip.kt
- SlashSection
- badgeOf
- ImageLoad
- SlashMenu

## God Nodes (most connected - your core abstractions)
1. `BlockEditor` - 81 edges
2. `MemoViewModel` - 68 edges
3. `EditorScreen()` - 46 edges
4. `Block` - 45 edges
5. `SlashCommand` - 45 edges
6. `Note` - 42 edges
7. `MemoDao` - 37 edges
8. `BlockType` - 36 edges
9. `NoteRepository` - 34 edges
10. `parseBlocks()` - 31 edges

## Surprising Connections (you probably didn't know these)
- `hasAttachments()` --references--> `Block`  [EXTRACTED]
  app/src/main/java/com/looin/memo/export/ExportText.kt → app/src/main/java/com/looin/memo/data/Blocks.kt
- `parseLine()` --calls--> `parseStyled()`  [INFERRED]
  app/src/main/java/com/looin/memo/data/Blocks.kt → app/src/main/java/com/looin/memo/data/Spans.kt
- `parseBlocks()` --calls--> `styledText()`  [INFERRED]
  app/src/main/java/com/looin/memo/data/Blocks.kt → app/src/main/java/com/looin/memo/data/Spans.kt
- `isBlankNote()` --calls--> `parseBlocks()`  [INFERRED]
  app/src/main/java/com/looin/memo/data/NoteText.kt → app/src/main/java/com/looin/memo/data/Blocks.kt
- `serializeBlocks()` --calls--> `styledText()`  [INFERRED]
  app/src/main/java/com/looin/memo/data/Blocks.kt → app/src/main/java/com/looin/memo/data/Spans.kt

## Import Cycles
- None detected.

## Communities (80 total, 32 thin omitted)

### Community 0 - "MemoViewModel"
Cohesion: 0.05
Nodes (31): stripSpans(), Exporter, ExportFormat, Docx, Markdown, Pdf, Xlsx, ExportRequest (+23 more)

### Community 1 - "reviews.py"
Cohesion: 0.20
Nodes (12): analyse(), FeedbackError, _host(), load_reviews(), load_themes(), main(), parse_date(), parse_rating() (+4 more)

### Community 2 - "Note"
Cohesion: 0.06
Nodes (16): BackupData, BackupJson, backupsToDelete(), MergePlan, planMerge(), sameState(), stamp(), versionKey() (+8 more)

### Community 3 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 5 - "extractLinks"
Cohesion: 0.24
Nodes (5): backlinksTo(), extractLinks(), matches(), preview(), NoteTextTest

### Community 8 - "SizeSpan"
Cohesion: 0.16
Nodes (15): applySize(), escape(), escapePlain(), normalizeSpans(), parseStyled(), remapSpans(), shiftSpans(), sizeAt() (+7 more)

### Community 9 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 10 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 11 - "BlockType"
Cohesion: 0.12
Nodes (16): BlockType, Bullet, Callout, Code, Divider, File, H1, H2 (+8 more)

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
Nodes (11): cleanName(), codeFence(), isFenceEnd(), isSeparator(), isTableRow(), parseBlocks(), searchableText(), serializeBlocks() (+3 more)

### Community 36 - "TagsTest.kt"
Cohesion: 0.17
Nodes (7): clean(), extractTags(), hasTag(), isTagLine(), normalizeTag(), tagCounts(), TagsTest

### Community 37 - "contrast.py"
Cohesion: 0.26
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

### Community 39 - "MainActivity.kt"
Cohesion: 0.06
Nodes (6): InkTool, Eraser, Highlighter, Pen, AppearOnInsert(), pressScale()

### Community 40 - "InkStroke"
Cohesion: 0.06
Nodes (24): DrawingSession, distanceToSegment(), fitInk(), Ink, inkBounds(), InkJson, inkRefFor(), inkSamples() (+16 more)

### Community 41 - "FolderDialogKind"
Cohesion: 0.40
Nodes (5): FolderDialogKind, Create, Delete, Rename, RenameTag

### Community 43 - "json"
Cohesion: 0.28
Nodes (7): combine(), load(), main(), MatrixError, render(), score(), visual_scores()

### Community 44 - "listing.py"
Cohesion: 0.33
Nodes (6): has_emoji(), length(), lint(), main(), render(), words()

### Community 47 - "ExportTest"
Cohesion: 0.15
Nodes (3): ExportImage, safeFileName(), ExportTest

### Community 48 - "DrawingScreen.kt"
Cohesion: 0.07
Nodes (3): ToolPill(), BarIcon(), TopBar()

### Community 49 - "SlashCommand"
Cohesion: 0.06
Nodes (34): SlashCommand, Big, Bullet, Callout, Code, Date, DateTime, Delete (+26 more)

### Community 51 - "listNumbers"
Cohesion: 0.36
Nodes (5): cellText(), listNumbers(), hasAttachments(), toMarkdown(), toPlainText()

### Community 53 - "argparse"
Cohesion: 0.36
Nodes (6): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep()

### Community 54 - "app-icon-gen.py"
Cohesion: 0.32
Nodes (4): full(), svg_items(), vd(), vd_items()

### Community 55 - "NoteRepository"
Cohesion: 0.07
Nodes (14): Discard, Deleted, Kept, Trashed, NoteRepository, isBlankNote(), ancestorIds(), childFolders() (+6 more)

### Community 56 - "BlockEditor"
Cohesion: 0.14
Nodes (11): tagQueryAt(), BlockEditor, EditBlock, AttachmentImage(), MediaBlock(), MenuItem(), rememberBlink(), SmallAction() (+3 more)

### Community 59 - "Block"
Cohesion: 0.21
Nodes (3): Block, parseLine(), parseMarks()

### Community 61 - "TextPrefs.kt"
Cohesion: 0.29
Nodes (4): NoteFont, Default, Mono, Serif

### Community 63 - "SpansTest.kt"
Cohesion: 0.16
Nodes (5): renameTagIn(), chosung(), filterSlash(), slashQueryAt(), SlashTest

### Community 65 - "Text"
Cohesion: 0.40
Nodes (11): Text, Crumb(), HomeScreen(), NameDialog(), NewNoteButton(), NoteRow(), Pill(), SearchField() (+3 more)

### Community 68 - "Screen"
Cohesion: 0.40
Nodes (5): depth(), Screen, Backup, Home, Trash

### Community 69 - "BackupScreen.kt"
Cohesion: 0.08
Nodes (9): BackupScreen(), Card(), PrimaryButton(), RestoreSource, FromAuto, FromUri, SecondaryButton(), sizeText() (+1 more)

### Community 76 - "SlashSection"
Cohesion: 0.25
Nodes (8): SlashSection, Action, App, Basic, Insert, Media, Page, Text

### Community 77 - "badgeOf"
Cohesion: 0.47
Nodes (4): Badge, badgeOf(), IconBadge, TextBadge

### Community 78 - "ImageLoad"
Cohesion: 0.40
Nodes (4): ImageLoad, Loading, Missing, Ready

## Knowledge Gaps
- **86 isolated node(s):** `Paragraph`, `H1`, `H2`, `H3`, `Bullet` (+81 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 388 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **32 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Note` connect `Note` to `MemoViewModel`, `Text`, `SpansTest`, `TagsTest.kt`, `extractLinks`, `EditorScreen.kt`, `MemoViewModel.kt`, `NoteRepository`, `BackupTest.kt`, `SpansTest.kt`?**
  _High betweenness centrality (0.081) - this node is a cross-community bridge._
- **Are the 8 inferred relationships involving `EditorScreen()` (e.g. with `MediaBlock()` and `rememberBlink()`) actually correct?**
  _`EditorScreen()` has 8 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Paragraph`, `H1`, `H2` to the rest of the system?**
  _86 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MemoViewModel` be split into smaller, more focused modules?**
  _Cohesion score 0.053069420539300055 - nodes in this community are weakly interconnected._
- **Why does `BlockEditor` connect `BlockEditor` to `Test`, `MemoViewModel`, `BlockViews.kt`, `SpansTest`, `TagsTest.kt`, `SizeSpan`, `MemoViewModel.kt`, `Block`, `SpansTest.kt`?**
  _High betweenness centrality (0.070) - this node is a cross-community bridge._
- **Should `Note` be split into smaller, more focused modules?**
  _Cohesion score 0.060083594566353184 - nodes in this community are weakly interconnected._
- **Why does `MemoViewModel` connect `MemoViewModel` to `Text`, `TagsTest.kt`, `BackupScreen.kt`, `EditorScreen.kt`, `InkStroke`, `MemoViewModel.kt`, `ScreenshotTest.kt`, `DrawingScreen.kt`, `BlockEditor`, `.read`, `AutoBackup`?**
  _High betweenness centrality (0.062) - this node is a cross-community bridge._