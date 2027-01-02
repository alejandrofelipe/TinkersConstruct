# Multi-Version Upgrade Roadmap — New Tinkers 1.21.1 → 26.2 (NeoForge)

> Program-level roadmap. Each **milestone** is its own sub-project and gets its own detailed
> plan (via `superpowers:writing-plans`) written **when it starts** — because each needs its
> version primer read fresh. This doc is the map + shared method + decision log.

**Goal:** Port the fork (Mantle `repo/` + TinkersConstruct `tinkers/`) forward from
**MC 1.21.1 / NeoForge 21.1.234** up to **MC 26.2 / NeoForge 26.2**, milestone by milestone.

**Strategy:** Milestone-incremental — port only at the ~7 major-break checkpoints (trivial point
releases piggyback onto the next checkpoint), gating each with the full test battery, tagging each.

**Decision log (2026-10-21):**
- Target = **26.2** — most mod support in the ecosystem today; **26.3 is NeoForge-beta-only**, so not yet.
  **Update 2026-11-25:** 26.3 has been **NeoForge-stable since 2026-10-11** (and 26.4 is in pre-release). Target stays
  **26.2** for now (user decision pending when M8 closes): 26.3 is much heavier (SDL input, `blaze3d` → `renderpearl`,
  legacy transfer API removed). Revisit after M8. Full dependency matrix + per-version breaks:
  [`2026-11-25-m6-plus-dependency-analysis.md`](2026-11-25-m6-plus-dependency-analysis.md).
- **Milestones from M6 regrouped (2026-11-25, dependency analysis):** **M6 = 1.21.11** · **M7 = 26.1.2** (folds 26.1 and
  26.1.1 — NeoForge beta-only) · **M8 = 26.2** 🏁 target. The old "M7 = 26.2 folds 26.1" violated the folding rule:
  26.1.2 has a stable NeoForge + JEI, and it is the biggest jump of the series (Java 25, unobfuscated jar), so it gets
  its own checkpoint before 26.2's rendering rewrite.
- Strategy = **milestone-incremental** (not jump-to-target, not every point release).
- **M1 lands on 1.21.4 / NF 21.4.161 (user decision, 2026-10-21) — folds the old M1 (1.21.2) + M2 (1.21.4).**
  Two findings drove it: (1) NeoForge for 1.21.2 never left beta (`21.2.0/1-beta`); (2) **JEI and Immersive
  Engineering skipped 1.21.2 AND 1.21.3 entirely** — JEI goes `jei-1.21.1` → `jei-1.21.4` (`20.0.0.4`), IE
  stayed on 1.21.1. So 1.21.3 is a dead version in the mod ecosystem (a tagged/deployed checkpoint there
  would have no JEI). 1.21.4 is the first stable, JEI-supported step. The 1.21.2/1.21.3 breaks are a subset,
  done on the way. **Consequence: the old M1 and M2 merge into one milestone** (adds the `GatherDataEvent` →
  `.Client`/`.Server` split + model-loading rewrite on top of the recipe/item/interaction walls); IE is
  re-excluded (was already an accepted known-issue crash). Exact pins: MC `1.21.4`, NeoForge `21.4.161`,
  Parchment `1.21.4 / 2025.03.23`, JEI `20.0.0.4` (new major → plugin API port), Java 21 (unchanged).
  Detailed plan: [`2026-10-21-m1-1.21.4-port.md`](2026-10-21-m1-1.21.4-port.md).
- **M3 starts 2026-10-24 on 1.21.5 / NF 21.5.101** — compat complete this time: JEI `21.4.0.27` (new major),
  Crafting Tweaks `21.5.3` + Balm `21.5.26`, Parchment `2025.06.15`, NeoGradle 7.1.39 + Gradle 9.2.1 unchanged.
  IE stays excluded (1.21.1 only); JSON Things has no 1.21.5 build (has 1.21.4/1.21.6 → re-add at M4). Mantle
  baseline: 258 compile errors. The real wall is **models (`BakedModel` removed, dynamic models → block-state
  level) + render pipeline (`RenderPipeline`) + NBT `Optional` getters + gametest framework rewrite**, more than
  the tool data components. Branch `1.21.5` in both repos. Detailed plan: [`2026-10-24-m3-1.21.5-port.md`](2026-10-24-m3-1.21.5-port.md).
- **M4 lands on 1.21.8 / NF 21.8.57 (user decision, 2026-10-24) — folds 1.21.6 + 1.21.7.** NeoForge 21.6 and 21.7
  never left beta and JEI skipped 1.21.6 (JEI 1.21.8 = `24.2.0.6`, new major). Parchment `2025.09.14`, Crafting
  Tweaks `21.8.2` + Balm `21.8.9`; IE and JSON Things excluded (JSON Things has 1.21.6/1.21.10+ only). Toolchain
  unchanged. Mantle baseline: 102 compile errors. Walls: **deferred GUI render state** (`Matrix3x2fStack`,
  `RenderPipeline` blits, PiP for 3D in GUIs, silent text-alpha/depth traps), **`ValueInput`/`ValueOutput`** for
  BEs/entities (tool NBT itself unaffected), **UBO shaders + fog rewrite**, **tag datagen appenders**. **M5 keeps
  only 1.21.9.** Branch `1.21.8`. Detailed plan: [`2026-10-24-m4-1.21.8-port.md`](2026-10-24-m4-1.21.8-port.md).
- **M4 done 🏁 (2026-11-23): released Mantle `1.15` / Tinkers `3.14.0`, annotated tags `v1.21.8-1.15` /
  `v1.21.8-3.14.0` + branch `1.21.8` pushed to origin.** Not deployed (no 1.21.8 game instance). Mantle 102 → 0 and Tinkers 546 → 0 compile
  errors; datagen tags byte-identical; battery green on the final code: `build` both repos + 674 unit + 58 gametest
  (57 + vanilla `always_pass`) + 31/31 uitest (30 scenarios + `mantle:suite_setup`), visual review side by side with a
  1.21.5 reference run. The port surfaced shipped bugs in earlier lines (built tools vanishing from saves, castless
  casting, thrown tool reload, JEI categories aborted/empty, recipe network codecs) — fixes for the save/casting/
  thrown-tool/JEI-fuel/`/mantle sources` ones were backported to the `1.21.1`/`1.21.3`/`1.21.5` branches. Known issue
  kept open: stackable + damageable tools vs `ItemStack.validateStrict` (creative-slot packet). Release targets: Mantle
  `1.15` / Tinkers `3.14.0`, tags `v1.21.8-1.15` / `v1.21.8-3.14.0`. Gotchas:
  [`repo/docs/migration/1.21.5-to-1.21.8.md`](../../../../repo/docs/migration/1.21.5-to-1.21.8.md).
- **M5 lands on 1.21.10 / NF 21.10.64 (user decision, 2026-11-23) — folds 1.21.9.** NeoForge 21.9 never left beta and
  JEI abandoned 1.21.9; 1.21.10 has JEI `26.3.0.31` (new major), Crafting Tweaks `21.10.1` + Balm `21.10.11`, JSON Things
  `0.16.0` (**re-added in M5's compat phase**), Parchment `2025.10.12`; IE stays excluded. Toolchain unchanged (NeoGradle
  7.1.39 / Gradle 9.2.1 / Java 21 verified on 1.21.10). Mantle baseline: 100 compile errors / 48 files. The roadmap row
  (`YawProvider`/`SkinTextures`, "baixo/médio") was wrong again: the walls are the **NeoForge transfer API rework**
  (`ResourceHandler`/`ItemAccess`/transactions; the old `Capabilities.FluidHandler/ItemHandler/EnergyStorage` are
  removed and NeoForge only bridges new → legacy), **two-phase rendering** (BER/entity/layer/particle
  `extractRenderState` + `submit(SubmitNodeCollector)`) and **event-based input**, plus a mechanical sweep
  (`Level#isClientSide()`, FML `getDist()`, reload-listener `SharedState`, …). Transfer decision (user): first only
  registration/lookup on the new capabilities, then a separate full-migration phase inside M5. Refined in Phase 0 (D-T1)
  once NeoForge turned out to ship only new → legacy bridges: **no legacy → new adapter** — every *registered* handler is
  ported natively in step 1, consumers stay on the legacy interfaces through the bridges until the full migration. Branch
  `1.21.10`. Detailed plan: [`2026-11-23-m5-1.21.10-port.md`](2026-11-23-m5-1.21.10-port.md).
