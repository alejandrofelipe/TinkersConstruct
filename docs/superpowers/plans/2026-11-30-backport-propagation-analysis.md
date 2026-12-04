# Backport propagation analysis: fixes and features missing from older release lines

> **Status:** analysis only (2026-11-30). No code, no Gradle run, no commit. Input for separate `nt-porter` agents, one per line, each
> in its own worktree, like the InventoryModule hotfix (`3.11.4` / `3.12.2` / `3.13.2`) and hotfix 2 (11 bugs, 4 lines).
> Companion analysis (same day, not touched here): `2026-11-30-test-volume-and-resolution-strategy.md`.

## 1. Method and line state

Evidence, in this order:

1. **Commit history.** The lines form a chain (`1.21.1` → `1.21.3` → `1.21.5` → `1.21.8` → `1.21.10` → `1.21.11` → `26.1.2` → `26.2`),
   each branch cut from the previous one. For every consecutive pair, `git merge-base` and the `fix|feat|perf` commits on the newer side
   only, plus the commits on the older side only (earlier backports), were listed and classified (port-only regression vs. bug that also
   lives on older lines). `git cherry -v 26.1.2 26.2` for the newest pair.
2. **Code checks per branch** (`git show <branch>:<path>`, `git grep <pattern> <branch>`): each row of the matrix below was checked on every
   branch, not inferred. The commands are reproducible (patterns are listed with each row in section 3).
3. **Docs:** the "release bugs that affect earlier lines" and "known issues" sections of every migration guide (`repo/docs/migration/*.md`),
   the post-M8 patch plan (`2026-11-29-post-m8-patch.md`, backport table), the 3.18.2 plan (`2026-11-30-tinkers-3.18.2-item-model-use-states.md`,
   per-line backport notes), the roadmap and `PROGRESS.md`.

| Line (branch) | MC | Latest tags (Mantle / Tinkers) | Unreleased commits on the branch tip | Worktree |
|---|---|---|---|---|
| `26.2` | 26.2 | `v26.2-1.19.1` / `v26.2-3.18.2` | docs only | main checkout (`New Tinkers\{repo,tinkers}`) |
| `26.1.2` | 26.1.2 | `v26.1.2-1.18.1` / `v26.1.2-3.17.2` | Mantle docs only | `C:\Users\aleja\DEV\nt-bp-2612` (clean) |
| `1.21.11` | 1.21.11 | `v1.21.11-1.17` / `v1.21.11-3.16.0` | **code**: R3 fluid render seam (Mantle `48eb3d16` new API `FluidRenderer.submitTiledBox`, Tinkers `c900c0a307`, `67541dfea6`, `74d8e2603c`), JSpecify `@Nullable` migration (Mantle `fb449c97`, Tinkers `e1008a913e`), M7 Phase 0.5c guards (`941c935d94`), AT checker script | none |
| `1.21.10` | 1.21.10 | `v1.21.10-1.16` / `v1.21.10-3.15.0` | tests only (Mantle golden diff `b3f8484a`/`aa6c4613`; Tinkers handler registration `4f6e505843`, recipe sync `1b9892d68b`) + docs | none |
| `1.21.8` | 1.21.8 | `v1.21.8-1.15.1` / `v1.21.8-3.14.2` | none | none |
| `1.21.5` | 1.21.5 | `v1.21.5-1.14.1` / `v1.21.5-3.13.3` | test only (`ec0e5bad78` block entity sync gametest) | none |
| `1.21.3` | **1.21.4** | `v1.21.4-1.13.1` / `v1.21.4-3.12.3` | test only (`3c5ef549b1` block entity sync gametest) | none |
| `1.21.1` | 1.21.1 | `v1.21.1-1.12.2` / `v1.21.1-3.11.6` | none | `C:\Users\aleja\DEV\nt-bp-1211` (clean, at the 3.11.6 tag) |

`1.21.1` is the only line with an in-game instance (Prism `1.21.1`); the intermediate lines (1.21.4 … 1.21.11) have no instance and, as far
as we know, no players.

Harness facts that shape every package (checked per Mantle branch):

- **Mantle uitest API on 1.21.1 … 1.21.11** is `UiTestContext` with 6–8 methods (`player`, `serverLevel`, `runOnServer`, `sendCommand`,
  `useBlock`, `lookAt`, + `parkMouse` from 1.21.8, `moveMouse` from 1.21.10). **No** `captureFrame`, `setScreen`, `clearInventory`,
  `UiTestTags`, `UiTestSelfChecks` (those are 26.1.2+). The 26.x pixel scenarios (`ClientExtensionScenarios`, `RenderPathScenarios`,
  `use_model_*`, `zoom_*`) do not port as is. The working technique on old lines is the one the 1.21.1 backport used for
  `extra_hearts_creative` (`606824fe19`): **read the main render target in `close()`**.
- **Tinkers mixins:** `tconstruct.mixins.json` + the `[[mixins]]` entry exist only from `1.21.10` (`ItemStackMixin`, M5). On `1.21.1` …
  `1.21.8` a mixin needs the config created first.
- **Gametests:** 1.21.1 and 1.21.4 register `@GameTest` methods (46 / 61 annotations); 1.21.5+ register programmatically
  (`TinkerGameTestRegistration`), so gametest code ports by hand between those two families.
- **Uitest scenario code ships in the Tinkers jar** (`src/main/java/.../client/uitest`). Any Mantle API it references becomes a hard Mantle
  minimum (the 26.1.2 `UiTestTags` crash lesson): either use only the line's existing Mantle API, or raise `mantle_range`.

## 2. Matrix

Columns are lines (branch name in brackets where it differs). ✅ has it · ❌ affected, missing · — not affected (the bug or the feature
does not exist there) · ? not verified. `❌*` = buggy code present, runtime effect measured only on a newer line (prove red-first on the line).

### A. Post-M8 gameplay fixes

| # | Fix | 1.21.1 | 1.21.4 (`1.21.3`) | 1.21.5 | 1.21.8 | 1.21.10 | 1.21.11 | 26.1.2 | 26.2 | Source commits |
|---|---|---|---|---|---|---|---|---|---|---|
| A1 | Piggyback pack mounts mobs on the player (vanilla 1.21.4 `startRiding` refuses a `noSave` vehicle) | — | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | 26.2 `c83e98eb7a` + `f66843d202`; 26.1.2 `d2932df25f` + `f67d097d68` |
| A2 | Tinkers slimes sized like the vanilla slime (`sized(0.52F)`) | ✅ `eaa37cbe6a` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | 26.2 `a901e74136`; 26.1.2 `df062d883a`; 1.21.1 `eaa37cbe6a` |
| A3 | Mantle extra hearts not drawn in creative/spectator (`canHurtPlayer`) | ✅ M `a73285c9` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | Mantle 26.2 `832ad43e`, 26.1.2 `5fb9c738`, 1.21.1 `a73285c9`; guard 1.21.1 `606824fe19` (render target in `close()`), 26.x `f4d437835b` + `13e5cb45e3` |

Checks: A1 `git grep withMountPermit` (2 files on 26.x, 0 elsewhere); A2 `sized\(2\.04F` in `TinkerWorld.java` (3 on 1.21.3…1.21.11, 0 on
1.21.1/26.x); A3 `canHurtPlayer` in Mantle (1.21.1, 26.1.2, 26.2 only).

### B1. Tool use state item models (Tinkers 3.18.2) and its prerequisites

| # | Fix | 1.21.1 | 1.21.4 | 1.21.5 | 1.21.8 | 1.21.10 | 1.21.11 | 26.1.2 | 26.2 | Source commits |
|---|---|---|---|---|---|---|---|---|---|---|
| B1.1 | Tool item models dispatch on use states (bow pulling, crossbow charge/loaded, staff charging, shield blocking, javelin throwing, rod cast) | — (legacy `ItemOverrides`) | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ 3.17.2 | ✅ 3.18.2 | 26.2 `98b4de0535`, `125b5c4489`, `2aee9d877b`, `9e1638235a` (+ uitest `42f7e001a8`, `25ceb46b76`, `fc5d164c9e`); 26.1.2 `0a8b68fa5c`, `2bddb9430e`, `91841d56c2`, `c537c5191c` |
| B1.2 | `ToolDataOwnership` client thread from the render thread (else the local player uses interaction tools with 0 use ticks: no use pose, and the `tconstruct:charging` property never reaches the use state models) | — (no `ToolDataOwnership`) | — | — | — | —† | —† | ✅ | ✅ | 26.2 `6d5238b2c1` (guard `tool_data_client_thread` in `e5f1558004`); 26.1.2 `4e8a943638` |
| B1.3 | N1: throwing uses `ItemUseAnimation.TRIDENT` (1.21.11 renamed the trident hold; `SPEAR` became the spear jab) | — | — | — | — | — (`SPEAR` is still the trident hold) | ❌ | ✅ | ✅ | part of 26.2 `e5f1558004` / 26.1.2 `2b4e6ef2c7` (3 lines: `ThrowingModule`, `TinkerItemProperties.Charging`, `ModifiableItemClientExtension`) |

