# Post-M8 bugfix patch (MC 26.2) — plan

> **Branch:** `26.2` in both repos, on top of the M8 release (Mantle `1.19` @ `08e30923`, Tinkers `3.18.0` @ `49bc043b2d`, tags
> `v26.2-1.19` / `v26.2-3.18.0`). **Targets:** Mantle `1.19.1` (Mantle changes: items 4 and 6d), Tinkers `3.18.1`. No version bump
> and no tags in this pass (bump + tags need the user's OK). Implementer: `nt-porter`.
>
> **Sources:** follow-up list of [`2026-11-27-m8-26.2-port.md`](2026-11-27-m8-26.2-port.md) (Phase 7), known issues of
> [`26.1.2-to-26.2.md`](../../../../repo/docs/migration/26.1.2-to-26.2.md#known-issues-as-of-m8), guards in
> [`boundary-contracts.md`](../../boundary-contracts.md) (known issues found by the M8 0.5c guards).

## Method

Per item: a test that fails first (or the guard that pins the bug, flipped to assert the correct behaviour), the fix, a mutation check
(revert the fix, the test goes red, restore). One commit per green step. Gate at the end: `build` on both repos, `runGameTestServer`,
full `runClientUiTest` on OpenGL; push `26.2` (no tags).

## Items

### 1. The piggyback pack never picks up a mob (since MC 1.21.4)

- **Cause:** vanilla 1.21.4 added `if (!level.isClientSide() && !vehicle.type.canSerialize()) return false;` to `Entity#startRiding`;
  `EntityTypes.PLAYER` is `noSave()`, so `PiggyBackPackItem#pickupEntity` can never mount a mob on the player. Checked in the decompiled
  trees: absent on 1.21.1, present on 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2.
- **Fix (match upstream / 1.21.1):** a narrow mixin on `Entity#startRiding`: the `canSerialize` check of the vehicle passes while the
  piggyback pack is mounting its target (a flag set only around that call). The rest of vanilla's checks (mount event, boarding cooldown,
  passenger loops) still run. Upstream's trade-off stays as it was: a carried mob is not saved with the chunk while riding (the player does not
  save into chunks), it is dismounted on logout (`ServerPlayer#disconnect` ejects passengers), as on 1.20.1/1.21.1.
- **Guard:** `ToolGameTests#piggybackpack_picks_up_the_clicked_mob` flipped: the pig rides the player, one pack moves to the chest slot,
  one stays in hand. Plus a control: a plain `startRiding` on the player (no pack) is still refused (the bypass does not leak).

### 2. Tinkers slimes are about 4x too wide (since the 1.21.1 port)

- **Cause:** MC 1.20.5 changed `Slime` to `sized(0.52F, 0.52F)` scaled by the size (1.20.1: `sized(2.04F, 2.04F)` × `0.255 × size`).
  Our types kept `sized(2.04F, 2.04F)`: `2.04 × size` wide, eye height `0.85 × 2.04 × size`, spawn box `2.04 × size`.
  Present on every released line (1.21.1 through 26.2: `git show <branch>:…/TinkerWorld.java`).
- **Fix:** sky slime, ender slime and terracube get vanilla's builder values: `.sized(0.52F, 0.52F).eyeHeight(0.325F).spawnDimensionsScale(4.0F)`
  (1.21.1 and 26.2 vanilla slime). The spawn box keeps its old size (`0.52 × 4 = 2.08` vs `2.04`), so spawn placement does not loosen; the
  renderers scale by `getSize()` only (`SlimeRenderer`, `TerracubeRenderer`), so the model never followed the hitbox. No Tinkers code reads the
  slime bounding box.
- **Guard:** `SlimeEntityGameTests#tinker_slimes_size` asserts width, height, eye height and spawn box of each Tinkers type at size 1, 2, 4
  equal to the vanilla slime's at the same size (replaces the `KNOWN_WIDTH` pin).

### 3. The antigravity ceiling hit never rebounds off slime — left as is

