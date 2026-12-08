# Graph Report - LooinRepository  (2026-12-08)

## Corpus Check
- 38 files · ~72,224 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 17 file(s) not represented in the graph (top: .xml 6, (none) 4, .properties 2)

## Summary
- 2033 nodes · 3643 edges · 153 communities (61 shown, 92 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 374 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a3cf0fe2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- imgdiff.py
- reviews.py
- contrast.py
- json
- replica-recon
- listing.py
- Recon map: {{app}} ({{platform}})
- argparse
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
- graphify-stop.sh
- bug-report.md
- test-plan.md
- three.min.js
- At
- Lt
- Ne
- yt
- ai
- ml
- yc
- vt
- se
- St
- nl
- ys
- yo
- Pt
- Hi
- constructor
- Ce
- xc
- Xe
- Ls
- tn
- jc
- Lc
- .set
- MainActivity.java
- re
- qc
- sn
- parse
- fe
- .setAttribute
- .copy
- eh
- .copy
- Jn
- .copy
- je
- ws
- ec
- .updateMatrix
- en
- i
- ia
- .copy
- parseObject
- GLTFLoader.js
- rh
- ca
- ct
- us
- .getHex
- la
- ge
- jn
- Kn
- en
- ol
- Na
- .setFromMatrixPosition
- t
- s
- ic
- Tt
- pl
- ht
- .constructor
- GLTFParser
- wo
- .assignTexture
- .constructor
- .constructor
- fl
- hl
- Vs
- bc
- po
- SkeletonUtils
- ac
- $c
- fa
- oc
- .constructor
- _i
- uc
- constructor
- .copy
- rc
- Uo
- Zc
- an
- .parse
- cn
- dn
- fn
- hn
- ln
- on
- pn
- un
- GLTFLoader
- .loadTextureImage
- json
- GLTFMaterialsPbrSpecularGlossinessExtension
- GLTFCubicSplineInterpolant
- GLTFLightsExtension
- .bind
- ht
- .toJSON
- tc
- Wl
- .copySRGBToLinear
- .copyLinearToSRGB

## God Nodes (most connected - your core abstractions)
1. `Lt` - 135 edges
2. `vt` - 90 edges
3. `tn` - 65 edges
4. `St` - 60 edges
5. `Ce` - 59 edges
6. `sn` - 53 edges
7. `se` - 49 edges
8. `At` - 37 edges
9. `en` - 35 edges
10. `Pt` - 35 edges

## Surprising Connections (you probably didn't know these)
- `ws()` --indirect_call--> `Tt()`  [INFERRED]
  game/vendor/three.min.js → game/vendor/three.min.js  _Bridges community 60 → community 63_
- `o()` --indirect_call--> `i()`  [INFERRED]
  game/vendor/three.min.js → game/vendor/three.min.js  _Bridges community 100 → community 67_
- `constructor()` --indirect_call--> `t()`  [INFERRED]
  game/vendor/three.min.js → game/vendor/three.min.js  _Bridges community 116 → community 87_
- `constructor()` --indirect_call--> `i()`  [INFERRED]
  game/vendor/three.min.js → game/vendor/three.min.js  _Bridges community 116 → community 67_
- `r()` --indirect_call--> `t()`  [INFERRED]
  game/vendor/three.min.js → game/vendor/three.min.js  _Bridges community 145 → community 87_

## Import Cycles
- None detected.

## Communities (153 total, 92 thin omitted)

### Community 0 - "imgdiff.py"
Cohesion: 0.12
Nodes (17): compare(), edges(), gray(), main(), _over_white(), _paeth(), PngError, read_png() (+9 more)

### Community 1 - "reviews.py"
Cohesion: 0.20
Nodes (12): analyse(), FeedbackError, _host(), load_reviews(), load_themes(), main(), parse_date(), parse_rating() (+4 more)

### Community 2 - "contrast.py"
Cohesion: 0.26
Nodes (9): check(), colours(), default_pairs(), flatten(), luminance(), main(), parse_hex(), ratio() (+1 more)

### Community 3 - "json"
Cohesion: 0.29
Nodes (7): combine(), load(), main(), MatrixError, render(), score(), visual_scores()

### Community 4 - "replica-recon"
Cohesion: 0.15
Nodes (12): Output, replica-recon, Step 1: scope, Step 2: list the sources, Step 3: screen inventory, Step 4: user flows, Step 5: components, Step 6: inferred data model (+4 more)

### Community 5 - "listing.py"
Cohesion: 0.33
Nodes (6): has_emoji(), length(), lint(), main(), render(), words()

### Community 6 - "Recon map: {{app}} ({{platform}})"
Cohesion: 0.18
Nodes (10): Components, Core loop, Feature matrix, Flows, Inferred data model, Out of scope (cannot or should not be cloned), Recon map: {{app}} ({{platform}}), Screens (+2 more)

### Community 7 - "argparse"
Cohesion: 0.36
Nodes (6): build_patterns(), is_binary(), main(), norm_hex(), render(), sweep()

### Community 8 - "replica-backend"
Cohesion: 0.20
Nodes (9): Auth, Database, Email and jobs, Integrations, Output, Payments, replica-backend, Security checklist (+1 more)

### Community 9 - "replica-build"
Cohesion: 0.20
Nodes (9): Definition of done, per screen, Output, replica-build, Step 1: the shell, Step 2: the vertical slice, Step 3: screen by screen, Step 4: the build log, The rules (+1 more)

### Community 10 - "replica-brand"
Cohesion: 0.22
Nodes (8): Output, replica-brand, Step 1: the name, Step 2: the checks, run, not assumed, Step 3: palette, Step 4: logo brief, Step 5: voice, Step 6: the sweep

### Community 11 - "replica-deploy"
Cohesion: 0.22
Nodes (8): Output, replica-deploy, Step 1: preflight, Step 2: production services, Step 3: host and domain, Step 4: watch it, Step 5: mobile, if there is an app, The rules

### Community 12 - "replica-entrepreneur"
Cohesion: 0.22
Nodes (8): Output, replica-entrepreneur, Step 1: collect, Step 2: rank, Step 3: three lists, Step 4: the fix plan, Step 5: the angle, The rules, which are not negotiable

### Community 13 - "replica-test"
Cohesion: 0.22
Nodes (8): Output, replica-test, Step 1: the plan, Step 2: automate what you can, Step 3: click through the rest, Step 4: report bugs, Step 5: fix loop, The rule

### Community 14 - "replica-architect"
Cohesion: 0.25
Nodes (7): Output, replica-architect, Step 1: the stack, Step 2: the schema, Step 3: the API, Step 4: the parts that bite, Step 5: build order

### Community 15 - "replica-design"
Cohesion: 0.25
Nodes (7): Output, replica-design, Step 1: measure, do not guess, Step 2: write the tokens, Step 3: component specs, Step 4: build the primitives, The rules

### Community 16 - "replica-diff"
Cohesion: 0.25
Nodes (7): Output, replica-diff, Step 1: feature parity, Step 2: layout diff, Step 3: behaviour diff, Step 4: the report, What parity means here

### Community 17 - "replica-launch"
Cohesion: 0.25
Nodes (7): Output, replica-launch, Step 1: landing page, Step 2: pricing, Step 3: store listing, Step 4: launch plan, The rules

### Community 18 - "Architecture: {{your app}} (a rebuild of {{app}}'s core features)"
Cohesion: 0.29
Nodes (6): API, Architecture: {{your app}} (a rebuild of {{app}}'s core features), Build order, Schema, Stack, The parts that bite

### Community 19 - "Deploy checklist: {{your app}}"
Cohesion: 0.33
Nodes (5): Deploy checklist: {{your app}}, Domain, Preflight (all must pass), Production, Watch

### Community 25 - "three.min.js"
Cohesion: 0.03
Nodes (23): as(), bind(), br(), copy(), Eo, es(), getValue(), is() (+15 more)

### Community 29 - "yt"
Cohesion: 0.06
Nodes (5): Aa, bt, li(), Ra, yt

### Community 30 - "ai"
Cohesion: 0.07
Nodes (6): ai, Jl, kl, Ql, vl(), Yl

### Community 31 - "ml"
Cohesion: 0.08
Nodes (5): Al, el, ml, Rl, Tl()

### Community 32 - "yc"
Cohesion: 0.09
Nodes (3): rt, xs, yc

### Community 36 - "nl"
Cohesion: 0.06
Nodes (7): n(), dl, il(), Ml(), nl, parseShapes(), zl

### Community 38 - "yo"
Cohesion: 0.09
Nodes (9): ds(), F(), G(), k(), V(), z(), jo, qo (+1 more)

### Community 39 - "Pt"
Cohesion: 0.06
Nodes (4): jt(), Jt, Pt, Dt()

### Community 40 - "Hi"
Cohesion: 0.15
Nodes (10): er(), Hi(), ji(), ki(), nr(), qi(), tr(), vi() (+2 more)

### Community 41 - "constructor"
Cohesion: 0.15
Nodes (15): _allocateTargets(), _applyPMREM(), _blur(), _cleanup(), fromCubemap(), fromEquirectangular(), fromScene(), _fromTexture() (+7 more)

### Community 42 - "Ce"
Cohesion: 0.08
Nodes (3): Ce, sh, ts()

### Community 44 - "Xe"
Cohesion: 0.17
Nodes (21): ao(), co(), eo(), go, ho(), io(), ja(), ka() (+13 more)

### Community 45 - "Ls"
Cohesion: 0.10
Nodes (4): Ls, i(), sc, yn()

### Community 54 - "parse"
Cohesion: 0.11
Nodes (12): bindSkeletons(), ei, ii, mc(), parse(), parseAnimations(), parseImages(), s() (+4 more)

### Community 56 - ".setAttribute"
Cohesion: 0.19
Nodes (6): Co, Ga, mn, Pa, So, Yh()

### Community 59 - ".copy"
Cohesion: 0.14
Nodes (3): No, Oo, zo

### Community 60 - "Jn"
Cohesion: 0.12
Nodes (7): Et, Jn, ni, ti, Tt(), Xn(), yi()

### Community 63 - "ws"
Cohesion: 0.07
Nodes (38): bi(), bs, Ei(), fi(), gi(), mi(), f(), h() (+30 more)

### Community 66 - "en"
Cohesion: 0.22
Nodes (4): hh, Si(), Ti(), uh()

### Community 67 - "i"
Cohesion: 0.22
Nodes (5): cl, i(), load(), c(), vc

### Community 70 - "parseObject"
Cohesion: 0.22
Nodes (3): $l, parseObject(), Ts

### Community 71 - "GLTFLoader.js"
Cohesion: 0.18
Nodes (11): addMorphTargets(), addPrimitiveAttributes(), addUnknownExtensionsToUserData(), assignExtrasToUserData(), createAttributesKey(), createDefaultMaterial(), createPrimitiveKey(), createDracoPrimitive() (+3 more)

### Community 73 - "ca"
Cohesion: 0.16
Nodes (6): Ah, ca, clone(), fh, Mh, ya

### Community 75 - "us"
Cohesion: 0.20
Nodes (8): cs, v(), S(), y(), g(), us(), b(), M()

### Community 84 - "Na"
Cohesion: 0.25
Nodes (4): Ba, Ko, Na, _o

### Community 87 - "t"
Cohesion: 0.28
Nodes (4): t(), l(), o(), p()

### Community 88 - "s"
Cohesion: 0.36
Nodes (7): s(), C(), G(), H(), O(), U(), z()

### Community 92 - "ht"
Cohesion: 0.33
Nodes (3): dt(), Qe(), ut()

### Community 96 - ".assignTexture"
Cohesion: 0.14
Nodes (3): GLTFMaterialsClearcoatExtension, GLTFMaterialsTransmissionExtension, GLTFMaterialsUnlitExtension

### Community 97 - ".constructor"
Cohesion: 0.14
Nodes (5): Ao, ci, Da, Mo, pi()

### Community 100 - "hl"
Cohesion: 0.29
Nodes (3): hl, ul, o()

### Community 103 - "po"
Cohesion: 0.33
Nodes (3): fo(), mo(), po

### Community 109 - "$c"
Cohesion: 0.67
Nodes (4): $c(), intersectObject(), intersectObjects(), Kc()

### Community 113 - "_i"
Cohesion: 0.50
Nodes (3): gn(), _i(), o()

### Community 116 - "constructor"
Cohesion: 0.19
Nodes (14): compileCubemapShader(), compileEquirectangularShader(), _compileMaterial(), constructor(), d(), u(), $h(), Io (+6 more)

### Community 117 - ".copy"
Cohesion: 0.13
Nodes (4): _a, Do, Fo, Ho

### Community 122 - ".parse"
Cohesion: 0.15
Nodes (4): GLTFBinaryExtension, GLTFDracoMeshCompressionExtension, GLTFMeshQuantizationExtension, GLTFTextureTransformExtension

### Community 138 - ".loadTextureImage"
Cohesion: 0.22
Nodes (3): GLTFTextureBasisUExtension, GLTFTextureWebPExtension, resolveURL()

### Community 139 - "json"
Cohesion: 0.26
Nodes (3): main(), pack(), shrink()

### Community 141 - "GLTFCubicSplineInterpolant"
Cohesion: 0.29
Nodes (3): computeBounds(), getNormalizedComponentScale(), GLTFCubicSplineInterpolant

### Community 144 - "ht"
Cohesion: 0.33
Nodes (4): bo, ht(), setFromCartesianCoords(), setFromVector3()

## Knowledge Gaps
- **92 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Lt` connect `Lt` to `ht`, `.fromJSON`, `three.min.js`, `Ne`, `ai`, `ml`, `yc`, `ys`, `Pt`, `Ce`, `Ls`, `re`, `qc`, `sn`, `fe`, `.setAttribute`, `.copy`, `.copy`, `je`, `ws`, `ec`, `.updateMatrix`, `rh`, `us`, `.applyMatrix3`, `ge`, `jn`, `.setFromMatrixPosition`, `.addVectors`, `t`, `s`, `ic`, `.constructor`, `wo`, `.constructor`, `.constructor`, `.constructor`, `constructor`?**
  _High betweenness centrality (0.100) - this node is a cross-community bridge._
- **Should `imgdiff.py` be split into smaller, more focused modules?**
  _Cohesion score 0.11724137931034483 - nodes in this community are weakly interconnected._
- **Why does `vt` connect `vt` to `ht`, `.fromJSON`, `three.min.js`, `yt`, `ai`, `ml`, `nl`, `Pt`, `.set`, `sn`, `.setAttribute`, `eh`, `.copy`, `.copy`, `ws`, `ec`, `.copy`, `us`, `.applyMatrix3`, `.setFromMatrixPosition`, `.addVectors`, `s`, `ic`, `.constructor`, `.constructor`, `fl`, `Vs`, `.constructor`, `.toArray`, `constructor`, `.copy`?**
  _High betweenness centrality (0.060) - this node is a cross-community bridge._
- **Should `three.min.js` be split into smaller, more focused modules?**
  _Cohesion score 0.03099099099099099 - nodes in this community are weakly interconnected._
- **Why does `tn` connect `tn` to `ht`, `.copySRGBToLinear`, `.copyLinearToSRGB`, `three.min.js`, `yc`, `yo`, `.set`, `.setAttribute`, `.copy`, `ws`, `.updateMatrix`, `en`, `parseObject`, `ca`, `.getHex`, `.setFromMatrixPosition`, `t`, `ic`, `ht`, `.constructor`, `.constructor`, `fl`, `Vs`, `.setStyle`, `constructor`, `.copy`?**
  _High betweenness centrality (0.039) - this node is a cross-community bridge._
- **Should `At` be split into smaller, more focused modules?**
  _Cohesion score 0.05656565656565657 - nodes in this community are weakly interconnected._
- **Should `Lt` be split into smaller, more focused modules?**
  _Cohesion score 0.05365402405180388 - nodes in this community are weakly interconnected._