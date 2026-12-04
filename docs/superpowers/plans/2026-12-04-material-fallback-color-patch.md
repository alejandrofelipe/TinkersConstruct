# Material fallback color patch (all lines 1.21.4 – 26.2)

Opened 2026-12-04 at the user's request ("Sim, abrir o patch"), from deferred finding 48 of
[`2026-11-30-backport-propagation-analysis.md`](2026-11-30-backport-propagation-analysis.md).

## Bug

`AbstractMaterialRenderInfoProvider#getBuilder` derives a material's render info `color` from
`spriteInfo.getTransformer().getFallbackColor()` when the provider gives no explicit `.color(...)`, and swaps red and blue
("colors are in AABBGGRR format, we want AARRGGBB"). The M1 port (1.21.4) made the sprite pipeline ARGB-native
(`GreyToColorMapping` / `GreyToSpriteTransformer`: "NativeImage now works in ARGB packing"), so the fallback color is already
ARGB and the swap now breaks it. Introduced by `59783ea543` (data(tinkers): regenerate datagen for 1.21.4); every Tinkers tag
from `v1.21.4-3.12.0` to `v26.2-3.18.3` ships it. 1.21.1 is not affected.

Effect: 37 generated `assets/tconstruct/tinkering/materials/*.json` carry a byte-swapped top-level `color` (e.g. skyslime
`FFD5D782` instead of `FF82D7D5`, blaze `FF00C1FF` instead of `FFFFC100`, blood `FF0000B8` instead of `FFB80000`); materials with
an explicit `.color(...)` (cobalt, ...) are right. The `color` is `MaterialRenderInfo#vertexColor`, used where no material
texture exists: the slimeskull's embedded skull (`SlimeskullArmorModel`: olive instead of teal), the armor texture fallback tint
(`MaterialArmorTextureSupplier`), the fishing hook fallback tint (`CombatFishingHookRenderer`) and the tool part fallback
tint. Generated textures themselves are right (they don't go through the swap). Addon datagen using the provider inherits the bug.

## Fix

1. `AbstractMaterialRenderInfoProvider#getBuilder`: use the fallback color as is (ARGB), keep the `0xFFFFFFFF` skip; fix the
   comment. Regenerate client datagen: only the 37 material JSONs change, each back to its 1.21.1 value (golden: compare with
   `v1.21.1-3.11.7`, materials present on both).
2. Guards (red without the fix):
   - unit test: the provider's builder writes the palette's grey 216 color unswapped for a `RecolorSpriteTransformer` /
     `GreyToColorMapping` material (ARGB in, same ARGB out);
   - unit test over the generated JSONs: for every material whose generator is a color mapping palette with a grey 216 entry,
     the top-level `color` equals that entry (catches a stale regen on any line);
   - uitest: `worn_armor` asserts the slimeskull skull is teal (hue band of skyslime), recalibrating the SKULL predicate that
     lines 1.21.4–1.21.8 calibrated on the olive color.
3. Datagen per line: 1.21.10+ through the battery's datagen step; 1.21.4–1.21.8 by hand, each side alone (#23).

## Lines, versions, verification

Tinkers only (no Mantle change; `mantle_range` unchanged on every line):

| Line | Worktree | Branch | Tinkers |
|---|---|---|---|
| 26.2 | `New Tinkers\tinkers` | `26.2` | 3.18.3 → **3.18.4** |
| 26.1.2 | `nt-bp-2612` | `26.1.2` | 3.17.3 → **3.17.4** |
| 1.21.11 | `nt-bp-12111` | `1.21.11` | 3.16.1 → **3.16.2** |
| 1.21.10 | `nt-bp-12110` | `1.21.10` | 3.15.1 → **3.15.2** |
| 1.21.8 | `nt-bp-1218` | `1.21.8` | 3.14.4 → **3.14.5** |
| 1.21.5 | `nt-bp-1215` | `1.21.5` | 3.13.5 → **3.13.6** |
| 1.21.4 | `nt-bp-1214` | `1.21.3` | 3.12.5 → **3.12.6** |

**Small patch** (one theme, about four commits on the newest line): one Fable review of the whole 26.2 candidate plus a
read-only delta review of the fixes; backport adaptations are checked by each line's T3. Order: 26.2 (fix + guards + regen, T3)
→ review → picks with `Invoke-Backport` onto the other six lines (T3 each; uitest serialized by the lock) → bump → T4 per line →
tags only with the user's OK. Tag messages from this plan, not from cherry-picked bodies.

## Deferred findings

(none yet)