- Upstream behaviour (KnightMiner `5654b6ff45`, 2025-05, "Implement brand new unique effects for slimy cakes"): the commit message lists
  "jumping, fall damage, and ladders" under antigravity, not bounce. The code restores the pre-collision upward speed and calls
  `Block#updateEntityAfterFallOn`, which mirrors vanilla's landing sequence (`fallOn` for damage, then the movement hook that stops the
  entity). Every bounce override (vanilla `SlimeBlock#bounceUp`, Tinkers' congealed/slimesteel) only reverses a **downward** speed, so on slime
  the upward speed is left and the ceiling stops it. Whether a ceiling bounce was meant (and how strong: restitution 1 against gravity −2×)
  is not stated anywhere; fall damage cancelling on slime is the only slime-specific effect the code clearly intends, and it works.
- **Decision:** not fixed (intent ambiguous). `BounceGameTests#antigravity_ceiling_bounce` stays and is re-labelled from "known issue" to
  documented upstream behaviour (no rebound on any ceiling, damage only on stone). Docs updated to say so.

### 4. Mantle's extra hearts draw in creative mode (since our 1.21.1 port, Mantle `7548e78e`)

- **Cause:** NeoForge wraps the vanilla layer condition (`canHurtPlayer() && !hidden`) inside the layer itself, and `GuiLayerManager` posts
  `RenderGuiLayerEvent.Pre` before calling it (javap, NeoForge 26.2.0.95), so Mantle's listener runs, cancels and draws even in creative /
  spectator. Upstream 1.20.1 checked `ForgeGui#shouldDrawSurvivalElements`. Present on every Mantle line (no mode check on 1.21.1 … 26.2).
- **Fix:** `ExtraHeartRenderHandler#renderHealthbar` returns early (no cancel, no draw, no cursor advance) unless
  `mc.gameMode.canHurtPlayer()`, like the vanilla layer condition.
- **Guard:** uitest `extra_hearts_creative` flipped: in creative, no orange (Mantle) and no red (vanilla) heart pixels in the health row;
  `extra_hearts` (survival) still asserts the hearts and the armor row above them.

### 5. Client extensions never registered since MC 1.21.4

NeoForge 21.2+ removed `initializeClient` from `Item`/`MobEffect`/`FluidType`; extensions must go through `RegisterClientExtensionsEvent`.
On 1.21.1 the `initializeClient` overrides are still honoured (`@Override`, NeoForge 21.1 `MobEffect#initializeClient` exists). Since 1.21.4
the methods below are dead (carry and helmet charging were fixed on 26.2 in `59cd842a42`; still dead on 1.21.4 … 26.1.2).

| Extension | What it does (upstream 1.20.1) | Fix | Guard |
|---|---|---|---|
| `TinkerEffect` show/hide (`IClientMobEffectExtensions`) | `isVisibleInInventory` / `isVisibleInGui` return the effect's `show` flag: Magnetic and Repulsive (`show = false`) are hidden in the inventory list and the HUD | `TinkerEffect#initializeClient` restored; every registered `TinkerEffect` registers through it (the carry effect overrides it with its icons, so its registration moves into the same loop) | uitest: survival inventory with only Magnetic active draws no effect panel, the control (Speed) does; per-effect visibility asserts |
| `PotionFluidType` client extension | `ClientTextureFluidType` tinted by the stored `PotionContents` (empty potion: the texture color) | 26.1+: textures and tint live in the `FluidModel`; register a `ClientTextureFluidType` subclass for the potion type whose tint source reads the potion color from the stack; Mantle's `RegisterFluidModelsEvent` listener then builds the model (fixes the known `Missing FluidModel for fluid 'tconstruct:potion'`) | uitest: a potion fluid stack drawn in a GUI shows the potion's color (two potions, plus the empty fallback) |
| `ModifiableItemClientExtension` (tools, launchers) and `ModifiableCrossbowClientExtension` (crossbow) | first-person arm transforms for Tinkers use animations (bow/crossbow draw scaled by draw time, crossbow merged into the general path, trident-style throw with the tool diagonal, eat/drink, brush); the crossbow adds the `CROSSBOW_HOLD` third-person arm pose when loaded | `ToolClientEvents#registerClientExtensions` registers every `ModifiableItem` / `ModifiableLauncherItem` (crossbow included, which supplies its own instance) | uitest: first-person crossbow charge pose (the held crossbow moves while charging; without the extension it stays put); registration of tool, bow and crossbow |

Plus a **sweep guard** so this cannot regress silently: a unit test scans the compiled Tinkers classes (`java.lang.classfile`) for every
class implementing a NeoForge `IClient*Extensions` interface and every `initializeClient(Consumer)` method, and fails when an
`initializeClient` has no caller or an extension class is never instantiated/referenced outside itself; and a runtime check (uitest) asserts
that every registered Tinkers item, mob effect and fluid type whose class declares `initializeClient` has a non-default extension.

### 6. Test/perf nits from the release-end delta review (26.2 only)

- (a) `fluid_camera_overlay`: require the best lag within 0.30–0.50 of the width; `RenderPathScenariosTest` gets a vertical-gradient frame
  (correlation 1.0 at every lag, best lag = the search minimum) that the acceptance check must reject.
- (b) `aoe_outline`: precondition `getDestroyStage() >= 5` (where `MIN_CRACKS` was calibrated).
- (c) a degenerate control region (fewer than 16 pixels) fails the scenario instead of passing with share 0 (`regionStats`, `countFrameRegion`).
- (d) Mantle `TextDataRenderer.cleanFormattingName`: a static `Pattern` instead of `String#replaceAll` (one regex compile per call). Pure
  perf: behaviour pinned by the existing equivalence test, no red-first test possible.

## Released lines affected and backport recommendation

Lines: `26.1.2`, `1.21.11`, `1.21.10`, `1.21.8`, `1.21.5`, `1.21.3` (= MC 1.21.4), `1.21.1`. Checked with `git show <branch>:<path>` and the
decompiled vanilla trees of each version.

| Item | 1.21.1 | 1.21.3 (1.21.4) | 1.21.5 | 1.21.8 | 1.21.10 | 1.21.11 | 26.1.2 | Backport recommendation |
|---|---|---|---|---|---|---|---|---|
| 1 Piggyback pickup | no (vanilla 1.21.1 has no check) | yes | yes | yes | yes | yes | yes | **26.1.2** (same code and mixin target); the 1.21.x lines only on request (the mixin descriptor differs before 1.21.9: `startRiding(Entity, boolean)`) |
| 2 Slime size | yes | yes | yes | yes | yes | yes | yes | **1.21.1 + 26.1.2** (gameplay, a 3-line change); others on request |
| 3 Antigravity ceiling | upstream behaviour everywhere | | | | | | | none (not a bug fix) |
| 4 Extra hearts in creative (Mantle) | yes | yes | yes | yes | yes | yes | yes | **1.21.1 + 26.1.2** (one guard line; visible to every creative player) |
| 5 Client extensions | no (`initializeClient` honoured) | yes | yes | yes | yes | yes | yes (+ carry/helmet) | **26.1.2 only if asked**: per-version API differences (render* vs extract* hooks, pre-26.1 fluid textures in the extension) make each line its own port; cosmetic |
| 6 Test/perf nits | — | — | — | — | — | — | — | none (26.2 test code; `RenderPathScenarios` exists only on 26.2) |

Cost vs value: the stable 1.21.1 line gets items 2 and 4 (gameplay/HUD bugs players see, trivial patches). 26.1.2 (previous release) gets
1, 2, 4. Items 5 and 6 stay 26.2-only unless the user asks.

## Found on the way (not fixed, for the user)

- **N1 — Tinkers throwing uses the 1.21.11 spear animation, not the trident one (since the 1.21.11 port).** 1.21.11 renamed
  `ItemUseAnimation.SPEAR` (id 5, the trident hold) to `TRIDENT` and added a new `SPEAR` (id 11, the spear jab, custom arm transform). Our
  `ThrowingModule#getUseAction`, `TinkerItemProperties` (charging property) and `ModifiableItemClientExtension` (`case SPEAR`) kept the name, so
  they now mean the jab. First person still looks right once the item extension is registered (its `case SPEAR` draws the old trident pose),
  but in third person `AvatarRenderer` gives the jab's `ArmPose.SPEAR` instead of upstream's `THROW_TRIDENT`. Fix = `SPEAR` → `TRIDENT` in those three
  places (1.21.11, 26.1.2, 26.2), with a guard on the use animation of a throwing tool. Recommended as its own small patch.

## Result

> **DONE (2026-11-29), no version bump, no tags.** Mantle `832ad43e`, `27cb6777`, `e8ffe5ce`; Tinkers `05c43ffb96` (plan), `c83e98eb7a`,
> `a901e74136`, `f4d437835b`, `4e5c047690`, `b7439e5a01`, `8a3199f24d`, `831f0b3b0b` (+ this result). Branch `26.2` pushed in both repos.
>
> | Item | Outcome | Guard | Red before the fix / mutation |
> |---|---|---|---|
> | 1 Piggyback | fixed (`EntityMixin`, `@ModifyExpressionValue` on the `canSerialize` call in `startRiding`, MixinExtras `@Local` for the vehicle) | `piggybackpack_picks_up_the_clicked_mob` flipped + plain-mount control | mixin returning `canSerialize`: "the pig rides null"; mixin returning `true`: the control fails ("exception leaks to other mounts") |
> | 2 Slime size | fixed (vanilla builder values) | `tinker_slimes_size` vs the vanilla slime (width, height, eye, spawn box); measured 0.52 / 1.04 / 2.08, eye 0.325 × size | `sized(2.04F)` back: red on all 3 types (2.04 × 2.04, eye 1.734 at size 1) |
> | 3 Antigravity | left as is (intent not stated upstream) | `antigravity_ceiling_bounce` relabelled | — |
> | 4 Hearts in creative | fixed in Mantle (`canHurtPlayer`) | `extra_hearts_creative` flipped (0 orange / 0 red / 0 bright) | check removed: 3420 orange, 3510 bright pixels; `extra_hearts` (survival) stays ok |
> | 5 Client extensions | fixed (all three) | sweep `client_extensions_registered` (8 extension classes found, all registered) + `hidden_effects_hud`, `hidden_effects_inventory`, `potion_fluid_tint`, `crossbow_charge_pose` | registrations removed: all 5 new scenarios red plus `effect_icons_hud` / `_inventory` (carry); the sweep lists every tool, effect and the potion type; potion squares #7C007C (missing model) vs #2DD1E3 / #E38800 / #DC00DC; crossbow idle zone 5903 bright pixels vs 0 |
> | 6 Nits | (a) lag window, (b) stage ≥ 5, (c) region ≥ 16 px, (d) static `Pattern` | unit `RenderPathScenariosTest` 3 → 6 tests | (a) period condition removed → `verticalGradientFailsTheCameraTilingCheck` red; (c) threshold 0 → `degenerateRegionFails` red; (b) a precondition, no mutation; (d) pure perf, `TextDataRendererTest` caught a static-init order bug in the first version (the pattern declared after the map) |
>
> - **Battery (final tree):** Mantle `build` green; Tinkers `build` **855 unit** (853 + 2 skipped; +3); `runGameTestServer` **199/199**;
>   full `runClientUiTest` on OpenGL **80/80** ok (75 + 5 new) + the known `warn: mantle:world_upgrade`. Client log: 0 `Missing FluidModel`
>   (the potion one is gone), 0 `Duplicate sprite`, `Error drawing entity`, `Can't create item stack`, FATAL.
> - **Gotchas:** `ModFileScanData` (FML) gives every class of the mod file with parent and interfaces, so the sweep needs no ASM and loads only
>   classes outside the mod file; the HUD/inventory effect checks run in front of a black wall and only on the left 10 px of the inventory
>   entries (JEI's ingredient list overlaps the rest); holding `options.keyUse` down is enough for the game to charge a crossbow in a uitest;
>   the selected item's name fades after about 2 s, so the crossbow scenario waits 60 ticks before it starts charging.
