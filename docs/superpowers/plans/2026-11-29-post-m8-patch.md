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
  piggyback pack is mounting its target (a permit set only around that call, keyed by passenger and vehicle since the release review). The pack
  mounts with `force = true` as upstream did, so `canRide` (the boarding cooldown) and `canAddPassenger` are skipped; the other checks
  (`couldAcceptPassenger`, passenger loops, the mount event) still run. Upstream's trade-off stays as it was: a carried mob is not saved with the
  chunk while riding (the player does not save into chunks), it is dismounted on logout (`ServerPlayer#disconnect` ejects passengers), as on
  1.20.1/1.21.1.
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

Plus a **sweep guard** so this cannot regress silently (as shipped: one uitest, no unit test): `client_extensions_registered` reads FML's
`ModFileScanData` for every non-abstract class of the Tinkers mod file implementing a NeoForge `IClient*Extensions` interface (directly or
through a superclass, Mantle's included) and fails when its class is not the class of an extension registered for some block, item, mob effect or
fluid type; and it fails when a Tinkers block, item, mob effect or fluid type whose class (or a superclass) declares an
`initializeClient(Consumer)` method, of any visibility, has no registered extension. Since the release review it also checks that the two
listeners registering every Tinkers item and effect class (`ToolClientEvents`, `CommonsClientEvents#registerClientExtensions`) run at the lowest
priority (item 9 of the review fixes).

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
  places (1.21.11, 26.1.2, 26.2), with a guard on the use animation of a throwing tool. Recommended as its own small patch. **Fixed on 26.2 in
  the final round** (see the result block).

## Result

> **DONE (2026-11-29); at this point no version bump and no tags (released afterwards, see the "Release" section at the end).** Mantle `832ad43e`, `27cb6777`, `e8ffe5ce`; Tinkers `05c43ffb96` (plan), `c83e98eb7a`,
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
>
> ### Review fixes (independent release review, 2026-11-29)
>
> Tinkers `f66843d202`, `ac6cc18b13`, `6d5238b2c1`, `58b3e3c331`, `13e5cb45e3`, `00e01304d4` (+ this docs commit); Mantle docs only (migration
> guide). N1 (`SPEAR` → `TRIDENT`) untouched, awaiting the user's decision.
>
> | # | Finding | Fix | Guard | Red without the fix (mutation) |
> |---|---|---|---|---|
> | 1 | Crossbow `getArmPose` fell back to `ITEM`; NeoForge's `AvatarRenderer` asks the extension first, so charging lost `CROSSBOW_CHARGE` / `BLOCK` | returns null unless loaded (Forge 1.20.1 asked it last, so upstream's `ITEM` was harmless) | `crossbow_charge_pose` resolves the third person poses through `AvatarRenderer#getArmPose` (reflection): `CROSSBOW_CHARGE` charging, `BLOCK` with the blocking modifier, `CROSSBOW_HOLD` loaded, `ITEM` control | `return ITEM`: "charging: ITEM, expected CROSSBOW_CHARGE; charging with blocking: ITEM, expected BLOCK" |
> | 2 | `applyForgeHandTransform` always true | `default: return false` for the use animations the copy has no case for (`SPYGLASS`, `TOOT_HORN`, `BUNDLE`, `TRIDENT`: no arm transform at all before, as in 1.20.1 vanilla) and the idle swing (vanilla's `WHACK` is the same transform and honours `swing_animation`). Kept as upstream parity: `BLOCK` = plain arm transform (Tinkers shields are no `ShieldItem`; vanilla's non-shield pose turns them edge on), bow/crossbow draw, throw pose (`SPEAR`, N1), eat/drink/brush (identical to vanilla), riptide 105° (upstream's change, about its diagonal-tool correction) | new uitests `shield_block_pose` (plate shield held up at the right: about 7200 bright px in the zone) and `zoom_use_pose` (zoom pickaxe in its arm transform: about 7300 px) | `BLOCK` → vanilla: 0 px (shield edge on along the bottom); `default: break` (old copy): 0 px (pickaxe off screen) |
> | 2b | **New (found by the guard):** the local player used interaction tools with 0 use ticks left, so no block/zoom/throw pose ever applied in first person or F5 | `ToolDataOwnership`'s client thread came from `FMLClientSetupEvent#enqueueWork`, which runs on `modloading-sync-worker`; every client-side tool write (the active modifier at use start) went into a detached copy. Now `Minecraft#getRunningThread()` from the setup event. Since M5; same code on `1.21.10`, `1.21.11`, `26.1.2` | `UsePoseScenario#assertUsing`: use ticks left on the client > 0 | old thread: "the client uses the item with -15 ticks left (use duration 72000 / 1200)" |
> | 3 | `fluid_camera_overlay` lag decided by noise on a vertical gradient | brightness minus each row's mean before correlating; the period window stays | unit `noisyVerticalGradientFailsTheCameraTilingCheck` (correlation < 0.2), `faintTilesOverAVerticalGradientPassTheCameraTilingCheck`; real frame 514 px, 0.998, deviation 1.09 | means kept: the noisy gradient correlates ≈ 1 (red) |
> | 4 | Plan text vs the shipped sweep; `hasInitializeClient` public only | plan text rewritten (one uitest, no unit test); declared methods of any visibility up the class chain; blocks checked too (no Tinkers block declares one today) | `client_extensions_registered` | potion registration removed + `initializeClient` private: "fluid type tconstruct:potion (PotionFluidType) has initializeClient but no registered extension" |
> | 6 | Docs claimed the boarding cooldown still applies | `EntityMixin` and plan: `force = true` skips `canRide` and `canAddPassenger`, as upstream | — (docs) | — |
> | 7 | `extra_hearts_creative` had no positive control | fails if the HUD is hidden or the hotbar has < 3000 bright px (measured 11 900) | itself | HUD hidden: "the hotbar is not drawn (0 bright pixels)" |
> | 8 | Empty-potion predicate accepted the missing model (#7C007C) | `followsTint`: channels within 24 of the tint scaled by the brightness ratio (0.7–1.05), red deviation < 60; cases explicit water (vanilla base blue, as upstream's `PotionUtils.getColor`) and Fire Resistance with a custom green (custom wins) | unit `ClientExtensionScenariosTest` (3 tests) + `potion_fluid_tint` | old predicate: `missingModelDoesNotFollowTheTextureColor` red; extension unregistered: all 5 squares red (#7C007C, deviation 124) |
> | 9 | Extension loops over every `TinkerEffect` / `ModifiableItem` could make an addon's own registration a duplicate | **not** restricted to `tconstruct` (that would drop JSON Things tools and armor, registered in their pack's namespace by `FlexItemTypes`): both listeners run at `EventPriority.LOWEST`, after every mod's normal listeners (`ModLoader#postEvent` loops priorities across all mods), and skip registered objects. Documented in the 26.2 guide | sweep checks the priority | priority removed: "ToolClientEvents#registerClientExtensions is not a lowest priority listener" |
> | 10 | Piggyback permit keyed by vehicle only | keyed by passenger and vehicle (`withMountPermit`) | `piggybackpack_picks_up_the_clicked_mob`: another mob mounting the same player under the permit is refused, the permitted one mounts (control) | vehicle-only key: "a mob mounted a player under the permit for another passenger" |
>
> - **Battery (final tree):** Tinkers `build` **860 unit** (858 + 2 skipped; +5); `runGameTestServer` **199/199**; full `runClientUiTest` on
>   OpenGL **82/82** ok (80 + `shield_block_pose`, `zoom_use_pose`) + the known `warn: mantle:world_upgrade`. Client log: 0 `Missing FluidModel`,
>   `Duplicate sprite`, `Error drawing entity`, `Can't create item stack`, FATAL, `Duplicate client extensions`. Mantle: docs only, no build.
> - **Gotchas:** `FMLClientSetupEvent#enqueueWork` is not the render thread on NeoForge 26.2 (`modloading-sync-worker`); a client-side
>   interaction tool use shows a wrong client state only through `getUseItemRemainingTicks()` (the server and other players are right), so the use
>   pose guards assert it; the plate shield's upstream block pose and vanilla's sword block pose differ in a single zone (right of the view, below
>   the center).
> - **Backport note:** 2b (client thread) is a one-line fix with real visual impact on `1.21.10`, `1.21.11`, `26.1.2`; recommended with the
>   26.1.2 backport of the patch.
>
> ### Final round (user decisions 2026-11-29)
>
> Decisions: antigravity stays upstream behaviour (no change); the client extension listeners keep `LOWEST` + skip-if-registered; the zooming
> tool goes back to hidden; N1 fixed now. Tinkers `85271b0bc4`, `e5f1558004`, `3c093ece41` (+ this docs commit); Mantle `ee3984ca` (guide only, no Mantle code, no Mantle build).
>
> | # | Change | Guard | Red without the fix (mutation) |
> |---|---|---|---|
> | 1 N1 | `ThrowingModule#getUseAction`, `TinkerItemProperties.Charging` (1.75) and `ModifiableItemClientExtension` (`case TRIDENT`, upstream's diagonal throw pose with the draw time, not vanilla's trident pose) move from `SPEAR` to `TRIDENT`; Javadoc fixed | new uitest `throw_use_pose` (javelin charging in front of the black wall): use animation `TRIDENT`, third person `AvatarRenderer#getArmPose` → `THROW_TRIDENT`, `tconstruct:charging` 1.75, first person upstream's pose (non-wall pixels: about 7800 at the top right, 0 at the right of the view below it; vanilla's trident pose: about 6600 / 22 200) | only `ThrowingModule` changed: "charging is 1.0; first person, the javelin is drawn in vanilla's trident pose (22154 pixels…)"; all three back on `SPEAR`: "use animation SPEAR, expected TRIDENT; third person arm pose SPEAR, expected THROW_TRIDENT" (first person still right, as noted in N1) |
> | 2 Zoom | `case SPYGLASS: break;` (return true, no arm transform), as upstream's switch without default. Measured from source: 1.20.1 and our 1.21.1 copy have no `SPYGLASS` case and return true, so the tool is drawn at the camera and does not show (vanilla hides a scoping spyglass through `Player#isScoping`, which a Tinkers tool is not); on 26.2 the review's `default: return false` drew it in vanilla's idle arm transform | `zoom_use_pose` inverted: nothing bright right of the crosshair above the hotbar row (measured 0), control: the same pickaxe without zoom in the off hand shows at the left (7294 bright pixels) | `case SPYGLASS` removed (vanilla's transform): "the zooming pickaxe shows at the right (7295 bright pixels, at most 100)" |
> | 3 Addon guard | a uitest-only normal priority `RegisterClientExtensionsEvent` listener (`TinkerUiTestScenarios#registerSentinelExtensions`, gated on `mantle.uitest`) registers sentinels before Tinkers' lowest priority listeners: the dagger (an anonymous `ModifiableItemClientExtension` subclass, same behaviour), Venom and helmet charging (each effect's own `initializeClient` extension, a new instance). No scenario holds a dagger or shows Venom, and every sentinel draws exactly like Tinkers' own, so no screenshot changes | `client_extensions_registered` asserts `IClientItemExtensions.of(dagger)` / `IClientMobEffectExtensions.of(venom / helmet charging)` are the sentinels | `!event.isItemRegistered(item)` removed: the client dies at boot, "Duplicate client extensions registration for tconstruct:dagger (old: ClientExtensionScenarios$1, new: ModifiableItemClientExtension)" (exit -1, task red); `!isMobEffectRegistered` removed in `CommonsClientEvents`: same for Venom (`TinkerEffect$1`) |
> | 4 Helmet NIT | `ToolClientEvents` registers helmet charging only if not registered | sentinel of 3 | check removed: boot dies on "Duplicate … HelmetChargingEffect" |
> | 5 Thread NIT | — (guard only) | new uitest `tool_data_client_thread`: `ToolDataOwnership#canOwnOnThisThread` true on the client thread (the scenario checks it runs there), false on a new thread | old `enqueueWork(() -> setClientThread(Thread.currentThread()))`: "tools may not give stacks their own data on the client thread Render thread" |
> | 6 Camera tiling NIT | not accepted, no code change: a horizontal ramp survives the row means and correlates over 0.9 at every lag, but most where its quantized steps first line up, below the 0.30 period window (search minimum for 4 and 16 pixel steps, 193 for 64); steps wide enough to line up only inside the window (about 128 px or more, 10 levels or fewer) leave the correlation under 0.9 with one level of noise (0.89 for 128). The real frame under the overlay is the flat fluid fog. Javadoc of `cameraTilingProblem` says so | unit `noisyHorizontalGradientFailsTheCameraTilingCheck` (ramps x/4, x/16, x/64, x/128 with noise) | period window removed: the test goes red |
> | 7 Guide | 26.2 guide "Addons": which armor gets an extension (`MultilayerArmorItem`, `SlimeskullItem`; basic `ModifiableArmorItem` / JSON Things `basic_armor` none), helmet charging, an addon at `LOWEST` loaded after Tinkers still duplicates (register higher or override `initializeClient`); TRIDENT rename and zoom parity documented | — | — |
> | 8 Release notes | guide: Tinkers `3.18.1` notes must mention the vanilla slime hitbox (gameplay: `Mob#checkSpawnObstruction` tests the small box, so slimes spawn next to water or other mobs where the wide box refused them; the natural spawn block box keeps its size) and the use poses visible again (thread fix) | — | — |
>
> - **Battery (final tree):** Tinkers `build` **861 unit** (859 + 2 skipped; +1); `runGameTestServer` **199/199**; full `runClientUiTest` on
>   OpenGL **84/84** ok (82 + `throw_use_pose`, `tool_data_client_thread`) + the known `warn: mantle:world_upgrade`. Client log: 0 `Missing FluidModel`, `Duplicate sprite`, `Error drawing entity`, `Can't create item stack`, FATAL, `Duplicate client extensions`; the sweep found 9 extension classes (the dagger sentinel included).
> - **Gotchas:** a duplicate client extension registration does not reach the loading error screen: `ClientExtensionsManager#init` runs in the
>   `Minecraft` constructor and the client exits (-1), so the uitest task fails without results; PowerShell `String.Replace` with `` `n `` does
>   not match the CRLF working tree (a first mutation silently did nothing, caught because the frame did not change): apply mutations with exact
>   edits and grep them before the run.
> - **Found on the way (not fixed):** the generated 26.2 item models (`assets/tconstruct/items/*.json`) select only on `tconstruct:broken`; the
>   `tconstruct:charging` / `charge` states of the legacy `tool_models/*.json` overrides (bow pulling, javelin throwing, shield blocking models)
>   are not wired in since the 1.21.4 item model rework, as far as the generated files and `ToolModel` show. To confirm with a uitest (held
>   javelin model idle vs throwing) before a fix.
>
> **Commits on `26.2` since the M8 release and backport grouping** (Tinkers since `49bc043b2d`, Mantle since `08e30923`):
>
> | Commit | What | `26.1.2` | `1.21.1` |
> |---|---|---|---|
> | Mantle `832ad43e` | extra hearts skip creative/spectator | yes (as is) | yes (same `renderHealthbar`) |
> | Mantle `27cb6777` | static formatting `Pattern` (perf nit) | no | no |
> | Mantle `e8ffe5ce`, `48e4e852`, `ee3984ca` | 26.2 guide / COMMANDS docs | no (write the line's own notes) | no |
> | `c83e98eb7a`, `f66843d202` | piggyback mount (mixin + gametest), permit by passenger and vehicle | yes (same `startRiding` descriptor) | no (vanilla 1.21.1 has no check) |
> | `a901e74136` | slime size + `tinker_slimes_size` | yes | yes, **adapted**: the 1.21.1 `TinkerWorld` lines carry the spawn egg colors in the same calls, and 1.21.1 has no `SlimeEntityGameTests` (the guard becomes a new gametest class) |
> | `f4d437835b`, `13e5cb45e3` | `extra_hearts_creative` flipped + positive control (Mantle hearts guard) | yes | **adapted**: 1.21.1 has only `ExtraHeartsScenario`, the creative variant is new there |
> | `b7439e5a01`, `ac6cc18b13`, `00e01304d4`, `85271b0bc4`, `e5f1558004` | client extensions registered (effects show/hide, potion fluid, tool/crossbow transforms), lowest priority + skip, crossbow null arm pose and transform fallbacks, zoom hidden, helmet skip, N1 `TRIDENT`, their uitests | yes, **adapted per line**: 26.1.2 has the older hooks (`HelmetChargingEffect#renderGuiIcon`, the pre-26.2 GUI/fluid model paths), and the uitests (`ClientExtensionScenarios`) use `RenderPathScenarios` helpers that exist only on 26.2 | no (`initializeClient` still honoured on 1.21.1; N1 is 1.21.11+) |
> | `6d5238b2c1` | `ToolDataOwnership` client thread from the render thread (+ `tool_data_client_thread` in `e5f1558004`) | yes, one line (26.1.2 sets it inside `enqueueWork`); also `1.21.10`, `1.21.11` if ever patched | no (`ToolDataOwnership` is 1.21.10+) |
> | `4e5c047690` | antigravity gametest relabelled | optional (test text only) | no |
> | `8a3199f24d`, `58b3e3c331`, `3c093ece41` | render path asserts, camera overlay correlation, horizontal gradient case | no (`RenderPathScenarios` is 26.2 only) | no |
> | `05c43ffb96`, `831f0b3b0b`, `c8944e20a2`, `c77207f0c3` and this round's docs commit | plan / boundary contracts docs | no | no |
>
> ### Final round review fixes (delta review of the final round, 2026-11-29)
>
> Behaviour unchanged (all five are tests and docs). Tinkers commits listed below; Mantle: 26.2 guide only (no Mantle code, no Mantle build).
>
> | # | Finding | Change | Red without the fix (mutation) |
> |---|---|---|---|
> | 1 IMPORTANT | the uitest helmet charging sentinel (`HelmetChargingEffect$1`, registered at normal priority) stood in for `ToolClientEvents`' own registration: the sweep, `hasInitializeClient && DEFAULT` and `effect_icons_*` were all satisfied by it, so deleting the production registration left the suite green | helmet charging sentinel removed (dagger + Venom kept, so both listeners' skip-if-registered stay guarded); the skip in `ToolClientEvents` for helmet charging is no longer exercised (it mirrors the item loop) | production helmet charging registration deleted: `client_extensions_registered` red ("mob effect tconstruct:helmet_charging (HelmetChargingEffect) has initializeClient but no registered extension; …HelmetChargingEffect$1 implements a client extension but is registered for nothing") and `effect_icons_hud` red ("helmet charging bar (duration 140) is not drawn: 0 of 12 opaque texels…"); `effect_icons_inventory` stays ok (the effect is hidden there either way) |
> | 2 MINOR | `SPYGLASS` with no arm transform hides the tool by geometry, not by rule; only a pickaxe was measured | measured with `NOT_WALL` right of the crosshair above the hotbar row (1280×720, black wall): **pickaxe 0, sword 75 198, cleaver 62 094** (the wooden handle in front of the near plane, magnified by the zoom into texels about a hundred pixels wide, top right and right of the view); identical in two runs. Behaviour kept (upstream parity, user decision). `ZoomUsePoseScenario` parametrized per tool, new `zoom_use_pose_sword` / `zoom_use_pose_cleaver`, each pinned to a range around its measured frame (0–100, 67 000–83 000, 55 000–69 000). Wording fixed in the `ModifiableItemClientExtension` Javadoc, the 26.2 guide (arm poses + 3.18.1 release notes) and `boundary-contracts.md`: it follows upstream (no arm transform while zooming, which puts most tools behind the camera), not "the tool is hidden" | `case SPYGLASS: return false` (vanilla's idle transform): all three red, pickaxe 32 781, sword 54 326, cleaver 106 268 |
> | 3 MINOR | `zoom_use_pose` measured "hidden" with `BRIGHT` (>= 80) | `NOT_WALL` (>= 36) for the zoomed region (pickaxe still 0) | in 2 |
> | 4 MINOR | `tconstruct:charging` 1.75 is asserted but no item model consumes it (the generated `assets/tconstruct/items/*.json` dispatch on `tconstruct:broken` only since 1.21.4) | assert kept, commented as a property contract consumed once the item model dispatch is restored; 26.2 guide: the 3.18.1 notes must not announce use state models, and a new known issue "tool item models ignore use states" (bow pulling, crossbow charge/ammo, staff charging, blocking/throwing display, fishing rod cast; every line since 1.21.4; root cause `AbstractToolItemModelProvider#toolItem` emits only `broken`; fix planned as a separate patch) | — (docs) |
> | 5 NIT | the camera tiling Javadoc and the x/128 unit case overstated the rejection | measured (standalone copy of `horizontalPeriodicity`): clean bands 400 / 450 / 500 px wide correlate 1.0 at periods 0.313 / 0.352 / 0.391 and **pass**; with one level of noise their correlation is 0.53–0.63 (30 seeds); noisy ramps with steps of 4–128 px peak at 0.125–0.151 of the width (varies by at most 0.002 over 15–60 seeds), x/128 correlating 0.892–0.894 (margin 0.006, no longer asserted). Javadoc of `cameraTilingProblem` says so; the unit case is split into `noisyNarrowStepGradientFailsOnThePeriodWindow` (period < 0.2, problem), `noisyWideStepGradientFailsOnCorrelation` (correlation < 0.75) and `cleanWideBandsPassTheCameraTilingCheck` (the known limit, pinned) | `MIN_TILING_PERIOD` 0.10: `noisyNarrowStepGradientFailsOnThePeriodWindow` red |
>
> - **Battery (final tree):** Tinkers `build` **863 unit** (861 + 2 skipped; +2); `runGameTestServer` **199/199**; full `runClientUiTest` on
>   OpenGL **86/86** ok (84 + `zoom_use_pose_sword`, `zoom_use_pose_cleaver`) + the known `warn: mantle:world_upgrade`. Client log: 0
>   `Missing FluidModel`, `Duplicate sprite`, `Error drawing entity`, `Can't create item stack`, FATAL, `Duplicate client extensions`; the
>   sweep found 9 extension classes. Vulkan not run: the zoom scenarios are tagged `render`, so the Vulkan smoke slice will run them; their
>   ranges (about ±10 %) are meant to absorb a backend difference.
> - **Gotcha:** `ClientExtensionScenarios#register` runs in the unit tests (`TinkerUiTestScenariosTest`) without FML: referencing
>   `TinkerTools.pickaxe` there initializes `TinkerTools`, whose static init calls `ModList.get()` (null) — pass `() -> TinkerTools.x.get()`.
> - **Decision to recheck (user):** the zoom parity was chosen on the claim that the zooming tool does not show; the sword and the cleaver do
>   show their handle across the right of the zoomed view. Behaviour left as upstream per the brief.
>
> ### Zoom hides the hands (user decision 2026-11-29)
>
> Replaces the zoom parity of the final round (item 2 there, and the "decision to recheck" above). Tinkers `b54f8901fa` (code + uitests),
> `328325fec0` (docs); Mantle `21f3f76f` (26.2 guide only, no Mantle code, no Mantle build).
>
> - **Behaviour:** while the zoom modifier zooms spyglass style (`ZoomModule.SPYGLASS`) — a tool right-click or the helmet keybind, whatever the
>   use animation (also `BLOCK`, when the tool can block) — first person rendering of both hands is skipped, as vanilla skips both hands while
>   `Player#isScoping`. No spyglass overlay (user decision). `scope` (bows) unchanged: the bow stays visible while drawn. Third person unchanged
>   (vanilla `SPYGLASS` arm pose for a tool zoom, nothing for the helmet). When the zoom stops the hands come back normally.
> - **Hook and state key:** `ModifierClientEvents#renderHand` cancels `RenderHandEvent` (fired per hand by NeoForge's
>   `ClientHooks#renderSpecificFirstPersonHand` before `ItemInHandRenderer#submitArmWithItem`, the method in which vanilla checks
>   `isScoping`) while `ZoomModule#isSpyglassZooming(player)`: a private `ComputableDataKey<Set<Identifier>>` (`tconstruct:spyglass_zoom`) in the
>   player's tinker data holding the ids of the modifiers zooming spyglass style. It is added in `startSpyglassZoom` (the `SPYGLASS` first use
>   tick and `startInteract`, where the 0.1 FOV entry is set) and removed in `stopZoom`, the single place that removes the FOV entry
>   (`afterStopUsing`, `stopInteract`, `onUnequip`). Chosen over the use animation (misses the helmet keybind and a blocking zoom tool) and over
>   reading `FOV_MODIFIER` (shared with `scope` and `FovModule`, no per-key read; a datapack may put `ZoomModule.SPYGLASS` on other
>   modifiers). Respawn, dimension change and relog: `ClientPacketListener#handleRespawn` creates a new `LocalPlayer` in both branches and the
>   tinker data is a `WeakHashMap` per entity, so the state starts empty (as the FOV entry always did).
> - **`ModifiableItemClientExtension`:** `case SPYGLASS` removed, `SPYGLASS` falls to `default: return false` (vanilla's transform). With the
>   hands hidden it is reached only by a `SPYGLASS` use without the zoom state (an addon or datapack item), where vanilla's behaviour is the
>   natural fallback; keeping `break` would draw such an item at the camera. Javadoc and comments updated.
>
> | Scenario (replaces `zoom_use_pose`, `_sword`, `_cleaver`) | Setup | Green (pixels not of the wall, main / off hand side) | Rule off, original code (`case SPYGLASS: break`) | Rule off, new fallback | Rule keyed on the `SPYGLASS` animation |
> |---|---|---|---|---|---|
> | `zoom_hides_hands` | zoom pickaxe, torch off hand, use key | 0 / 0 | red 0 / 9782 | red 32 781 / 9782 | green |
> | `zoom_hides_hands_sword` | zoom sword, Tinkers pickaxe off hand | 0 / 0 | red 52 388 / 32 786 | red 54 326 / 32 786 | green |
> | `zoom_hides_hands_cleaver` | zoom cleaver, torch | 0 / 0 | red 62 094 / 9782 | red 106 268 / 9782 | green |
> | `zoom_hides_hands_blocking` | pickaxe with zoom + blocking (`BLOCK`), torch | 0 / 0 | red 41 079 / 9782 | red 41 079 / 9782 | **red** 41 079 / 9782 |
> | `zoom_hides_hands_helmet` | plate helmet with zoom, helmet keybind held (`HELMET_INTERACT` from `options.keyMappings`, the real `handleKeyBindings` path), pickaxe + torch | 0 / 0 | red 41 079 / 9782 | red 41 079 / 9782 | **red** 41 079 / 9782 |
> | `zoom_hands_control` | zoom pickaxe + torch, nothing pressed | 41 079 / 9782 | green | green | green |
> | `zoom_hands_after_stop` | use key released at tick 15, captured 25 ticks later | 41 079 / 9782 | green | green | green |
> | `zoom_hands_helmet_after_stop` | helmet key released at tick 15 | 41 079 / 9782 | green | green | green |
> | `scope_bow_hands` | longbow with scope drawn (FOV 0.58) | about 74 500 / — | green | green | green |
>
> Each scenario also checks the state with the frame (spyglass: hands-hidden state true and FOV multiplier 0.1; scope: 0.4–1 and not hidden;
> none: 1.0 and not hidden; the stopped variants: zoom active when the key was released) and the hotbar (at least 3000 bright pixels, about
> 12 600), so neither a frame without zoom nor one with the HUD hidden (which skips the hands too) passes. Extra mutations for the controls:
> the rule also catching any FOV narrowing → `scope_bow_hands` red (0 pixels, isolated run); `stopZoom` not clearing the set → the state leaks
> into every later scenario of the run: `zoom_hands_control`, both after-stop scenarios and the bow red ("hands hidden true").
>
> - **Battery (final tree):** Tinkers `build` **863 unit** (861 + 2 skipped; unchanged); `runGameTestServer` **199/199**; full
>   `runClientUiTest` on OpenGL **92/92** ok (86 − 3 `zoom_use_pose*` + 9 new) + the known `warn: mantle:world_upgrade`. Client log: 0
>   `Missing FluidModel`, `Duplicate sprite`, `Error drawing entity`, `Can't create item stack`, FATAL, `Duplicate client extensions`; the sweep
>   found 9 extension classes. Mantle: guide only, no build.
> - **Gotchas:** the hand counts include dark pixels (`NOT_WALL` >= 36), so a hidden frame is exactly 0 left and right of the crosshair (the
>   crosshair box ±10 GUI pixels and the hotbar row are excluded); the client-side zoom state survives across uitest scenarios (same
>   `LocalPlayer`), so the helmet scenarios stop the zoom in `cleanup` if it is still on. The old `zoom_use_pose_sword` measured 75 198 at the
>   right with the parity code; the red-first run of the same code measured 52 388 in the new frame (the cleaver matched exactly, 62 094, and
>   the vanilla-transform counts match the final round's mutation exactly). Not investigated: the parity code no longer ships.
> - **Backport:** to `26.1.2` together with the other client extension fixes (`b7439e5a01`, `ac6cc18b13`, `00e01304d4`, `85271b0bc4`,
>   `e5f1558004`, adapted per line); not to `1.21.1` (upstream behaviour there, `initializeClient` path).
>
> ### Zoom: hands hidden only when zooming is the action (user decision 2026-11-29)
>
> The review of `b54f8901fa` found that upstream starts the 10x zoom on the first use tick of **any** use of a tool with `zoom`
> (`ZoomModule.SPYGLASS#onUsingTick`, "zoom will work if another modifier clicks as well"), so drawing a longbow or crossbow with `zoom`,
> charging a javelin, blocking, eating, brushing or slurping also hid the hands. User decision: keep the hands visible when the zoom rides along
> another use; hide them only when zooming **is** the action. The FOV zoom itself is unchanged in every case (0.1 while drawing a bow with
> `zoom`, as upstream). Tinkers `08ea047caa` (code + uitests) + this docs commit (plan, boundary contracts); Mantle `fab04d2d` (26.2 guide +
> COMMANDS, no Mantle code, no Mantle build).
>
> - **Change:** `startSpyglassZoom(modifier, living, hideHands)` always sets the 0.1 `FOV_MODIFIER` entry and enters `tconstruct:spyglass_zoom`
>   only when `hideHands`: in `onUsingTick` when the active modifier is the zoom modifier itself (`modifier.getId().equals(activeModifier.getId())`,
>   i.e. `ZoomModule#onToolUse` started the use with its right click), and always from the helmet keybind (`startInteract`). `stopZoom` is
>   unchanged and still clears both (FOV entry and set) from `afterStopUsing`, `stopInteract` and `onUnequip`. Javadoc of `isSpyglassZooming`:
>   only meaningful for the local player (remote players may carry stale entries; only `Minecraft.player` is read).
> - **Consequence to check (user):** a zoom tool that also blocks (`zoom` + `blocking`) now keeps its hands: `blocking` (module priority 50)
>   handles the right click before `zoom` (10), so the use is a block with the zoom along. It was `zoom_hides_hands_blocking` (0 / 0), now
>   `zoom_hands_blocking` (FOV 0.1, hands drawn). Such a tool cannot zoom "as the action" with right click at all (upstream ordering).
>
> | Scenario | Setup | Green (main / off hand side, pixels not of the wall) | Mutation → result |
> |---|---|---|---|
> | `zoom_hides_hands` / `_sword` / `_cleaver` | zoom tool right-clicked (`SPYGLASS` animation, zoom is the active modifier) | 0 / 0, hidden, FOV 0.1 | — (unchanged guards) |
> | `zoom_hides_hands_helmet` | helmet keybind | 0 / 0, hidden, FOV 0.1 | helmet path skipped (`startInteract` with `false`): **red** 41 079 / 9782, "hands hidden false, FOV 0.1"; also red `zoom_hands_helmet_after_stop` and `zoom_hands_helmet_removed` ("the zoom never started before the key was released or the item removed") |
> | `zoom_hands_blocking` (was `zoom_hides_hands_blocking`) | pickaxe with `zoom` + `blocking`, torch (`BLOCK`) | 41 079 / 9782, not hidden, FOV 0.1 | set entered for any use (`true`): **red** 0 / 0, "hands hidden true" |
> | `zoom_hands_bow` (new) | longbow with `zoom` + arrows drawn (`BOW`, no active modifier) | 75 015 / —, not hidden, FOV 0.1 | any use: **red** 0 / 0 |
> | `zoom_hands_throw` (new) | javelin with `zoom` charging (`TRIDENT`, `throwing` active) | 8065 / —, not hidden, FOV 0.1 | any use: **red** 0 / 0 |
> | `zoom_hands_after_drop` (new, review MINOR) | zoom pickaxe right-clicked, use key held, main hand emptied on the server at tick 15, captured 25 ticks later (empty off hand, or the held key would place the torch) | 17 888 (bare arm) / 0, not hidden, FOV 1 | `onUnequip` clear removed: **green** (expected: vanilla's `LivingEntity#updatingUsingItem` stops the use in `tick()` and `ModifiableItem#onStopUsing` → `afterStopUsing` clears first; the client equipment watcher runs later, at `PlayerTickEvent.Post`); `onUnequip` **and** `afterStopUsing` clears removed: **red** 0 / 0, "hands hidden true, FOV 0.058" (the leak also turns `zoom_hands_control` / `_after_stop` red) |
> | `zoom_hands_helmet_removed` (new, review MINOR) | helmet keybind held, helmet removed on the server at tick 15 | 41 079 / 9782, not hidden, FOV 1 | `onUnequip` clear removed: **red** 0 / 0, "hands hidden true, FOV 0.1" (nothing else stops a helmet zoom while the key is held) |
>
> All mutations were applied with exact edits, grepped (`MUTATION` marker) before each run, run with `-PuitestOnly=hands` (13 scenarios),
> and reverted (grep empty, `git diff` only the intended change).
>
> - **Battery (final tree):** Tinkers `build` **863 unit** (861 + 2 skipped; unchanged); `runGameTestServer` **199/199**; full
>   `runClientUiTest` on OpenGL **96/96** ok (92 + `zoom_hands_bow`, `_throw`, `_after_drop`, `_helmet_removed`; `zoom_hides_hands_blocking`
>   renamed) + the known `warn: mantle:world_upgrade`. Client log: 0 `Missing FluidModel`, `Duplicate sprite`, `Error drawing entity`,
>   `Can't create item stack`, FATAL, `Duplicate client extensions`; the sweep found 9 extension classes. Mantle: docs only, no build.
> - **Backport to `26.1.2`, in apply order** (Tinkers since `49bc043b2d`, Mantle since `08e30923`; docs commits not cherry-picked, the line
>   gets its own notes): Mantle `832ad43e` (hearts); Tinkers `c83e98eb7a` + `f66843d202` (piggyback mixin, permit by passenger and vehicle),
>   `a901e74136` (slime size), `f4d437835b` + `13e5cb45e3` (hearts guard + control), `b7439e5a01` (client extensions registered),
>   `ac6cc18b13` (lowest priority + skip), `6d5238b2c1` (client thread), `00e01304d4` (crossbow null pose, transform fallbacks), `85271b0bc4`
>   (helmet skip), `e5f1558004` (N1 `TRIDENT` + `throw_use_pose` / `tool_data_client_thread`), `8b4c5a7dbc` (zoom pose per tool, superseded
>   next; picked only so the next cherry-picks apply cleanly), `b54f8901fa` + `08ea047caa` (zoom hides the hands, only when zooming is the
>   action). Adaptation per commit as in the final round's commit table (26.1.2's older client hooks; the uitests use `RenderPathScenarios`
>   helpers that exist only on 26.2).
> - **Gotchas:** the client never fires `LivingEquipmentChangeEvent` (`detectEquipmentUpdates` is server-only in `LivingEntity#tick`); the
>   client-side `onUnequip` comes from `EquipmentChangeWatcher`'s `PlayerTickEvent.Post` comparison, after vanilla's use update in the same
>   tick. NeoGradle shared cache gotcha from the 1.21.1 backport documented in COMMANDS (troubleshooting table).
>
> ### Zoom review follow-ups (review of `08ea047caa`, verdict ship; 2026-11-29)
>
> Tests and docs only, behaviour unchanged, on top of the 3.18.1 bump (`134c98a937`). Tinkers `592790367c` (+ this docs commit); backported to
> `26.1.2` (see its migration guide).
>
> | # | Change | Green | Mutation → result |
> |---|---|---|---|
> | MINOR 1 | new `zoom_hides_hands_parrying`: sword with `zoom` + `parrying` right-clicked in the main hand. Parrying handles only the off hand right click, so zoom starts the use as the action; parrying's shield block ability makes it `BLOCK`. Also asserts the third person arm pose `BLOCK` (added for every `BLOCK` zoom scenario) | 0 / 0, hidden, FOV 0.1, `BLOCK` animation and pose | hide keyed on the `SPYGLASS` use animation instead of the active modifier id: **red** 55 943 / 9782, "hands hidden false" (also red `zoom_hands_bow` / `_throw`, hidden true) |
> | MINOR 2 | new `zoom_hands_after_replace` (`USE_REPLACED`): zoom pickaxe right-clicked, use key held, the server puts the same pickaxe without zoom in the main hand at tick 15. Measured first: the use **goes on** with the replacement (NeoForge `canContinueUsing` = same item, `ModifiableItem#canContinueUsing` only finishes the old stack's active modifier), so no `afterStopUsing` runs; the client `EquipmentChangeWatcher` unequips the old stack (`ItemStack.matches` differs) and `onUnequip` sees a replacement without zoom → clears. Pinned: still using the replacement (no animation, about 1160 ticks left), hands drawn, FOV 1. Not a bug | 41 079 / 0, not hidden, FOV 1 | `onUnequip` clearing only on an empty slot (`replacement == null`): **red** 0 / 0, "hands hidden true, FOV 0.1" (only this scenario) |
> | NIT a | `ZoomModule#startSpyglassZoom` Javadoc (+ comment at the call): the active modifier id comparison cannot tell two modules of one modifier apart (a datapack modifier with `SPYGLASS` and another interaction module always counts its zoom as the action); the Tinkers `zoom` modifier has only this module | — | — |
> | NIT b | stale Javadocs of `zoomBlockingPickaxe` (blocking handles the click, the zoom rides along) and `ZoomHandsScenario#zoom` (the `ALONG` case) | — | — |
> | NIT c | `ZoomHandsScenario#cleanup` also stops a leftover zoom through `ZoomModule.SPYGLASS#stopInteract` (no item needed) when the hide state or a FOV entry is still there after the key/use cleanup | with `onUnequip`'s clear removed, `-PuitestOnly=hands,throw_use_pose`: `zoom_hands_helmet_removed` and `_after_replace` red, `throw_use_pose` ok (8065 px) | same mutation, the new cleanup off: the leak also turns `throw_use_pose` red ("the javelin does not show at the top right (0 pixels)") |
>
> - **Battery (final tree, `26.2`):** Tinkers `build` **863 unit** (861 + 2 skipped; unchanged); `runGameTestServer` **199/199**; full
>   `runClientUiTest` on OpenGL **98/98** ok (96 + `zoom_hides_hands_parrying`, `zoom_hands_after_replace`) + the known
>   `warn: mantle:world_upgrade`. Client log: 0 `Missing FluidModel`, `Duplicate sprite`, `Error drawing entity`, `Can't create item stack`,
>   FATAL, `Duplicate client extensions`. Release jars rebuilt: `Mantle-26.2-1.19.1.jar`, `TinkersConstruct-26.2-3.18.1.jar`.

## Release (2026-11-29)

Released on three lines; all tags annotated (template `repo/docs/RELEASE-TAGS.md`) and pushed with the user's OK; **not deployed**.

| Line | Mantle | Tinkers | Tags @ commit | Battery |
|---|---|---|---|---|
| `26.2` | `1.19.1` | `3.18.1` | `v26.2-1.19.1` @ `7f1b2387` / `v26.2-3.18.1` @ `5ffa65c17c` | `build` + 863 unit (2 skipped) + 199/199 gametest + 98/98 uitest OpenGL (+ the known `mantle:world_upgrade` warn) |
| `26.1.2` | `1.18.1` | `3.17.1` | `v26.1.2-1.18.1` @ `19fdd57d` / `v26.1.2-3.17.1` @ `3d8695309b` | 827 unit + 195/195 gametest + 89/89 uitest |
| `1.21.1` | `1.12.2` | `3.11.6` | `v1.21.1-1.12.2` @ `ca8cf166` / `v1.21.1-3.11.6` @ `5bcf152405` | 678 unit + 36/36 gametest + 15/15 uitest (only the extra hearts fix + slime hitbox) |

- **Jars (26.2):** `Mantle-26.2-1.19.1.jar` and `TinkersConstruct-26.2-3.18.1.jar` (`build/libs` of each repo); the other two lines' jars are
  built the same way in their own checkouts.
- **Mantle range decision per line (`mantle_range` in `neoforge.mods.toml`):**
  - `26.2`: Tinkers `3.18.1` **requires Mantle 1.19** (range unchanged: the patch needs no new Mantle API) and **recommends 1.19.1** (the
    extra hearts fix lives in Mantle; with 1.19 the hearts bug stays but nothing crashes).
  - `26.1.2`: Tinkers `3.17.1` **requires Mantle 1.18.1** (range raised): its uitests and the production code use `UiTestTags`, which only
    Mantle 1.18.1 has; with 1.18 it crashes at load. Found by the release-end review.
  - `1.21.1`: Tinkers `3.11.6` **requires Mantle 1.12.2** (the hearts fix is the Mantle half of the same patch).
- **Next:** Tinkers `3.18.2` (tool item model use states dispatch, per-line backports), then M9 = MC 26.3.