- **M5 done 🏁 (2026-11-25): released Mantle `1.16` / Tinkers `3.15.0`, annotated tags `v1.21.10-1.16` /
  `v1.21.10-3.15.0` + branch `1.21.10` pushed to origin.** Not deployed (no 1.21.10 game instance). Final battery on the
  release state: build + 793 unit + 143 gametest + 43/43 uitest. Mantle 100 → 0 and Tinkers 594 → 0 compile errors; datagen tags
  byte-identical (`minecraft:chain` → `iron_chain` in 8 recipes, `DataVersion` 4440 → 4556); the full transfer migration
  (Phase 6) left **0 transfer and 0 JEI `[removal]` warnings** in both repos (Tinkers had 713 legacy-symbol references in
  123 files), so NeoForge 26.3's removal of the legacy API is already absorbed. Battery on the final code: `build` both
  repos + 793 unit + 138 gametest (137 + vanilla `always_pass`) + 43/43 uitest (42 scenarios + `mantle:suite_setup`),
  side by side with a 1.21.8 reference run in Phase 4. JSON Things is back (0.16.0). Release bugs found on the way were
  backported in Tinkers `3.11.5` / `3.12.3` / `3.13.3` / `3.14.1` and Mantle `1.12.1` / `1.13.1` / `1.14.1` / `1.15.1`
  (tool item capabilities — not in 3.14.1 —, armor copy sharing, empty-tank disconnect on 1.21.8, set loadable order).
  Gotchas: [`repo/docs/migration/1.21.8-to-1.21.10.md`](../../../../repo/docs/migration/1.21.8-to-1.21.10.md).
