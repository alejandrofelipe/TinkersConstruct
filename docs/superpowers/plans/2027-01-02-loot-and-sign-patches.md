# Loot injection and sign item data patches (all released lines before 26.3)

Opened 2027-01-02. Decided by the user on 2027-01-01 (loot fix on all eight lines) and 2027-01-02 (the sign fix goes into the same
patches); source: "Deferred findings" of [`2026-12-04-m9-26.3-port.md`](2026-12-04-m9-26.3-port.md). Goal: one patch release per line
with two Mantle fixes already released on 26.3, and their Tinkers tests. 26.2 first, then down the lines.

## Fixes

**A. Loot injections** (Mantle `a9df8d4c` + its javadoc `fedc8ad7`; Tinkers tests `a8ebdf7476`). `data/<namespace>/mantle/loot_injectors`:

- NeoForge posts `LootTableLoadEvent` while the reloadable registries load, before the reload listeners exist. So `LootTableInjector` had no
  data on a world's first load, and the previous load's data after `/reload`. Now its listener adds the entries to the tables of the same load.
- NeoForge names an unnamed pool `main` only if it is the table's only one, else `pool<i>`. `main` now also finds `pool0`.
- Effect for players: the Tinkers loot appears in vanilla chests, fishing, bartering and hero gifts. New loot only in chests opened after the update.
- Addons: injected entries are not visible to `LootTableLoadEvent` handlers any more, and `LootTableInjector` no longer implements
  `IEarlyReloadListener` (`INSTANCE`, `init()`, `FOLDER` and the listener id stay).

**D1. Sign item data** (Mantle `dbe20443`, without its 26.3 guide hunk; Tinkers tests `e21f891455`). `mantle:sign` and `mantle:hanging_sign` were
registered without the op-only flag, so the `block_entity_data` of a placed sign item, click commands included, applied for every player. A
sign runs its commands with operator permissions. Now the data applies only for an operator in creative mode, as for vanilla's signs.

## Rules

- **Small patch** (COMMANDS.md "Review findings"): one theme by the user's decision, five source commits on the newest line (`fedc8ad7` is docs only).
  One Fable review of the whole candidate on 26.2 plus a read-only delta review of its fixes. Then, per line: version bump and one T4.
- Before the review each line runs T3 and no bump. `Get-VerificationTier` says T4 because of `Mantle.java` and `TinkerGameTestRegistration`; that is the line's one T4.
- Each line proves its tests red without the fixes.
- 1.21.1 gets only fix A: there `BlockEntity#onlyOpCanSetNbt` is inherited from `SignBlockEntity`.

## Lines

Versions in *italics* are the expected next patch, to confirm when the line starts. `mantle_range` stays as it is on every line: **the fixes are in
Mantle only, so a Tinkers patch with an older Mantle does not have them.** Recommend the new Mantle in the release notes.

| Line (branch) | Fixes | Mantle | Tinkers | Mantle commits | Tinkers commits | Status |
|---|---|---|---|---|---|---|
| 26.2 | A, D1 | 1.19.2 → 1.19.3 | 3.18.4 → 3.18.5 | `0afdc1ac`, `b6e1dfd4`, `5002889d` | `7776addf1c`, `1011bd3e6a`, `a7196e21f4`, `8d40b5e21f`, `4140ee0046` | T3 green, pushed; waiting for the review, then bump + T4 |
| 26.1.2 | A, D1 | 1.18.2 → *1.18.3* | 3.17.4 → *3.17.5* | | | not started |
| 1.21.11 | A, D1 | 1.17.2 → *1.17.3* | 3.16.2 → *3.16.3* | | | not started |
| 1.21.10 | A, D1 | 1.16.2 → *1.16.3* | 3.15.2 → *3.15.3* | | | not started |
| 1.21.8 | A, D1 | 1.15.4 → *1.15.5* | 3.14.5 → *3.14.6* | | | not started |
| 1.21.5 | A, D1 | 1.14.4 → *1.14.5* | 3.13.6 → *3.13.7* | | | not started |
| 1.21.4 (`1.21.3`) | A, D1 | 1.13.4 → *1.13.5* | 3.12.6 → *3.12.7* | | | not started |
| 1.21.1 | A | 1.12.3 → *1.12.4* | 3.11.7 → *3.11.8* | | | not started |

## Results: 26.2

