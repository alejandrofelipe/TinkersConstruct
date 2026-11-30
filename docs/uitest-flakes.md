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
| 7 | `mantle:baseline_reset` (control) | 2026-11-30, 26.2, phase 4, filtered run `jei_tinker_station_transfer,jei_tool_inventory_transfer,jei_crafting_station_slot,baseline_reset` (once in 7 runs of it) | `control: the dirty state did not land … fishing hook`: no bobber on the client (state dump: entities within 16 blocks = the pig only), every other dirt present | not found; the hook was cast (`new FishingHook(player, …)` flies along the look); the server side was not read then | Steadied: the hook is placed on the ground next to the player with no velocity, and the control reports the server's hooks; green in the 2 runs after it and in the T4. Next occurrence: read the server part of the message |

Cause behind all six: **state that leaks into a scenario**. Since strategy phase 4 (2026-11-30, Mantle `9eca2f0a`) the suite resets a
baseline before every scenario and after the last, verifies it, and writes `<id>.fail.txt` next to the PNG of a failed scenario (Mantle
`repo/docs/COMMANDS.md`, "Baseline reset between scenarios" and "State dump on failure"; self-check `mantle:baseline_reset`).

**Phase 4 replay of the six cases** (reset = what the reset rules out now; dump = what a recurrence would show in one run):

| # | Outcome | Evidence |
|---|---|---|
| 1, 2 | **Practically eliminated** across scenarios (a 2-tick margin plus the reset's verification, not a guarantee): the reset's server half runs 2 ticks after the previous `cleanup` (so its commands practically always land first) and empties the inventory itself, resending every slot, and `prepare` runs only after the reset was seen by the client (about 4 ticks), so a command sent by a `cleanup` would have to arrive more than 2 ticks late, and after the verified reset, to wipe the next setup; one that lands before the verification and leaves state fails the scenario before it. A command sent by a scenario's own `prepare` still races its own `runOnServer` work (COMMANDS "Commands vs `runOnServer`") | `trimmed_armor`, `worn_armor`, `aoe_outline`, `aoe_outline_high_contrast` green in the phase 4 slice and in the T4 |
| 3 | **Impossible**: the reset closes any screen and menu, client and server, and verifies the server player is back on its inventory menu | `mantle:baseline_reset` leaves a server chest menu open; the reset verifies it closed (mutation "reset does nothing": red, `server: menu ChestMenu open`) |
| 4 | **Partly impossible, diagnosed by the dump**: a use-driven zoom ends with the reset's `stopUsingItem` (NeoForge `onStopUsing` → Tinkers `afterStopUsing` clears it); the helmet keybind zoom is Tinkers state the suite cannot reach (the zoom scenarios still stop it in `cleanup`). A leak shows in the dump as `FOV modifier 0.100` | `zoom_*` green in the phase 4 slice and in the T4 |
| 5 | **Not a leak** (the scenario's own iron hook): the reset cannot prevent it; the dump would have named it in the first red run (`effects: [tconstruct:magnetic …]`, the particle count, the bobber in the entity list) and the reset rules out the wrong first hypothesis (particles from an earlier scenario are cleared before every scenario) | rod alone green (icon differences 111 / 0 / 432) |
| 6 | **Impossible** as order dependence: the reset aligns body and head with the spawn yaw before every scenario, so the javelin's starting offset no longer depends on its predecessor. Its own alignment after the teleport stays (a standing body is only clamped to 50° of the head) | "body yaw before aligning": -50.0° alone, -50.0° right after `use_model_shield_blocking`, -50.0° in the slice (before the reset: 50°, 8.4°, 2.5°); the mutation without the realignment shows the world's saved player starts with the body 50° off the head |