Checks: B1.1 the 3.18.2 plan verified the broken-only `toolItem` on every intermediate line; B1.2 `setClientThread` inside `enqueueWork`
in `ToolClientEvents` on 1.21.10 (`:207`) and 1.21.11 (`:242`), `getRunningThread` only on 26.x; B1.3 `ItemUseAnimation.SPEAR` in
`ThrowingModule:65`, `TinkerItemProperties:97`, `ModifiableItemClientExtension:101` on 1.21.11.

† B1.2 corrected 2026-12-01 (1.21.11 release review): on NeoForge 21.10.64 and 21.11.48 `ClientModLoader.onResourceReload` passes the
reload's apply executor (the render thread) as the sync executor of `ModLoader.dispatchParallelEvent`, so `enqueueWork` already runs on the
render thread; only 26.x uses `ModWorkManager.syncExecutor()` (the `modloading-sync-worker`). The guard `tool_data_client_thread` passes on
1.21.11 without `4e8a943638`, which is not picked there; P-12110-B1 drops it too (keep the scenario as an invariant guard).

### B2. Client extensions (dead since 1.21.4: NeoForge 21.2+ removed `initializeClient`)

| # | Fix | 1.21.1 | 1.21.4 | 1.21.5 | 1.21.8 | 1.21.10 | 1.21.11 | 26.1.2 | 26.2 | Source commits |
|---|---|---|---|---|---|---|---|---|---|---|
| B2.1 | Tool / launcher / crossbow first person arm transforms and the loaded crossbow pose; crossbow `getArmPose` null unless loaded; transform fallbacks to vanilla | — (`initializeClient` honoured) | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | 26.2 `b7439e5a01`, `ac6cc18b13`, `00e01304d4`; 26.1.2 `8fc52d8968`, `5f3ba55e0c`, `c712782635` |
| B2.2 | `TinkerEffect` show/hide (Magnetic, Repulsive hidden in HUD and inventory) | — | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | same as B2.1 (`b7439e5a01`) |
| B2.3 | Carry (piggyback) level icons, helmet charging bar and its inventory hiding | — | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | 26.2 `59cd842a42`, `85271b0bc4` (26.1.2 drew them through its extract hooks: `99d6f164c4` + `613b240e36`, 26.1-only API) |
| B2.4 | Potion fluid tinted by its `PotionContents` (pre-26.1: `IClientFluidTypeExtensions` tint) | — | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | `b7439e5a01` (26.x moves the tint into the fluid model; older lines use upstream's `ClientTextureFluidType` tint) |
| B2.5 | Zoom hides both first person hands when zooming is the action (user decision for 26.x; upstream draws the tool with no arm transform) | n/a (upstream path, kept by decision) | decision D3 | decision D3 | decision D3 | decision D3 | decision D3 | ✅ | ✅ | 26.2 `b54f8901fa`, `08ea047caa`, `592790367c`; 26.1.2 `d1c6ce2a93`, `b4e243f954`, `82eeb1fc9a` |

Checks: `git grep 'registerMobEffect(|event.registerItem('` on 1.21.3 … 1.21.10 finds only capability registrations and comments ("kept
here as the extension factory"); `RegisterClientExtensionsEvent` listeners: none on 1.21.3 … 1.21.10, one on 1.21.11
(`ToolClientEvents#registerClientExtensions`, armor only, from the M6 worn armor fix). Mantle registers fluid textures for JSON-textured
fluids (`MantleClientFluidTypes`), so the potion fluid most likely shows an untinted texture rather than a missing one (to confirm).

### C. Worn Tinkers armor and trims (fixed in M6 on 1.21.11)

| # | Fix | 1.21.1 | 1.21.4 | 1.21.5 | 1.21.8 | 1.21.10 | 1.21.11 | 26.1.2 | 26.2 | Source commits |
|---|---|---|---|---|---|---|---|---|---|---|
| C1 | Worn plate / travelers / slime / slimeskull armor drawn by Tinkers (not as vanilla iron): `TinkerArmorLayer`, `tconstruct:tinker_armor` / `tinker_wings` equipment assets, armor dispatchers registered | — | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | ✅ | 1.21.11 `32c134a149`, `39863618d9` (guards `6796f7564c`, `bd29a6ada7`, `b01034d65e`, gametests `armor_equipment_assets`, `jsonthings_armor_equipment_assets`) |
| C2 | Worn trims from `trims/entity/humanoid*` (32 missing palette textures), decal trim render type, wings order, resin trims | — | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | ✅ | 1.21.11 `670833fa4b`, `958868a1d5` (guard uitest `trimmed_armor`, `0e1d228634`) |

Checks: `trims/entity/humanoid` only on 1.21.11+; 1.21.10 guide "release bugs" table lists both as affecting 1.21.4, 1.21.5, 1.21.8, 1.21.10
("pending decision"). The fixes are written against 1.21.9+ two-phase rendering (`SubmitNodeCollector`): 1.21.10 is close, 1.21.4 … 1.21.8
draw immediately (`MultiBufferSource`) and need a rewrite of `TinkerArmorLayer` / `MultilayerArmorModel` / `SlimeskullArmorModel`. The
1.21.11-only atlas commits (`16234c5324`, `63acb79cd5`, `6f7de854ee`) do not apply.

### D. Upstream / pre-existing bugs fixed in M5 on 1.21.10 (M5 guide table, rows marked "no")

| # | Fix | 1.21.1 | 1.21.4 | 1.21.5 | 1.21.8 | 1.21.10+ | Source commits |
|---|---|---|---|---|---|---|---|
| D1 | **Cast chest loses its casts when broken and placed again** (loot wrote custom data, placement read block entity data), and when broken in creative | ❌ | ❌ | ❌ | ❌ | ✅ | `b44364a98a` (final design: `minecraft:container` through implicit components; supersedes `b070fe1b1d`, cherry-pick both or port the end state), `454d15193e` |
| D2 | Charged creeper heads: `spawnAtLocation` inside `LivingDropsEvent` (duplicate UUID, head dropped even when the drops are cancelled) | ❌ | ❌ | ❌ | ❌ | ✅ | `634bfba9f1` |
| D3 | Channel default state `powered=true` (`/setblock`, structures lose the down connection on the first neighbor update) | ❌ | ❌ | ❌ | ❌ | ✅ | `18bddb4414` |
| D4 | Smeltery/foundry `insideCheck` saved but never read | ❌ | ❌ | ❌ | ❌ | ✅ | `ddf7b30c65` |
| D5 | Client block entities keep stale contents when a key is absent from the update tag (texture, material, casting recipe/fluid/filter; Mantle: name, texture, inventory slots) | ❌ | ❌ | ❌ | ❌ | ✅ | Tinkers `2d22115aca`; Mantle `1c044073` |
| D6 | Retextured tables never refresh the client model on a texture change | ❌ | ❌ | ❌ | ❌ | ✅ | `dd99d44da9` |
| D7 | Mantle `BookScreen#keyPressed` calls `super` twice (Tab skips two widgets, Escape handled twice) | ❌ | ❌ | ❌ | ❌ | ✅ | Mantle `671a69a5` (BookScreen hunk only; the `FluidRenderer` deprecation is 1.21.9+) |
| D8 | Mantle quick-move refill ignores `mayPlace` (latent: a refusing slot holding the same item is grown) | ❌ | ❌ | ❌ | ❌ | ✅ | Mantle `4fda582c` (`1b9914a1`, `d3c012a5` are transfer-API specific, 1.21.10 only) |
| D9 | JEI tank clickable areas in GUI coordinates; JEI slot areas shifted on `MultiModuleScreen`s with a left side panel (mouse lookups only) | ❌ | ❌ | ❌ | ❌ | ✅ | Tinkers `6369bcc022` (JEI 26 factory: adapt to each line's JEI 19 / 20 / 21 / 24 API); Mantle `caf4423a` |

Checks: D1 `collectImplicitComponents` in `CastChestBlockEntity` and `playerWillDestroy` in `ChestBlock` only on 1.21.10+; D2
`drops().add(dying.spawnAtLocation` on 1.21.1 … 1.21.8; D3 `onPlace` / `POWERED, false` in `ChannelBlock` only on 1.21.10+; D4 one
`insideCheck =` (write only) on 1.21.1 … 1.21.8 vs two; D6 the same `data.get(BLOCK_PROPERTY) != normalizedTexture` compare on 1.21.1; D7
`super.keyPressed` twice on 1.21.1; D8 the refill pass without `mayPlace` on 1.21.1.

### E. Port leftovers of 1.21.4 / 1.21.5 (M4 guide table, rows marked "no")

| # | Fix | 1.21.1 | 1.21.4 | 1.21.5 | 1.21.8 | 1.21.10+ | Source commits |
|---|---|---|---|---|---|---|---|
| E1 | `FluidContainerModel` cache keyed by `FluidStack` never hits: rebake every frame, **unbounded map** (memory grows while a fluid container renders) | — | ❌ | ❌ | ✅ | ✅ | 1.21.8 `6b90dd261c`, `371c0efe32` (skip `f31c936c31`: it needs Mantle `f48f5927`) |
| E2 | BER frustum culling with the renderer's 1-block box (smeltery/channel/faucet/table fluids vanish at the screen edge) | — | — (NeoForge 21.4 asks the BE) | ❌ | ✅ | ✅ | hand port of the renderer `getRenderBoundingBox` delegation from 1.21.8 `cb702aa920` |
| E3 | Tinker Station layout icon and slot backgrounds drawn opaque (`blit` ignores `setShaderColor`) | — | ? | ❌ | ✅ | ✅ | hand fix from 1.21.8 `5d0e5c742c` (color into the `blit`) |
| E4 | Tinkers spawn eggs: model parent `item/template_spawn_egg` removed in 1.21.5 (missing model); 1.21.4 item definitions have no tints | — | ? (likely untinted) | ❌ | ❌ | ✅ | 1.21.10 `17b98d12df` (datagen `SpawnEggTextureProvider` + datagen-only template layers) |

Checks: E1 `Map<FluidStack, …> cache = new ConcurrentHashMap` on 1.21.3/1.21.5, the custom-hash map on 1.21.8; E2 renderers override
`getRenderBoundingBox` only on 1.21.8+ (BEs do on all); E4 `parent: item/template_spawn_egg` in `models/item/*_spawn_egg.json` on 1.21.3
… 1.21.8, items JSON without `tints` on 1.21.3.

### F. Test infrastructure (lower priority)

| # | Item | 1.21.1 … 1.21.11 | 26.1.2 / 26.2 | Note |
|---|---|---|---|---|
| F1 | Mantle `UiTestContext#setScreen(null)` closes the server menu (self-check `mantle:menu_close`) | latent (the default `close()` calls `mc.setScreen(null)` directly) | ✅ (`0fd92b72` / `55c5169e`) | Port only if a new armor scenario flakes after a block menu scenario (the 1.21.11 full suite passes today). |
| F2 | uitest skips the accessibility onboarding screen | ? (fresh worktrees ran fine in hotfix 2 and the 1.21.1 backport) | ✅ (`9464f405`) | If a new worktree stalls on it, seed `onboardAccessibility:false` in the run dir's `options.txt`; no Mantle change. |
| F3 | Mantle uitest harness (`captureFrame`, `setScreen`, `clearInventory`, `UiTestTags`, progress, input isolation) | absent | ✅ | Porting it means a Mantle patch per line and a `mantle_range` raise (decision D5). |
| F5 | **Suite UX of the uitest harness**: onboarding skip (`9464f405`), OS input isolation (`4905659e`, self-check `mantle:input_isolation`), clock paused while Shift/Ctrl/Alt are held (`045ce032`), progress bar + `uitest n/N` title hidden from every capture (`c73f7350`, `1c0d23e3`, `21fe070f`, self-check `mantle:progress_hidden`) | absent | ✅ | **Decided 2026-12-01: port to every line this round**, as package `P-<line>-F`, **first** in each line (before its uitest runs). Suite-internal: Tinkers never calls it, so `mantle_range` does not change (unlike F3) and it rides the Mantle bump each line already gets. The progress bar may be dropped on a line (title kept) if its self-check cannot prove the bar never reaches a capture there. ≈1–1.5 h per line. |
| F6 | **Client without JEI fails to load Tinkers** (found by the 1.21.1 release review, 2026-12-01): `TinkerUiTestScenarios` (`@EventBusSubscriber(Dist.CLIENT)`, loaded on every client) references JEI types in its own methods/lambdas; FML `AutomaticEventSubscriber` → `Class.forName` → the verifier loads them → `NoClassDefFoundError`, mod construction fails. Confirmed by running a client without JEI on 26.2 (`3.18.2`) and 26.1.2 (`3.17.2`); 1.21.1 `3.11.6` clean (introduced in the candidate, fixed `bce010d149`). Released tags with JEI types in the outer class: `v1.21.11-3.16.0`, every 26.1.2 / 26.2 tag; `v1.21.8-*` / `v1.21.10-3.15.0` unverified. | ? (1.21.8 / 1.21.10 / 1.21.11) | ❌ crash | **Every line of this round:** move the JEI helpers into the nested scenario classes + port the guard `OptionalModReferenceTest` (1.21.1 `bce010d149`, ASM scan of `@EventBusSubscriber`/`@Mod` classes for optional-mod packages), red first; check with a client without JEI. |
| F4 | Contract guards (block entity sync/round trip, handler registration, recipe sync, golden diff) | ✅ BE sync on 1.21.1 … 1.21.8 (hotfix 2), round trip + handler/recipe guards on 1.21.10 tip | ✅ | No action. |

### Already everywhere (no action)

Hotfix 1 and 2 items (InventoryModule save, built tool `max_damage`, castless casting, thrown tool `"item"`, JEI fuel sort, alloying/entity
melting/severing sync, molding NPE, compound `FluidIngredient`, `MapLoadable` / `SetLoadable` order, `/mantle sources`, tool copies owning
their data, empty tank on 1.21.8). **Tool item capabilities:** ✅ on every line — 1.21.8 got them in `3.14.2` (`4114d7c2fb`); the M5 guide row
"not in 3.14.1 (1.21.8 still unregistered)" is stale and can be updated. **26.1.2 has nothing missing:** `git cherry -v 26.1.2 26.2` lists
only 26.2-specific fixes (knockback overload, congealed slime bounce, banner/logo, display ids, whole-pixel book font, slime block bounce)
and commits already backported with adaptation.

### Not backport candidates

- **Newer-line-only regressions** (checked): M7 chestplate click location (`1276df7e1e`, `3a6a9c8d45`, `a736eb196d`: 26.1 `Entity#interact`
  takes a location; 1.21.x calls `target.interact(player, hand)`), cauldron chaining (`4b398ec766`: M7 port), layout icon templates, enchantable
  tool cache, head item skull transform, creative tabs, loot priorities (26.1); `ToolHarvestLogic` stack copy (`fb713d9eeb`: NeoForge's
  `onDestroyedByPlayer` takes no stack before 1.21.10); AOE high contrast outline (`f2cd3367fd`: option added in MC 1.21.9); book font
  descriptions (`4cdbcf9806`: `FontDescription` is 1.21.9+, older lines keep upstream's `rl -> uniform`); JEI 27 subtype/egg fixes
  (1.21.11-only per the M6 guide); transfer/slot fixes (1.21.10 transfer API); `GreyToColorMapping` channel math (`c9335b99de`: datagen
  only, shipped textures are upstream's).
- **Open everywhere, no fix to propagate:** stackable + damageable tools vs `ItemStack.validateStrict`, fluid buckets/copper can as a full
  fluid square, the legacy `tconstruct:trim` modifier model loader, the crossbow/longbow ammo overlay, `BlockModelSkullRenderer` /
  `SlimeArmorLayer` placeholders, filled tank items without fluid in the GUI, the cape over elytra-modifier wings.
- **Upstream behaviour kept by decision:** antigravity ceiling hit (no rebound).

## 3. Work packages

Package id = `P-<line>-<bundle>`. One `nt-porter` agent per **line** executes that line's packages in the order given, in one worktree,
committing per green step; packages of one line share the final bump/battery/release step (`P-<line>-R`). Lines are independent of each
other.

### 3.1 Common rules for every package

- **Worktree** (both repos, siblings, so the composite build finds `../repo`):
  ```powershell
  git -C "C:\Users\aleja\DEV\New Tinkers\repo" worktree add "C:\Users\aleja\DEV\nt-bp-<id>\repo" <branch>
  git -C "C:\Users\aleja\DEV\New Tinkers\tinkers" worktree add "C:\Users\aleja\DEV\nt-bp-<id>\tinkers" <branch>
  ```
  `<id>`: `1214` (`1.21.3`), `1215`, `1218`, `12110`, `12111`. `1.21.1` reuses `C:\Users\aleja\DEV\nt-bp-1211` (clean, at `v1.21.1-3.11.6`).
  Java 21 (`temurin21-jdk`) on every 1.21.x line. First build per worktree is a cold NeoForm setup (minutes; background it).
- **NeoGradle shared cache gotcha** (COMMANDS troubleshooting): `ng_execute\<hash>\libraries.txt` keeps the library paths of the worktree that
  first filled it (the removed `nt-hotfix2-*` worktrees filled 1.21.1/1.21.4/1.21.5/1.21.8). On `NoSuchFileException … client-extra.jar`,
  rewrite the stale path in that file to the new worktree and delete the worktree's own `build\neoForm\…\steps\listLibraries\libraries.txt`.
  Do not delete the cache entry.
- **Process sweep scoped to the agent's own worktree** when several agents run: add `-and $_.CommandLine -match 'nt-bp-<id>'` to the
  workspace sweep filter, or one agent kills another agent's legitimate Gradle/game JVM.
- **Red first:** every fix gets a guard that fails without it on that line (mutation or pre-fix run), then reverted.
- **Battery per line** (`P-<line>-R`): Mantle `build`; Tinkers `build` (unit), `runGameTestServer`, full `runClientUiTest` (all bundles but D
  touch rendering). After `runData` on 1.21.4 / 1.21.5 / 1.21.8 (no `DatagenCacheKeeper` before M5) run `runServerData` too or `git restore`
  the purged side; check nothing appeared at `C:\`. Client log greps: `Duplicate sprite`, missing textures/models, FATAL, `Duplicate client
  extensions`.
- **Last recorded batteries** (baseline to re-measure first): 1.21.1 678 unit / 36 gametest / 15 uitest; 1.21.4 681 / 49 / 11 scenarios;
  1.21.5 682 / 51 / 13; 1.21.8 680 / 61 / 15; 1.21.10 793 / 143 / 43 at release (tip has more guards); 1.21.11 796 / 159 / 48 at release
  (tip has the M7 0.5c guards).
- **Release step** (`P-<line>-R`): bump commits (`build(tinkers): release 3.x.y for MC …`, `build: release Mantle 1.x.y for MC …`), the line's
  own migration guide notes on that branch, jars; push the branch (allowed). **Tags only with the user's OK**; deploy (1.21.1 Prism) only with
  the user's OK. Docs for the 26.2 canonical guides and `PROGRESS.md` are the orchestrator's.
- **Mantle minimum rule:** Tinkers code (uitest scenarios included, they ship in the jar) that calls Mantle API added in the same patch raises
  `mantle_range`. A Mantle-only fix (hearts) keeps the range and "recommends" the new Mantle, as Tinkers 3.18.1 did.

### 3.2 Version bumps per line

| Line | Tinkers next | Mantle next (only if a Mantle fix is in the line's scope) | `mantle_range` |
|---|---|---|---|
| `1.21.1` | `3.11.7` | `1.12.3` (D5, D7, D8, D9 if taken) | `[1.12.2,)` unchanged unless Tinkers calls new Mantle API |
| `1.21.3` (1.21.4) | `3.12.4` | `1.13.2` (A3, D5, D7…) | `[1.13,)` unchanged (recommend 1.13.2) |
| `1.21.5` | `3.13.4` | `1.14.2` | `[1.14,)` unchanged |
| `1.21.8` | `3.14.3` | `1.15.2` | `[1.15,)` unchanged |
| `1.21.10` | `3.15.1` | `1.16.1` | `[1.16,)` unchanged |
| `1.21.11` | `3.16.1` | `1.17.1` | **`[1.17.1,)`** if released from the branch tip: Tinkers' R3 seam commits call `FluidRenderer.submitTiledBox`, absent from Mantle `1.17` (decision D2) |
| `26.1.2` | none | none | — |

### 3.3 Packages

#### `1.21.1` (the played line)

| Package | Content | Commits to port | Adaptations | Guards | Effort / risk |
|---|---|---|---|---|---|
| **P-1211-D** | D1 cast chest (+ creative break), D2 creeper heads, D3 channel, D4 insideCheck, D5 stale BE data (Tinkers + Mantle), D6 retextured table; optional D7 book keys, D8 refill, D9 JEI areas | `b44364a98a` end state (+ `454d15193e`), `634bfba9f1`, `18bddb4414`, `ddf7b30c65`, `2d22115aca`, `dd99d44da9`; Mantle `1c044073`, `671a69a5` (BookScreen hunk), `4fda582c`, `caf4423a`; `6369bcc022` | `CompoundTag` instead of `ValueInput` everywhere; cast chest: 1.21.1 has `collectImplicitComponents` / `applyImplicitComponents` / `DataComponents.CONTAINER` (1.20.5+) but no `tooltip_display` (1.21.5) — check whether a container component shows a vanilla tooltip on a non-shulker item in 1.21.1 (likely not) and drop the hiding; keep reading the legacy `TinkerData.Items` custom data; JEI 19 clickable API for D9 | new `DropGameTests` (cast chest kept, legacy format read, creative break, creeper head once and respects cancel) as `@GameTest` methods; `channel_placed_takes_neighbor_power`; BE stale reset through the existing `BlockEntitySyncGameTests` (empty after filled); `RetexturedTableBlockEntityTest` (unit, mocked level) | M (≈4 h + release 1 h) / low-medium: D1 changes the drop format (old chests still restore) |

#### `1.21.11` (`nt-bp-12111`)

| Package | Content | Commits | Adaptations | Guards | Effort / risk |
|---|---|---|---|---|---|
| **P-12111-A** | A1, A2, A3 | Tinkers `d2932df25f`, `f67d097d68`, `df062d883a`; Mantle `5fb9c738`; uitest from 1.21.1 `606824fe19` | mixin infra exists; `startRiding(Entity;ZZ)Z` descriptor as on 26.x (1.21.9+); `Identifier` already; slime gametest: new `SlimeEntityGameTests` in the programmatic registration style (26.1.2's class as template); hearts scenario: 1.21.1's render-target-in-`close()` variant (no `captureFrame`) | `piggybackpack_picks_up_the_clicked_mob` + plain mount control + permit key test; `tinker_slimes_size`; `extra_hearts_creative` (+ hotbar positive control) | S (≈2 h) / low |
| **P-12111-B1** | B1.3 N1 first, B1.2 thread, then B1.1 use states | N1 by hand (3 lines, from `2b4e6ef2c7` minus the `SPYGLASS` hunk); `4e8a943638`; `0a8b68fa5c`, `2bddb9430e`, `91841d56c2`, `c537c5191c` (drop their uitest hunks) | `runData` + check only `items/*.json` and the new display models change; uitest use state scenarios rewritten without `captureFrame` (model identity via `TrackingItemStackRenderState` exists since 1.21.6; hotbar pixel diff read in `close()`); javelin needs N1 + thread fix to reach `charging` 1.75 | `ToolItemModelUseStatesTest` + `AbstractToolItemModelProviderTest` (unit, port as is); `tool_data_client_thread` (uitest, plain thread check); `throw_use_pose` reduced to the use animation and `tconstruct:charging` (no pixels); at least `use_model_bow_pulling` and `use_model_javelin_throwing` | M (≈3 h) / low |
| **P-12111-B2** | B2.1 … B2.4 (B2.5 per decision D3) | `8fc52d8968`, `5f3ba55e0c`, `c712782635`, `98ee37c6aa`, the `SPYGLASS` hunk of `2b4e6ef2c7` (upstream `case SPYGLASS: break`) or the zoom set (D3); carry/helmet registration as 26.2 `59cd842a42` | extend the existing armor-only `ToolClientEvents#registerClientExtensions` (keep armor first, `LOWEST` + skip-if-registered); effect icons use the 1.21.11 GUI hooks (`renderGuiIcon` path, not 26.1's extract hooks); potion fluid: register upstream's tinted `ClientTextureFluidType` subclass through `registerFluidType` | sweep `client_extensions_registered` (FML `ModFileScanData`, no Mantle API needed) + `hidden_effects_hud` / `_inventory`, `effect_icons_hud`, `potion_fluid_tint`, `crossbow_charge_pose` rewritten with render-target reads; `shield_block_pose` | M (≈3 h) / medium (visual, per-version hooks) |
| **P-12111-R** | bump, full battery, notes | — | release from the tip (D2): R3 seam + JSpecify ride along, `mantle_range [1.17.1,)` | full battery, Vulkan n/a | 1 h |

#### `1.21.10` (`nt-bp-12110`)

| Package | Content | Commits | Adaptations | Guards | Effort / risk |
|---|---|---|---|---|---|
| **P-12110-A** | A1, A2, A3 | as P-12111-A | `ResourceLocation` (pre-rename); otherwise as 1.21.11 | as P-12111-A | S (≈2 h) / low |
| **P-12110-B1** | B1.2 thread, B1.1 use states (no N1: `SPEAR` is right here) | `4e8a943638`; `0a8b68fa5c`, `2bddb9430e`, `91841d56c2`, `c537c5191c` | `ResourceLocation` in provider and tests; `ItemOwner` exists; scenarios as P-12111-B1 | as P-12111-B1 minus N1 | M (≈3 h) / low |
| **P-12110-C** | C1, C2 (before B2: it creates the extension listener) | 1.21.11 `670833fa4b`, `32c134a149`, `39863618d9`, `958868a1d5` + tests `0e1d228634`, `6796f7564c`, `bd29a6ada7`, `b01034d65e` | closest line: two-phase rendering and equipment assets exist; `ResourceLocation`; the blocks-atlas regeneration of `958868a1d5` re-run with `runData`; JSON Things gametest items if the thingpack exists on the line | `trimmed_armor`, `worn_armor` (pixel asserts), gametests `armor_equipment_assets`, `jsonthings_armor_equipment_assets`; client log 0 missing trim palettes | M-L (≈5 h) / medium |
| **P-12110-B2** | B2.1 … B2.4 (B2.5 per D3) | as P-12111-B2 | 1.21.10 GUI hooks; extend the listener created by P-12110-C | as P-12111-B2 | M (≈3.5 h) / medium |
| **P-12110-R** | bump, battery, notes | — | release from the tip (tests only beyond the tag) | full battery | 1 h |

#### `1.21.8` (`nt-bp-1218`)

| Package | Content | Commits | Adaptations | Guards | Effort / risk |
|---|---|---|---|---|---|
| **P-1218-A** | A1, A2, A3 | as P-12111-A | **create the mixin config** (`tconstruct.mixins.json` + `[[mixins]]` in `neoforge.mods.toml`, as M5 `829f1a8bf5` did); descriptor `startRiding(Lnet/minecraft/world/entity/Entity;Z)Z` (pre-1.21.9); verify MixinExtras ships with NeoForge 21.8; hearts on the 1.21.8 deferred HUD handler | as P-12111-A (programmatic gametests) | M (≈3 h) / low-medium (first mixin on the line) |
| **P-1218-B1** | B1.1 | `0a8b68fa5c`, `2bddb9430e`, `91841d56c2`, `c537c5191c` | `ResourceLocation`; range properties take a `LivingEntity` holder; data runs purge each other (run both or `git restore`); model identity exists (1.21.6 GUI atlas) | unit tests as is; use state scenarios without `captureFrame` | M (≈3.5 h) / low |
| **P-1218-C** | C1, C2 | as P-12110-C | **rewrite for immediate rendering**: `TinkerArmorLayer#render(PoseStack, MultiBufferSource, …)` instead of submit nodes; armor textures draw into the buffer source in vanilla's order; equipment asset JSONs as 1.21.11 | as P-12110-C | L (≈7 h) / high |
| **P-1218-B2** | B2.1 … B2.4 (B2.5 per D3) | as P-12111-B2 | 1.21.8 deferred GUI effect icon hooks; fluid tint extension | as P-12111-B2 | M (≈4 h) / medium |
| **P-1218-D** | D1 … D6 (+ optional D7 … D9) | as P-1211-D | `ValueInput`/`ValueOutput` exist (closest to 1.21.10 code); `tooltip_display` exists (1.21.5+); JEI 24 API for D9 | new `DropGameTests` (programmatic), channel gametest, `RetexturedTableBlockEntityTest`, `BlockEntitySyncGameTests` empty-after-filled | M (≈3.5 h) / low |
| **P-1218-E** | E4 spawn eggs | `17b98d12df` | datagen-only resource set + `build.gradle` `--existing`; texture provider through the data cache (no `DatagenCacheKeeper`: check the purge) | `SpawnEggTextureTest`; `head_items` uitest shows the eggs | S (≈2 h) / low |
| **P-1218-R** | bump, battery, notes | — | — | full battery | 1 h |

#### `1.21.5` (`nt-bp-1215`)

| Package | Content | Commits | Adaptations | Guards | Effort / risk |
|---|---|---|---|---|---|
| **P-1215-A** | A1, A2, A3 | as P-1218-A | mixin config; pre-1.21.9 descriptor; CompoundTag NBT Optional getters (1.21.5) | as P-1218-A | M (≈3 h) |
| **P-1215-B1** | B1.1 | as P-1218-B1 | no GUI model identity before 1.21.6: compare the render state's layers; check uitest helpers on Mantle 1.14 | as P-1218-B1 | M (≈4 h) |
| **P-1215-C** | C1, C2 | as P-1218-C | immediate rendering, 1.21.5 render pipelines; equipment assets exist since 1.21.4 | as P-12110-C | L (≈7 h) / high |
| **P-1215-B2** | B2.1 … B2.4 | as P-12111-B2 | pre-deferred GUI (1.21.5 immediate `GuiGraphics`) | as P-12111-B2 | M (≈4 h) |
| **P-1215-D** | D1 … D6 (+ optional) | as P-1211-D | CompoundTag with Optional getters; JEI 21 | as P-1218-D | M (≈3.5 h) |
| **P-1215-E** | E1 cache, E2 frustum, E3 station opacity, E4 spawn eggs | `6b90dd261c`, `371c0efe32`; hand ports from `cb702aa920` / `5d0e5c742c`; `17b98d12df` | renderers delegate `getRenderBoundingBox` to the BE; color into the `blit` | unit test for the cache key (new; red: map grows per call); uitest edge-of-screen smeltery fluid (or a gametest-free render bound unit check); station icon opacity pixel check; `SpawnEggTextureTest` | M (≈3 h) |
| **P-1215-R** | bump, battery, notes | — | — | full battery | 1 h |

#### `1.21.4` (branch `1.21.3`, `nt-bp-1214`)

| Package | Content | Commits | Adaptations | Guards | Effort / risk |
|---|---|---|---|---|---|
| **P-1214-A** | A1, A2, A3 | as P-1218-A | mixin config; pre-1.21.9 descriptor; `@GameTest` annotation style (like 1.21.1) | as P-1218-A | M (≈3 h) |
| **P-1214-B1** | B1.1 | as P-1215-B1 | as 1.21.5 | as P-1215-B1 | M (≈4 h) |
| **P-1214-C** | C1, C2 | as P-1218-C | immediate rendering, pre-pipeline render types | as P-12110-C | L (≈7 h) / high |
| **P-1214-B2** | B2.1 … B2.4 | as P-12111-B2 | 1.21.4 GUI | as P-12111-B2 | M (≈4 h) |
| **P-1214-D** | D1 … D6 (+ optional) | as P-1211-D | CompoundTag; JEI 20; no `tooltip_display` | as P-1211-D (`@GameTest`) | M (≈3.5 h) |
| **P-1214-E** | E1 cache; verify E3 and E4 first | `6b90dd261c`, `371c0efe32`; E3/E4 only if verified affected | — | cache unit test; opacity/egg checks if fixed | S (≈1.5 h) |
| **P-1214-R** | bump, battery, notes | — | — | full battery | 1 h |

**Count:** 26 work packages (1 on 1.21.1, 3 on 1.21.11, 4 on 1.21.10, 6 each on 1.21.8 / 1.21.5 / 1.21.4) plus 6 release steps. 26.1.2
needs none.

### 3.4 Order and dependencies

- **Within a line:** F (suite UX, F5; added 2026-12-01) → A → B1 → C → B2 → D → E → R. B1 before B2 on 1.21.10/1.21.11 (the thread fix and N1 are prerequisites of the use
  pose guards); C before B2 on 1.21.4 … 1.21.10 (C creates `ToolClientEvents#registerClientExtensions`, B2 extends it, as in the 26.x
  history). A, D, E have no dependency and can be reordered. The Mantle commits of a line (A3, D5, D7 …) go into that line's Mantle
  worktree; one Mantle bump per line release.
- **Across lines:** none. Run the lines closest to 26.x first (1.21.11, 1.21.10): their cherry-picks are nearly clean, and the per-line
  adaptations they settle (uitest scenarios without `captureFrame`, the slime gametest in the programmatic style) become templates for the
  older lines.
- **Parallelism limits:** one Gradle run per checkout; **uitest serialized machine-wide** (one screen; a run steals focus and needs an
  unlocked session) — the orchestrator hands out the uitest slot; build/unit/gametest of different worktrees can overlap, but keep at most
  **2–3 concurrent Gradle runs** (NeoGradle builds take several GB each). Cold NeoForm setups of new worktrees are the heaviest part: stagger
  them.

## 4. Priority and suggested execution order

Impact × usage: 1.21.1 is the only played line; on the intermediate lines no one plays, so a fix there is about release correctness and
parity, not players.

| Tier | Packages | Why | Agent hours (incl. release) |
|---|---|---|---|
| **1 — do now** | P-1211-D + P-1211-R | the cast chest losing casts is a real gameplay bug on the played line; the rest are small upstream fixes with gametests | ≈5 h |
| **2 — close the deferred 3.18.2 and the post-M8 parity** | P-<line>-A + P-<line>-B1 on 1.21.11, 1.21.10, 1.21.8, 1.21.5, 1.21.4 (+ R per line) | the user deferred 3.18.2 explicitly; A is cheap; both have strong unit/gametest guards | 1.21.11 6 h, 1.21.10 6 h, 1.21.8 7.5 h, 1.21.5 8 h, 1.21.4 8 h → ≈35.5 h |
| **3 — full rendering parity on the closest lines** | P-12111-B2, P-12110-C, P-12110-B2 | worn armor drawn as iron is the most visible bug left on an intermediate line; 1.21.10/1.21.11 are cheap because two-phase rendering matches the fix | ≈11.5 h (+ a second R per line if tier 2 was already released) |
| **4 — optional** | C and B2 on 1.21.8 / 1.21.5 / 1.21.4; D and E on the intermediate lines | rewrites for immediate rendering (high risk), on lines without players | C 21 h + B2 12 h + D 10.5 h + E 6.5 h ≈ 50 h |

**Total if everything is done:** ≈102 agent hours. With two or three line agents in parallel and the uitest slot serialized, tier 1 + 2
take about 2–3 working days of wall clock, tier 3 one more day.

Suggested order: P-1211-D → (P-12111-A, P-12111-B1 ‖ P-12110-A, P-12110-B1) → (P-1218-A/B1 ‖ P-1215-A/B1) → P-1214-A/B1 → tier 3 → tier 4
only on request. Release per line at the end of its tier (one tag pair per line per tier, user OK each time).

## 5. Open decisions for the user

1. **Scope on the intermediate lines (1.21.4 … 1.21.11).** (a) Everything (tiers 1–4, ≈102 h); (b) tiers 1–3: 1.21.1 + post-M8 parity and
   use state models everywhere + rendering parity on 1.21.10/1.21.11, and record C/B2/D/E on 1.21.4–1.21.8 as known issues; (c) only 1.21.1.
   **Recommendation: (b)** — the cheap, well-guarded fixes reach every line, the expensive rewrites stay where no one plays.
   **Answered 2026-12-01: (b) now, tier 4 later** — tiers 1–3 in this round; C/B2/D/E on 1.21.4–1.21.8 (tier 4) stay pending as
   future work (listed as known issues in those lines' releases until done), not dropped. **Tier 4 done 2026-12-04:** released as
   Tinkers 3.12.5 / 3.13.5 / 3.14.4 with Mantle 1.13.3 / 1.14.3 / 1.15.3 (findings 48–62 below).
2. **1.21.11 release base.** (a) Release from the branch tip, shipping the unreleased R3 fluid render seam and the JSpecify annotation
   migration (already validated in M7 Phase 0), with Mantle `1.17.1` required (`[1.17.1,)`); (b) branch the patch from the `v1.21.11-3.16.0` tag
   and leave the tip commits unreleased (the branch then diverges from what ships). **Recommendation: (a)** — linear history, the hearts fix
   needs a Mantle `1.17.1` anyway. **Answered 2026-11-30: (a)** — release from the tip, `mantle_range [1.17.1,)`.
3. **Zoom on lines that get the client extensions (B2.5).** (a) Upstream parity, as decided for 1.21.1 (`case SPYGLASS: break`: the tool is
   drawn with no arm transform; a sword/cleaver handle shows magnified while zooming); (b) port the 26.x rule (both hands hidden when zooming
   is the action; +≈1.5 h per line, about 15 uitest scenarios that need rewriting without `captureFrame`). **Recommendation: (a)**, consistent with
   1.21.1 and keeps B2 small; revisit if the intermediate lines ever get players. **Answered 2026-12-01: (a)** — upstream zoom parity.
4. **Upstream behaviour changes in D for 1.21.1** (channel unpowered default, `insideCheck` restored, creeper head only in the drops).
   (a) Take them (they shipped on 1.21.10+ without complaints; existing worlds keep their channel states); (b) take only D1 (cast chest) and
   D5/D6. **Recommendation: (a)**. **Answered 2026-12-01: (a)** — take all of D1–D6.
5. **uitest harness on old lines.** (a) Write the new guards with the line's own Mantle API (render target read in `close()`, as 1.21.1 did),
   `mantle_range` unchanged; (b) port Mantle's `captureFrame` / `setScreen` / `UiTestTags` to each Mantle line and raise `mantle_range`.
   **Recommendation: (a)** — no new Mantle minimums for a test-only gain. **Answered 2026-12-01: (a)**.
6. **Mantle minimum for the hearts fix.** (a) Keep `mantle_range` and recommend the new Mantle (Tinkers 3.18.1 precedent: with the old Mantle
   the hearts bug stays, nothing crashes); (b) raise the range on every line. **Recommendation: (a)** (except 1.21.11, see 2).
   **Answered 2026-12-01: (a)** — keep `mantle_range` and recommend the new Mantle (1.21.11 still `[1.17.1,)` per decision 2).
7. **Release cadence.** (a) One release per line per tier; (b) one release per line at the end of all its packages. **Recommendation: (a)**:
   tier 2 ships the 3.18.2 parity soon, tier 3 does not block it. **Answered 2026-12-01: (b)** — one release (one T4 certification) per
   line at the end of all its packages in this round; 1.21.1 ships after tier 1 (its only tier).
8. **Deploy 3.11.7 / Mantle 1.12.3 to the Prism `1.21.1` instance** after the tags. (a) Yes, with the old jars moved to `mods-backup` as in
   hotfix 2; (b) no. **Recommendation: (a)** — it is the line that is actually played (needs your explicit OK when the time comes).
   **Answered 2026-12-01: (a)** — deploy after the tags; tags and deploy still each need the user's explicit OK at that moment.

## Deferred findings

From the 1.21.1 release delta review (2026-12-01):
1. `OptionalModReferenceTest` (1.21.1 `bce010d149`, `src/test/java/slimeknights/tconstruct/common/OptionalModReferenceTest.java:101`) has no
   positive detection control: the "> 10 classes" control proves the scan finds annotated classes, not that it detects a reference. Add a
   second test running `optionalReferences` on a test fixture annotated `@EventBusSubscriber` that uses a JEI type (expects a non-empty
   list). Do it in the first line that ports the guard and carry it to the others.
2. Same file, Javadoc lines 27-33: says "classes FML always loads" but only scans annotated classes (classes loaded transitively by the
   `@Mod` constructor or a subscriber's `<clinit>` are not covered). Make the text precise.
3. **Status:** items 1 and 2 are done in the 26.x patch (26.2 `b1d4665f93`, 26.1.2 `e3a5543cf5`): positive controls on ASM-generated fixtures, precise Javadoc, and the guard now also flags a referenced class that extends/implements an optional type (the 26.1.2 crash went through `UiTestTransferContext` → `IRecipeTransferContext`). The released 1.21.1 `3.11.7` keeps the first version of the guard (fix itself verified by a client without JEI); **port the 26.2 version of `OptionalModReferenceTest` to every line of this round and to the next 1.21.1 patch.**

From the release review of Tinkers 3.18.3 / 3.17.3 (2026-12-01):
4. A minimal install (Mantle + Tinkers without JEI, Crafting Tweaks/Balm/kuma and JSON Things) was only checked statically (jdeps); the
   executed no-JEI clients still had the other optional mods. Start a client without all of them once, or say in tags that only the
   JEI absence was executed.
5. Widen `OptionalModReferenceTest` to "every main class outside `plugin/**` and an allowlist of uitest nested JEI/CT classes references
   no optional mod" (jdeps shows it already holds); it would cover `TConstruct#registerModule` (`getDeclaredMethods` on 13 unannotated
   modules) and `TinkerClient`.
6. The guard is conservative (generic signatures, LocalVariableTable, annotations, `isLoaded`-guarded static calls) and silently skips
   classes missing from the test classpath (`OptionalModReferenceTest.java:77-79`).
7. No positive control for `@Mod` (fixtures use `@EventBusSubscriber` only; `OptionalModReferenceTest.java:47,172`).
8. 26.1.2 `e3a5543cf5` does not compile alone (bisect only).
9. Mantle has no equivalent guard.
From the 1.21.11 release review (Fable, 2026-12-01; no blocker, no important):

10. 1.21.11 `7a14a93fdd` compiles only together with `399e53d015` (`FluidTintSource` is absent on the line; bisect only, same as item 8).
11. `use_model_javelin_throwing` on 1.21.11 was red only before the TRIDENT fix (N1), never with the use state dispatch alone; the bow
    scenario has the measured red for the same mechanism.
12. Each later line's pick of B2 should drop the "post-M8 patch" / "Since 26.2" version labels from comments in the same adaptation
    commit as the use state comments (`6d0ef50719` did it only for B1 on 1.21.11; B2 fixed there in the review batch).
13. From the 1.21.11 delta review: cleanup tasks that call `ctx.serverLevel()` inside `runOnServer` (`ToolUseScenario`,
    `hidden_effects_hud`, `jei_tool_inventory_transfer`) can log a FATAL when the scenario is the last one of a filtered run; fix once in
    Mantle (`UiTestContext#runOnServer` resolves the server first, or the suite waits one server tick before FINISH). `checkIcon` derives
    the GUI scale from frame width / GUI width (use the window's GUI scale); the helmet charging bar window keeps ticking during a
    Shift/Ctrl/Alt pause (~3 s pause = false red); `effect_icons_inventory` restores `creative` instead of the previous game mode.

From the 1.21.10 release review (Fable, 2026-12-02; verdict ship, no blocker, no important; candidate Tinkers `v1.21.10-3.15.0..c8d09e5922`,
Mantle `v1.21.10-1.16..173766f1`):

14. **Tag text (minor, blocking only if the tag repeats it):** on 1.21.10, 3.15.0 already loaded without JEI (`8c58de7847` body: a
    `getstatic` handing an `IRecipeType` to a constructor does not make the verifier load the type). Describe F6 there as hardening + guard,
    not as a crash fix. The workspace CLAUDE.md status line was corrected.
15. **Tag text (minor):** package C changes addon-facing armor API in a patch release — `AbstractArmorModel` removed,
    `ArmorTexture#renderTexture` → `submit`, `MultilayerArmorModel` loses `setup`/`renderArmor`/protected fields, `ArmorModelDispatcher`
    loses its `getHumanoidArmorModel` override (an addon `ArmorTexture` built against 3.15.0 gets `AbstractMethodError` when worn; the path
    was dead at runtime in 3.15.0). List them in the tag with the new API (`TinkerEffect#initializeClient`, `PotionFluidType#initializeClient` /
    `tintColor`, `PiggyBackPackItem#withMountPermit` / `isMountingOn`, constructors taking `equipmentAsset`). Same applies to 1.21.11 3.16.1.
16. Zoom comments (`ModifiableItemClientExtension.java:35-37,158`, `TinkerUiTestScenarios.java:3748-3751`) say the zooming tool "does not
    show"; the 26.2 measurement (`b54f8901fa`) and decision D3 say sword/cleaver handles show. `zoom_use_pose` checks only "handled +
    identity matrix". Same on 1.21.11. Fix the comments in a later patch; never repeat "does not show" in tags.
17. Published commit bodies wrong for 1.21.10 (do not rewrite): `156593bd8b` carries the previous commit's message (empty `f1b51a593c`
    documents it); `7218df2ad5`, `85ea228c3c` mention TRIDENT/SPEAR jab/`WHACK`/`swing_animation` from 1.21.11. Write tags from this plan.
18. `TinkerArmorLayer.java:33` says "equipment asset without layers" (it has one transparent layer).
19. `potion_fluid_tint` texture `== null` check can never fail (`FluidTextureManager` returns the water FALLBACK); tint checks are real.
20. `TinkerSpriteSourceProvider.java:36` `TRIMS` lacks `bolt` and `flow` (fallback tint + `LOG.error` with a Tinkers trim material); same on 26.2.
21. Piggyback carrying a mob across teleport / dimension change has no guard (re-mount may bypass the permit).
22. For T4/tag: the full uitest must confirm the 60 results `COMMANDS.md` claims; the no-JEI client run in `8c58de7847` predates B2 — run
    once at the head or say the head was checked statically (guard + jdeps).

From the 1.21.8 packages F/A/B1 (2026-12-02, Mantle `20ad83b2..e4a7ec7b`, Tinkers `17eea4d71e..f1ec240467`):

23. `Invoke-Battery -Datagen` is always red on 1.21.8 (and likely 1.21.4/1.21.5: no `DatagenCacheKeeper` before M5): it runs `runData`
    then `runServerData`, which purge each other, so the golden diff sees the purged side. Needs per-line handling (run each side and
    diff only its own tree, or `git restore` the purged side). Until then, verify datagen on those lines by hand.
24. Picks kept their source subjects on 1.21.8: Mantle `4005e84e` and Tinkers `f1ec240467` say "fix(1.21.10)". Write tags from the plan.
25. On 1.21.8 `runClientUiTest` does not fail on a bad result — read `uitest-results.json` (noted in that line's COMMANDS).
26. F6 on 1.21.8: `v1.21.8-3.14.2` loads without JEI (executed, 0 `NoClassDefFoundError`); the guard is hardening there too.

From the 1.21.8 release review (Fable, 2026-12-02; verdict ship-after-fixes; candidate Tinkers `v1.21.8-3.14.2..f1ec240467`, Mantle `20ad83b2..e4a7ec7b`):

27. **Important (in the fix batch):** B1.1 without B2.1 changes first person blocking: 1.21.8 `ItemInHandRenderer` applies the sword-block
    rotation to every non-`ShieldItem`, and the `blocking` display variants (designed for an unrotated arm) now ride under it. Measure with a
    first person blocking scenario (head vs 3.14.2); if wrong, a minimal BLOCK-only item extension (arm transform, no rotation). **Check the
    same `case BLOCK` on 1.21.5 / 1.21.4 before P-1215-B1 / P-1214-B1.**
28. Mantle self-checks `input_isolation` / `progress_hidden` did not run at the 1.21.8 head (only dirty at `ba286f41`); the T4 must confirm the
    37 results by reading `uitest-results.json` (item 25).
29. The client side of datagen on 1.21.8 has no recorded check (item 23): in the T4 run `runData` alone and `git status` before
    `runServerData`, or the tag says "client side checked by hand".
30. Tag must not claim first person use poses fixed (B1 changes model selection only; arms stay vanilla while B2 is deferred), nor a no-JEI
    client executed at the head (static: guard + `javap`), nor Mantle 1.15.2 required; must list C/B2/D/E as known issues and mention the
    first mixin config (`tconstruct.mixins.json`, MixinExtras 0.5.3 from NeoForge 21.8.57).
31. With `-Dmantle.uitest` and no JEI, `JeiCategoryScenario.melting()` fails in `clientSetup` (dev only).

From the 1.21.8 delta review of the blocking fix (2026-12-02, Tinkers `f1ec240467..399b54e453`; ship after T4):

32. `TinkerUiTestScenarios.java:1512` (`SWORD`, 0.015 / 0.70): the sword pixel guard alone would pass with 3.14.2's look (0.039 / 0.59);
    the extension identity check catches that regression. Note it in the enum Javadoc.
33. No offhand or left-handed block scenario (the code mirrors vanilla); optional offhand variant of `shield_block_pose`.
34. When B2.1 is ported to 1.21.8 (or 1.21.5 / 1.21.4 after they take this fix), it must **replace** `ToolBlockPoseClientExtension` and its
    listener, not add to them: two LOWEST listeners in one class have undefined order and `isItemRegistered` makes the first win silently.
35. An addon `ModifiableItem` without a `blocking` variant now shows idle while blocking (no vanilla rotation) — upstream / 1.21.10 parity.

From the 1.21.5 packages and release review (Fable, 2026-12-02; verdict ship; Tinkers `v1.21.5-3.13.3..e3ae8325f7`, Mantle `v1.21.5-1.14.1..347e88ef`):

36. F6 on 1.21.5: `v1.21.5-3.13.3` has no JEI reference in the outer `TinkerUiTestScenarios` (`javap`); hardening + guard, checked statically.
37. `v1.21.5-3.13.3` already points at `ec0e5bad78` (the block entity sync gametest shipped); §1 of this plan was wrong — do not list it as new.
38. The 1.21.5 `UiTestSuite` has no SETUP phase (no `doMobSpawning false`, no join cancel; superflat slimes spawn): `extra_hearts_creative`
    can go falsely red and the block pose pixel criteria falsely green (the extension identity check still holds). Fix in the rigs with
    `gamerule doMobSpawning false` + `kill @e[type=!player,distance=..24]` via `ctx.sendCommand` (no new Mantle API). A red there = test isolation.
39. No `UiTestScenario#cleanup` on 1.21.5: a failing `open`/`capture`/timeout skips `close()` and leaks use key / third person / survival
    to the next scenario — a red right after a failed tool-use scenario = test isolation.
40. Tinkers' `UiTestSuiteTest` calls package-private methods only in Mantle 1.14.2 — compiling 3.13.4's tests needs the sibling Mantle head
    (runtime `mantle_range` unchanged). The battery JSON does not record the composite Mantle SHA.
41. Mantle `docs/COMMANDS.md:337-338` (1.21.5) says Mantle self-checks run first; they run last. Published bodies wrong for the line:
    Tinkers `4c784dff95` ("not compiled on 1.21.8"), Mantle `4ff7247c` ("1.21.11 WAIT_WORLD phase") — write tags from the plan.

From the 1.21.4 packages and release review (Fable, 2026-12-02; verdict ship; Tinkers `v1.21.4-3.12.3..9d34e99aab`, Mantle `v1.21.4-1.13.1..d1c8f32e`):

42. **Test isolation (fixed before the T4):** `prepareRig` (`TinkerUiTestScenarios.java:591`) reads the client game mode in the tick the previous
    scenario's `close()` sent `gamemode creative`, so `extra_hearts_creative` restores SURVIVAL and the last 7 scenarios ran in survival (HUD
    pixels in the block pose frames, slime hits possible). 1.21.5 masks it because `head_items` restores creative first. Same code on 1.21.5.
43. `3c5ef549b1` (block entity sync gametest) is already in `v1.21.4-3.12.3`; §1 of this plan was wrong (as #37) — not new in the tag.
44. The 13 new "Missing texture references … particle" warnings on 1.21.4 (18 → 31) are benign: per item that first bakes a display model
    without `particle`; they saturate at 31. The 123 "Failed to load model" (legacy `tconstruct:tool` / `fluid_container` loader models kept
    in `models/item`) stay until the 1.21.5 `tool_models/` layout is ported (package E).
45. 1.21.4 provider: the `run()` filter (display model replaces the derived legacy model on the same path) has no test of its own; addons
    whose hand-written override is a child of the legacy model now fail in datagen — say it in the tag. Published body of `ad0e7bb797`
    claims `close()` restores the game mode (it restored the wrong one, #42).

From the 1.21.4 release step (2026-12-02; isolation fix Tinkers `42f72b81e0`, bump Mantle `8c7240c3` / Tinkers `6280177ed3`):

46. The block pose frames (1.21.8 / 1.21.5 / 1.21.4) contain a brown object at the bottom right (x ≈ 965–1165) that the coverage count
    includes; the "sword without extension 0.0002" is likely that object, not the blade (the blade is not visible). The guard still holds
    (thresholds + extension identity); exclude that region or identify the object before reusing the numbers.
47. `Invoke-Battery`'s "missing textures" client-log check counts the benign "Missing texture references … particle" warnings, so the 1.21.4
    T4 JSON is red with all suites green (31 warnings: 18 pre-existing on 3.12.3 + 13 from B1's display models, #44). Give the check a
    per-line allowlist for the `particle` reference (or match only real missing sprites) before the next pre-1.21.5 certification.

From tier 4 (packages C, B2, D, E on 1.21.4 / 1.21.5 / 1.21.8; Opus reviews per group + Fable release reviews, all ship; released
2026-12-04 as `v1.21.4-3.12.5` / `v1.21.4-1.13.3`, `v1.21.5-3.13.5` / `v1.21.5-1.14.3`, `v1.21.8-3.14.4` / `v1.21.8-1.15.3`):

48. **Real bug, all lines 1.21.4–26.2:** the sky slime color is stored byte-swapped by datagen (`FFD5D782` against `FF82D7D5` on 1.21.1),
    so the slimeskull skull renders olive instead of teal; every `vertexColor` tint is suspect (armor fallbacks, fishing rod, probably every
    generated material). The `worn_armor` SKULL predicate is calibrated on the wrong color (its javadoc asks for recalibration). Next patch.
49. All lines (shipped 1.21.1 and 1.21.10+ too): `ChannelBlock#onPlace` calls a nested `level.setBlock(UPDATE_CLIENTS)` inside
    `LevelChunk.setBlockState`, so the outer call skips `updateNeighborsAt` / `updateNeighbourShapes`: `/setblock` of a channel next to redstone
    and another channel leaves the neighbor's side connection stale. Fix with `UPDATE_ALL` or a scheduled tick + a gametest with a neighbor channel.
50. All 1.21.4+ lines: the shared `UNSTACKABLE_PROPS` (`TinkerModule.java:83`, `TinkerTools.java:244-256`) is mutated by component/setId and
    `ArmorMaterial.humanoidProperties`, so `travelers_shield` / `plate_shield` inherit equippable, attributes, max damage, enchantable and
    repairable. Harmless today (held armor goes to the offhand) but any later item built from it becomes chest-equippable: fresh Properties per
    item + a negative-control gametest.
51. A cape shows through the wings of the `wings` modifier on plate / travelers / slime chests (the `tinker_armor` asset has no wings layer;
    only `tinker_wings` hides the cape). Same on 1.21.10+. Idea: switch the Equippable to the wings asset when the ELYTRA flag is set.
52. Cast chest (pre-existing, as 1.21.10): a named chest broken in creative loses its name (`NameableBlockEntity` does not collect
    `CUSTOM_NAME`); a chest broken as a secondary block of a creative AOE tool loses its contents (`ToolHarvestLogic.java:153-155` skips
    `playerWillDestroy`; vanilla shulker behaves the same); the block entity keeps the legacy `custom_data` forever; the 1.21.4 item has no
    contents tooltip; 1.20 worlds with a `Count` byte in the block entity NBT are not converted (unverified).
53. 1.21.4 / 1.21.5: `ToolBuildingCategory.java:108-120` (JEI) and `ModifierIconManager.java:131-133` keep the `setShaderColor` pattern around
    batched blits that E3 fixed in the station (slot backgrounds likely opaque; unverified, listed as a known issue). `GuiUtil.renderHighlight`'s
    `disableDepthTest` / `colorMask` around a batched fill likely has no effect.
54. All lines: `FluidClientEvents.java:45-48` registers the potion fluid extension without `isFluidTypeRegistered`, so an addon registering
    one first gets a duplicate-registration load error (the item/effect listeners skip registered entries).
55. 1.21.8: `build.gradle:252` calls `spawnEggTemplateJar()` in the test `doFirst`, so `gradlew build` may download the 28 MB 1.21.4 client jar
    without a cached copy (offline: warn + skip); restrict it to `runData`. The system property set in `doFirst` is not a declared input. The
    download route was never exercised (the NeoGradle cache jar was used); commit `7a2de86681` describes it as fact.
56. The Mojang template spawn egg PNGs stay reachable in the published 1.21.10+ history (`17b98d12df`, removed by `520af4e318`); rewriting
    published branches/tags is the user's call (recommendation: leave). Not on 1.21.4 / 1.21.5 / 1.21.8.
57. E4 leftovers: 1.21.5 commits the three generated egg PNGs without a generator; egg colors are duplicated in item JSONs / registerWithEgg
    arguments that Mantle 1.13–1.15 ignore; plan §2 E4 / §3.3 P-1218-E should cite the 1.21.10 end state (`17b98d12df` + `fcbc3603d9` +
    `520af4e318` + `3e07c2b6bf`), not only `17b98d12df`; plan cites `5d0e5c742c` for E3, the real source is `b88f67694b`.
58. Missing translation key `item.tconstruct.blaze_head` (the HUD shows the raw key; `en_us` only has `block.tconstruct.blaze_head`); probably
    pre-existing on every line.
59. `charged_creeper_drops_one_head` passes without its fix (a control, all lines); a commit body (`39fbf0cfa5`) claims both tests were red.
    E2 channel/faucet bounds extend one block below while `renderFaucetFluids` may continue (upstream limitation).
60. Tests: no gametest for `PLAIN_EQUIPMENT_ASSET` / JSON Things armor; `TintedArmorTexture` alpha untested; no guard for the decal render type
    or resin trim icons; the skull pose is not pixel-discriminated; `checkIcon` scale and the helmet charging bar during pause (#13) stay open;
    `clearMobs` kills split big slimes; the T4 client runs with the dagger / Venom uitest sentinels. Obsolete AT line
    `HumanoidArmorLayer ARMOR_LOCATION_CACHE` (1.21.8 `accesstransformer.cfg:229`); `ThrowUsePoseScenario` javadoc obsolete; runData writes
    `.mcmeta` with LF (noise); runData does not regenerate ~10.5k committed assets on 1.21.8 (check under #23).
61. Process: uitest lock must wait for any Gradle JVM of another worktree (the shared NeoGradle asset cache breaks `DownloadAssets` with
    concurrent worktrees); `Get-VerificationTier` classifies uitest scenario class changes and `TinkerTools.java` as CROSS/T4;
    `Invoke-Backport` should accept a short sha trailer; several picks compile only with their next adaptation commit and several bodies
    cite other lines (AvatarRenderer, "fix(1.21.10)", 1.21.11 SPEAR) — tag texts were written from this plan.
62. 1.21.4: the 3-arg `PlayerRenderer#getArmPose` is deprecated and ignores the client extension (helpers use the 4-arg overload);
    1.21.5 / 1.21.8 consult it. Zoom has no visible change on 1.21.4–1.21.10 (`ItemInHandRenderer` has no SPYGLASS case).
