# Material fallback color patch (all lines 1.21.4 – 26.2; Tinkers + Mantle)

Opened 2026-12-04 at the user's request ("Sim, abrir o patch"), from deferred finding 48 of
[`2026-11-30-backport-propagation-analysis.md`](2026-11-30-backport-propagation-analysis.md).

**Status: RELEASED 2026-12-04** (user's OK "Pushar as sete"): 14 annotated tags on the release commits (table under "Lines,
versions, verification"; hashes in the results below) and the seven branches pushed in both repositories. Not deployed. Deferred
findings 2–13 below feed later patches.

## Bug

`AbstractMaterialRenderInfoProvider#getBuilder` derives a material's render info `color` from
`spriteInfo.getTransformer().getFallbackColor()` when the provider gives no explicit `.color(...)`, and swaps red and blue
("colors are in AABBGGRR format, we want AARRGGBB"). The M1 port (1.21.4) made the sprite pipeline ARGB-native
(`GreyToColorMapping` / `GreyToSpriteTransformer`: "NativeImage now works in ARGB packing"), so the fallback color is already
ARGB and the swap now breaks it. Introduced by `59783ea543` (data(tinkers): regenerate datagen for 1.21.4); every Tinkers tag
from `v1.21.4-3.12.0` to `v26.2-3.18.3` ships it. 1.21.1 is not affected.

Effect: 63 generated `assets/tconstruct/tinkering/materials/**.json` carry a byte-swapped top-level `color` (e.g. skyslime
`FFD5D782` instead of `FF82D7D5`, blaze `FF00C1FF` instead of `FFFFC100`, blood `FF0000B8` instead of `FFB80000`); materials with
an explicit `.color(...)` (cobalt, ...) are right. The `color` is `MaterialRenderInfo#vertexColor`, used where no material
texture exists: the slimeskull's embedded skull (`SlimeskullArmorModel`: olive instead of teal), the armor texture fallback tint
(`MaterialArmorTextureSupplier`), the fishing hook fallback tint (`CombatFishingHookRenderer`) and the tool part fallback
tint. Generated textures themselves are right (they don't go through the swap). Addon datagen using the provider inherits the bug.

## Fix

1. `AbstractMaterialRenderInfoProvider#getBuilder`: use the fallback color as is (ARGB), keep the `0xFFFFFFFF` skip; fix the
   comment. Regenerate client datagen: only the 63 material JSONs change, each back to its 1.21.1 value (golden: compare with
   `v1.21.1-3.11.7`, materials present on both).
2. Guards (red without the fix):
   - unit test: the provider's builder writes the palette's grey 216 color unswapped for a `RecolorSpriteTransformer` /
     `GreyToColorMapping` material (ARGB in, same ARGB out);
   - unit test over the generated JSONs: for every material whose generator is a color mapping palette with a grey 216 entry,
     the top-level `color` equals that entry (catches a stale regen on any line);
   - uitest: `worn_armor` asserts the slimeskull skull is teal (hue band of skyslime), recalibrating the SKULL predicate that
     lines 1.21.4–1.21.8 calibrated on the olive color.
3. Datagen per line: 1.21.10+ through the battery's datagen step; 1.21.4–1.21.8 by hand, each side alone (#23).

## Mantle half: texture average color (added 2026-12-04, user's decision)

Promoted from deferred finding 1 into this round.

**Bug.** `TextureColorHelper#computeAverageColor` decodes `TextureAtlasSprite#getPixelRGBA(0, x, y)` as `0xAABBGGRR`
(`cr = argb & 0xFF`, `cb = argb >> 16 & 0xFF`). Decompiled sources, per line (`repo/build/neoForm/neoFormJoined<ver>`):

| MC | `TextureAtlasSprite#getPixelRGBA` returns | packing | Mantle bug |
|---|---|---|---|
| 1.21.1 | `getOriginalImage().getPixelRGBA(x, y)` = `MemoryUtil.memGetInt` (raw) | ABGR | no |
| 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2 | `getOriginalImage().getPixel(x, y)` = `ARGB.fromABGR(getPixelABGR(x, y))` | ARGB | **yes** |

So every Mantle release from the 1.21.4 port on (1.13.x through 1.19.1) has red and blue swapped in the average. The method
returns `0xFF000000 | r << 16 | g << 8 | b` (ARGB) on every line, 1.21.1 included, and every caller reads ARGB
(`FluidTexture#fogColor` → `ClientTextureFluidType` uses `ARGB.red/green/blue`), so only the decode was wrong. Effect: the
in-fluid fog color of every fluid texture with `"fog": {"calculate_color": true}` (57 Tinkers fluid textures whose fog is calculated: 69 carry the flag, but `FluidTexture#deserialize` only reads it when `color` is white; honey, blazing
blood, ichor, ...), plus `getItemColor` / `getBlockColor` for addons (Tinkers does not call them). The six identical
`TextureColorHelper` hunks on the backport worktrees were checked: same code, same bug.

**Fix.** Decode ARGB (`cr = argb >> 16`, `cb = argb & 0xFF`); the return format is unchanged, so the fog color equals what 1.21.1
computed for the same texture. The upstream `Color.RGBtoHSB(ca, cr, cg, hsb)` quirk (alpha passed as red, used only as a
saturation weight) predates the port and still gets the true red and green: left alone.

**Guard.** `tinkers/src/test/java/slimeknights/mantle/client/model/TextureColorHelperTest` (Mantle has no test source set; its
unit tests live in the Tinkers suite): builds a real `NativeImage` from PNG bytes written by `ImageIO` (independent of the image's
pixel packing), wraps it in `SpriteContents` + an anonymous `TextureAtlasSprite` and checks `getAverageColor`: pure red →
`ffff0000`, pure blue → `ff0000ff`, a uniform `E08020` keeps each channel (±1). LWJGL/STB natives load in the plain unit JVM.

**Other ABGR/packing reads in Mantle (checked, not this bug class):** `MantleItemLayerModel` reads only alpha from
`getPixelRGBA` (same byte in both packings); `RenderTargetCapture` reads the RGBA8 buffer as little-endian ABGR and writes
`setPixelABGR` (correct, guarded by `mantle:capture_orientation`); `UiTestSelfChecks` uses `getPixel` as ARGB (correct, documented);
`BookCommand` / `GenericTextureGenerator` / `DeanimateTextureGenerator` only copy/read/write whole images. Leftover:
`ColoredBlockModel#swapColorRedBlue` (public API, ARGB↔ABGR) has no caller in Mantle or Tinkers since the 1.21.11 `BakedColors`
port; kept as API.

**Backport note.** The Tinkers guard needs the Mantle fix on the same line (composite build): pick the Mantle commit first. Test
adaptations: 1.21.4–1.21.10 use `ResourceLocation`; 1.21.4–1.21.8 `SpriteContents(name, frameSize, image, ResourceMetadata)`;
1.21.4–1.21.10 `TextureAtlasSprite(atlas, contents, originX, originY, x, y)` (6 args); 1.21.11 and 26.x have the 3-arg
`SpriteContents` and the 7-arg sprite constructor.

## Lines, versions, verification

Tinkers + Mantle. `mantle_range` is unchanged on every line: Tinkers calls no new Mantle API, the fix is internal (tag messages
say "new Mantle recommended"). Only the Tinkers unit guard needs the new Mantle, and it only runs in the composite build.

| Line | Worktree | Branch | Mantle | Tinkers |
|---|---|---|---|---|
| 26.2 | `New Tinkers\tinkers` | `26.2` | 1.19.1 → **1.19.2** | 3.18.3 → **3.18.4** |
| 26.1.2 | `nt-bp-2612` | `26.1.2` | 1.18.1 → **1.18.2** | 3.17.3 → **3.17.4** |
| 1.21.11 | `nt-bp-12111` | `1.21.11` | 1.17.1 → **1.17.2** | 3.16.1 → **3.16.2** |
| 1.21.10 | `nt-bp-12110` | `1.21.10` | 1.16.1 → **1.16.2** | 3.15.1 → **3.15.2** |
| 1.21.8 | `nt-bp-1218` | `1.21.8` | 1.15.3 → **1.15.4** | 3.14.4 → **3.14.5** |
| 1.21.5 | `nt-bp-1215` | `1.21.5` | 1.14.3 → **1.14.4** | 3.13.5 → **3.13.6** |
| 1.21.4 | `nt-bp-1214` | `1.21.3` | 1.13.3 → **1.13.4** | 3.12.5 → **3.12.6** |

**Small patch** (one theme, about four commits on the newest line; with the Mantle half five code/test commits across both
repositories, still small): one Fable review of the whole 26.2 candidate (both repositories) plus a read-only delta review of the
fixes; backport adaptations are checked by each line's T3. Order: 26.2 (fix + guards + regen, T3) → review → picks with
`Invoke-Backport` onto the other six lines, Mantle before Tinkers (T3 each; uitest serialized by the lock) → bump both repos →
T4 per line → tags only with the user's OK. Tag messages from this plan, not from cherry-picked bodies.

## Result (26.2, 2026-12-04)

- Commits: `6f3720099c` docs(plan), `27c0291a4a` fix(datagen) (fix + javadocs + 2 unit guards + regen of 63 material JSONs),
  `b79fe47ff0` test(uitest) (`worn_armor` skull region). No version bump, no tag, not pushed.
- Red proofs: provider unit test `FFD5D782` instead of `FF82D7D5` before the fix; generated-JSON test listed the swapped
  materials before the regen; `worn_armor` with the old `skyslime.json` 0/540 pixels (average `#575835`, olive), with the fix
  540/540 (average `#355857`, hue 178-180, saturation 0.38-0.39).
- Datagen: `runData` only changed the 63 material JSONs' `color` line; all 138 equal `v1.21.1-3.11.7`; golden diff OK with
  `-Allow` on `tinkering/materials`.
- T3 battery at `b79fe47ff0` (`-Tags render,gui,armor -Only worn_armor`): build + 877 unit (875 passed, 2 skipped), gametest
  199/199, `worn_armor` alone 2/3 ok + the known `warn: mantle:world_upgrade`, slice `render,gui,armor,smoke` 99/100 ok + the same
  warn, client log checks 0.

## Result (26.2 Mantle, 2026-12-04)

- Commits: Mantle `ce93cba9cc` fix(client) (ARGB decode in `computeAverageColor`, javadoc says ARGB); Tinkers `a03e7b7c65`
  test(mantle) (`TextureColorHelperTest`, 3 tests). No version bump, no tag, not pushed.
- Red proof (test written first, run before the fix): pure red came back `ff0000ff`, pure blue `ffff0000`, the orange's red
  channel `0x20` instead of `0xE0`; 3/3 failed. After the fix 3/3 pass.
- T3 battery at Mantle `ce93cba9cc` + Tinkers `a03e7b7c65` (`Get-VerificationTier`: RUNTIME, slice `render,gui`; run with
  `-Tags render,gui,fluid` since the effect is the fluid fog): Mantle build + Tinkers build, 880 unit (878 passed, 2 skipped),
  gametest 199/199, uitest slice `render,gui,fluid,smoke` 99/100 ok + the known `warn: mantle:world_upgrade`, client log checks 0;
  record `repo/build/battery/ce93cba9cc9655c1f12935be6c68bffbd06cd412.json` (green).
- No uitest covers a computed fog: `fluid_camera_overlay` uses mushroom stew, whose texture has a `color` (`FFCD8C6F`), and
  `FluidTexture#deserialize` reads `calculate_color` only when `color` is white; its PNG average is the same before and after the
  fix (R 135, G 106, B 103). The unit test is the guard.

## Release review (Fable, 2026-12-04) — ship

Range Tinkers `83c9364d66..108321f14b`, Mantle `9add5e66..ce93cba9`. No code finding. Text findings (T0, rule 4) applied in the
plan: 57 fluid textures with a calculated fog, not 69 (F1); 63 material JSONs, not 37 (F3). F2 (release step): Mantle 1.19.2 is
the first 26.2 release with the uitest baseline reset (`9eca2f0a`, `f739a836`: inventory emptied, entities removed between
scenarios); its tag message must say so, the bump commit changes `repo/docs/migration/26.1.2-to-26.2.md:434` "not released yet"
to "released in 1.19.2", and the 26.2 T4 is a full run (no carry-forward).

Facts for the tag messages:
- Tinkers: `ISpriteTransformer#getFallbackColor` is AARRGGBB (the javadoc said AABBGGRR): a custom transformer returning ABGR
  per the old javadoc came out right before and comes out swapped now. Addon JSONs already generated keep the swapped color
  until the addon reruns datagen — do not claim the fix repairs addon materials.
- Mantle: `TextureColorHelper#getAverageColor`, `getItemColor`, `getBlockColor` change output (red/blue); an addon compensating
  the swap must drop the compensation. The fog only changes with the new Mantle; `mantle_range` stays, Tinkers tags say
  "recommended". Do not claim an in-game check of the fog (the guard is a unit test).

Backport acceptance:
- `git rev-parse HEAD:src/generated/resources/assets/tconstruct/tinkering/materials` must be `d04fc0e3dc9f0ae2ac08f218519d25a4d3376093`
  (= `v1.21.1-3.11.7` = 26.2 after the fix) on every line; the pre-fix tree is identical on all lines, so the pick applies clean
  and the line's datagen must then produce no diff.
- 1.21.4 / 1.21.5 / 1.21.8 already have `SKULL_REGION` (336..396 × 318..350) and `SKULL = hued(50, 68, 0.3f, 25)` calibrated on
  the olive color: the pick of `b79fe47ff0` conflicts; replace the predicate with the skyslime one and recalibrate the region.
- `TextureColorHelperTest` adaptations: `SpriteContents` 4-arg on 1.21.4–1.21.8, 6-arg sprite constructor through 1.21.10,
  `ResourceLocation` through 1.21.10. Pick Mantle before Tinkers.

Review deferred (added below as 7–10).

## Result (backports, 2026-12-04)

T4 per line, run in two parts with the same content: `Invoke-Battery -Tier 2 -Datagen -GameTest` (build + unit, runData,
runServerData, golden diff, gametest, jar check) without the uitest lock, then the full uitest under the lock (record
`<sha>-uitest.json` next to `<sha>.json`). Material tree `d04fc0e3…` and no datagen diff on every line below; `mantle_range`
unchanged; `worn_armor` PNG skull teal.

| Line | Mantle (fix / release / guide) | Tinkers (fix / uitest / test / [adapt] / release) | T4 |
|---|---|---|---|
| 26.1.2 | `9d2c5f70` / `7401582e` 1.18.2 / `3278b34c` | `7e6bd97da3` / `4d658d56a7` / `9ddc8c35f6` / `2a1882b962` 3.17.4 | 841 unit (2 skipped), 195/195 gametest, uitest 94/94, log 0 |
| 1.21.11 | `a225da0a` / `3a75f891` 1.17.2 / `360c7883` | `732c2c04d6` / `7f1f377309` / `3369f0bd7f` / `6b4662bc51` 3.16.2 | 820 unit (2 skipped), 164/164, 64/64, log 0 |
| 1.21.10 | `68e32f07` / `aece34d8` 1.16.2 / `b220b643` | `7903131b8c` / `5c156312a5` / `d41160639c` / `6ea409c950` (test: `ResourceLocation`, 6-arg sprite) / `340a505d3b` 3.15.2 | 809 unit (2 skipped), 152/152, 60/60, log 0 |
| 1.21.8 | `d4dc7e6b` / `2edf9b0b` 1.15.4 / `57272059` | `d08836774b` / `555d7f8b72` (conflict: SKYSLIME predicate on the old region) / `39c199d627` / `eb5b4bb881` (test adapt) / `f1cd09359b` (zombie persistence) / `4d47567760` (skull region) / `7dfc57f476` 3.14.5 | 704 unit (2 skipped), 73/73, 54/54, log 0 |
| 1.21.5 | `0fd78d3e` / `386dd0f6` 1.14.4 / `37e70924` | `4fb3a9fe95` / `da3d83524f` / `2544ba67f2` / `b8d992eace` / `d5d7b8df3a` / `b61f5b7439` / `66ab013789` 3.13.6 | 711 unit (2 skipped), 63/63, 41/41, log 0 |
| 1.21.4 | `90291f07` / `43c77053` 1.13.4 / `383eb016` | `1fa4e2ca9f` / `155087222b` / `89ba92a7d5` / `db4848ad6c` / `5e17ac81ff` / `8d05acc011` / `02039f52fb` 3.12.6 | 705 unit (2 skipped), 61/61, 39/39, log: the 31 `particle` warnings (#47; record red on that check only) |

Mutation checks: 26.1.2 both fixes reverted (provider `FFD5D782`, `TextureColorHelperTest` 3/3 red); 1.21.10 the adapted
`TextureColorHelperTest` 3/3 red without the Mantle fix; 1.21.4–1.21.8 both, once per line (`MaterialRenderInfoColorTest` stays
green under the code mutation, as expected: it watches the regenerated JSONs). Tag drafts: `New Tinkers\notes\color-patch-2026-12-04\`.

Pre-M5 lines (1.21.4–1.21.8): T4 through a copy of the battery without datagen that takes the uitest lock, refreshes the assets
and watches the client; `runData` by hand (no content change; the #23 purge restored); `runServerData` not rerun (no server data
change). Skull region 332..390 × 320..329 (522 px), identical geometry on the three lines: with the fix 522/522 (average
`#345656` / `#335655`, hue 178–180, saturation 0.38–0.40), with the old JSON 0/522 (average `#555634`).

## Result (26.2 release, 2026-12-04)

Mantle `a8920add` build 1.19.2 (+ guide line 434 "released in Mantle 1.19.2"), `6c4a0c6c` docs(migration); Tinkers `26da7f5961`
build 3.18.4 (`mantle_range [1.19,)` unchanged). Full T4 at `26da7f5961` on Mantle `a8920add` (record
`build/battery/26da7f596130353ce2555584ff094508383bb742.json`, green): build + 880 unit (2 skipped), runData + runServerData +
golden diff unchanged, gametest 199/199, uitest (OpenGL) 104/105 + the known `warn: mantle:world_upgrade`, client log checks 0,
jar `tconstruct 3.18.4`, `mantle [1.19,)`; material tree `d04fc0e3…`; `worn_armor` skull teal.

## Deferred findings

1. **Mantle `TextureColorHelper#computeAverageColor` has the same ABGR leftover.** *Promoted into this round on 2026-12-04 (user's
   decision); see "Mantle half" and "Result (26.2 Mantle)".* It reads `sprite.getPixelRGBA(0, x, y)` as `0xAABBGGRR` (`cr = argb & 0xFF`), but on 26.2
   `TextureAtlasSprite#getPixelRGBA` returns `contents.getOriginalImage().getPixel(x, y)`, and `NativeImage#getPixel` is
   `ARGB.fromABGR(getPixelABGR(x, y))` (decompiled `neoFormJoined26.2-2`), so the average comes out with red and blue swapped. In
   1.21.1 the same call returned ABGR, so this is a port regression like the provider swap. Effect: the in-fluid fog color of
   every fluid texture with `"fog": {"calculate_color": true}` (`FluidTexture#fogColor`; 57 Tinkers fluid textures with a calculated fog (69 carry the flag; 12 have a non-white `color`), e.g. honey,
   blazing blood, ichor) is red/blue swapped. Fixing it needs a Mantle release on every line (and a guard: a unit test on the
   average of a known sprite, or a uitest camera-in-fluid fog sample). Recommendation: a separate Mantle patch (or an extension of
   this one, if the user prefers one round). The upstream quirk `Color.RGBtoHSB(ca, cr, cg, hsb)` (alpha passed as red, used only
   as a saturation weight) predates the port; leave it.
2. **Count:** 63 generated material JSONs changed, not 37: the top-level folder plus `rock/`, `slimewood/`, `whitestone/`,
   `wood/` and the 16 `wool/` variants (grey-to-sprite fallbacks). After the regen all 138 material JSONs have the same `color` as
   `v1.21.1-3.11.7`. Use 63 (and "every material JSON equals 1.21.1") for the backport golden diffs.
3. **Guard coverage:** `MaterialRenderInfoColorTest` checks only `recolor_sprite` + `grey_to_color` generators (59 materials,
   29 explicit-color exceptions listed in the test). Grey-to-sprite, frames and animated generators (wool, knightslime, queens
   slime, enderbark, fiery, blazewood, ...) fall back to a sprite average that the JSON alone can't recompute; they are covered by
   the golden comparison with 1.21.1 and the provider unit test only.
4. **Harmless leftovers:** `GreyToColorMapping`/`GreyToSpriteTransformer` still call `addABGR(0, 0xFF000000)` (opaque black is
   the same in both packings); `Util#translateColorBGR` is used only by `addABGR`. The stale `AABBGGRR` javadocs on
   `IColorMapping#mapColor` and `ISpriteTransformer#getFallbackColor` were corrected in the fix commit.
5. **No runtime check of a computed fog color.** The Mantle guard is a unit test on `TextureColorHelper`; no uitest puts the camera
   in a fluid whose fog is computed (`calculate_color` with a white `color`, e.g. honey or blazing blood). A camera-in-fluid fog hue
   sample would cover the `FluidTexture` → `ClientTextureFluidType` path end to end; not needed for this fix (that path reads ARGB
   and did not change).
6. **`ColoredBlockModel#swapColorRedBlue`** (Mantle public API) has no caller since the 1.21.11 `BakedColors` port; kept as API.
7. `TextureColorHelperTest` uses uniform images only and does not pin the saturation weighting; a two-pixel case would.
8. `ClientTextureFluidType.fogColor` (`Vector3f`) is never invalidated on resource reload (as on 1.21.1).
9. The mushroom stew sentence in "Result (26.2 Mantle)" means the stew's fog uses its fixed `color`, so the fix cannot change it.
10. The `ToolModel` ammo overlay is still a stub since the 1.21.4 port (out of theme; already a known issue).
11. **Fixed 2026-12-04 in the battery** (Mantle `dbc3b073`, `d1318a86`, `fc2096af`, `79cac6f4`, `695e2b81` + the delta fix; Opus
    review + delta review, self-test 57 → 113 cases, real T2 smoke green with the client picked through the process tree:
    battery pwsh → cmd → wrapper → daemon → client). `Invoke-Battery` holds a machine lock `%LOCALAPPDATA%\NewTinkers\uitest.lock`
    during uitest steps, every Gradle step waits while another process holds it, the uitest step waits for other checkouts' JVMs
    (two empty polls), reruns the line's `DownloadAssets` and runs the client under a watchdog (kill + one retry on a missing
    asset object; `CLIENT STUCK AT STARTUP` otherwise; the `gradlew` tree is stopped when no client is found or Gradle does not
    return). COMMANDS.md "Shared asset index" has the rule for hand-run Gradle. Left (deferred): a millisecond race when two
    batteries take over the same stale lock (atomic rename / held handle); long-lived unrelated Gradle JVMs (IDE daemon) hold the
    JVM wait up to `-JvmWaitSeconds`; the refresh (~110 s per uitest step) could be skipped when the index already is the line's;
    NeoForm folder pick by `LastWriteTime`; PPID reuse could make an orphan cmd of another pair look like the battery's own
    (`CreationDate` parent ≥ child check); the self-test watchdog cases other than `assetonce` wait up to 1800 s if another
    checkout's Gradle runs; the manual lock-check snippet ignores start ticks.
    Original finding: **the uitest lock does not protect the shared asset index.** NeoGradle writes one
    `caches\minecraft\assets\indexes\asset-index.json` for every MC version; a runData / gametest / DownloadAssets of another
    worktree rewrites it at any time, including the ~1.5 min in which a starting client reads it. On 1.21.10 two uitest attempts
    stopped on `Failed to open pack …assets\objects\<hash>` (the index was 1.21.5's) followed by the FATAL
    `mantle:registry already registered` on the reload. Workaround used: under the lock, `DownloadAssets --rerun` right before the
    uitest, with a watchdog killing the client on `Failed to open pack`. Fix candidate: the lock also blocks other worktrees' Gradle
    runs while a client starts, or per-version asset index paths. The same fault hit 1.21.8 (two runs stuck on `broken mod
    state`) and a Mantle build on 1.21.5 (`DownloadAssets`); 3872 of 3910 objects were measured missing during one run. Wants a
    COMMANDS.md line and the watchdog in the official battery.
12. `worn_armor` zombie persistence (`setPersistenceRequired`) is only on 1.21.4–1.21.8: there the scenario failed alone (the
    server despawned the non-persistent zombie, >128 blocks from the player, before the `/tp` arrived). 26.2–1.21.10 pass alone
    (26.2 T3 `worn_armor` alone green); pick it there only if it fails.
13. The skull region checks the tint color, not that the skull is drawn (the slime helmet's back is teal too); same on 26.2.