- **M6 starts 2026-11-25 on 1.21.11 / NF 21.11.48** (nothing folded). Pins = newest stable of each line, re-checked
  against Maven metadata: JEI `27.55.0.122` (new major), Crafting Tweaks `21.11.5` + Balm `21.11.9.1` (pulls
  `kuma-api-neoforge 21.11.12`), JSON Things `0.17.0`, Parchment `2025.12.20` (the last one); IE stays excluded.
  Toolchain unchanged (NeoGradle 7.1.39 / Gradle 9.2.1 / Java 21 decompile + recompile 1.21.11). Mantle baseline:
  **1172 compile errors / 263 files, 849 of them the `ResourceLocation` → `Identifier` rename and 156 the removed
  vanilla `MethodsReturnNonnullByDefault` in `package-info`** → 167 / 54 files left, ≈130 real (render/model,
  GUI, permissions, game rules). **jsr305 still ships** (NeoForm 1.21.11's library list, not Minecraft any more), so
  `javax.annotation` compiles. Walls to watch: `BakedQuad` without `int[]` + `RenderType` → `RenderSetup`, and the
  **item atlas split** (item textures left the blocks atlas — silent). Proposed decisions, to confirm with the user:
  scripted type-token rename keeping Mantle's public `*ResourceLocation*` names, `package-info` → JSpecify
  `@NullMarked`, JSpecify `@Nullable` migration deferred (optional phase or M7), release Mantle `1.17` / Tinkers
  `3.16.0`. Branch `1.21.11`. Detailed plan: [`2026-11-25-m6-1.21.11-port.md`](2026-11-25-m6-1.21.11-port.md).
- **M6 status (2026-11-26): Phases 0–6 done, Phase 7 (release Mantle `1.17` / Tinkers `3.16.0`, tags `v1.21.11-1.17` /
  `v1.21.11-3.16.0`) pending — not released yet.** Decisions confirmed by the user (2026-11-26): D-R1/D-R2 token script
  keeping Mantle's/Tinkers' public names, D-N1 `@NullMarked` by script, D-N2 JSpecify `@Nullable` deferred (Phase 5b
  skipped), backup pushes without tags; D-P implemented under the R2 rule (int constants kept + `MantleCommand.hasPermission`
  helpers). Phase 0.5 built R4 (rename-map) and R1 (boundary-contract catalogue, datagen golden diff, client-sync and
  handler-registration gametests, proven on 1.21.10). Compile errors: **Mantle 1172 → 145 by the scripts → 0, Tinkers
  3570 → 221 by the scripts → 0**; datagen: Mantle byte-identical, Tinkers only atlases (trims, `item/tool/` filter, worn trim
  paths) + structure `DataVersion` 4556 → 4671, every change explained by the golden diff. Battery on the final code:
  `build` both repos + 796 unit (2 skipped) + 159 gametest (158 + vanilla `always_pass`) + 48/48 uitest (47 scenarios +
  `mantle:suite_setup`), side by side with a 1.21.10 reference run in Phase 4; JEI `[removal]`/`[deprecation]` warnings 0
  in both repos. Release bugs found on the way (backport pending decision): worn Tinkers armor drawn as vanilla iron and
  worn trims on pre-1.21.4 texture paths, both since 1.21.4. Gotchas:
  [`repo/docs/migration/1.21.10-to-1.21.11.md`](../../../../repo/docs/migration/1.21.10-to-1.21.11.md).
  **→ Released 2026-11-26:** Mantle `1.17` / Tinkers `3.16.0`, tags `v1.21.11-1.17` / `v1.21.11-3.16.0` pushed; not deployed.
- **M7 starts 2026-11-26 on 26.1.2 / NF 26.1.2.130** (26.1 + 26.1.1 folded in, NeoForge beta-only there). Pins re-verified
  against Maven metadata: JEI `29.54.0.123` (new transitive dep `mezz_config`), Crafting Tweaks `26.1.2.4` + Balm `26.1.2.15`,
  JSON Things `0.18.5`; IE stays excluded. Toolchain: NeoGradle 7.1.39 / Gradle 9.2.1 unchanged (official MDK), **Java 25**,
  **no Parchment**, Lombok pinned to `1.18.42` (1.18.32 crashes javac 25). Mantle baseline: **770 compile errors / 90 files**.
  Decisions by the user (2026-11-26): D-PUSH backup pushes without tags, **D-TPL** Mantle `ItemOutput`/`FluidOutput` stay the
  boundary (templates inside, stacks built lazily), **D-N2 JSpecify `@Nullable` migrated now, in an isolated phase on
  `1.21.11`** (Phase 0.6), D-REL Mantle `1.18` / Tinkers `3.17.0`, D-SCREEN AT `protected-f` on `imageWidth/imageHeight`,
  **D-TOOL** jar diff + compiler-driven member applier, **D-R3 no more pre-port rendering seams in M7** (GUI widget seam
  dropped; R3 resumes for 26.2's `MultiBufferSource` removal), D-HOTSWAP JBR 25 installed by hand when needed. Branch
  `26.1.2`. Detailed plan: [`2026-11-26-m7-26.1.2-port.md`](2026-11-26-m7-26.1.2-port.md).
- **M7 status (2026-11-27): Phases 0–6 done, Phase 7 (release Mantle `1.18` / Tinkers `3.17.0`, tags `v26.1.2-1.18` /
  `v26.1.2-3.17.0`) pending the user's OK — not released yet.** Compile errors: **Mantle 770 → 237 by the class map → 204 by
  the applier → 0; Tinkers 1246 → 647 → 568 → 0**. Datagen: Mantle byte-identical; Tinkers `"count": 1` dropped by the
  template codecs (190 recipes + 41 advancements), `global_loot_modifiers.json` deleted (NeoForge dropped the index; GLM
  order is now explicit priorities), structure `DataVersion`, trades as data. Battery on the final code: `build` both repos +
  **814 unit** (2 skipped) + **172 gametest** + **57/57 uitest** (56 scenarios + `mantle:suite_setup`), side by side with a
  1.21.11 reference run in Phase 4; 0 JEI `[removal]` warnings. User decisions on the way: wandering trader trade as data with
  6 config-gated copies (default chance = 1.21.11), `render_type` removal accepted as is (retextured ice/slime/honey stations
  translucent, the seared lantern shows its fluid). Gotchas:
  [`repo/docs/migration/1.21.11-to-26.1.2.md`](../../../../repo/docs/migration/1.21.11-to-26.1.2.md).
  **→ Released 2026-11-27:** Mantle `1.18` / Tinkers `3.17.0`, tags `v26.1.2-1.18` / `v26.1.2-3.17.0` pushed (messages
  on the new template `repo/docs/RELEASE-TAGS.md`), GitHub default branch `26.1.2` in both forks; not deployed (a JEI 29
  instance also needs `mezz_config`).
- **M8 starts 2026-11-27 on 26.2 / NF 26.2.0.95** (nothing folded). Pins re-verified against Maven metadata, all as
  predicted: JEI `30.48.0.244` (line frozen since 2026-10-28 and behind 29.54: no `IIngredientRenderContext`), Crafting
  Tweaks `26.2.0.4` + Balm `26.2.0.9` + kuma `26.2.0.5`, JSON Things `0.19.0`, NeoForm `26.2-2`; toolchain unchanged
  (NeoGradle 7.1.39 / Gradle 9.2.1 / Java 25, official MDK). Mantle baseline: **114 compile errors / 25 files** → 83 by
  the class map → 79 by the applier; Tinkers estimate ≈ 750–950 before the tools. The roadmap row named the wrong wall
  again: `MultiBufferSource` is in 3 Mantle + 2 Tinkers files (R3 and M5 already moved rendering to the collector, whose
  `submitCustomGeometry` is unchanged). The walls are the **`Gui`/`Hud` split, bind group layouts + typed vertex formats +
  reverse-Z + a Vulkan backend, tag datagen without intrinsic appenders, the `EntityPredicate` data shape, signs as block
  models, bounce physics on entities, cube mobs**. 26.3 stays NeoForge-stable (newest `26.3.0.118`) with an active JEI but
  no JSON Things; 26.4 is not released (`26.4-pre-2`). Decisions pending with the user: D-TARGET (recommended: release
  26.2, then M9 = 26.3), D-PUSH, D-REL (Mantle `1.19` / Tinkers `3.18.0`), D-R3 (no new seam), D-VK, D-TAGS, D-BOUNCE,
  D-TOOL, D-GUARD. Branch `26.2`. Detailed plan: [`2026-11-27-m8-26.2-port.md`](2026-11-27-m8-26.2-port.md).
  **Decisions taken 2026-11-27: all nine recommended options** (D-TARGET (1) release 26.2, then M9 = 26.3; D-PUSH (1); D-REL (1)
  Mantle `1.19` / Tinkers `3.18.0`; D-R3 (1) no new seam; D-VK (1) OpenGL gate + Vulkan smoke; D-TAGS (1) one Mantle appender;
  D-BOUNCE (1) parity port, re-based in Phase 4 with ratio asserts; D-TOOL (1) `field` + `moved` rules; D-GUARD (1) guards committed
  on `26.1.2`).
- **M8 status (2026-11-29): released as Mantle `1.19` / Tinkers `3.18.0` (branch `26.2`, pushed; release jars built; tags
  `v26.2-1.19` / `v26.2-3.18.0` pushed, GitHub default branch `26.2`).** Compile errors: **Mantle 114 → 62 by the class + field map → 46 by the applier → 0;
  Tinkers 985 → 330 → 316 → 309 (AT) → 0** (the 750–950 estimate held at the top). R4 grew two rule kinds (`field`, `moved`) because the
  biggest mechanical groups were *moves*. Datagen: every change explained (663 Tinkers changes: vanilla codecs omitting defaults, the
  10 entity-predicate files, sign models, structure `DataVersion`), **tags byte-identical**. Battery on the final code: `build` both
  repos + **852 unit** (2 skipped) + **199 gametest** (198 + vanilla `always_pass`) + **75/75 uitest** on OpenGL (74 scenarios +
  `mantle:suite_setup`, plus the expected `warn: mantle:world_upgrade`) + **49/49 Vulkan smoke** (`render,fluid,book,smoke`), side by side with a
  26.1.2 reference run in Phase 4 (62 shared pairs viewed); 0 JEI `[removal]` warnings. Silent breaks found and guarded: the
  uitest capture's `GlFence` wait, the world-upgrade-done prompt, `logoFile` → `bannerFile`, `Entity#getId()` on a client-built entity
  (station crash, JEI entities falling back), bounce on entities (items need `stepOn`), knockback overloads (dragon/creaking),
  unifont half-pixel advances (books 3 % wider), a server menu left open by `setScreen(null)`. User decisions on the way: S5 bounce
  absolutes re-based plus ratio asserts, a uitest window that takes no focus. Known issues (guide): the NeoForge 26.2.0.95 early-window
  dialog on Vulkan, 4 pre-existing gameplay bugs pinned by guards (post-M8 patch); the dev asset cache gaps were refilled in Phase 7. Gotchas:
  [`repo/docs/migration/26.1.2-to-26.2.md`](../../../../repo/docs/migration/26.1.2-to-26.2.md).
- **Post-M8 patch status (2026-11-29): released on three lines, tags annotated and pushed, not deployed.** 26.2: Mantle `1.19.1`
  (`v26.2-1.19.1` @ `7f1b2387`) / Tinkers `3.18.1` (`v26.2-3.18.1` @ `5ffa65c17c`; requires Mantle 1.19, 1.19.1 recommended); battery build
  + 863 unit (2 skipped) + 199/199 gametest + 98/98 uitest OpenGL (+ the known `mantle:world_upgrade` warn). 26.1.2: Mantle `1.18.1`
  (`v26.1.2-1.18.1` @ `19fdd57d`) / Tinkers `3.17.1` (`v26.1.2-3.17.1` @ `3d8695309b`, **requires Mantle 1.18.1**); 827 unit + 195/195 gametest +
  89/89 uitest. 1.21.1: Mantle `1.12.2` (`v1.21.1-1.12.2` @ `ca8cf166`) / Tinkers `3.11.6` (`v1.21.1-3.11.6` @ `5bcf152405`, requires Mantle
  1.12.2; only the extra hearts fix + slime hitbox); 678 unit + 36/36 gametest + 15/15 uitest. Plan:
  [`2026-11-29-post-m8-patch.md`](2026-11-29-post-m8-patch.md). **Then Tinkers `3.18.2`** (see the status below), **then M9 = MC 26.3.**
- **Tinkers 3.18.2 status (2026-11-30): released on 26.2 and 26.1.2, tags annotated and pushed, not deployed.** Tool item models dispatch on
  the use states again (bow pulling, crossbow, staff charging, shield blocking, javelin throwing, fishing rod cast). 26.2: Tinkers `3.18.2`
  (`v26.2-3.18.2` @ `5fd19e4c95`, requires Mantle 1.19, 1.19.1 recommended; Mantle had no release); `build` + 867 unit (2 skipped) + 199/199
  gametest + 103/103 uitest OpenGL (+ the known `mantle:world_upgrade` warn). 26.1.2: Tinkers `3.17.2` (`v26.1.2-3.17.2` @ `3b3188a4a4`,
  requires Mantle 1.18.1); 831 unit (2 skipped) + 195/195 gametest + 94/94 uitest. The backport to the intermediate lines (1.21.4, 1.21.5,
  1.21.8, 1.21.10, 1.21.11) is deferred by the user (1.21.11 needs the `TRIDENT` throwing fix along). Remaining known issue: the crossbow /
  longbow arrow ammo overlay is stubbed since 1.21.4. Plan: [`2026-11-30-tinkers-3.18.2-item-model-use-states.md`](2026-11-30-tinkers-3.18.2-item-model-use-states.md).
  **Next: M9 = MC 26.3** (not started; ask the user first).
- **M9 status (2026-12-04): opening analysis, decisions pending.** The user approved opening M9 = MC 26.3 on 2026-12-04. Plan:
  [`2026-12-04-m9-26.3-port.md`](2026-12-04-m9-26.3-port.md). Verified pins: NeoForge `26.3.0.119` (stable since `26.3.0.76`, NeoForm
  `26.3-1`), JEI `31.24.0.132` (+ `mezz_config` 0.7.1), Crafting Tweaks `26.3.0.2` / Balm `26.3.0.4`, **no JSON Things**, NeoGradle 7.1.39 /
  Gradle 9.2.1 / Java 25 unchanged. MC 26.4 is at `rc-1` with no NeoForge and no JEI: the plan recommends staying on 26.3. Mantle baseline
  measured in a scratch worktree: **297 errors / 54 files** (223 / 45 after the R4 tools); Tinkers estimated at 900–1400 / 180–260
  (unverified). The walls are not the `renderpearl` rename (186 class moves, mechanical) but GLFW → SDL (the uitest harness), reloadable
  datapack registries (recipe / advancement / loot datagen through registry bootstraps), the loot data shape, Shaderc shaders + OIT +
  paletted trims, merged worldgen features and gameplay hooks turned into data. Fourteen decisions (D-TARGET … D-TRIM) wait for the user;
  no branch cut, no product code changed.
- **M9 status (2027-01-02): RELEASED, Mantle `1.20` / Tinkers `3.19.0`, tags `v26.3-1.20` / `v26.3-3.19.0`, branch `26.3`.** All 14 decisions taken 2026-12-04 (option 1);
  D-OIT settled 2027-01-01 (fix the crash before the release). Compile errors: Mantle 297 → 0, Tinkers 602 → 0. Certification:
  906 unit tests (904 passed, 2 skipped), 230/230 gametest, full uitest 130 ok + the known `mantle:world_upgrade` warn of 131,
  Vulkan slice 100 ok + the warn of 101, datagen without a diff. Gotchas:
  [`repo/docs/migration/26.2-to-26.3.md`](../../../../repo/docs/migration/26.2-to-26.3.md).
- **Next step after M9 (user decision, 2027-01-01): the loot injection fix goes to all eight released lines** (1.21.1, 1.21.4, 1.21.5,
  1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2), one patch per line, after the 26.3 release (Mantle `a9df8d4c`, Tinkers tests
  `a8ebdf7476`). The Mantle commit merges cleanly on 26.2, 26.1.2 and 1.21.11; the other lines need adaptation
  (`LootTableInjector` conflicts), and 1.21.1 lacks `ContextKey.OPS`. The same patches carry the sign item data fix (Mantle `dbe20443`,
  Tinkers tests `e21f891455`) on 1.21.4–26.2; 1.21.1 does not have that gap. Not started.

## Global constraints (apply to every milestone)

- **Composite order: Mantle ports first**, then Tinkers consumes it. Same as the 1.21.1 port.
- **Gate per milestone:** `build` + unit + `runGameTestServer` + `runClientUiTest` all green (baseline 649 unit / 28 gametests /
  13 uitest), as one certification at the release head; phase gates follow the verification tiers (`repo/docs/COMMANDS.md`
  "Verification tiers"; strategy: [`2026-11-30-test-volume-and-resolution-strategy.md`](2026-11-30-test-volume-and-resolution-strategy.md)).
  Missing coverage → ADD a test as part of the change.
- **Build via PowerShell** + per-version `JAVA_HOME`. **Java 21** through MC 1.21.11; **Java 25 from 26.x**.
- Conventional commits, **no co-author trailer**. Tag each milestone (`v<mc>-<modver>`), annotated.
- Per milestone: confirm **NeoForge + Parchment** builds exist for the version; check **compat mods**
  (JEI / Immersive Engineering / Crafting Tweaks / JSON Things) have target builds, else re-exclude (M6-style).
- `ARTIFACT_VERSION` env drops `.DEV` for release jars (build Mantle/Tinkers **separately** — the env
  var leaks through the composite). LICENSE now ships in the jar (`from("LICENSE")`) — keep it.

## The ladder & milestones

> **M1 scope note (2026-10-21):** M1 now lands on **1.21.4** (NF `21.4.161`) with 1.21.2 + 1.21.3 folded in
> **and the old M2 merged in** (JEI/IE skipped 1.21.3) — see the decision log above. Milestones renumber
> implicitly from here: old M3 (1.21.5) is the next after this merged M1+M2.

Above 1.21.1: `1.21.2 → 1.21.3 → 1.21.4 → 1.21.5 → 1.21.6 → 1.21.7 → 1.21.8 → 1.21.9 → 1.21.10 →
1.21.11 → 26.1 → 26.2 (→ 26.3)`. The **2026 numbering change** moved MC from `1.21.x` to year-based `26.x`.

| # | Checkpoint (MC / NeoForge) | Piggyback | Headline breaks | Tinkers impact |
|---|---|---|---|---|
| **M1** | 1.21.4 / NF 21.4.161 | 1.21.2, 1.21.3 | 🔴 **Recipes → datapack registry** (`display()`/`PlacementInfo`, `RecipeHolder`→`ResourceKey`); **item/block `setId` required**; `InteractionResultHolder` removed; `GuiGraphics.blit`+`CoreShaders`; **EntityRenderState**; model `bake`/`resolveDependencies`; `Tier`→`ToolMaterial`, `ArmorItem.Type`→`ArmorType`; `FoodProperties`→`Consumable`; registry/holder renames; `getMaxY` off-by-one; `hurt`→`hurtServer`; **+ folded M2:** `GatherDataEvent`→`.Client`/`.Server`, model loading, **JEI 19→20** | 🔴 **Alto** (M1+M2 merged) — recipes + InteractionResult (~73 files) + item/block ID (~200 sites) + client-render rewrite + JEI-20 port (see M1 plan) |
| ~~**M2**~~ | ~~1.21.4 / NF 21.4~~ | — | **Merged into M1** (2026-10-21) — JEI/IE skipped 1.21.3, so M1 lands directly on 1.21.4 | — |
| **M3** | 1.21.5 / NF 21.5 | — | 🔴 **Data components for weapons/tools/armor**; model-loading rewrite; `@Mod` constructed before MC | 🔴 **ENORME** — the core tool/armor/stat system |
| **M4** | 1.21.8 / NF 21.8.57 (was 1.21.6) | 1.21.6, 1.21.7 | 🔴 Serialization `CompoundTag` → **`ValueInput`/`ValueOutput`**; **deferred GUI** (`RenderPipelines` blits, `Matrix3x2fStack`, PiP, GUI item atlas); UBO shaders + fog; tag datagen appenders | 🟠 **Alto** (smaller than predicted — tool NBT untouched; the cost was silent GUI breakage) |
| **M5** | 1.21.10 / NF 21.10.64 (was 1.21.9) | 1.21.9 | 🔴 NeoForge **transfer API rework** (`ResourceHandler<FluidResource/ItemResource>`, `ItemAccess`, transactions; old capabilities removed); **two-phase rendering** (BER/entity/layer/particle extract + `submit`, `ExtractBlockOutlineRenderStateEvent`, `AtlasManager`); **event-based input** (`MouseButtonEvent`/`KeyEvent`/`InputWithModifiers`, `KeyMapping.Category`); `Level#isClientSide()`, `Entity#getServer()` removed, reload `SharedState`, FML `getDist()`/`isProduction()`, `TypedEntityData`, `ContainerUser`, `entityInside(…, boolean)` | 🔴 **Alto** (actual; predicted 🟠 médio-alto) — Mantle 100 errors / 48 files, Tinkers **594 / 239** (est. 450–650; 202 of them `isClientSide`); the transfer API was done twice: native registered handlers + new → legacy bridges to compile, then a full migration of 713 legacy references / 123 Tinkers files to 0 `[removal]`; two-phase rendering (9 BERs, 5 entity renderers, particles) and event input broke silently; `verifyComponentsAfterLoad` removal needed a design (lazy verification + Tinkers' first mixin). Battery 674 → 793 unit, 58 → 138 gametest, 31 → 43 uitest |
| **M6** | 1.21.11 / NF 21.11.48 | — (1.21.10 moved into M5) | **`ResourceLocation` → `Identifier`** (Mojang rename, confirmed); vanilla `MethodsReturnNonnullByDefault`/`FieldsAreNonnullByDefault` removed (breaks every `package-info`); `BakedQuad` no longer `int[]`; vanilla render types → `RenderTypes`; game rules, buttons, `FMLLoader.isProduction()` | 🟠 **Mecânico mas pervasivo** (actual: as predicted for volume; the judgment went to render/atlas) — `ResourceLocation` in Mantle 174 / Tinkers 511 files; `package-info` 78 + 278; `BakedQuad` 6 + 24; render types 7 + 15. Phase 0: `javax.annotation` (jsr305) **still ships** (NeoForm library list) — no forced migration; `FMLLoader`/`FMLEnvironment.isProduction()` still exist; added: item atlas split, permissions. Actual: Mantle 1172 errors / 263 files, Tinkers **3570 / 869**; the R4 scripts left 145 / 221. The silent part: **item atlas split** (per-atlas item layers, `BLOCK_OR_ITEM`, trims on the items atlas), `RenderSetup` render types, `BakedQuad` records, JEI 27 behaviour (dead `getRegistryName`, empty stacks dropped), an AT the rename never sees — and worn Tinkers armor found drawn as iron since 1.21.4. Battery 793 → 796 unit, 143 → 159 gametest, 43 → 48 uitest. Pins: NF `21.11.48`, JEI `27.55.0.122`, CT `21.11.5` / Balm `21.11.9.1`, Parchment `2025.12.20`, JSON Things `0.17.0`, NeoGradle 7.1.39 / Gradle 9.2.1 / **Java 21** |
| **M7** | 26.1.2 / NF 26.1.2.130 | 26.1, 26.1.1 (NeoForge beta-only) | 🔴 **Java 25**; **unobfuscated jar → no Parchment** (drop the Parchment block); `ItemStack`/`FluidStack` require loaded registries; `ItemStackTemplate` in recipes; `RecipeSerializer` becomes a record; `GuiGraphics` → `GuiGraphicsExtractor` + renamed render methods; loot `*Type`s removed | 🔴 **Alto** — the biggest jump: `FluidStack` in 188 Tinkers files; `RecipeSerializer` 11 + 68; `GuiGraphics` 29 + 52. Actual: 🔴 as predicted, but smaller in volume than M6 and deeper in semantics — Mantle 770 errors / 90 files, Tinkers **1246 / 285** (est. 2000–2600; unresolved classes hide member errors); the jar-diff tools left 237 / 647. The silent part: **stacks need bound data components** (decode, datagen, static init, unit tests — recipes/loot/advancements dropped with a log line), **per-quad render layers** (`render_type` removed), fluid models, pipelines without a default depth test, non-abstract `renderBg` successor, head items' skull transform, creative tabs rejecting repeated stacks, GLM index gone. Battery 796 → 814 unit, 159 → 172 gametest, 48 → 57 uitest. Pins: NF `26.1.2.130` (4-part versions from 26.x), JEI `29.54.0.123`, CT `26.1.2.4` / Balm `26.1.2.15` (new transitive dep `kuma-api-neoforge` — repository filters may block it, like JSON Things did), JSON Things `0.18.5`, NeoGradle 7.1.39 / Gradle 9.2.1 / **Java 25** (installed: `C:\Users\aleja\scoop\apps\temurin25-jdk\current`) |
| **M8** 🏁 | 26.2 / NF 26.2.0.95 | — | 🔴 **Rendering rewrite**: `MultiBufferSource` removed, **inverted depth test**; advancements packages + `EntityPredicate` changed; `EntityType.X` → `EntityTypes` | 🟠 **Médio-alto** — tank/smeltery renderers, the 42-advancement provider rewritten, `EntityTypes` 25 Tinkers files. Pins: NF `26.2.0.95`, JEI `30.48.0.244` (no new builds since 2026-10-28), CT `26.2.0.4` / Balm `26.2.0.9`, JSON Things `0.19.0`, Java 25. Legacy transfer API still present (deprecated) — removed only in 26.3, so M5 Phase 6 (full transfer migration) keeps us ahead. **Actual: 🟠 as predicted for volume, wrong wall again** — `MultiBufferSource` was in 3 + 2 files (R3/M5 had moved rendering to the collector); Mantle **114 errors / 25 files**, Tinkers **985 / 105** (est. 750–950); the R4 tools (now with `field` and `moved` rules) left 46 / 309. The silent part: **reverse-Z**, **a Vulkan backend**, the uitest capture's `GlFence` wait, the `EntityPredicate` JSON map shape, vanilla codecs omitting defaults, signs as block models, bounce on entities, cube mobs, `Entity#getId()` on a client-built entity, the `Gui`/`Hud` split, unifont half-pixel advances (books 3 % wider). Battery 814 → 852 unit, 172 → 199 gametest, 57 → 75 uitest (+ 49 Vulkan smoke). Pins as predicted, kuma pin dropped |
| **M9** 🏁 | 26.3 / NF 26.3.0.119 (Java 25; **released 2027-01-02**) | — (26.4 had no NeoForge at the opening) | 🔴 **LWJGL GLFW → SDL3**; **reloadable datapack registries** (recipes, advancements, loot tables, loot conditions/functions; datagen through `GatherDataRegistryEntriesEvent` bootstraps); loot `conditions`/`functions` → single `condition`/`modifier`; `blaze3d` → `renderpearl` (186 class moves); shaders through Shaderc, order-independent transparency, `ItemQuads`, paletted trims; `ConfiguredFeature` merged into `Feature`; fuel / brewing / compost / strip hooks → components, recipes, `BlockTransformer` | 🔴 **Alto** — Mantle **297 errors / 54 files** (43 % the uitest harness); Tinkers **602 / 142** (estimate was 900–1400 / 180–260). The silent part: **mouse buttons count from 1**, **improved transparency crashes** on a render type without an OIT set, **old loot keys ignored**, model `shade` ignored, old structure NBT read as air, book structures empty, **loot injections that never worked on a first load** (older lines too). Pins: NF `26.3.0.119`, JEI `31.24.0.132`, CT `26.3.0.2` / Balm `26.3.0.4`, **no JSON Things**, Java 25. Plan: [`2026-12-04-m9-26.3-port.md`](2026-12-04-m9-26.3-port.md) |

> Sources to pull each milestone's exact checklist from: NeoForge release notes
> ([21.4](https://neoforged.net/news/21.4release/), [21.5](https://neoforged.net/news/21.5release/),
> [21.6](https://neoforged.net/news/21.6release/), [26.1](https://neoforged.net/news/26.1release/)),
> ChampionAsh5357's per-version Minecraft-change primers (NeoForge links them), and the Fabric
> porting pages (`docs.fabricmc.net/<ver>/develop/porting/`, third-party but useful for vanilla changes).

## Per-milestone method (the recipe — repeat each checkpoint)

1. **Read the primer** for the version (NeoForge notes + ChampionAsh5357 + Fabric porting) → extract a break checklist. Write the milestone's detailed plan (`writing-plans`).
2. **Bump versions** in `gradle.properties` (both repos): `minecraft_version`, `neoforge_version`, `parchment_version` (+ `mantle_version` dep pin on the Tinkers side).
3. **Port Mantle** (`repo/`): `compileJava` → fix breaks → full `build` green.
4. **Port Tinkers** (`tinkers/`): `compileJava` → fix breaks → `build` → `runData` → `runGameTestServer` → `runClientUiTest` green.
5. **Compat mods:** bump deps to target builds, or re-exclude the ones without a build (re-add later).
6. **Record gotchas** in the migration doc (`repo/docs/migration/`), one section per milestone.
7. **Commit per green step; tag the milestone** (`v<mc>-<modver>`); deploy to the instance if desired.
8. **Write the next milestone's detailed plan.**

**Upgrade-cost measures (adopted 2026-11-25; analysis + evidence:
[`2026-11-25-upgrade-architecture-analysis.md`](2026-11-25-upgrade-architecture-analysis.md)).** No hexagonal/DDD
rewrite (87% of files import `net.minecraft`; paradigm and silent changes leak through any port). Instead, five
incremental measures folded into the recipe above:
- **R1 — boundary contract tests** (highest ROI; silent changes caused 9/12 hotfixes): keep the catalogue
  `tinkers/docs/boundary-contracts.md` complete; every new vanilla integration point gets a test; datagen golden diff in
  step 4's `runData`. Review the catalogue in each milestone's Phase 0. First built in M6 Phase 0.5.
- **R2 — vocabulary rule for Mantle's public API:** for concepts stable in the domain (ids, serialization schema,
  input, network send, lifecycle hooks, fluid action, permissions), Mantle APIs consumed by Tinkers take/return
  Mantle-owned or primitive types. Applied only when a milestone forces the API to change anyway; never to rendering
  pipeline types, registries, codecs or data components. Record each application in the migration guide's "Mantle API
  changes for downstream" table.
- **R3 — rendering seams before M7:** route Tinkers' repeated vanilla rendering patterns through a few Mantle helpers in
  the current paradigm, so 26.1 (`GuiGraphicsExtractor`) and 26.2 (no `MultiBufferSource`) are fixed in N helpers, not M
  call sites. Pilot = fluid rendering (`FluidRenderer` + Faucet/Channel/Casting/Heating renderers), between M6 and M7;
  continue only if it measurably shrinks the M7 rendering diff. **Pilot done 2026-11-26** (after the `v1.21.11-*` tags,
  ships with the next Mantle release): `FluidRenderInfo` + `FluidRenderer.submitCuboid/submitPouring/submitTiledBox` +
  `MantleRenderTypes.FLUID_NO_CULL`; world fluid-path metric 6 → 1 Tinkers files (the one left is the error-block lines),
  pixel parity verified, new uitest `smeltery_tank_world`. Continue: GUI fluid/tank widgets next (26.1), then
  item-in-world rendering. **M7 (D-R3): no further seam before 26.1** — the 26.1 GUI changes were renames (D-TOOL), and the
  pilot meant the fluid model change (sprite + tint lookup) landed in Mantle's `FluidRenderInfo.of` with Tinkers call sites
  unchanged; R3 resumes for 26.2's `MultiBufferSource` removal (M8).
- **R4 — rename-map tool** (`repo/scripts/rename-map/`): step 1 also produces the milestone's map file from the primer
  (from 26.1, unobfuscated jars allow a jar-to-jar API diff to seed it); steps 3–4 apply it before hand fixes. First built
  in M6 Phase 0.5.
- **R5 — scripted multi-line backports:** keep branch-per-version (ecosystem norm; Stonecutter rejected). A script
  cherry-picks a fix across the release lines in throwaway worktrees, runs the battery per line and reports which lines
  need manual adaptation. Build it on the next hotfix.

## Cross-cutting risks / notes

- **M3 (1.21.5) + M4 (1.21.6) are the two walls.** Budget the most time there — data components for
  equipment (M3) and the ValueInput/ValueOutput serialization rewrite (M4) hit the heart of Tinkers
  (ToolStack, materials, modifiers, tool/armor stats). Consider splitting each into sub-milestones if needed.
- **M6 rename (`ResourceLocation` → `Identifier`)** is huge in surface area but mechanical; a mapping
  sweep + the compiler is the tool. The 1.21.1 port already decoupled MaterialId/ModifierId from
  ResourceLocation, which softens the blow.
- **M7 Java 25:** JDK 25 **already installed** (2026-11-25, scoop `temurin25-jdk` 25.0.5, at
  `C:\Users\aleja\scoop\apps\temurin25-jdk\current`; the machine default stays JDK 17 — `scoop reset temurin17-jdk` was
  run after the install because scoop repoints `JAVA_HOME`/`PATH`). From M7 on, pass that path as `JAVA_HOME` in the
  same command as Gradle and bump the Gradle toolchain to 25. The official 26.x MDKs still use NeoGradle 7.1.39 +
  Gradle 9.2.1 (no switch to ModDevGradle required). Drop the Parchment block (26.x ships unobfuscated).
- **Compat is optional per milestone** — core Tinkers green is the gate; a compat mod without a target
  build gets re-excluded (M6 decision pattern), re-added when a build appears.
- **uitest flake:** the AMD `atio6axx.dll` GL-init crash will recur; retry, and if it stays env-blocked,
  accept visual-neutral changes as in the 1.21.1 close. (It never fired during M1 — every uitest run booted.)
- **Lessons from M1 (apply to every milestone):**
  - Pick the checkpoint by **compat availability** (JEI/IE skipped 1.21.2–1.21.3), not just NeoForge stability.
  - Each gate hides the next bug class — "compiles + unit green" was ~5 layers from "playable": mod-load
    (`setId`, eager tags) → datapack load (registry-aware ops) → **client join** (recipe-sync decode, which
    server-only gametests can't see) → visual (uitest `"ok"` ≠ correct pixels: *view the screenshots*).
    Run `runServer`/`runClientUiTest` early, not only at the end.
  - Datagen needs `runData` **and** `runServerData`, which purge each other's outputs — regenerate one side,
    restore the other from HEAD.
  - Flow-gate (`-XDshould-stop.ifError=FLOW` via a scratchpad init script) makes `compileJava` report
    method-body errors past the first attribution failure — essential for category-by-category porting.
  - Sessions restarted mid-batch several times: have subagents commit **per green stage**.
- **Lessons from M3 (1.21.5):**
  - The roadmap's predicted wall (tool data components) was the small part; the real walls were **models**
    (`BakedModel` removed → block-state-level dynamic models), the **render pipeline** (`RenderPipeline`), **NBT
    `Optional` getters** and the **gametest framework** rewrite. Read the primer before trusting the roadmap row.
  - Pre-reading the new API in the decompiled tree and handing subagents a **verified design** (Phase 1c, 2B) worked
    better than letting them improvise; sequential subagents per package group (shared Gradle build dir).
  - **API changes that turn a return type into `Optional` compile wherever an `Object` is accepted** — 4 silent bugs
    (one disabled a whole family of modifier reads). The worldgen gametests caught the first; a regex sweep found the
    rest. Add this sweep to every milestone where getters change shape.
  - Review every uitest PNG *and* the client log: three bugs (creative tabs, empty book recipes, magenta items) passed a
    14/14 `"ok"`; two had been there since 1.21.4. Add a scenario for whatever a rewrite touches (here:
    `dynamic_block_models`).
- **Lessons from M4 (1.21.8):**
  - **uitest `"ok"` ≠ correct, even with the PNGs open.** The first run said 16/16 ok while every capture held the
    *previous* scenario's frame (async GPU readback raced the persistently mapped buffer). Reviewing PNGs alone would not
    have caught it. The real gate is a **reference run of the previous milestone** (its release tags in throwaway
    worktrees outside the workspace, same suite) plus a **side-by-side review of every PNG pair**. That review also found
    the GUI item atlas identity bug (station tabs showing an arrow) and showed that 1.21.5 itself drew the station cover
    opaque.
  - **Singleplayer hides network codec bugs.** The integrated server never serializes packets, so a broken
    `STREAM_CODEC` passes every client test. A gametest that round-trips every synced recipe through
    `RecipeHolder.STREAM_CODEC` found two Mantle bugs on its first run. Do the same for any new synced type.
  - **Round-trip save gametests find shipped data loss.** Checking BE/entity/tool save → load against the previous
    on-disk shapes found built tools vanishing from saves (1.21.4+) and, in the same area, modifier inventories losing
    items (1.21.1+). Both had shipped. Add a round-trip test whenever serialization changes shape.
  - **The GUI rewrite breaks silently**: text without alpha draws nothing, `renderBackground` moved before `render`,
    deferred tooltips are first-wins and drawn without the pose, PiP bounds ignore the pose, GUI items share one atlas slot
    without a model identity. None of these produce an error. Sweep color literals and list these checks in the plan for
    the uitest review.
  - **Read the client log for JEI plugin errors** — an exception in `registerRecipes` removed half the JEI categories
    since 1.21.4 while every uitest passed. One uitest scenario per JEI category now fails when a category is missing or
    empty.
  - **uitest needs an unlocked screen.** While Windows is locked, GL window creation fails in `atio6axx.dll`. That is
    not the driver flake from the 1.21.1 close, and retrying is pointless until the screen is unlocked.
  - The roadmap row again predicted the wrong wall (tool NBT); the decompiled-tree pre-investigation (shaders, NBT parity,
    PiP, JEI API diff) before Phase 1 gave subagents verified designs and avoided rework.
- **Lessons from M5 (1.21.10):**
  - **Review after every batch, not only at the end.** Independent reviews of each batch caught real regressions that the
    battery passed: the smeltery alloy cache never invalidated by native fills, a stale duct mapping after an aborted
    transaction, a server crash when a smeltery shrank with its menu open, item loss/dupes in native side inventories, the
    `StackCopySlot` write-back losing fluid, and a copy-ownership design that broke long-lived bound tools. Each got a
    gametest run red first.
  - **A safety-net gametest for every block entity** (save → load → re-save, update tag + data packet into a fresh client
    copy; empty, filled and filled → empty) is cheap and found a shipped client disconnect (empty tanks, 1.21.8), 26 blocks
    leaving stale client data and an upstream field written but never read. Backported to every released line.
  - **Keep the stream codec round trip** (every synced recipe through `RecipeHolder.STREAM_CODEC`, byte-equal) green on
    every line; it caught the per-JVM random `SetLoadable` order, backported to all four Mantle lines.
  - **Transactional APIs have semantics the compiler can't see:** side effects only on root commit, never open a root
    inside a transaction (legacy bridges do), `CLOSING` callbacks can't open anything, cached views go stale after an
    abort, overloads get ambiguous while both APIs coexist. Write simulate/abort/nested-abort/commit-once tests for every
    native handler, and keep the saved NBT shape with byte-level fixtures (native base classes write other keys).
  - **A removed hook can turn into shared state.** `verifyComponentsAfterLoad` gave every `ItemStack` copy its own tag by
    accident; without it copies shared the live tag. Tests must compare the copy, the original and derived snapshots (the
    equipment change detection) after mutating — "it still compiles and nothing crashes" proves nothing.
  - **Make the gate fail.** `runClientUiTest` exited green whatever `uitest-results.json` said; it now fails on any
    non-`ok` result, a missing `mantle:suite_setup` or a stale file. Check that every gate can actually go red.
  - The **reference run of the previous release** (D8) stays the visual gate; add a scenario for every rewritten renderer or
    input path the suite doesn't show (M5 added 12, incl. JEI mouse areas — which exposed two upstream JEI coordinate bugs).
    Unlock the screen first.
  - **Port silent-break APIs top-down and re-sweep.** Event-based input and two-phase rendering compile with an old
    signature left un-`@Override`d; subclasses that compiled only because the parent still had the old signature never
    appear in the error list. Atlas lookups by the wrong id compile and throw at runtime.
  - **Absorb the next deprecation wave early.** Migrating off the legacy transfer API (removed in NeoForge 26.3) and the
    JEI 26 renames inside M5 cost a phase but leaves M6–M8 without that debt; decide such phases per milestone with the
    user, after the minimal compile step is green.
- **Lessons from M6 (1.21.11):**
  - **R4 paid for itself on the first use.** The rename-map (`ResourceLocation` → `Identifier`, moved packages),
    `Find-MovedClasses.ps1` (33 moved Tinkers classes seeded from the target jar instead of the non-exhaustive primer) and
    the `@NullMarked` converter took **Mantle 1172 → 145 and Tinkers 3570 → 221** unique errors in a few pure, reviewable
    commits; a compiler-driven `ResourceKey#identifier()` pass (never regex: `TagKey`/`SoundEvent` keep `location()`)
    took 46 / 106 more. Keep receiver-dependent renames compiler-driven and out of the map.
  - **The scripts only see `src/**/*.java`.** The access transformer names moved classes and old descriptors; a stale
    entry only logs a warning. Check every AT entry against the target jar in each milestone (a checker script is a
    candidate for `repo/scripts/`), and guard AT-dependent behaviour with a gametest (`longbow_arrow_damage_and_pierce`).
  - **R1 made the datagen review cheap and trustworthy.** The golden diff (`-Allow` per step) explained every generated
    change (atlases + structure `DataVersion`); Mantle data stayed byte-identical. The client-sync and handler-registration
    gametests were proven (and mutation-checked) on 1.21.10 before the port, so they never had to be debugged during it.
  - **The reference-run PNG review found nothing but JEI 27 layout diffs** — the real breaks were silent and were caught
    by targeted checks instead: the item atlas split (`item_atlas_grid`, the client log's "Duplicate sprite"/missing
    texture counts), worn Tinkers armor drawn as vanilla iron **since 1.21.4** and worn trims on pre-1.21.4 paths
    (`trimmed_armor`/`worn_armor` pixel asserts — a bug the reference release shares is invisible to a side-by-side
    review), JEI 27 calling `getIdentifier` instead of our 8 `getRegistryName`
    overrides (the `javap` API diff), JEI 27 dropping empty stacks and hiding recipes by grouping uid (layout and recipe
    count scenarios). Add **pixel/state asserts** for anything a scenario is meant to prove, not only a screenshot.
  - **Overrides of renamed library methods compile and die silently** (JEI `getRegistryName` → `getIdentifier`), like the
    un-`@Override`d input methods in M5: after every API diff, grep our overrides of deprecated-but-default methods.
  - **Subagents per batch + an independent review after each batch** kept working: reviews caught `block_or_item`
    materials crashing `AtlasManager#get`, mixed-atlas item layers and a sampler filter mismatch (Mantle render/models), the
    vanilla trim regression (Tinkers models), and the invisible JSON Things plain armor + cape offset (worn armor fix).
  - **R2 held at its first application:** keeping `MantleCommand.PERMISSION_*` as ints with `hasPermission` helpers meant
    Tinkers' 9 subcommands and two item checks never touch the vanilla permission types; a gametest pins the level mapping.
- **Lessons from M7 (26.1.2):**
  - **R4's jar diff replaced the hand-written map.** With unobfuscated jars, `Find-ApiRenames` found every class rename the
    plan had listed by hand plus some it hadn't (179 pairs), and the compiler-driven applier did the receiver-dependent
    member renames (`drawString` → `text`, `render*` → `extract*`) that a regex can't: Mantle 770 → 204, Tinkers 1246 → 568
    without a hand edit. **What a diff can't see goes in the overrides file:** same-simple-name swaps (old `Material` →
    `SpriteId` while a new `Material` exists), same-name member swaps (`RenderTypes.entityCutout` now means no-cull — the old
    call compiles and silently loses culling) and removed methods with no successor (`renderBg`, a `hint`).
  - **R1 guards written before the port paid off on the first 26.1.2 run.** Datapack completeness (recipes, loot tables,
    GLMs) and the static-init stack scan were proven on the green 1.21.11 line, so "a recipe decoder that builds a stack is
    skipped with a log line" was visible immediately instead of as missing content later. Add an "everything shipped is
    loaded" guard for every data type (advancements got theirs in Phase 4, after three were found dropped).
  - **Isolate cross-cutting mechanical changes on the green previous line.** The JSpecify `@Nullable` migration ran on
    `1.21.11` (battery green, `javap` identical before/after) and was merged in, so it never mixed with port errors.
  - **Load-time vs. bound-time is the new axis for every API that builds a stack**: decoders, datagen, static init,
    registration, item model loading, unit tests and caches across reloads. Templates at the boundary (D-TPL) plus one
    binding helper for data runs and unit tests (`DatagenComponents`, `BaseMcTest#bindDefaultComponents`) covered it with no
    provider rewrite. `ItemStack#getPrototype()` can't detect stale stacks: drop caches from reload listeners.
  - **The first boot is datagen.** It found the load blockers (a mixin target, a constructor-time component read) before
    any gametest; and a 26.1 `PackOutput.PathProvider` with an empty folder wrote to the drive root — check outside the repo
    after the first data run.
  - **The reference run found real regressions this time** (fluids through blocks from the pipeline depth default, upside-down
    head items, two whole creative tabs missing, JEI side-panel slot areas), all invisible to the compiler and the logic
    tests. Keep viewing every PNG pair, and add a pixel/state assert for each fix (`fluid_depth_test` with a positive
    control, `head_items`, `creative_tabs_build`).
  - **Behaviour decisions go to the user with evidence.** `render_type` removal changed how translucent textures render; a
    side-by-side review page (crops + full shots) made "accept as is" a quick, informed decision. The trade rewrite went
    through two user decisions (on/off, then 6 gated copies that reproduce the old chance) — compute the old probability
    before replacing a weight-based mechanic.
  - **Link-check optional compat jars against the runtime versions** (CT built on an older Balm) and pin transitive runtime
    deps that crash (kuma). A required runtime mod that is not jar-in-jar (JEI 29 → `mezz_config`) is a deploy note.
  - **Make the uitest suite get past new startup screens without hiding problems:** proceed past third-party warnings and a
    plain world upgrade (`warn:`), fail on our own mods' warnings and any other world prompt.

- **Lessons from M8 (26.2):**
  - **The roadmap row named the wrong wall again.** "Rendering rewrite, `MultiBufferSource` removed" was 5 files because R3
    and M5 had already moved rendering to the collector; the cost sat in reverse-Z, bind group layouts, a second backend, the GPU
    readback, and data/entity semantics. Read the primer **and** measure usage before trusting a row's headline; the Phase 0
    compile baseline (114 / 25) and a grep estimate for Tinkers set the real size.
  - **Moves are a mechanical class of their own.** The jar diff pairs renames, not relocations: static fields moved to another class
    (`EntityType.X` → `EntityTypes.X`), members moved behind another object (`mc.screen` → `mc.gui.screen()`), constants folded into
    collections (`Items.RED_DYE` → `Items.DYE.pick(…)`). D-TOOL added `field` rules and `moved` lines (fixture-tested, idempotent,
    refusing stale logs) and took Mantle 114 → 46 and Tinkers 985 → 309 before any hand fix; the compiler still finds moved static *methods*. Review the tool
    before it touches the tree: the independent review found a non-idempotent rule before it did harm.
  - **Write the guards on the green previous line, with numbers.** D-GUARD (test code on `26.1.2`, mutation-checked, merged forward)
    gave every silent behaviour a reference: bounce apexes, knockback speeds, sign pixels, hearts, entity predicates. When 26.2 moved
    the numbers (bounce, in proportion, vanilla's slime block included) the decision was a re-base **plus ratio asserts against the
    vanilla block in the same run**. Some risks cannot be guarded (the export's depth clear value is inert on 26.1.2): find those by
    reading, and write that down.
  - **Prove the test harness's own eyes first, and review its glue code.** `RenderTargetCapture` changed API in the milestone that
    also flipped depth and added a backend; the capture self-check ran first, and the Phase 1 review found by reading that 26.2's
    `GlFence` waits for a frame submit (a mid-frame capture can't). Runtime proof came with the first uitest run.
  - **A "Vulkan-only" flake was an ordering bug.** `trimmed_armor` failed in a tag subset on Vulkan; the cause was a server menu left
    open by the test helper, reproducible on OpenGL once known. Check the other backend before blaming the new one; a flaky scenario
    is a hidden ordering dependency (fix the scenario, not the profile).
  - **The reference run again found real regressions**: the world-upgrade-done prompt stalling the suite, `logoFile` tripping our own
    mod-loading check, the station crash on `Entity#getId()`, JEI entity ingredients silently falling back to the missing egg
    (a renderer that catches and blacklists hides it — make the harness fail on the fallback), and books 3 % wider. Keep viewing every
    PNG pair, add a pixel/state assert per fix, and **chase a visual diff to its cause** (the unifont advance, `fdiv` vs `idiv`, found by
    `javap -c` on both jars, not by tuning).
  - **Vanilla codec changes show up as data noise, not errors.** `optionalFieldOf` removed every default-valued field from generated
    JSON (663 files); the golden diff with one `-Allow` glob per cause kept the real changes (the 10 entity-predicate files, signs)
    visible, and tags stayed byte-identical as the D-TAGS proof.
  - **Check API overloads, not only names.** `knockback`'s 6-argument form compiled and pushed a sitting ender dragon and a frozen
    creaking, which override only the 5-argument one. When a signature gains parameters, read who overrides which overload.
  - **A new graphics backend is a platform decision, not a port item.** Keep OpenGL as the gate, add a Vulkan smoke slice
    (`-PuitestBackend`, fail on a silent fallback), fix what is local (shader `#version 330`, bind group layouts) and record the
    rest as a known issue (the NeoForge 26.2.0.95 early-window dialog; the workaround is `earlyWindowControl = false`).
  - **Re-test compat pins every milestone, and drop the ones that stopped being needed** (kuma-api); keep deploy notes for required
    non-bundled mods (`mezz_config` 0.6.6 next to JEI 30). JEI's 26.2 line is frozen: a milestone can land on a line that lags the
    next one.
  - **Find pre-existing bugs with the guards you write** — the 0.5c guards pinned four gameplay bugs that predate M8 (piggyback pack,
    slime width, antigravity ceiling rebound, extra hearts in creative). They were not fixed in the port (parity only) and go to a
    post-M8 patch, each guard flipping deliberately.
  - **Release-end `fable` reviews catch real issues** (post-M8 patch): the crossbow arm pose fallback (the item extension returned a
    non-null pose that overrode vanilla's), a sentinel that masked the production registration (the guard stayed green with the code
    deleted), and the Mantle minimum-version crash on 26.1.2 (Tinkers `3.17.1` uses `UiTestTags`, so it requires Mantle `1.18.1`).
  - **Measure assumptions before fixing.** The zoom parity premise ("upstream hides the tool") was wrong: a sword or cleaver handle showed
    on 26.2; measuring the pixels first led to the user decision to hide both hands.
  - **NeoGradle `ng_execute` `libraries.txt` cache can point at a deleted worktree**: a stale shared cache entry breaks runs after a
    worktree is removed. Check it (and clear the stale entry) when a run in a fresh worktree fails to find libraries.
- **Lessons from M9 (26.3):**
  - The predicted rename (`blaze3d` → `renderpearl`) was mechanical again; the cost was the platform layer (SDL3) and data shapes
    (reloadable registries, loot).
  - **Literals are a silent break no rename tool sees** (mouse buttons 0/1/2 → 1/2/3). Drive the screens with real clicks.
  - **Test the optional rendering modes with them on**: improved transparency is one video preset away and crashed the client.
  - **Optional codec fields hide old data**: a negative case per loot condition, written on the previous version, caught it.
  - **The golden diff finds product bugs**, not only shape changes (a renamed ability, structures written as air).
  - **A loot or data test must check the world's first load and a `/reload`**: the injections had never worked on a first load.

## Progress

- [x] **M1** — 1.21.4 / NF 21.4.161 (1.21.2 + 1.21.3 + old M2 folded in) 🏁 2026-10-24 — Mantle `1.13` / Tinkers `3.12.0`, tags `v1.21.4-1.13` / `v1.21.4-3.12.0`; battery: build + 672 unit + 31 gametest + 14/14 uitest (visual verified). Gotchas: [`repo/docs/migration/1.21.1-to-1.21.4.md`](../../../../repo/docs/migration/1.21.1-to-1.21.4.md)
- [x] ~~**M2**~~ — merged into M1
- [x] **M1 patch** — Tinkers `3.12.1` (2026-10-24): first-boot staged-tags fix + worldgen gametests (38 gametest)
- [x] **M3** — 1.21.5 / NF 21.5.101 🏁 2026-10-24 — Mantle `1.14` / Tinkers `3.13.0`, tags `v1.21.5-1.14` / `v1.21.5-3.13.0`; battery: build + 673 unit + 40 gametest (39 + vanilla `always_pass`) + 15/15 uitest (visual verified). Plan [`2026-10-24-m3-1.21.5-port.md`](2026-10-24-m3-1.21.5-port.md); gotchas [`repo/docs/migration/1.21.4-to-1.21.5.md`](../../../../repo/docs/migration/1.21.4-to-1.21.5.md)
- [x] **M3 patch** — Tinkers `3.13.1` (2026-10-24): mob head item rendering + legacy tool model cleanup (16 uitest)
- [x] **M4** — **1.21.8** / NF 21.8.57 (1.21.6 + 1.21.7 folded in) 🔴 — **FECHADO 🏁 2026-11-23**: Fases 0–7 ✅ (2026-10-24 → 2026-11-23), release Mantle `1.15` / Tinkers `3.14.0`, tags `v1.21.8-1.15` / `v1.21.8-3.14.0` pushadas; battery: build + 674 unit + 58 gametest (57 + vanilla `always_pass`) + 31/31 uitest (visual verified vs 1.21.5 reference). Plano [`2026-10-24-m4-1.21.8-port.md`](2026-10-24-m4-1.21.8-port.md); gotchas [`repo/docs/migration/1.21.5-to-1.21.8.md`](../../../../repo/docs/migration/1.21.5-to-1.21.8.md)
- [x] **M5** — **1.21.10** / NF 21.10.64 (1.21.9 folded in) 🔴 — **FECHADO 🏁 2026-11-25**: Fases 0–8 ✅ (2026-11-23 → 2026-11-25), release Mantle `1.16` / Tinkers `3.15.0`, tags `v1.21.10-1.16` / `v1.21.10-3.15.0` pushadas; battery: build + 793 unit + 143 gametest + 43/43 uitest (42 scenarios + `mantle:suite_setup`); 0 transfer/JEI `[removal]` warnings. Plano [`2026-11-23-m5-1.21.10-port.md`](2026-11-23-m5-1.21.10-port.md); gotchas [`repo/docs/migration/1.21.8-to-1.21.10.md`](../../../../repo/docs/migration/1.21.8-to-1.21.10.md)
- [x] **M6** — 1.21.11 / NF 21.11.48 (1.21.10 moved into M5) 🟠 — **FECHADO 🏁 2026-11-26**: Fases 0–7 ✅ (2026-11-25 → 2026-11-26), release Mantle `1.17` / Tinkers `3.16.0`, tags `v1.21.11-1.17` / `v1.21.11-3.16.0` pushadas; battery: build + 796 unit (2 skipped) + 159 gametest (158 + vanilla `always_pass`) + 48/48 uitest (47 scenarios + `mantle:suite_setup`); 0 JEI `[removal]` warnings. Plano [`2026-11-25-m6-1.21.11-port.md`](2026-11-25-m6-1.21.11-port.md); gotchas [`repo/docs/migration/1.21.10-to-1.21.11.md`](../../../../repo/docs/migration/1.21.10-to-1.21.11.md)
- [x] **M7** — 26.1.2 / NF 26.1.2.130 (26.1 + 26.1.1 folded in; Java 25, unobfuscated → no Parchment) 🔴 — **FECHADO 🏁 2026-11-27**: Fases 0–7 ✅ (2026-11-26 → 2026-11-27, incl. 0.5 tooling/guards e 0.6 JSpecify), release Mantle `1.18` / Tinkers `3.17.0`, tags `v26.1.2-1.18` / `v26.1.2-3.17.0` pushadas (template `repo/docs/RELEASE-TAGS.md`), branch padrão `26.1.2`; battery: build + 814 unit (2 skipped) + 172 gametest + 57/57 uitest (56 scenarios + `mantle:suite_setup`; visual verified vs 1.21.11 reference); 0 JEI `[removal]` warnings; não deployado. Plano [`2026-11-26-m7-26.1.2-port.md`](2026-11-26-m7-26.1.2-port.md); gotchas [`repo/docs/migration/1.21.11-to-26.1.2.md`](../../../../repo/docs/migration/1.21.11-to-26.1.2.md)
- [x] **M8** — 26.2 / NF 26.2.0.95 (Java 25) 🏁 — **RELEASED 2026-11-29: Fases 0–7 ✅, Mantle `1.19` / Tinkers `3.18.0` na branch `26.2` (pushada); tags `v26.2-1.19` / `v26.2-3.18.0` pushadas e branch padrão do GitHub `26.2`**; battery: build + 852 unit (2 skipped) + 199 gametest + 75/75 uitest OpenGL (+ `warn: mantle:world_upgrade`) + 49/49 Vulkan smoke (visual verified vs 26.1.2 reference). Plano [`2026-11-27-m8-26.2-port.md`](2026-11-27-m8-26.2-port.md); gotchas [`repo/docs/migration/26.1.2-to-26.2.md`](../../../../repo/docs/migration/26.1.2-to-26.2.md). Depois: patch com os 4 bugs pré-existentes, então **M9 = 26.3** (NeoForge-stable desde 2026-10-11; sem JSON Things)
- [x] **Post-M8 patch** 🏁 — **RELEASED 2026-11-29** (tags anotadas pushadas, não deployado): 26.2 Mantle `1.19.1` / Tinkers `3.18.1` (`v26.2-1.19.1`, `v26.2-3.18.1`; 863 unit + 199 gametest + 98/98 uitest), 26.1.2 Mantle `1.18.1` / Tinkers `3.17.1` (`v26.1.2-1.18.1`, `v26.1.2-3.17.1`; 827 unit + 195 gametest + 89/89 uitest), 1.21.1 Mantle `1.12.2` / Tinkers `3.11.6` (`v1.21.1-1.12.2`, `v1.21.1-3.11.6`; 678 unit + 36 gametest + 15/15 uitest). Plano [`2026-11-29-post-m8-patch.md`](2026-11-29-post-m8-patch.md). Depois: Tinkers `3.18.2` liberado 2026-11-30 (26.2 + backport 26.1.2 `3.17.2`; backport das linhas intermediárias adiado), então **M9 = 26.3**
- [x] **M9** — 26.3 / NF 26.3.0.119 (Java 25) 🏁 — **RELEASED 2027-01-02: Fases 0–7 ✅, Mantle `1.20` / Tinkers `3.19.0` na branch `26.3`; tags `v26.3-1.20` / `v26.3-3.19.0`; não deployado**; battery: build + 906 unit (2 skipped) + 230 gametest + 130/131 uitest OpenGL + 100/101 Vulkan (o outro de cada é o `warn: mantle:world_upgrade`). Plano [`2026-12-04-m9-26.3-port.md`](2026-12-04-m9-26.3-port.md); gotchas [`repo/docs/migration/26.2-to-26.3.md`](../../../../repo/docs/migration/26.2-to-26.3.md). Depois: correção das loot injections nas oito linhas lançadas (um patch por linha)
