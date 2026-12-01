# Test volume and problem-resolution strategy — analysis and proposal

**Date:** 2026-11-30 · **Scope:** Mantle (`repo/`) + TinkersConstruct (`tinkers/`), every release line · **Status:** adopted
2026-11-30 (D1–D8 = option 1, §14). Phase 1 (text edits §11.1–11.9, flake ledger) applied the same day: Mantle `c5176183`,
Tinkers `e9a53a778f`, `rerere` enabled. Phase 2 (the §11.10 tools 1–3 with self-tests) applied the same day: Mantle
`d71e60a8` / `2f047b29` / `d416000d`, gate result in §12. §1–§10 are the analysis as proposed. Builds on [`2026-11-25-upgrade-architecture-analysis.md`](2026-11-25-upgrade-architecture-analysis.md)
(R1–R5): it keeps R1 (contract tests) and the per-phase and end-of-release reviews, and finally specifies R5 (scripted backports),
which was adopted on 2026-11-25 and never built.

**The request (user):** cut how many times the test suite is run, and find a more assertive way to resolve problems and
conflicts.

---

## 1. TL;DR

- **Measured:** between 2026-07-16 and 2026-11-30 the sessions ran at least **1,153 Gradle commands = 1,250 task invocations**
  (+ 42 script-driven executions): **109 full `runClientUiTest`**, 193 filtered ones, 153 full `runGameTestServer`, 241 `build`,
  ≈ 38 h of Gradle wall-clock. The Tinkers 3.18.2 patch alone (one datagen provider + JSON, two lines) took **9 full uitest
  runs, 6 full gametest runs, ≥ 15 builds, 7 agent rounds and ≈ 5 h**; the minimum that certifies what shipped is 2 full uitest
  runs (one per line).
- **A single full battery is not the expensive part** (26.2: build ≈ 3–4 min, gametest ≈ 2.5 min, full uitest ≈ 6.5 min). The
  cost is the **round** around it (30–70 min of agent time each) and the number of rounds: the full battery is attached to
  *every* implementer round, to the version bump, to every review-fix round and to every line.
- **Five causes** explain almost all repeats (§3): (1) "every round ends with the full battery" is written into the agent
  definitions; (2) the release battery runs **before** the release review, whose findings then invalidate it; (3) findings that
  do not change shipped behaviour (tests, docs) are fixed before the tag and re-certified on every line; (4) a red run is
  answered with another full run (11 of the 19 red full runs were the locked-screen GL failure, retried blindly up to 6 times;
  one flaky scenario cost 4 full runs in 3.18.2); (5) each backport line repeats the whole sequence.
- **Proposal:** verification **tiers** chosen from the diff (§5), **one certification battery per released line**, run once on
  the release-candidate head after the reviews and the version bump (§6), a **carry-forward rule** for test-only / docs-only /
  datagen-identical diffs after the certification (§5.3), a **failed-only rerun + flake ledger** policy (§8), a per-line minimum
  for backports with `git rerere`, patch-id checks and separate adaptation commits (§7), and a triage protocol that demands a
  narrow reproduction and a sourced root cause before a fix (§9).
- **Estimated effect** (§10): 3.18.2 — full uitest 9 → 2, rounds 7 → 4, ≈ 4.8 h → ≈ 3.1 h of agent time; post-M8 patch — 12 →
  4–5 full uitest, 20 → ≈ 12 rounds; M8 — 14 → 6 full uitest, but only ≈ 10–15 % of the milestone's time (a port's cost is the
  port).

---

## 2. How it was measured

Source: the Claude Code session transcripts of this workspace (`~/.claude/projects/C--Users-aleja-DEV-New-Tinkers`, 294 `.jsonl`
files, 937 MB, main sessions and subagents). A script collected every tool call whose command names `gradlew`, de-duplicated by
tool-use id, split multi-statement commands, classified the tasks and filters (`-PuitestOnly`, `-PuitestTags`, `-PgametestOnly`,
`--tests`), and joined each command with its completion (foreground result, or the background task notification) for duration
and exit status. Times are local (UTC−3).

Limits, so the numbers are read correctly:
- **Lower bound.** Loops (`foreach ($l in '1211','1214','1215') { … }`) count once; 42 executions of ad-hoc battery scripts
  (`run.ps1`, `battery.ps1`, `release-battery.ps1`, …) are counted separately because the Gradle line lives in the script. For
  3.18.2 the scripted runs were added by hand from the transcript.
- Status is unknown for foreground commands cut by the 3-minute tool timeout ("?" below).
- A red run is not always a failure: mutation ("red first") runs are red by design. Declared red/mutation runs are reported
  separately (from the command description).
- Sessions before 2026-07-16 (the 1.21.1 port) are not in these transcripts.
- The scan scripts (Python, ≈ 300 lines in all) are not committed: they read private session transcripts and belong to the
  workspace, not to either repository. Keeping them as a workspace-level script is tooling item 8 in §11.10, because the
  success measures of §12 are this same scan run again.

---

## 3. Diagnosis

### 3.1 Totals (2026-07-16 → 2026-11-30)

| Kind | Runs | Green | Red | ? | Median green run | Timed total |
|---|---|---|---|---|---|---|
| `runClientUiTest`, full | **109** (+ ≥ 3 scripted) | 79 | 19 | 11 | 3.8 min (26.2 today: 6.3–6.7) | 6.2 h |
| `runClientUiTest`, filtered | 193 | 83 | 91 (65 declared red/mutation) | 19 | 1.5 min | 5.3 h |
| `runGameTestServer`, full | 153 (+ ≈ 35 scripted) | 91 | 52 (21 declared) | 10 | 0.9 min (26.2: ≈ 2.5) | 2.6 h |
| `runGameTestServer`, filtered | 43 | 11 | 27 (12 declared) | 5 | 0.9 min | 0.9 h |
| `build` (includes the unit suite) | 241 | 203 | 19 | 19 | 1.8 min (p90 4.7) | 6.2 h |
| `test` (all / `--tests`) | 14 / 76 | 6 / 33 | 7 / 37 (26 declared) | 1 / 6 | 1.2 / 1.6 min | 2.2 h |
| `runData` / `runServerData` | 124 | 76 | 36 | 12 | 0.8 min | 2.0 h |
| `compileJava` (port error loop) | 292 | 63 | 194 (expected) | 35 | 0.7 min | 6.6 h |
| **All** | **1,250** | | | | | **≈ 37.9 h** |

Two readings:
- The full uitest suite is 16 % of the Gradle time. **Run time is not the problem; the count of rounds is.** In the three most
  recent work items Gradle was 42–62 % of the agents' wall-clock (M8 6.2 h of 12.8 h; post-M8 patch 4.1 h of 9.8 h; 3.18.2
  ≈ 2.95 h of 4.8 h). The rest is the agent reading, waiting, polling and reporting around each run.
- Filtered runs are used well (193, most of the red ones deliberate). The targeted layer already exists and works; the policy
  simply does not let it *replace* a full run anywhere.

### 3.2 Per work item (the `nt-*` agent era)

| Work item | Window | Full uitest (red) | Filtered uitest | Full gametest | `build` | Gradle | Agent rounds | Released lines |
|---|---|---|---|---|---|---|---|---|
| M8 (26.2 port) | 11-27 21:24 → 11-29 11:28 | 14 (2) | 52 | 21 | 27 | 6.2 h | 13 porter + 8 review + 3 runner + 1 architect (12.8 h) | 1 |
| Post-M8 patch (3.18.1 / 3.17.1 / 3.11.6) | 11-29 11:29 → 22:30 | 12 (2) | 47 | 21 | 33 | 4.1 h | 10 porter + 7 review + 3 runner = 20 (9.8 h) | 3 |
| Tinkers 3.18.2 / 3.17.2 | 11-30 12:16 → 17:15 | **9** (2) | 13 | 6 | 11 (+ 2 in scripted batteries, + 2 jar builds) | ≈ 2.95 h | 3 porter + 2 review + 2 runner (4.8 h) | 2 |

Full uitest runs per released line: M8 14, post-M8 patch 4, 3.18.2 4.5. The target of this proposal is ≤ 1.5.

### 3.3 The 3.18.2 patch, run by run

Shipped change: `AbstractToolItemModelProvider` (a datagen provider), 29 regenerated `items/*.json`, 63 generated display models,
5 hand-written model parents. Every later commit on `26.2` was a doc, a unit test, a uitest scenario, the version bump, or a
provider change whose `runData` wrote 0 files (commit classes from `git log --name-only`):