- **Confirmed in the sources:** `ReloadableServerResources.loadResources` and `ReloadableServerRegistries.scheduleRegistryLoad` (event before the listeners);
  `CommonHooks.lootPoolsCodec` in the NeoForge 26.2.0.95 jar (`main` for a list of one, else `pool<i>`, pools removed by conditions counted);
  `BlockItem.updateCustomBlockEntityTag`, `BlockEntityType#onlyOpCanSetNbt` and `BlockEntityTypes.OP_ONLY_CUSTOM_DATA` (vanilla marks its signs with this set; a mod type
  uses the constructor flag, and Mantle's adapter passes `false`).
- **Mantle picks unchanged** in the code. **Tests adapted:** loot entries take a `functions` list, `Pack::open` gives one pack, other constructor arguments of
  `ReloadableServerResources` and `AddServerReloadListenersEvent`; the sign text and the wax are in `block_entity_data`, so the test asks that the whole text is ignored below op 2.
- **Red without the fixes:**

  | Test | Original Mantle code | Partial mutation |
  |---|---|---|
  | `loot_injections_present_on_first_load` | red, 32 of 32 entries missing | red, 20 of 32 (no `main` fallback) |
  | `loot_injections_survive_reload` | red, 20 of 32 | red, 20 of 32 (same) |
  | `loot_injections_read_the_loading_datapacks` | red | red (same) |
  | unit `LootPoolInjectionTest#main_severalPools_isTheFirst` | red | not run |
  | `sign_item_data_needs_op_2` | red: at op 0 the click command ran | red for the hanging sign (only its flag removed) |
  | `loot_injections_roll_usable_items` | green | red (a tool entry without its materials function) |
  | `plain_sign_placed_and_edited_without_op` | green | red (sign without an editor) |

  An injection that names an enchantment and a loot table was also dropped by the original code (28 of 29 files loaded); it loads now.
  The last two are not evidence for the fixes: they guard what players now find, and that plain signs still work. The other four cases of `LootPoolInjectionTest` also
  pass on the original code; they pin the naming that the fallback must not change.
- **T3** at Mantle `5002889d` / Tinkers `4140ee0046`: green. Both builds, 890 unit (888 + 2 skipped), 224 / 224 gametest, `wood_signs` + `sign_edit_screen_*` 6 / 7
  and `smoke` 12 / 13 (the other result is the known `warn: mantle:world_upgrade` in both), client log checks 0. Record: `nt-m9-guards\repo\build\battery\5002889d….json`.

## Notes for the next lines

Simulated with `git merge-tree`, not built:

- **26.1.2, 1.21.11:** the Mantle code merges; drop the 26.3 guide file from `dbe20443`. Pick the Tinkers tests from **26.2** (they have the older
  loot keys and sign API). `TinkerGameTestRegistration` conflicts: these lines lack the M9 guard classes, so add only `LootInjectionGameTests`.
  On 1.21.11 the `ReloadableServerResources` constructor likely has no `newComponents` argument (26.1 added the component initializers).
- **1.21.10 and older:** `LootTableInjector` conflicts (`ResourceLocation`). `PermissionGameTests` does not exist (permission sets are 1.21.11): the sign tests need another class.
  1.21.8 and older have no `TypedEntityData`. 1.21.4 and 1.21.1 have no `TinkerGameTestRegistration` (they use `@GameTest`), and 1.21.1 no `ContextKey.OPS`.

## Review: 26.2

Fable, pass 1 (2027-01-02) over Mantle `15d97aa6..5002889d` and Tinkers `37e9dbe17e..4140ee0046`: **SHIP**, no blocker. Its one finding for this release (the 26.2
guide did not name the changes addons see, and `utilities.md` called the class itself a listener) is fixed in a docs commit before the bump. Same text on the next lines.

## Deferred findings

- **`LootInjectionGameTests#load` leaves static state of its fake load behind** (T2): it posts a real `AddServerReloadListenersEvent`, so the handlers of other managers
  (`ModifierManager`, `MaterialRegistry`, `FluidEffectManager`, ...) keep the condition context of that load. Nothing reads it outside a reload today. Restore it, or correct the
  javadoc ("Only Mantle's injector runs" is true for the listeners, not for the handlers). Also on 26.3.
- **Injected entries are not validated** (vanilla validates the tables before the listeners): a wrong id in an injected `minecraft:loot_table` entry gives no message.
- `docs/boundary-contracts.md` lists `loot_injections_roll_usable_items` with the tests that prove the fix; it only guards the content.
- **Loot balance, now that the injections apply** (data as generated, not changed): the lodestone of `bastion_bridge` drops from 100 % to 50 % with slimy loot on, the
  `pillager_outpost` crossbow shares its pool with the war pick, and the swasher of `buried_treasure` is at 40 %, not the 50 % its comment says.
