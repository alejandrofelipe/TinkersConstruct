# uitest flake ledger

Scenarios of the `runClientUiTest` suite that failed intermittently or depending on order, with the measured values and the
status. Policy and limits: [`2026-11-30-test-volume-and-resolution-strategy.md`](superpowers/plans/2026-11-30-test-volume-and-resolution-strategy.md)
§8 and `repo/docs/COMMANDS.md` "Red runs".

- **Format:** id, first seen (date, line, run), symptom with the measured values, hypothesis / cause, status.
- **Quarantine:** a scenario seen flaky twice without a fix keeps running but records `warn: flaky: …`. At most 3 in
  quarantine, none for longer than one patch or one milestone, never the only guard of a shipped fix; it does not count as
  coverage in `boundary-contracts.md` until it is back. Nothing is quarantined today (the suite has no quarantine tag yet).
- **Certification with a flake:** at most 2 scenarios, each green alone twice and with its predecessor, none the only guard
  of a fix shipping in the release; each needs an entry here.
- **Seed:** the six known cases of strategy §8.1. Their first-seen dates and run ids were not re-derived for the seed; the
  symptom values are the ones recorded in the strategy and the plans it cites. Fill in the date/run when an entry is next touched.

| # | Id | First seen | Symptom (measured) | Cause / hypothesis | Status |
|---|---|---|---|---|---|
| 1 | `tconstruct:trimmed_armor` | date/run not recorded | red intermittently in the full run | `clear @s` sent as a command in the previous scenario's `cleanup` raced the next scenario's `runOnServer` setup and wiped the armor it equipped | Fixed 2026-11-27 (post-M7 uitest UX batch, Mantle `9749803e`): `UiTestContext#clearInventory()` through `runOnServer`; guard `mantle:clear_inventory` |
| 2 | `tconstruct:aoe_outline_high_contrast` | date/run not recorded | red intermittently, same pattern as #1 (tool wiped) | same `clear @s` race as #1 | Fixed 2026-11-27 with #1 (Mantle `9749803e`) |
| 3 | `tconstruct:trimmed_armor` (second case) | M8 Phase 4 (2026-11-28), Vulkan subset `render,fluid,book,smoke`, twice in a row right after `dynamic_item_icons` | `worn HELMET lacks its trim, found air`: armor set later never reached the client | the melter menu opened through `useBlock` was left open on the server: the client-only `setScreen(null)` did not close it, and the server syncs only the open menu | Fixed in M8 Phase 5 (Mantle `55c5169e`): `UiTestContext#setScreen(null)` closes the container on the server too; guard `mantle:menu_close` |
| 4 | zoom scenarios (`zoom_*`) | date/run not recorded | passed or failed depending on the scenario that ran before them | order dependence (leaked state); fixed inside each scenario | Fixed per scenario; the suite does not reset the baseline between scenarios |
| 5 | rod control scenario | 2026-11-30, 26.2 and 26.1.2, 3.18.2 patch (2 red full runs, then a diagnostic run) | control region counted 9 px (expected 0) in some full runs; cost 4 full runs across two lines | the scenario's own iron hook adds Magnetic particles seen through a translucent hotbar slot; the first stated cause ("particles left by an earlier scenario") was wrong | Fixed: steadied in the scenario on both lines (3.18.2) |
| 6 | javelin scenario | 2026-11-30, 26.1.2 backport of 3.18.2 (steadied in `42f7e001a8`: limit 150 -> 350) | throwing frame up to 184 px right of the raised hand against a limit of 150; later failed when run alone, passed in the full order | body yaw offset left by the previous scenario (yaw log: 50° alone, 8.4° after the shield scenario, 2.5° in the full run); the first stated cause ("the body keeps turning") was wrong: the 3.18.2 release review only refuted it | Fixed inside the scenario (`fc5d164c9e`: body faced forward, iron head checked) |

Open cause behind all six: **state that leaks into a scenario**. Suite-level hardening (baseline reset per scenario, state dump
on failure; strategy §8.7 and tooling item 4) is planned, not built.