| Time | Agent | Line | What ran | Why | Needed to certify the release? |
|---|---|---|---|---|---|
| 12:16–13:24 | porter | 26.2 | red-first unit + uitest slice, `runData`, `build`, slice green, mutation slice, `build` + gametest, **full uitest (red: rod control, 9 px)**, **full uitest (green)** | fix + "full battery" | no (targeted evidence was already complete; the full run found a test flake, not a product bug) |
| 13:24–13:32 | reviewer | — | read-only | "ship"; 1 minor (unit test too weak), 1 nit | — |
| 13:33–14:43 | porter | 26.2 → 26.1.2 | 26.2: `build` only (right-sized). 26.1.2: datagen ×2, `build`, mutation slice, gametest, **full uitest (red: same rod flake)**, **full uitest with diagnostics (green)**, steadying fix on both lines (`build` + slice ×2), **full uitest (green)** | backport + flake hunt | one of the three |
| 14:44–15:24 | runner | both | **full battery ×2** (build + gametest + full uitest per line) | version bump (`gradle.properties`) | this would be the certification — but it ran *before* the release review |
| 15:25–15:36 | reviewer (Fable) | — | read-only | "ship"; 3 minors (addon broken-model regression, javelin scenario cause, unit test gaps) + a docs note | — |
| 15:36–17:03 | porter | both | 7 filtered uitest runs, datagen ×2 (0 files written), **full battery ×2** (scripted), jars ×2 | minors fixed before the tags | no: test-only + docs + a datagen change with byte-identical output |

Totals: 9 full uitest runs (4 attributable to one flaky scenario: 2 red, 1 diagnostic, 1 confirmation), 6 full gametest runs.
Full batteries per line: 3 on 26.2, 3 on 26.1.2. Needed: 1 per line.

### 3.4 Why the suite gets repeated — ranked

1. **The full battery is welded to every round.** `nt-porter`'s definition says "Implements, verifies with the full battery";
   the workspace guide says "after runtime-affecting changes run `test`, `runGameTestServer` and/or `runClientUiTest`" with no
   notion of *which part*; the COMMANDS profile table says "phase gates, release: everything". In the post-M8 patch each of the
   7 implementer rounds on 26.2 ended with a full uitest run (12:20, 13:43, 16:37, 17:15, 17:59, 19:38, 21:33), each for a diff
   of 1–9 main files.
2. **Certification before review.** In 3.18.2 the bump battery (both lines) ran 14:44–15:24 and the Fable release review started
   at 15:25; its findings cost two more full batteries. In M8 the release battery and the bump commits predate the slime-bounce
   blocker the end-of-milestone review found, so the battery was repeated and the tags moved to later heads (already recorded as
   an M8 lesson). Reviews find what batteries cannot (the `mantle_range` gap of 3.17.1, inherited vanilla behaviour that
   disappeared): running them last guarantees a repeat.
3. **No rule for findings that do not change what ships.** The 3.18.2 release-review minors were two test changes, a docs note
   and one provider fix with identical output; all were fixed before the tag and both lines were fully re-certified.
   `RELEASE-TAGS.md` reinforces it: "the battery on that commit is green" — any commit after the battery forces a new battery.
4. **Red answered with a rerun.** 11 of the 19 red full uitest runs died in under a minute — the GL-init failure of a locked
   screen, going by the run descriptions ("AMD GL flake") and the M4 notes: 3 in a row on 10-21, 7 in a row on 11-18 ("third…
   sixth attempt"), 1 on 11-27. The rod scenario's intermittent control cost 4 full runs across two lines
   because its failure message did not carry enough state to diagnose from one red run, and the first diagnosis was wrong
   ("particles left by an earlier scenario"; the cause was the scenario's own iron hook). The javelin scenario's first stated
   cause ("the body keeps turning") was also wrong and became a release-review finding with its own round.
5. **Per-line repetition.** A backport line repeats implement → battery → bump battery → review-fix battery. In 3.18.2 the
   cherry-picks to 26.1.2 were clean and the regenerated data byte-identical, yet the line got 5 full uitest runs.
6. **Scope growing inside a patch** (post-M8): two behaviour changes and a tests/docs round entered after the first review, each
   with its own implement → review → battery cycle (20 agent rounds for one patch).

### 3.5 What the full runs actually caught

Of the 68 full uitest runs from 2026-11-25 on: 51 green, 9 without a recorded status, 8 red — 1 environment (GL init), 1 deliberate
(seven mutations in one run: an efficient pattern, keep it), 2 the rod flake, and 4 real (M7 Phase 4 runtime on 11-27; the M8
pre-port guard fixes on 11-27, cause not inspected for this analysis; two runs on the 26.1.2 backport on 11-29 that found
line-specific bugs: effect icons through the `extract*` hooks and `setScreen(null)` leaving the server menu open).

So: (a) a full run is worth it **the first time a body of change meets a line**, including a backport line — the 26.1.2 finding
is the proof, and the reason this proposal keeps one full certification per released line instead of trusting identical
cherry-picks; (b) the *repeats* after that first run found nothing in this period.

---

## 4. Established practice this builds on

| Practice | Source | What is taken from it |
|---|---|---|
| Test impact analysis: run the tests mapped to the changed files, plus new and previously failing tests; **fall back to all tests** for changes the map cannot reason about; run everything at a set periodicity | [Hammant, "The Rise of Test Impact Analysis"](https://martinfowler.com/articles/rise-test-impact-analysis.html); [Azure Pipelines TIA](https://learn.microsoft.com/en-us/azure/devops/pipelines/test/test-impact-analysis) | §5: a path → tier/tag map with a safe fallback; the certification battery is the periodic "run all" |
| Staged pipeline: fast stages first, each later stage adds confidence at more cost | [Fowler, "DeploymentPipeline"](https://martinfowler.com/bliki/DeploymentPipeline.html) | §5–6: tiers; the expensive stage runs once on the candidate |
| Test pyramid: push a check to the lowest level that can make it; do not duplicate checks across levels | [Vocke, "The Practical Test Pyramid"](https://martinfowler.com/articles/practical-test-pyramid.html) | §9: a bug found by a uitest gets a unit/gametest guard when one can express it (3.18.2 did this with `ToolItemModelUseStatesTest`) |
| Non-deterministic tests: the usual cause is lack of isolation; rebuild a clean starting state per test; poll with a timeout instead of sleeping; **quarantine** with a cap and a time limit | [Fowler, "Eradicating Non-Determinism in Tests"](https://martinfowler.com/articles/nonDeterminism.html) | §8: suite-level baseline reset, quarantine ledger with limits |
| Flaky tests: one immediate retry removes most flake-caused failures; persistently flaky tests leave the gating run and are run and tracked separately | [Gradle, "How we handle flaky tests"](https://blog.gradle.org/how-we-handle-flaky-tests-in-gradle); [Google Testing Blog, 2016](https://testing.googleblog.com/2016/05/flaky-tests-at-google-and-how-we.html) (only the header and comment thread of this post could be fetched; nothing is quoted from its body) | §8: retry once, then quarantine; never a blind full rerun |
| Review comments carry a severity; minor ones do not block; approve when the change improves the code even if imperfect | [Google eng-practices: the standard of code review](https://google.github.io/eng-practices/review/reviewer/standard.html), [review comments](https://google.github.io/eng-practices/review/reviewer/comments.html); [Conventional Comments](https://conventionalcomments.org/) (`(blocking)` / `(non-blocking)` / `(if-minor)`) | §6.2: findings labelled blocking / non-blocking; non-blocking ones go to the next patch |
| `git rerere` replays a recorded conflict resolution when the same conflict recurs; `cherry-pick` uses it (`--rerere-autoupdate` / `--no-rerere-autoupdate`) | [git-rerere](https://git-scm.com/docs/git-rerere), [git-cherry-pick](https://git-scm.com/docs/git-cherry-pick) | §7.3 |
| Patch ids identify "the same change" across branches regardless of line numbers; `git cherry` lists which commits have no equivalent upstream | [git-patch-id](https://git-scm.com/docs/git-patch-id), [git-cherry](https://git-scm.com/docs/git-cherry) | §7.1: classify each backported commit as identical / same patch / adapted |
| `git bisect run <script>`: exit 0 good, 1–127 bad, 125 skip | [git-bisect](https://git-scm.com/docs/git-bisect) | §9.4: "since when is this broken" with the narrowest test |
| Gradle test filtering (`--tests`), tests skipped when inputs are unchanged, `--rerun` to force | [Gradle: Testing in Java & JVM projects](https://docs.gradle.org/current/userguide/java_testing.html) | already used (`build` runs the unit suite once; a later `test` is UP-TO-DATE) |

Not adopted: coverage-based automatic test selection (Develocity Predictive Test Selection, JaCoCo-derived maps). The suites that
cost time here are a game client and a game server, not JVM unit tests; a file-level map kept by hand is enough at this size, and
the Azure guidance itself says selection pays off when a run is long (this one is 6.5 min).

---

## 5. Verification tiers

### 5.1 The tiers

| Tier | Runs | Typical cost (26.2) |
|---|---|---|
| **T0** | nothing | 0 |
| **T1** | `build` (compiles everything, runs the unit suite) | 3–4 min |
| **T2** | `build` + the changed/added tests + the proof of its class (table below) | 4–8 min |
| **T3** | `build` + full `runGameTestServer` + the uitest slice of the touched area + `smoke` | 8–10 min |
| **T4 — certification** | `build` + full gametest + full uitest on OpenGL (+ the Vulkan slice on 26.2+ when render code changed since the last certified tag) + datagen golden diff clean + jar metadata check + PNG sample review | 13–20 min |

`runGameTestServer` is always run whole: it takes 1–2.5 min, a filter saves nothing worth a rule. The uitest is the suite to
slice.

### 5.2 Change class → tier

CROSS is checked first (a file matching CROSS is CROSS), then the first matching row wins per file; a commit range takes the
**highest** tier of its files and the union of the commands. There is no "comments" class: a comment-only `.java` edit is
classified by its path. Phase 2 added `TOOLING` (T0: `scripts/**`, `hotswap.ps1`), `GEN-CACHE` (T0:
`src/generated/resources/.cache/**`) and non-shipped repository files under DOC; the rules live in
`repo/scripts/verify-tier/tier-rules.psd1` and in COMMANDS.md "Verification tiers".

| Class | Paths | Tier | Proof / command |
|---|---|---|---|
| CROSS (checked first) | registration holders, `TConstruct.java`, `TinkerClient`, `**/mixin/**`, `**/network/**`, `*.mixins.json` (at the root of `src/main/resources`, not `META-INF`), `META-INF/**` (mods.toml, access transformer), the switches that keep test code inert (`GameTestHooks.isGametestEnabled()` in `TinkerGameTestRegistration#init`, `UiTestScenarios.isActive()` and its call sites in Mantle `ClientEvents`), a GAMETEST / UITEST-FW / UITEST file whose diff adds or removes an event hook, a `static {` initializer or a guard line (`@EventBusSubscriber`, `@SubscribeEvent`, `isActive(`, `isGametestEnabled(`, `mantle.uitest`; `TinkerUiTestScenarios` is loaded in every client and inert only through `isActive()`), `build.gradle`, dependency / Minecraft / NeoForge versions in `gradle.properties` | T4 | everything |
| DOC | `docs/**`, `**/*.md`, `LICENSE*`, `.gitignore`, `.gitattributes`, workspace `CLAUDE.md` / `PROGRESS.md` | T0 | the path list itself |
| VERSION | `gradle.properties` where only `mod_version` / `mantle_version` / `mantle_range` lines changed | T1 | `build`, then read `META-INF/neoforge.mods.toml` inside the jar: versions and ranges; `mantle_range` checked against the Mantle tag it names |
| UNIT | `src/test/**` | T1 | `build` (+ mutation proof for a new guard) |
| GAMETEST | `src/main/java/**/gametest/**`, `src/gametest/**`, generated `structure/gametest/**` | T2 | `build` + full gametest |
| UITEST | Tinkers `src/main/java/**/client/uitest/**`, `src/uitest/**` | T2 | `build` + the changed scenarios **alone** and **inside their tag slice** (order matters), green twice; mutation proof for a new assert |
| UITEST-FW | Mantle `src/main/java/slimeknights/mantle/client/uitest/**` | T2 now | `build` + `"-PuitestTags=suite,smoke"`; the next T4 covers the rest |
| DATAGEN | provider classes (`*Provider.java`, `*Generator.java` under a `data` package) — a hand-kept allow-list, because `data` packages also hold runtime code. Excluded: `library/client/data/**` (`MaterialPartTextureGenerator`, `AbstractPartSpriteProvider`, `AbstractMaterialSpriteProvider` run in game through `ClientGeneratePartTexturesCommand`) and any provider referenced from non-data code (`VillagerTradeProvider`, read by `TradeGameTests`). Mantle's `slimeknights.mantle.data` is mostly runtime: only `GenericDataProvider`, `BuiltinRegistryTagProvider` and `datamap/*Provider` (plus `datagen/*Provider`) are datagen. A changed public `library/**` provider also needs a unit test of the changed branch (identical Tinkers output does not cover addons) | T2 | `runData` + `runServerData` + `Test-GeneratedUnchanged.ps1`. **Output byte-identical ⇒ done (T1).** Otherwise the changed generated paths decide (next two rows) |
| GEN-CLIENT | `src/generated/resources/assets/**`, `src/main/resources/assets/**` | T2/T3 | `build` + uitest `render` slice + the scenarios of the feature |
| GEN-SERVER | `src/generated/resources/data/**`, `src/main/resources/data/**` | T2/T3 | `build` + full gametest (+ `jei` slice when recipes changed) |
| RUNTIME | any other `src/main/java/**` | T3 | area slice from the map below |
| UNKNOWN | anything else | T4 | safe fallback, as in test impact analysis |

Area map for RUNTIME (uitest tags as defined in `UiTestTags` / `TinkerUiTestScenarios`; checked against the scenario inventory
in phase 2 — every tag exists and has scenarios — and kept in the tool's `tier-rules.psd1`; a RUNTIME path no row matches gets
`smoke` and a note):

| Touched | uitest slice |
|---|---|
| `smeltery/**`, `fluids/**`, Mantle `fluid/**`, `transfer/**` | `fluid` |
| `tables/**`, station screens | `station` |
| `plugin/jei/**` | `jei` |
| other `plugin/**` | `compat` |
| `tools/**`, `library/tools/**`, `library/modifiers/**`, item models | `render,armor` + the id tokens of the feature (e.g. `use_model_,_pose,zoom_,scope_`) |
| `client/**`, `library/client/**`, Mantle `client/**` (not `book`, not `uitest`) | `render,gui` |
| Mantle `client/book/**` | `book` |
| `world/**`, `gadgets/**`, `shared/**`, `common/**` | `smoke` (their logic is guarded by gametests) |

Every slice also includes `smoke`.

### 5.3 When each tier runs

| Moment | Tier |
|---|---|
| Iterating on a fix (red first → green → mutation) | the narrowest test only (`--tests`, `-PuitestOnly`, one gametest) |
| A commit ("green step") | the tier of that commit's diff, never above T3 |
| Handing a range to review | the tier of the range, never above T3. Reviews are read-only and do not need a battery behind them |
| Milestone phase gate | compile phases T1; datagen phase T2 (`smoke`); **runtime phase: one full uitest at the end of the phase**; compat phase `"-PuitestTags=jei,compat"` (the profile table already says this; the agent definitions overrode it) |
| Release candidate (all reviews done, bump committed, scope frozen) | **T4, once per released line** |
| After a T4 | the carry-forward rule |

**Carry-forward rule.** A green T4 at commit `C` remains the certification of head `H` when the classes of `C..H` are only DOC,
VERSION, UNIT, GAMETEST, UITEST, or DATAGEN with byte-identical output. Run only what those classes ask for, and record both
commits in the tag message ("certified at `C`; `C..H`: test-only + docs"). Anything else in `C..H` ⇒ a new T4 — which is the
reason to do the reviews first.

Caveat stated plainly: gametest and uitest classes live in `src/main` and ship in the jar (inert unless `-Dmantle.uitest` /
the gametest server enables them), so the jar's bytes do change with a test-only commit; what carries forward is the
certification of *behaviour*, and `build` proves the jar still assembles.

### 5.4 Guarantees kept

- R1 contract gametests run whole at T2 (when touched), T3 and T4 — unchanged.
- Every fix still gets a guard, red first, with a mutation proof.
- Each released line still gets one full battery on (an ancestor of) the tagged commit, with PNG sampling and the client-log
  greps.
- The per-phase reviews and the Fable end-of-release review stay; they move earlier.
- The datagen golden diff stays a gate of T4.

What is given up: finding a cross-area regression *one round earlier*. It is still found at T4, where the diff to bisect is the
whole patch instead of one round. Section 3.5 is the evidence that this trade is cheap; §12 lists it as a risk.

---

## 6. Release flow, reordered

### 6.1 Patch

1. **Plan with a frozen item list.** User decisions the items need are asked together, up front. Later ideas and "found on the
   way" bugs go to the next patch unless they meet a blocking rule (6.2).
2. **Implement on the newest line**, per item: guard red first, fix, mutation proof, tier of the diff (≤ T3).
3. **One review of the whole candidate range, before any full battery.** For a small patch (one theme, about ten commits or
   fewer) this *is* the release review (Fable) — see decision D7. Larger patches keep the per-group Opus reviews and end with
   the Fable one.
4. **One fix round for the batch of findings** (6.2), then a read-only delta review limited to those fixes.
5. **Backport** to the other lines (§7), tier of each line's diff.
6. **Version bump commits on every line.**
7. **T4 once per line**, sequentially (the uitest cannot run in parallel), by `nt-runner`. A red result goes through §8/§9,
   never straight to a rerun.
8. Jars from the certified heads, tag drafts, user OK, tags, then the "as released" docs (T0).

Against the 3.18.2 sequence this removes: the full battery after the fix, the two bump batteries that preceded the release
review, and the two batteries after the release-review minors.

### 6.2 Findings: what blocks, what waits

The reviewer labels each finding with severity, **ship impact** (does fixing it change what a player, a server or an addon
gets?) and the tier needed to verify the fix.

A finding is fixed before the tag when it is any of:
1. a blocker or important finding (crash, data loss, save or network incompatibility, wrong gameplay);
2. a behaviour change against the previous release that the patch did not intend, for players **or addons** (3.18.2's M2:
   a tool model without a `broken` override lost its broken model);
3. the guard of a shipped fix does not prove the fix (passes with the fix removed, or no positive control) — the release would
   claim something untested;
4. a false statement in something that ships with the tag: the tag message, release notes, the migration guide's "fixed in".

Everything else — stronger asserts on a guard that already goes red without the fix, scenario robustness, calibration,
comments, performance nits, refactors — goes to a **"Deferred findings"** list in the plan and is picked up by the next patch
or the next milestone's Phase 0.5. A flaky scenario is handled by §8, not by this list.

Rules that keep rounds from multiplying:
- Findings are fixed **in one batch per review**, not one round per finding.
- A delta review verifies the fixes and what they could have broken. New non-blocking observations it makes go to "Deferred
  findings"; they do not open a round.
- At most two review passes per release (review + delta). A third needs a blocker.

Applied to 3.18.2's release review: M2 blocks (rule 2) and is verified at T1 (unit test + `runData` wrote 0 files); N6 is a
T0 fix (rule 4); M3 (javelin cause/limit) and M4 (unit test gaps) are test-only — deferred, or fixed at T2 if the scenario is
unreliable. No full battery follows any of them.

### 6.3 Milestone

Unchanged in shape (the phases of the M8 plan), with three edits: phase gates use §5.3; the end-of-milestone Fable review
runs **before** the release battery and the bump; the release battery is the single T4. One full uitest baseline on the old
line (reference run) and the "all mutations in one run" proof stay as they are.

---

## 7. Backport lines

### 7.1 Classify each backported commit

| Class | Test | Meaning |
|---|---|---|
| **identical** | `git cherry-pick -x` applies cleanly; `git cherry <line> <source>` marks the commit `-` (same patch id); for generated data, `runData` (+ `runServerData`) leaves the tree clean, i.e. the regenerated files equal the cherry-picked blobs | the same change met the same surrounding code |
| **same patch** | clean pick, same patch id, but the touched files differ elsewhere between the lines | same change, different context |
| **adapted** | conflict resolved by hand, or a follow-up adaptation commit was needed | line-specific code |

### 7.2 Minimum verification per line

| Step | identical / same patch | adapted |
|---|---|---|
| `build` (unit) + full gametest | yes | yes |
| The change's own guards (new scenarios alone and in their slice) | yes | yes |
| Mutation proof on the line | one representative guard when the guard is a calibrated pixel assert; otherwise none (it was proven on the source line with the same code) | every adapted guard |
| Datagen golden diff | yes when the change regenerates data | yes |
| **T4** | **once, at the line's release head** | once, at the line's release head |

A line that is released gets exactly one T4. The 26.1.2 backport of the post-M8 patch is why this is not relaxed further: the
first full run on that line found two line-specific bugs that no clean cherry-pick predicts. A line that receives the commits
but is *not* released in the same pass gets no T4 until its release.

### 7.3 Fewer and cheaper conflicts

- **Cascade, newest to oldest.** Pick from the nearest already-adapted line, not always from the newest: the `ResourceLocation`
  adaptation made for 1.21.10 applies unchanged to 1.21.8, 1.21.5 and 1.21.3.
- **Keep the pick and the adaptation apart.** `git cherry-pick -x <sha>` untouched when it applies; line-specific edits in a
  following commit `fix(<line>): adapt <what> (<why>)`. When the pick itself conflicts, resolve minimally and say what was
  adapted in the message body. The patch-id check and later picks stay meaningful.
- **Enable `rerere`** in both repositories: `git config rerere.enabled true` (and `rerere.autoUpdate false`, so a replayed
  resolution is reviewed with `git diff` before `git add`). Verified locally: a linked worktree resolves `rr-cache` to the main
  repository's `.git/rr-cache` (`git rev-parse --git-path rr-cache` in `nt-bp-2612/tinkers`), so every line's worktree shares
  the recorded resolutions. It replays only when the conflict text matches, which is the common case inside a version family
  and for a fix-up re-picked onto a line that already conflicted once.
- **Do not put line-specific text in code.** The only conflict of the 3.18.2 backport was a javadoc sentence naming the
  version ("3.18.2" vs "3.17.2"); a second commit existed just to rewrite such comments. Version numbers belong in the plan, the
  migration guide and the tag message, which differ per line anyway.
- **Check completeness with `git cherry -v <line> <source-range>`** before the line's T4: every intended commit must show `-`
  or be listed as adapted.
- After a conflicted sequence, end with `git status` clean and no sequencer state (the 3.18.2 run needed `--skip` and `--quit`
  to clear a leftover empty pick).

### 7.4 R5, specified

`repo/scripts/backport/Invoke-Backport.ps1 -Commits <shas> -Lines <26.1.2,1.21.11,…>`: per line, in that line's worktree —
cherry-pick `-x` in order, stop at the first conflict and report the file and hunk; classify each commit (7.1); run
`Get-VerificationTier` on the result; run that tier; write one table (line × commit: class, tier run, counts, failed ids). The
deferred 3.18.2 backport to five intermediate lines is the natural first use.

---

## 8. Flaky and failing uitest runs

### 8.1 The pattern behind the flakes so far

`trimmed_armor` / `aoe_outline_high_contrast` (a `clear @s` racing the next scenario's setup), `trimmed_armor` again (a server
menu left open), the zoom scenarios (order), the rod control (the scenario's own Magnetic particles through a translucent
hotbar slot), the javelin (body yaw offset left by the previous scenario; failed when run alone). All are **state that leaks
into a scenario** — Fowler's "lack of isolation" — and each was fixed inside one scenario. Between two scenarios the suite
itself does only two things: it calls the finished scenario's own `cleanup` and centers the cursor (`UiTestSuite#endScenario`
→ `cleanupScenario`, then `startScenario`; read on `26.2`). Everything else is left to each scenario's discipline. (Until phase 4: the
suite now resets a verified baseline between scenarios, §12.)

### 8.2 On a red uitest run

1. **No full rerun.** Read `uitest-results.json`; keep the PNG and the log.
2. **Environment first:** a client that died before the world (no `mantle:suite_setup`, run under a minute) is the locked
   screen or GL init — fix the environment, do not count it as a test result, do not retry in a loop.
3. **Rerun the failed ids only**, twice alone, then once with the scenario that ran before each of them (the suite logs
   `uitest: [n/N] <id>`): `runClientUiTest "-PuitestOnly=<prev>,<failed>"`. About 1.5 min per run.

| Alone | With its predecessor | Class | Next step |
|---|---|---|---|
| red | — | deterministic | product bug or wrong test: §9 |
| green | red | order-dependent (isolation) | fix the leak at its source (suite baseline or the leaking scenario); a test-only diff |
| green ×2 | green | intermittent | flake ledger entry; decide by 8.3 |

### 8.3 Certification with a flake

A T4 whose only red results are scenarios that then pass alone twice and with their predecessor is **green with a flake note**
when: at most 2 scenarios are involved, none of them is the only guard of a fix shipping in this release, and each gets a
ledger entry. More than 2 ⇒ systemic ⇒ stop and investigate. The tag message says so ("103/103; `<id>` passed on targeted
rerun, see the flake ledger"). This replaces the second and third full runs of 3.18.2 by three 1.5-minute runs. (Decision D3.)

### 8.4 Ledger and quarantine

`tinkers/docs/uitest-flakes.md`: id, first seen (date, line, run), symptom with the measured values, hypothesis, status. A
scenario seen flaky twice without a fix is **quarantined**: it keeps running but its failure is recorded as `warn: flaky: …`
(the suite and the Gradle task already treat `warn:` results as non-failing). Limits: at most 3 scenarios in quarantine, none
for longer than one patch or one milestone, and never the only guard of a shipped fix. A quarantined scenario does not count
as coverage in `boundary-contracts.md` until it is back.

### 8.5 Admission of a new scenario

Before it joins the suite: green alone twice, green inside its tag slice twice (3.18.2's scenarios were green in their slice,
one was red in the full order and one was red alone), mutation proof recorded with both measured values, and the checklist
below.

### 8.6 Deterministic-setup checklist (author and reviewer)

- **State the whole starting state**, do not inherit it: game mode, position, yaw and pitch **and** body/head rotation
  (`yBodyRot`, `yHeadRot` and their previous-tick fields), selected hotbar slot, inventory (`UiTestContext#clearInventory()`),
  no effects, no open menu (`setScreen(null)`), cursor parked.
- **No side effects from the props:** materials and modifiers with traits that add effects, particles or sounds (iron →
  `magnetic`) are not used unless they are the subject.
- **Passes alone and after any neighbour.** Server work goes through `runOnServer`; nothing depends on a command sent earlier.
- **Wait for a condition, not for ticks**, when the state is observable (item in hand, menu open, use ticks ≥ n), with a
  timeout that names what it waited for.
- **Pixel asserts:** a positive and a negative control in the same frame; the limit at the midpoint of the measured red and
  green values, both recorded; regions calibrated on at least three runs (alone, slice, full); no translucent background behind
  the measured region, or mask it.
- **A failure message that diagnoses in one run:** measured value, limit, and the surrounding state (effects, particle count,
  nearby entities, rotations, open menu).
- **A stated cause about vanilla behaviour cites the decompiled method or a discriminating measurement** (see §9.3).

### 8.7 Suite hardening (Mantle; tooling items in §11)

- **Baseline reset in `startScenario`** (recommended): effects, particles, body/head rotation, open menu, hotbar slot,
  carried item — the checklist's state, applied by the suite, plus a self-check scenario (`mantle:baseline_reset`). The
  particle-clearing call on 26.2 is not verified here.
- **State dump on failure** (recommended): on any failed phase the suite writes `<id>.fail.txt` next to the PNG with the
  state listed above. This is what would have made the first red rod run sufficient.
- **Pre-flight** (recommended): refuse to launch the client when the session is locked or another Gradle/Java of the workspace
  is alive. Detecting the lock (e.g. a running `LogonUI.exe`) is a heuristic to verify on this machine.
- **Retry once inside the suite** (optional, D4): a failed scenario is cleaned up, reset and run again; a pass is recorded as
  `warn: flaky (first attempt: …)`. Gradle's own practice is one immediate retry; the risk is hiding a real intermittent
  rendering bug, which the ledger limits are there to contain.
- **Shuffled order** (optional): `-PuitestShuffle=<seed>` to surface order dependencies on purpose, once per milestone
  Phase 0.5.

---

## 9. Problem resolution protocol

### 9.1 Stop, capture, classify

A red result stops the queue: no further run is started to "see if it passes". Capture the head commit, the command, the
failing ids, the log excerpt, the PNG. Then classify — one decision, a few minutes:

| Class | Signs | First experiment |
|---|---|---|
| Environment | client or server died before the suite started; `atio6axx`; missing assets; a stale NeoGradle cache path | pre-flight; the COMMANDS troubleshooting table |
| Test defect | passes alone / fails in order; value near its limit; red on an unrelated diff | §8.2 |
| Product regression | red after a diff that touches the area; the guard was green at the previous tag | narrowest reproduction (9.2), then the diff |
| Pre-existing product bug | the same guard is red on the previous tag or line | record it; it is a new item, not part of this round, unless it blocks the guard |
| Line-specific | red on one line only | compare the decompiled sources of the two versions for the API in the stack or frame |

### 9.2 Reproduce at the narrowest level

Unit test < one gametest < one uitest scenario < slice < full. If no test at a lower level expresses the failure, write it
first and see it red. Only the narrow test is run while iterating.

### 9.3 Root cause before fix

Before changing code, write one statement in the plan or the report: *what happens, because of what, shown by which evidence,
and which alternative was ruled out by which observation.* A claim about vanilla or NeoForge behaviour cites the decompiled
class and method; a claim about timing or state cites a measurement that separates the hypotheses (the yaw log that settled
the javelin: 50° alone, 8.4° after the shield scenario, 2.5° in the full run). Two wrong causes in 3.18.2 each cost a
fix → run loop, and one became a release-review finding.

### 9.4 "Since when"

When the diff does not show the cause in about 15 minutes: `git bisect run` with a script that runs the narrow test and maps
its result to 0 / 1 / 125 (125 when the commit does not build). With the daemon off, each step is a cold start, so ≈ 6 steps
for 60 commits is still under a full battery round. Across release lines the existing worktrees answer "since which Minecraft
version" in at most three checks.

### 9.5 Fix, prove, right-size

Fix; mutation proof at the narrow level; then the tier of the diff (§5). Push the guard down when a lower level can hold it.

### 9.6 Escalation counts hypotheses, not runs

- `nt-runner`: first unexpected failure → the failed-only reruns of §8.2 (they are part of its recipe), then report and stop.
- `nt-porter`: after **two refuted hypotheses**, or three narrow runs that added no information, stop and write the state
  down; the next step is `nt-architect` (as today).
- Anything found on the way that is not needed to make the current guard green is listed for the user, not fixed in the round.

### 9.7 Parallel work in the same checkouts

One Gradle run at a time is already a rule; reviewers and analysis agents stay read-only; anything that builds a second line
uses that line's worktree. A change spanning both repositories is committed in Mantle first (composite build).

---

## 10. Re-costing under the proposal

Estimates, not measurements. They assume the same findings, the same flake, and no new failure class; historical red rate of
full uitest runs is ≈ 17 % (19/109 overall, 6/35 in the last three work items), now answered by failed-only reruns.

### 10.1 Tinkers 3.18.2 / 3.17.2

| Round | Then | Proposed |
|---|---|---|
| Fix on 26.2 | red-first + slices + `build` + gametest + **2 full uitest** (68 min) | the same without gametest and full uitest: assets-only change ⇒ T2 with the `render` slice (≈ 50 min) |
| Review | Opus review (8 min), later Fable release review (11 min) | one Fable review of the candidate (≈ 11 min) |
| Fixes + backport | two porter rounds (71 + 87 min), **3 + 2 full uitest** on the way | one round: M2 at T1, test fixes at T2, cherry-picks, per-line T2 (≈ 70 min) |
| Bump + certification | two full batteries before the review, two after (40 min + part of the 87) | bump, then **T4 ×2** (≈ 30 min of Gradle); if the rod flake shows: 3 targeted reruns, a test-only fix at T2, carry-forward (≈ 55 min in all) |

| | Then | Proposed |
|---|---|---|
| Full uitest runs | 9 | 2 |
| Full gametest runs | 6 | 2–4 |
| Agent rounds | 7 | 4 |
| Gradle time | ≈ 2.95 h | ≈ 1.7 h |
| Agent wall-clock | ≈ 4.8 h | ≈ 3.1 h (−35 %) |

### 10.2 Post-M8 patch (three lines)

Then: 12 full uitest runs, 21 full gametest, 33 builds, 20 rounds, 9.8 h. Proposed: T4 once on 26.2 at scope freeze, once on
1.21.1, twice on 26.1.2 (the first one legitimately red on line-specific bugs, the fix being RUNTIME ⇒ a second T4) = **4–5
full uitest runs**; ≈ 12 rounds if the three behaviour decisions are batched; ≈ 6.5 h (−30 to −35 %). A third of that saving
depends on the scope freeze, i.e. on decisions being asked and answered together.

### 10.3 M8

Then: 14 full uitest runs, 21 full gametest, 27 builds, 25 rounds, 12.8 h. Proposed: the old-line baseline, one after the
pre-port guards, one at the end of Phase 4, the 26.1.2 reference run, the all-mutations run, the release T4 = **6 full uitest
runs**; the compat phase and the review-fix rounds use slices; the Fable review precedes the bump and the release battery.
Saves ≈ 1 h of Gradle and two to three rounds: **≈ 10–15 %** of the milestone. The 52 filtered runs and the 28 compile loops
are the port itself and stay.

### 10.4 Across the three

Full uitest runs 35 → 12–13 (−63 %); agent rounds 52 → ≈ 38.

---

## 11. Proposed edits and tooling (phase 1 applied 2026-11-30, phase 2 tools 1–3 applied 2026-11-30)

> **Applied 2026-11-30 (phase 1):** §11.1–11.9 and item 6 of §11.10 (the flake ledger) were applied as written, plus the
> "planned" markers and the D7 rule where reviews are described (`nt-reviewer.md`, workspace `CLAUDE.md`).
> **Applied 2026-11-30 (phase 2):** items 1–3 of §11.10 (`repo/scripts/verify-tier`, `repo/scripts/battery`,
> `repo/scripts/backport`, each with a README and a `Test-*.ps1` self-test); the "planned" markers were replaced by real
> usage, together with the phase-1 gate review's findings F1–F10 (§12). Items 4, 5, 7, 8 are not built.

### 11.1 Workspace `CLAUDE.md` → Workflow — **recommended**

Replace the "Verification" bullet with:

```markdown
- **Verification is sized to the diff (tiers; table in COMMANDS.md "Verification tiers").** The full battery (build + unit +
  `runGameTestServer` + full `runClientUiTest`) is a **certification**: it runs once per released line, on the
  release-candidate head, after the reviews and the version bump — not after every change.
  - T0 docs-only: nothing. T1 unit tests, comments, version bump: `build` (a bump also checks the jar's `neoforge.mods.toml`).
  - T2 test-only or datagen-only: `build` + the changed tests (gametest: the whole server run; uitest: the changed scenarios
    alone **and** in their tag slice) / `runData` + `runServerData` + golden diff (byte-identical output ⇒ done).
  - T3 runtime change: `build` + `runGameTestServer` + the uitest slice of the touched area + `smoke`.
  - T4 certification: everything, once. A green T4 at commit C still certifies head H when C..H is only docs, tests, a
    version bump or datagen with identical output (`Get-VerificationTier`); say so in the tag message.
  - A milestone's runtime phase ends with one full uitest; no other phase gate needs it.
  - Reviews come **before** T4. Findings are fixed in one batch; a finding that does not change what ships goes to the
    plan's "Deferred findings" unless a blocking rule applies (COMMANDS.md "Review findings").
  - A red run is never answered with a full rerun: rerun the failed ids (alone, then with their predecessor), classify
    (environment / test isolation / product), fix at the narrowest level (COMMANDS.md "Red runs").
  - Prefer a full `build` over incremental `compileJava` (incremental hides errors in untouched files). Missing coverage =
    ADD a gametest/uitest scenario as part of the change. Manual `runClient` smoke tests are the last resort.
```

### 11.2 `.claude/agents/nt-porter.md` — **recommended**

- Description: "Implements, verifies with the full battery and commits per green step." → "Implements, verifies each step
  with the tier its diff needs (the full battery only when the brief asks for a certification) and commits per green step."
- Working method, replace the "Prefer a full `build`…" bullet with:

```markdown
- Verification is sized to the diff (workspace `CLAUDE.md`, COMMANDS.md "Verification tiers"): iterate on the narrowest test;
  per commit run the tier of that commit, at most T3 (`build` + gametest + the uitest slice of the area + `smoke`). Do not
  run the full `runClientUiTest` unless the brief says "certification" or you are closing a milestone's runtime phase. State
  in the report which tier ran and why.
- A red result stops the queue. Reproduce it with the narrowest test, write the root cause with its evidence (decompiled
  method or a discriminating measurement) before the fix, and never rerun a whole suite to see whether it passes. A failed
  uitest scenario is rerun alone and with its predecessor (COMMANDS.md "Red runs"). After two refuted hypotheses, stop and
  report.
- Review findings: fix the whole batch in one round. Fix what the brief marks blocking; list the rest under "Deferred
  findings" in the plan.
- Backports: `git cherry-pick -x`, line-specific edits in a separate `fix(<line>): adapt …` commit, no version numbers in
  code comments, `git cherry -v` to confirm the line has every commit.
- New uitest scenario: the deterministic-setup checklist and the admission runs (COMMANDS.md).
```

### 11.3 `.claude/agents/nt-runner.md` — **recommended**

Add to Scope:

```markdown
- **Certification (T4):** commit the version bump first, then per line, one at a time: `build`, `runGameTestServer`, full
  `runClientUiTest` (pre-flight: screen unlocked, no leftover Java). Report counts, the head commit and the durations.
- **A red uitest run:** do not rerun the suite. Rerun the failed ids alone (twice) and each with the scenario that ran before
  it; report the classification table and stop. A client that died before the world loaded is an environment failure: report
  it, do not retry in a loop.
- **A change after a green T4:** run `Get-VerificationTier <certified>..HEAD`; if it reports only docs, tests, a version bump
  or identical datagen, run just that tier and report "certified at <sha>, carried forward"; otherwise report that a new T4 is
  needed and stop.
```

### 11.4 `.claude/agents/nt-reviewer.md` — **recommended**

Replace the Findings line of the output with:

```markdown
- **Findings:** each with severity (blocker / important / minor / nit), `file:line`, a concrete failure scenario, a suggested
  fix, **ship impact** (does the fix change what a player, a server or an addon gets: yes / no), **blocking: yes / no** with
  the rule (blocker or important; unintended behaviour change against the previous release; the guard of a shipped fix does
  not prove it; a false statement in the tag message, release notes or guide), and the **tier** that verifies the fix.
- A delta review checks the fixes and what they could have broken. New non-blocking observations go under "Deferred", not
  under Findings.
- Flag any stated root cause that is not backed by the decompiled source or a measurement.
```

### 11.5 `.claude/agents/nt-architect.md` — optional

Plans state a **verification budget**: the tier of each phase gate and the planned number of full uitest runs.

### 11.6 `repo/docs/COMMANDS.md` — **recommended**

- New section "Verification tiers" (§5.1–5.3 of this document: tier table, class table, area map, carry-forward rule).
- New section "Review findings" (§6.2) and "Red runs" (§8.2–8.4, §9.1), with the failed-only recipe:

```powershell
$r = Get-Content "<tinkers>\run\clientUiTest\uitest-results.json" -Raw | ConvertFrom-Json
$ids = $r.PSObject.Properties | Where-Object { $_.Value -notmatch '^(ok$|warn:)' } | ForEach-Object { ($_.Name -split ':')[-1] }
& "<tinkers>\gradlew.bat" -p "<tinkers>" runClientUiTest "-PuitestOnly=$($ids -join ',')"
```

- "Profiles" table: the last row ("Runtime phase, phase gates, release → everything") becomes "End of a milestone's runtime
  phase; release certification (T4) → everything" and a row "Patch work, review hand-off → the tier of the diff".
- "Adding a scenario": the checklist of §8.6 and the admission runs of §8.5.
- Troubleshooting: "uitest client dies in `glfwCreateWindow`" → add "one failure is enough; six retries on 2026-11-18 changed
  nothing".

### 11.7 `repo/docs/RELEASE-TAGS.md` — **recommended**

- Line 21–22: "Counts are the ones from the battery run on the release commit" → "…from the certification battery: run on the
  release commit, or on an ancestor of it when every later commit is docs, tests, a version bump or datagen with identical
  output; then the message names both commits."
- Checklist item 2: "The battery on that commit is green…" → "The certification covers that commit (COMMANDS.md
  'Verification tiers', carry-forward rule), and its counts are in the message."

### 11.8 Roadmap "Global constraints" — optional

"Gate per milestone: `build` + unit + `runGameTestServer` + `runClientUiTest` all green" → add "as one certification at the
release head; phase gates follow the tiers".

### 11.9 Git configuration — **recommended** (user's OK needed: it is configuration)

`git config rerere.enabled true` and `git config rerere.autoUpdate false` in `repo` and `tinkers` (the worktrees inherit both
and share `rr-cache`).

### 11.10 Tooling

| # | Tool | What | Size | |
|---|---|---|---|---|
| 1 | `repo/scripts/verify-tier/Get-VerificationTier.ps1 -Repo <path> -Range <A..B>` | classifies the changed paths (§5.2 table + area map kept in a data file), prints the classes, the tier and the exact commands; unknown path ⇒ T4; exit code = tier. Self-test on a throwaway repo, like `Test-VerifyGenerated.ps1` | small (≈ ½ session) | **recommended** — applied 2026-11-30 (Mantle `d71e60a8`) |
| 2 | `repo/scripts/battery/Invoke-Battery.ps1 -Repo <path> -Tier <n> [-Tags …]` | pre-flight (locked screen, leftover Java), runs the tier's tasks in order, stops at the first failure, on a red uitest prints the failed ids and the failed-only command, writes `build/battery/<sha>.json` (tier, counts, durations) as the certification record. Replaces the ad-hoc `battery.ps1` / `run.ps1` / `release-battery.ps1` scripts rewritten in the scratchpad at least ten times | small (≈ ½ session) | **recommended** — applied 2026-11-30 (Mantle `d416000d`) |
| 3 | `repo/scripts/backport/Invoke-Backport.ps1` | §7.4 (R5) | medium (≈ 1 session) | **recommended**, before the five-line 3.18.2 backport — applied 2026-11-30 (Mantle `2f047b29`) |
| 4 | Mantle `UiTestSuite`: baseline reset per scenario + `mantle:baseline_reset` self-check + state dump on failure | §8.7 | medium; a Mantle change with its own guards and a T4 | **recommended** — applied 2026-11-30 (Mantle `9eca2f0a`, `f739a836`; phase 4 result in §12) |
| 5 | Mantle `UiTestSuite`: retry once (`warn: flaky`), `UiTestTags.QUARANTINE`, `-PuitestShuffle` | §8.4, §8.7 | medium | optional (D4) |
| 6 | `tinkers/docs/uitest-flakes.md` | the ledger of §8.4, seeded with the six known cases of §8.1 | trivial | **recommended** — applied 2026-11-30 |
| 7 | One Gradle invocation for a T4 (`build runGameTestServer runClientUiTest`) to save two cold starts (≈ 1–2 min) | not verified that the three tasks behave in one invocation | trivial | optional |
| 8 | Workspace-level run-count scan (`New Tinkers/.claude/scripts/`, outside both repositories) | the measurement of §2, parameterised by date window; prints the tables of §3.1–3.2 | small | optional (needed once per pilot/milestone to check §12's measures) |

Explicitly not proposed: enabling the Gradle daemon (the process-hygiene rule exists for a reason), coverage-based test
selection, running the uitest in parallel, dropping any guard.

---

## 12. Adoption phases and gates

| Phase | Content | Gate |
|---|---|---|
| 0 | The user answers D1–D8 | — |
| 1 | Text edits 11.1–11.8, the flake ledger (item 6), `rerere` if approved | T0; a reviewer reads the edited agent definitions against this document |
| 2 | Tools 1–3 with their self-tests | the self-tests green; `Get-VerificationTier` replayed on the 3.18.2 history must report: `98b4de0535` T2/T3 (assets), `125b5c4489` T1, `42f7e001a8` T2-uitest, `646ba52fcc` T1 (version), `2aee9d877b` T2-datagen, `9e1638235a` T1, `fc5d164c9e` T2-uitest |
| 3 | **Pilot: the deferred 3.18.2 backport to 1.21.11, 1.21.10, 1.21.8, 1.21.5, 1.21.3** (five lines, with the `TRIDENT` fix on 1.21.11) under the new flow | per line: one T4; measure with the transcript scan of §2 |
| 4 | Suite hardening (tool 4, optionally 5) | Mantle T4; the six known flakes replayed: each must be either impossible after the reset or diagnosed by the state dump |
| 5 | M9 opens with the verification budget in its plan | — |

**Phase 2 result (2026-11-30): gate passed.**
- Self-tests green: `Test-VerificationTier.ps1` 47/47, `Test-Battery.ps1` 36/36 (parsers on fixtures, dry-run plans, full runs
  against a fake checkout pair), `Test-Backport.ps1` 16/16.
- `Get-VerificationTier` replayed on the 3.18.2 history (each commit as `<sha>^..<sha>`), all as expected: `98b4de0535`
  T2/T3 (assets, datagen, uitest), `125b5c4489` T1 (unit), `42f7e001a8` T2 (uitest), `646ba52fcc` T1 (version), `2aee9d877b`
  T2 (datagen; T1 with `-DatagenIdentical`, which is what `runData` writing 0 files showed), `9e1638235a` T1 (unit),
  `fc5d164c9e` T2 (uitest). The whole `v26.2-3.18.1..v26.2-3.18.2` range: T2/T3, no carry-forward (GEN-CLIENT, DATAGEN).
- One real plumbing run: `Invoke-Battery -Repo repo -Tier 1` (Mantle `build` 114 s + Tinkers `build` 326 s) green, 867 unit
  tests (2 skipped), jar version lines recorded, record `repo/build/battery/<sha>.json`, nothing left to sweep.
- `Invoke-Backport -Lines 26.1.2 -DryRun` on the shipped 3.18.2 commits: four `present`, `98b4de0535` and `2aee9d877b`
  `present (adapted)`, nothing new on the line.
- Lock detection: verified only unlocked on this machine (input desktop `Default`, no `LogonUI.exe`); the locked case cannot
  be produced by an agent without locking the user's session (scripts/battery README).
- The phase-1 gate review's findings F1–F10 were applied with phase 2 (CROSS first, DATAGEN allow-list, carry-forward
  wording, failed-only guard, uitest environment rule, T4 list, D7 text, flake ledger facts, this status, the tag template).

**Phase 4 result (2026-11-30): gate passed** (tool 4 only; tool 5 not in scope, D4 = option 1).
- **Built** (Mantle `UiTestBaseline`, `UiTestSuite`, `UiTestSelfChecks`; `repo/docs/COMMANDS.md` "Baseline reset between scenarios" and
  "State dump on failure"): before every scenario and after the last, the player goes back to the spawn state of the run (position,
  yaw/pitch with `yBodyRot`/`yBodyRotO`/`yHeadRot`/`yHeadRotO` and the hand sway aligned, game mode, hotbar slot), empty inventory resent
  whole, no effects, no screen or menu (server too), no item in use, keys released, no fishing hook, fire/air/health/food/hurt reset, first
  person camera on the player, HUD shown, no particles, ticks unfrozen, entities spawned during the run removed (and kept out when their
  chunk reloads). Time and weather untouched (the suite does not set them; the dump logs them). The server half waits 2 ticks for the
  previous cleanup's commands; the suite then waits for the client to see the reset and verifies it; leftovers fail the previous scenario.
  Cost in the full run: 104 resets, 390 ticks (about 20 s, 3.75 ticks each), slowest 47 ticks.
- **Self-check `mantle:baseline_reset`** (tags `suite`, `smoke`, `world`): dirties survival mode, a shield in use in hotbar slot 3, a rod
  with its hook, Speed, fire, a pig, the player moved and turned, a server chest menu, third person, hidden HUD, the held use key, the
  body and head off the view, particles and a client-only stack; no cleanup. Mutations, `-PuitestOnly=baseline_reset`: reset doing
  nothing → red, 20 problems (and `mantle:suite_setup` red); body realignment skipped → red, `body yaw 150.5 … expected 100.5`; only the
  changed slots sent → red, `slots [5: 1 minecraft:dirt]` (and `jei_tool_inventory_transfer` red).
- **State dump:** `<id>.fail.txt` next to the PNG plus one log line; the Tinkers use state model scenarios' local "around the player"
  suffix (`25ceb46b76`) removed as redundant (Tinkers `e3c2ea5929`, with the unit test `UiTestBaselineTest`, 3 cases).
- **Found by the first T4 with the reset:** a ghost stack. `jei_tool_inventory_transfer`'s cleanup closes the tool menu (its grid goes
  back through `Inventory#placeItemBackInInventory`, which sends the slot straight to the client past the menu's sent-slot cache) and
  clears the server inventory, which then matches that cache and is never sent: the client kept 2 planks in hotbar slot 1 for the rest of
  the run, invisible before the reset verified it. Fix in the suite: the reset resends the whole inventory (`sendAllDataToRemote`).
- **Six flakes replayed:** see the ledger (`tinkers/docs/uitest-flakes.md`, "Phase 4 replay"): #3, #6 impossible after the reset; #1, #2
  practically eliminated (a 2-tick margin plus the reset's verification: a timing margin, not a guarantee);
  #4 partly (use-driven zoom ends with `stopUsingItem`; the helmet zoom is Tinkers state, diagnosed by the dump's FOV modifier); #5 was
  the scenario's own hook, diagnosed by the dump. Javelin "body yaw before aligning": -50.0° alone, after `use_model_shield_blocking`, in
  the slice and in the full run (before: 50°, 8.4°, 2.5°). Replays green: javelin alone, shield + javelin, rod alone.
- **Battery** (`Invoke-Battery -Repo repo -Tier 4`, record `repo/build/battery/622366fa03….json`, green): Mantle `build`, Tinkers `build`
  **870 unit** (868 + 2 skipped; +3), Mantle `runData` + `runServerData` + golden diff clean (datagen untouched, run because T4 lists it;
  Tinkers datagen not touched and not run), `runGameTestServer` **199/199**, full `runClientUiTest` **104/105 ok + the known
  `warn: mantle:world_upgrade`** (103 scenarios + `mantle:suite_setup`; +1 scenario). Two full uitest runs: the first red (the ghost
  stack, a suite-code fix followed), the second green. No Vulkan slice: no render code changed. PNG sample (javelin, tinker station,
  baseline_reset) reviewed.
- **Tool friction (first real use):** the T4 client-log check counted the 13 passing `item_atlas_grid` lines as missing textures (fixed,
  Mantle `ca339e14`, self-test case red with the old pattern); `Get-VerificationTier` exits with the tier, so a T2 shows as a failed
  command in shells that report non-zero exits (by design, documented); `Invoke-Battery` has no build-less uitest step, so filtered
  iteration runs Gradle directly (as COMMANDS says for iterating).
- **Open:** once, in a 4-scenario filtered run after `jei_crafting_station_slot`, the self-check's cast fishing hook was gone before the
  control (no bobber on the client, cause not found); the hook is now placed next to the player instead of cast and the control reports the
  server's hooks: green in the 2 runs after it and in the T4. The slowest reset (47 ticks) is not attributed (the suite logs only totals).

**Review of phases 2 + 4 (2026-11-30, one review of both):** 0 blocker, 2 important, 10 minor/nit. Fixed in one batch (T0, tooling and
docs; proof = the self-tests: `Test-Battery.ps1` 37 → 50, `Test-VerificationTier.ps1` 47 → 54, each new guard red under its mutation):
- **F1** (important): `Invoke-Battery` decided green/red on the Gradle exit codes only; the client-log checks were printed, not gated, and
  read only after the full T4 uitest. Now they run after every uitest step (T2/T3 slices too) and any hit, the `FATAL` `Error executing
  task` included, makes the step red (exit 1). Mantle `7becf578`.
- **F2** (important): a commit removing the `isActive()` guard of `TinkerUiTestScenarios` (an `@EventBusSubscriber(Dist.CLIENT)` loaded in
  every client) or adding an unguarded `@SubscribeEvent` there classified as UITEST (T2, carry-forward). A GAMETEST / UITEST-FW / UITEST
  file whose diff adds or removes an event hook, a `static {` initializer or a guard line is now CROSS with a note (`addListener` left out:
  in these folders it is a scenario's own tick poller). Mantle `31b95433`.
- Minors fixed: an untracked file under `src/` makes the battery's tree dirty (2); the suite timeout key `suite` is a suite result, not a
  scenario to rerun, also in the COMMANDS snippet (3); a `mantle:suite_setup` failed by the baseline reset is a framework failure, not the
  environment (4); flakes #1/#2 are "practically eliminated" (a 2-tick margin plus the reset's verification), not "impossible" (6); a
  missing blank line in COMMANDS (10). Mantle `7becf578`, `6e451a07`; this document and the flake ledger in the Tinkers docs commit.
- Deferred: minors 1, 5, 7, 8, 9 (see "Deferred findings" below).

**Success measures** (re-run the scan of §2 after the pilot and after M9): full uitest runs per released line ≤ 1.5 (was 4–4.5);
full batteries after the release review = 0 unless a blocking runtime finding exists; blind full reruns = 0; rounds per patch
≤ 5 per line family; no released bug that a mid-patch full run would have caught (checked at the next milestone's Phase 0).

---

## 13. Risks

- **A cross-area regression is found one or more rounds later** (at T4 instead of right after the commit that caused it), with
  a larger diff to search. Mitigations: the area slices, gametests always whole, `git bisect run` with the failing scenario.
  If two consecutive T4s are red for cross-area reasons, add a mid-patch full run back for that kind of change.
- **The path → tier table can be wrong.** A provider class used at runtime, a "test" helper called from product code, an
  area map that misses a dependency. Mitigations: unknown ⇒ T4; the allow-list is explicit; T4 always runs before a tag.
- **"Green with a flake note" can hide an intermittent product bug** (a real race in rendering looks like a flake).
  Mitigations: the limits of §8.3–8.4, the ledger, and never for the only guard of a shipped fix.
- **Deferring minors lets them rot.** Mitigation: the "Deferred findings" list is an input of the next patch plan and of each
  milestone's Phase 0.5; `PROGRESS.md` carries the count.
- **A suite baseline reset can mask a product bug that only shows with leftover state** (e.g. an effect that should have been
  removed by the game). Mitigation: scenarios that test such state set it up themselves; the reset is suite hygiene, not
  product behaviour.
- **The estimates of §10 assume the same findings.** A release review that finds a blocking runtime bug still costs a second
  T4 on that line; the proposal removes repeats, not real failures.
- **Scope freeze depends on the user as much as on the agents**: a behaviour decision arriving mid-patch is a new item. The
  proposal only makes its cost visible (one more round and, if runtime, the T4 moves after it).

---

## 14. Decisions for the user

> **Answered 2026-11-30:** the user accepted every recommendation, **D1–D8 = option 1** (including 11.5, the architect's
> verification budget, and 11.8, the roadmap gate wording). D7 reading: a small patch (one theme, about ten commits or fewer)
> gets one release review with Fable plus a read-only delta review of the fixes; larger work keeps the review after the fix
> and Fable at the end. `git rerere` (11.9) was enabled in `repo` and `tinkers` the same day.

**D1 — Certification once per released line.** Today every implementer round, the bump and every review-fix round end with the
full battery.
1. Adopt: tiers per diff, one T4 per released line at the release-candidate head, carry-forward for docs/tests/bump/identical
   datagen.
2. Adopt, plus one mid-patch full run whenever a round touches more than N main files.
3. Keep the full battery per round.
Recommendation: **1**. The repeats found nothing in the measured period (§3.5), and T4 still runs before every tag.

**D2 — Findings that do not change what ships.** Today all review findings are fixed before the tag.
1. Defer by default to the next patch ("Deferred findings"), with the four blocking rules of §6.2.
2. Fix them before the tag, verified at T1/T2 only (no full battery).
3. Keep fixing and fully re-certifying.
Recommendation: **1**; 2 is acceptable when the fix is a few lines and the review asks for it `(if-minor)`.

**D3 — A certification with a flaky scenario.**
1. Accept "green with a flake note" under the limits of §8.3 (≤ 2 scenarios, targeted reruns green, ledger entry, not the
   only guard of a shipped fix).
2. Require a clean full run for a tag (a flake means: fix the scenario at T2, then one more full run).
Recommendation: **1**. With 103 scenarios and growing, 2 keeps one intermittent control able to cost a round per line.

**D4 — Suite hardening in Mantle.**
1. Baseline reset + state dump on failure + pre-flight now; retry-once / quarantine tag / shuffle later, if the ledger shows
   flakes surviving the reset.
2. Everything at once.
3. Nothing in the suite; rely on the checklist.
Recommendation: **1**. The six known flakes share one cause (leaked state); fix that first and measure.

**D5 — Backport minimum.**
1. One T4 per released line; before it only `build` + gametest + the change's own guards (§7.2).
2. For "identical" cherry-picks skip the line's full uitest and release on the slice.
Recommendation: **1**. The 26.1.2 backport of the post-M8 patch found line-specific bugs in its first full run.

**D6 — When to build the tools (classifier, battery script, backport script).**
1. Now, before the deferred five-line 3.18.2 backport, and use that backport as the pilot.
2. With M9 Phase 0.5.
3. Text rules only, no tools.
Recommendation: **1**: five lines is where a scripted backport and a tier classifier pay back first, and it tests the policy
on low-risk work before a milestone depends on it.

**D7 — Reviews of a small patch.**
1. One review of the candidate (Fable, as the release review), plus a read-only delta of the fixes.
2. Keep both: an Opus review after the fix and the Fable review at the end.
Recommendation: **1** for a patch with one theme and about ten commits or fewer; 2 for anything larger. In 3.18.2 the two
reviews found the same weakness of the unit test in two instalments, each with its own round.

**D8 — `git rerere` and the edits of §11.**
1. Apply 11.1–11.9 as written.
2. Apply after your edits to the wording.
3. Apply only the COMMANDS.md sections and leave the agent definitions as they are.
Recommendation: **1** or **2**. Option 3 does not work: the agent definitions are where "full battery every round" is
written.

---

## Deferred findings

Input of the next patch plan (§6.2). Line numbers as of Mantle `6e451a07`.

From the review of phases 2 + 4 (2026-11-30):
1. **A Mantle range does not run the Tinkers datagen / golden diff.** `Get-VerificationTier` puts `runData`, `runServerData` and
   `Test-GeneratedUnchanged.ps1` on `$Repo` only (`repo/scripts/verify-tier/Get-VerificationTier.ps1:236-238` for T4, `:247-249` for
   DATAGEN), and so does `Invoke-Battery` (`repo/scripts/battery/Invoke-Battery.ps1:89-93`): a Mantle change that alters Tinkers'
   generated output (a Mantle provider or loadable Tinkers' providers use) is never diffed on the Tinkers side.
2. **The `Battery:` line of `Get-VerificationTier` is incomplete for T2/T3** (`Get-VerificationTier.ps1:276-281`): no `-Datagen` when a
   range is RUNTIME + DATAGEN (T3 drops it), no `-Tags <slice>` for UITEST (only `-Only <changed scenario ids>`), and the class's "green
   twice" is not implemented by `Invoke-Battery` (one run per step).
3. **An entity in a loaded but unreachable chunk escapes the reset** (`repo/src/main/java/slimeknights/mantle/client/uitest/UiTestBaseline.java:167-177`):
   an entity whose chunk is loaded but not accessible is not returned by `ServerLevel#getEntity(uuid)` there, so it goes to `LEFTOVERS`
   without being discarded, and the verification (`settled`) checks only the removed ids (as reported by the review; check the
   decompiled lookup before fixing).
4. **The battery's sweep and pre-flight look at the whole checkout pair** (`repo/scripts/battery/Battery.psm1:133-140`,
   `Invoke-Battery.ps1:127-131` and `:240-244`): the final sweep can stop another agent's Gradle run in the same pair, and the pre-flight
   refuses when the battery itself is started through `bash -c "... <pair path> ..."` (the parent shell matches the filter).
5. **The reset clears leaks without a trace:** a scenario that leaks state is no longer red, and nothing records what the reset had to
   change. Suggestion: log per reset the fields it found off the baseline (one line, only when non-empty), so a leaking scenario stays
   visible.

From the delta review of the fixes (2026-11-30, Mantle `6e451a07`):
6. **The CROSS promotion of test files is line-based, so it has realistic gaps** (`repo/scripts/verify-tier/tier-rules.psd1:23`): a new
   static field initializer with a call (`static final X F = sideEffect();`) runs at class load on every client like a `static {` but is
   not matched (`TinkerUiTestScenarios.java:292-294` already does this with `UiTestTags.register`); moving a call out of an
   `if (UiTestScenarios.isActive())` block, or above `if (!isActive()) return;`, or deleting only the `return;`, touches no matched line.
   Suggestion: a pattern for static fields initialized by a call, and a README note that code moved relative to the guard is invisible to
   the heuristic (review stays the defence). `mantle\.uitest` also matches the Javadoc at `:285` (a comment-only edit becomes T4;
   conservative, accepted).
7. **The stale-log skip of the battery has no self-test** (`repo/scripts/battery/Invoke-Battery.ps1:213`): the fake `gradlew.bat` always
   rewrites `latest.log`, so "log older than the step" and "Gradle exit 0 with no findings record" are never exercised. Suggestion: a
   fixture that writes no log, with exit 0 and exit 1.
8. **The suite does not detect an environment change** (2026-12-01, 26.1.2 T4 of 3.17.3): mid-session the GL context moved from the RTX 3060 to the integrated GPU on a 1024x600 display; the window was clamped to ~1028x580 and two pixel scenarios (`book_structure`, `book_export`) went red, looking like a product regression until the tagged 3.17.2 failed the same way. Suggestion: `mantle:suite_setup` records the GL renderer and framebuffer size and fails as an environment failure when the frame is not 1280x720; `Invoke-Battery` prints the `GL info` line in its summary.
9. **Backport friction from the 1.21.11 line** (2026-12-01): (a) `Get-VerificationTier` promotes any change to `TinkerUiTestScenarios` to T4 because it is an `@EventBusSubscriber`; on this line the trigger was a Javadoc line (same root as item 6: comments are not stripped before matching). (b) `git rerere` replayed resolutions recorded on other lines into files absent from this line, bringing back whole `ClientExtensionScenarios` and `SlimeEntityGameTests` files that had to be discarded by hand; `Invoke-Backport` could run picks with `-c rerere.enabled=false`, or check after each pick that no file outside the pick's own paths appeared. (c) `-PgametestOnly` with a comma-separated list runs only the first id; either split on commas or document one id per run.
