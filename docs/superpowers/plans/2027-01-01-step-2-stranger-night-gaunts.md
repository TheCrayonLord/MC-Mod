# Step 2: The Stranger and Night-Gaunts Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the stranger (three forms, half hidden behind cover, at the window, sometimes leaving a torn page) and night-gaunts (snatch, carry, drop; held back by a roof or a warding lantern) to the Eldritch Horror mod.

**Architecture:** As in step 1: decisions live in pure Java under `core`, and thin adapters in `world`, `entity`, `net`, `item`, `block`, `command` and `client` apply them to the game. The stranger is never a server entity: the server picks the place and runs the sighting, and each sighting is shown to one player only by a payload, as step 1's phantom is. Night-gaunts are real entities that spawn by the group's stage and carry the player as a passenger.

**Tech Stack:** Minecraft 26.4.1 (Java 25), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib 5.6, JUnit 5, Fabric game tests. Python 3 with numpy and Pillow for generated models, textures and pictures.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (the stranger and night-gaunts in 5.3; 5.4; 5.6; 5.9; 5.10). Earlier decisions: `docs/step-1-decisions.md`. API names found so far: `docs/dev/api-notes-26.4.1.md`.

## Global Constraints

- Mod id `eldritchhorror`; base package `io.github.thecrayonlord.eldritchhorror`.
- `core` imports nothing from `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Every gameplay number is a `HorrorConfig` setting with validation in `sanitized()` (lower and upper limits; a bad value falls back to its default) and a test. No gameplay number is a literal in an adapter.
- New fields in saved data use optional codec fields, so worlds saved by step 1 load. A settings file written by step 1 gains the new settings at their defaults and keeps its existing values.
- Server-authoritative. Nothing ever tells a player their sanity, their stage or their night count, except the operator-only `/eldritch status`.
- The common source set references no client-only class. The mod must start on a dedicated server.
- No creature added here breaks, places or changes a block. (The warding lantern is a block the player places.)
- The stranger never attacks, never speaks, and is never seen standing in the open.
- Night-gaunts are silent: they have no ambient, hurt or wing sound.
- Dying only loses items. Night count and sanity survive death, a night-gaunt carry included.
- Nothing from any other mod is copied: no code, model, texture or sound. Vanilla textures are not copied into this mod either; the "almost a villager" form is our own model and our own texture.
- Models stay as GeckoLib/Blockbench JSON written by a script in `tools/`, so they can be regenerated and adjusted by hand. Each creature's pictures go in `docs/art/<creature>/` for Levi's approval; what is in the game before that approval is a proposal and says so in the notes.
- No model name or identifier of any AI system in code, comments, commit subjects or docs.
- `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` before Gradle. `./gradlew test` runs unit tests, `./gradlew runGameTest` the game tests, `./gradlew build` both. A new game-test class must be listed in `src/gametest/resources/fabric.mod.json`. Only one Gradle build runs in the tree at a time.
- Game tests must not depend on the natural schedule: `GameTestSetup` holds every natural countdown (screecher, stranger, night-gaunt) off for the test world, and each test that changes shared state restores it.

## Review Focus

1. **Logging out, dying or changing dimension while carried.** A person expects to come back standing on the ground, not inside a block or falling to their death on login, and no night-gaunt is left hovering with nothing. Test in Task 6.
2. **Where the drop lands.** Never over lava, fire, the void or inside blocks, and the fall is survivable by an unarmoured player at full health. Test in Task 5.
3. **The stranger caught in the open.** If its cover is broken, or the player circles round before it has finished slipping away, it vanishes at once; it never peeks nearer than the slip distance and is never seen nearer than the vanish distance. Test in Task 2.
4. **Friends.** One player's stranger is never sent to another player. Night-gaunts follow the lowest stage among players close together, so a newcomer beside a veteran is not snatched before stage 3. Tests in Tasks 2 and 6.
5. **Worlds and settings from step 1.** A step 1 save loads with no stranger or night-gaunt state, and a step 1 settings file keeps its values and gains the new ones. Tests in Tasks 1 and 4.

## Decisions made for this plan

Levi was away when this plan was written. These follow the design where it speaks and are the smallest reasonable choice where it does not. Each is copied to `docs/step-2-decisions.md` in Task 9.

- **A sighting belongs to one player.** Friends standing together do not see each other's stranger. This fits hidden sanity and lets the form follow that player's own sanity. Cost if wrong: making sightings shared means sending the payload to nearby players and choosing whose sanity picks the form.
- **The stranger also appears at night**, in its tall pale form, since the decided mapping gives it a night form. Never while a screecher visit is near the player.
- **Low sanity** for the form mapping means sanity tier 2 or worse.
- **What it leaves** is a torn page with one short line of lore. The six lines are drafts for Levi's review. Pages are the first piece of lore delivery; the journal that collects them comes later.
- **Night-gaunts do not hurt directly.** The snatch ignores armour because it is not damage; the harm is the fall and being lost.
- **Hitting it while carried makes it let go early**, from higher up. That is the price of fighting back.
- **The lantern from 5.4 protects a place, not a person.** It is a block; night-gaunts will not swoop at anyone within its radius. A lantern carried in the hand does nothing, so nobody becomes immune by gear.
- **Night-gaunts leave the screecher's quarry alone** while a visit is near, and do not take players who are asleep, gliding, in creative or spectating.

---

## File Structure

```
src/main/java/io/github/thecrayonlord/eldritchhorror/
  core/StrangerForm.java        which of the three forms a sighting takes
  core/CoverGeometry.java       where it stands to be half hidden, and where it slips to
  core/StrangerSighting.java    the course of one sighting: peeking, slipping, gone
  core/GauntRules.java          whom a night-gaunt may take, and when it gives up
  core/GauntFlight.java         the course of one carry: climb, cruise, descend, drop
  core/HorrorConfig.java        (modify) new settings
  world/StrangerDirector.java   per-player countdown, finding cover or a window, running sightings
  world/StrangerCover.java      world queries: cover columns, windows, lines of sight, villages
  world/GauntDirector.java      per-player countdown, spawning by group stage, caps
  world/GauntDropPoint.java     world queries: a safe place to set the player down
  world/WardingLanterns.java    is a position within reach of a placed lantern
  entity/StrangerEntity.java    display only; never added to a server world
  entity/NightGauntEntity.java  flying, swoop, snatch, carry, drop, leave
  entity/ModEntities.java       (modify)
  net/StrangerPayload.java      appear / slip / gone, to one player
  item/ModItems.java            (modify) torn_page, gaunt_hide, warding_lantern
  block/ModBlocks.java          warding_lantern
  command/EldritchCommand.java  (modify) stranger and gaunt subcommands, status lines
src/client/java/.../client/
  StrangerManager.java, StrangerRenderer.java, StrangerModel.java
  NightGauntRenderer.java, NightGauntModel.java
tools/
  creature_assets.py            shared helpers split out of make_screecher_assets.py
  make_stranger_assets.py, make_night_gaunt_assets.py, make_item_textures.py
  render_creature.py            render_screecher.py made general (any creature, any pose)
docs/art/stranger/, docs/art/night-gaunt/
docs/playtest-step-2.md, docs/step-2-decisions.md
```

---

### Task 1: Settings and rules for the stranger

**Files:**
- Modify: `core/HorrorConfig.java`, `src/test/.../core/HorrorConfigTest.java`, `ConfigIOTest.java`
- Create: `core/StrangerForm.java`, `core/CoverGeometry.java`, `core/StrangerSighting.java`
- Test: `src/test/.../core/StrangerFormTest.java`, `CoverGeometryTest.java`, `StrangerSightingTest.java`

**Interfaces:**
- Produces:
  - Settings (name, default, allowed range): `strangerMinMinutes` 20 (1..600), `strangerMaxMinutes` 45 (min..600), `strangerRetrySeconds` 30 (5..600), `strangerMinDistance` 24 (8..96), `strangerMaxDistance` 48 (min..128), `strangerSlipDistance` 18 (4..min distance), `strangerSlipTicks` 30 (5..200), `strangerLifetimeSeconds` 90 (5..600), `strangerViewAngle` 70 (10..180, degrees either side of where the player looks), `strangerSearchTries` 24 (1..200), `strangerLowSanityTier` 2 (1..3), `strangerVillageDistance` 48 (8..128), `strangerWindowChance` 0.5 (0..1), `strangerWindowReach` 10 (3..32, how far from the player a window may be), `strangerWindowVanishDistance` 3 (1..reach; was 5, changed by a later decision), `strangerSeenAngle` 15 (1..90), `strangerDuskTicks` 1200 (0..6000), `strangerVanishDistance` 8 (1..slip distance), `strangerWindowLifetimeSeconds` 40 (5..600), `strangerLeaveChance` 0.25 (0..1).
  - `enum StrangerForm { HAT_AND_COAT, ALMOST_VILLAGER, TALL_PALE; static StrangerForm choose(boolean night, boolean dusk, boolean nearVillage, int sanityTier, HorrorConfig c) }`. Tall pale if night or `sanityTier >= c.strangerLowSanityTier()`; otherwise almost a villager if dusk or near a village; otherwise hat and coat. `double height()`: 1.9, 1.9 and 2.9; cover must be at least that tall, rounded up.
  - `record CoverGeometry.Spots(double hideX, double hideZ, double peekX, double peekZ, float yawToViewer)` and `static Spots CoverGeometry.behind(double viewerX, double viewerZ, int coverX, int coverZ, boolean leftSide)`. The hiding spot is the point exactly one block beyond the cover block's centre, on the line from the viewer through that centre (not snapped to a column); the peeking spot is to the side of it, at right angles to that line, by the cover's half-width as seen from the viewer plus 0.05 (`0.5 * (|awayX| + |awayZ|) + 0.05`), so the figure is half hidden at every angle; the yaw faces the viewer.
  - `enum StrangerSighting.Phase { PEEKING, SLIPPING, GONE }` and `static Phase StrangerSighting.next(Phase now, int ticksInPhase, double distance, boolean coverStands, boolean hideSpotInView, boolean viewerGone, int age, HorrorConfig c)`:
    - anything → GONE if `viewerGone`, or `!coverStands`, or `age >= strangerLifetimeSeconds * 20`;
    - anything → GONE at once when `distance <= strangerVanishDistance` (setting added in Task 2: default 8, 1..slip distance);
    - PEEKING → SLIPPING when `distance <= strangerSlipDistance`, or when its covered side comes into view (`bodyExposed`, a parameter added in Task 2);
    - SLIPPING → GONE when `ticksInPhase >= strangerSlipTicks`, or at once if `hideSpotInView`.
  - `static Phase StrangerSighting.nextAtWindow(int age, double distance, boolean windowStands, boolean inView, boolean wasSeen, boolean viewerGone, HorrorConfig c)`: GONE if `viewerGone`, `!windowStands`, `distance <= strangerWindowVanishDistance`, the player had seen it and now has no line of sight to it (`wasSeen && !inView`), or `age >= strangerWindowLifetimeSeconds * 20`; otherwise PEEKING.

- [ ] **Step 1:** Unit tests. `StrangerFormTest`: the eight combinations of night/dusk/village at tier 0, tier 2 by day gives TALL_PALE, and tier 1 by day with `strangerLowSanityTier` 1 gives TALL_PALE. `CoverGeometryTest`: viewer at (0,0.5), cover at (10,0): hide spot (11.5, 0.5), peek spot (11.5, 0.5 ± 0.55) by side, yaw faces −X; a diagonal case where the hide spot, cover centre and viewer are collinear within 0.01 and the peek spot is about 0.757 from the hide spot. `StrangerSightingTest`: one test per rule above, plus "a slip that is watched to the end still ends at `strangerSlipTicks`". `HorrorConfigTest`: each new setting below its lower limit, above its upper limit, and each relationship (`strangerMaxMinutes < strangerMinMinutes`, `strangerSlipDistance > strangerMinDistance`, `strangerWindowVanishDistance > strangerWindowReach`) falls back to the default with one warning. `ConfigIOTest.stepOneFileKeepsItsValuesAndGainsTheNewOnes`: a file holding only `{"omenRadius": 20}` loads with `omenRadius` 20 and `strangerMinMinutes` 20.
- [ ] **Step 2:** Run `./gradlew test`; the new tests fail to compile.
- [ ] **Step 3:** Add the settings to `HorrorConfig` (record components, `defaults()`, `sanitized()`, and the JSON read and write in `ConfigIO` in the existing pattern) and write the three classes.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Add the stranger's settings and rules".

### Task 2: Sightings behind cover

**Files:**
- Create: `world/StrangerDirector.java`, `world/StrangerCover.java`, `net/StrangerPayload.java`
- Modify: `item/ModItems.java` (`torn_page`), `EldritchHorror.java`, `command/EldritchCommand.java`, `world/PlayerHorror.java` or a new attachment, `assets/eldritchhorror/lang/en_us.json`, item model and texture files, `tools/make_item_textures.py`
- Test: `src/gametest/.../StrangerGameTest.java`, `GameTestSetup.java`, `CommandGameTest.java`

**Interfaces:**
- Consumes: Task 1; `NightTracker.isNight`, `PlayerHorror.get`, `SanityModel` tier, `ScreecherDirector.isVisitNear`, `TestPlayers` (mock players and the packets they receive).
- Produces:
  - `record StrangerPayload(int action, Vec3 peek, Vec3 hide, float yaw, int form, int slipTicks)` with actions `APPEAR = 0`, `SLIP = 1`, `GONE = 2`, registered server-to-client as `eldritchhorror:stranger`.
  - `StrangerDirector.register()`, `StrangerDirector.tick(ServerPlayer)`, `static boolean StrangerDirector.appear(ServerPlayer)` (forces a cover sighting now; false if no cover was found), `static boolean StrangerDirector.hasSighting(ServerPlayer)`, `static void StrangerDirector.end(ServerPlayer)`.
  - `StrangerCover.findCover(ServerPlayer, StrangerForm, HorrorConfig) -> Optional<Place>` (changed by a later decision), `StrangerCover.nearVillage(ServerLevel, BlockPos, int)`, `StrangerCover.canSee(ServerPlayer, Vec3 feet, double height)`.
  - A saved per-player countdown in ticks until the next sighting (optional codec field, so step 1 saves load; a player without one draws a fresh value). It runs only while the player is alive, not spectating, in the Overworld and not underground.
  - `ModItems.TORN_PAGE`: stacks to 1, carries a page number 1 to 6 in a data component, and its tooltip shows that page's line (`item.eldritchhorror.torn_page.line.1` … `.6`).
  - `/eldritch stranger appear <player>`: replies `The stranger is watching <name>` or fails with `No cover near <name>`, `The stranger is already watching <name>` or `The stranger will not come to <name> now` (changed by a later decision). `/eldritch status` gains a line with the seconds until that player's next sighting.

**Rules the adapter applies:**
- Cover is a column, as tall as the form (two blocks, or three for the tall one; changed by a later decision), of full-cube, sight-blocking blocks (a trunk, a wall corner) standing on the surface between `strangerMinDistance` and `strangerMaxDistance` from the player and within `strangerViewAngle` of where they look. Up to `strangerSearchTries` random candidates are tried per attempt. A candidate is accepted when: both spots have a sturdy floor and as many blocks of air; from the player's eyes the hiding spot is not visible at foot, waist or head height; and the peeking spot is visible at head height. If none is found, try again in `strangerRetrySeconds`.
- No sighting starts while `ScreecherDirector.isVisitNear` is true for the player, or while they already have one. A visit that comes near ends a sighting (changed by a later decision).
- On start, send APPEAR to that player only, with the form from `StrangerForm.choose`. Each tick, feed `StrangerSighting.next`; on SLIPPING send SLIP, on GONE send GONE. `coverStands` is rechecked from the world every tick; `hideSpotInView` is the three-height test again.
- On GONE after a slip (not after broken cover, a timeout, or the viewer leaving), with chance `strangerLeaveChance`, drop one torn page with a random page number as an item at the peeking spot.
- The viewer is gone if they log out, die, change dimension or go into spectator. A sighting is not saved: after a restart there is none.
- The six draft lines, for Levi's review:
  1. "We counted the nights at first. Then we stopped wanting to know."
  2. "It is not coming. It was always here. We are only now loud enough to wake it."
  3. "Aldous says the tall one in the field is a scarecrow. We have no scarecrow."
  4. "Do not go to look. It wants you to go and look."
  5. "The sound came from the hills again. The dogs would not come out from under the house."
  6. "If you are reading this, someone stood where you are standing, and watched you, and left it."

- [ ] **Step 1:** Game tests in `StrangerGameTest`, built on a flat area with a two-block-wide, three-high wall segment placed 30 blocks in front of a mock player:
  - `appearsHalfHiddenBehindCover`: after `appear`, the player received one APPEAR; the hide spot is hidden and the peek spot visible from the player's eyes (assert with `StrangerCover.canSee`); its distance is within the min and max.
  - `noCoverNoSighting`: on bare flat ground `appear` returns false and nothing is sent.
  - `slipsAwayWhenApproached`: moving the player to within `strangerSlipDistance` sends SLIP, then GONE `strangerSlipTicks` later.
  - `vanishesIfCoverIsBroken`: removing the wall sends GONE on the next tick (Review Focus 3).
  - `vanishesIfCircledDuringTheSlip`: during SLIPPING, moving the player to where the hide spot is in view sends GONE at once (Review Focus 3).
  - `seenByOnePlayerOnly`: a second mock player standing beside the first receives no stranger payload (Review Focus 4).
  - `leavesAPageSometimes`: with `strangerLeaveChance` 1 a torn page item lies at the peek spot after the slip; with 0 there is none; none after broken cover.
  - `notDuringAVisit`: with a screecher visit near, `appear` returns false.
  - `countdownRunsOnlyOnTheSurface`, `countdownSurvivesDeathAndRelog`, `formFollowsSanityAndTime` (tier 2 by day sends TALL_PALE; dusk sends ALMOST_VILLAGER; day at full sanity sends HAT_AND_COAT).
  - `CommandGameTest`: the two replies, and the new status line.
- [ ] **Step 2:** Run `./gradlew runGameTest`; they fail.
- [ ] **Step 3:** Implement. `GameTestSetup` sets every test player's stranger countdown out of reach.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five times in a row.
- [ ] **Step 5:** Commit: "Let the stranger watch from behind cover".

### Task 3: The stranger at the window

**Files:**
- Modify: `world/StrangerDirector.java`, `world/StrangerCover.java`, `command/EldritchCommand.java`
- Test: `StrangerGameTest.java`, `CommandGameTest.java`

**Interfaces:**
- Consumes: Tasks 1 and 2; `NightTracker.hasOpenSky`.
- Produces: `StrangerCover.findWindow(ServerPlayer, StrangerForm, HorrorConfig) -> Optional<Window>` (changed by a later decision); `static boolean StrangerDirector.appearAtWindow(ServerPlayer)`; `/eldritch stranger window <player>` replying `The stranger is at <name>'s window` or failing with `No window near <name>`.

**Rules:**
- A window is a glass block or glass pane (any colour; use the block tags the game provides) within `strangerWindowReach` of the player, at the player's eye height or one above or below, that the player has a clear line to, where the player has no open sky above them and the block just beyond the glass, away from the player, is the head space of a spot with a sturdy floor, as many blocks of air as the form is tall, and open sky (changed by a later decision).
- It stands at that spot, facing the player. It is sent as APPEAR with `peek == hide` and is never sent SLIP.
- When a sighting falls due and a window is found, it is a window sighting with chance `strangerWindowChance`; otherwise a cover sighting is tried, and if that finds nothing and a window exists, the window is used.
- Each tick apply `StrangerSighting.nextAtWindow`. `inView` is a clear line from the player's eyes to its head, or to its chest if the window frames only that; `wasSeen` becomes true once the player has looked within `strangerSeenAngle` of it while in view. It also ends if the player could see any of it with no glass between, or has no roof over them (changed by a later decision). A window sighting leaves nothing behind.

- [ ] **Step 1:** Game tests with a small roofed hut with one glass block in a wall: `standsOutsideTheGlass` (spot is outside, within one block of the glass, facing the player); `goneWhenThePlayerComesClose`; `goneWhenLookedAwayFromAfterBeingSeen` (turn the player to face it, then put a wall between: GONE; a player who never faced it does not trigger this); `goneWhenTheGlassIsBroken`; `noWindowNoSighting` (a hut with no glass; a glass block with no floor outside; a player under open sky); `aPaneCountsAsAWindow`; `lastsNoLongerThanItsLifetime`; the two command replies.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Let the stranger look in at the window".

### Task 4: The stranger's three forms on the client

**Files:**
- Create: `entity/StrangerEntity.java`, `client/StrangerManager.java`, `client/StrangerRenderer.java`, `client/StrangerModel.java`, `tools/creature_assets.py`, `tools/make_stranger_assets.py`, `tools/render_creature.py`, generated files under `assets/eldritchhorror/geckolib/` and `textures/entity/`, `docs/art/stranger/*.png` and `README.md`
- Modify: `entity/ModEntities.java`, `client/EldritchHorrorClient.java`, `tools/make_screecher_assets.py` and `tools/render_screecher.py` (only to move shared helpers out; the screecher's generated files must come out byte-identical)
- Test: `src/test/.../client/StrangerAssetsTest.java`, `src/gametest/.../LoadGameTest.java`

**Interfaces:**
- Consumes: `StrangerPayload`; step 1's `PhantomManager` as the pattern for a display-only entity added to the client world; `docs/dev/api-notes-26.4.1.md` for GeckoLib 5.6 names.
- Produces:
  - `ModEntities.STRANGER`: `StrangerEntity`, 0.6 wide and 1.9 high, `.noSave()`, never summonable into a server world by this mod, with a `form` the client sets when it builds one. It is a `GeoEntity` with animations `idle` (a barely visible sway and a slow head tilt, looping), and `slip` (a sideways lean, played once).
  - `StrangerManager`: on APPEAR adds one display-only stranger at `peek` facing `yaw`; on SLIP moves it in a straight line from `peek` to `hide` over `slipTicks` while playing `slip`; on GONE, on disconnect and on leaving the world, removes it. A second APPEAR replaces the first. It has no collision and cannot be hit or pushed.
  - Three models and textures chosen by form: `stranger_hat_and_coat` (a man's height, long coat, wide-brimmed hat that shadows the face), `stranger_almost_villager` (robed, arms folded, the proportions slightly wrong: neck and arms too long, face blank below the brow), `stranger_tall_pale` (about 2.9 blocks tall, thin, pale, arms to the knees, no features). All original geometry and hand-generated textures; follow the mockups `docs/superpowers/specs/mockups/stranger-A…`, `-B…`, `-C…` for the idea only.
  - `python3 tools/make_stranger_assets.py` writes the three models, one animation file and three textures. `python3 tools/render_creature.py stranger` writes `docs/art/stranger/forms.png` (the three side by side with a player-height figure for scale), `peeking.png` (each form half hidden behind a trunk, seen from 30 blocks) and `at-the-window.png`.

- [ ] **Step 1:** Unit test `StrangerAssetsTest`: for each form the model file parses, has a bone named `head` and a bone named `body`, every cube's texture area lies inside its texture's size, and the animation file defines `idle` and `slip` touching only bones every form has. Game test in `LoadGameTest`: the entity type is registered and a dedicated server starts with it (the existing load test covers the server start).
- [ ] **Step 2:** Run `./gradlew test`; fails.
- [ ] **Step 3:** Split the shared helpers into `tools/creature_assets.py`, regenerate the screecher and confirm with `git status` that its generated files did not change. Write the stranger script, run it, and commit its output.
- [ ] **Step 4:** Write the entity, manager, model and renderer. Then run a real client as step 1 did (the method is in `docs/dev/api-notes-26.4.1.md`): use `/eldritch stranger appear` and `/eldritch stranger window` and save one screenshot of each to `docs/art/stranger/in-game-peeking.png` and `in-game-window.png`. If the client cannot be run, say so in the report and in `docs/art/stranger/README.md`; do not claim it was seen.
- [ ] **Step 5:** `./gradlew build` passes. Look at every picture you made before committing; a picture that shows the figure cut off, floating or inside the trunk is a defect to fix.
- [ ] **Step 6:** Commit: "Give the stranger its three forms".

### Task 5: Settings and rules for night-gaunts

**Files:**
- Modify: `core/HorrorConfig.java`, `HorrorConfigTest.java`
- Create: `core/GauntRules.java`, `core/GauntFlight.java`, `world/GauntDropPoint.java`
- Test: `src/test/.../core/GauntRulesTest.java`, `GauntFlightTest.java`; `src/gametest/.../GauntDropPointGameTest.java`

**Interfaces:**
- Produces:
  - Settings: `gauntFromStage` 3 (1..7), `gauntMinSeconds` 240 (10..7200), `gauntMaxSeconds` 600 (min..7200), `gauntPairFromStage` 5 (1..8; 8 means never), `gauntMaxNearPlayer` 2 (1..8), `gauntSpawnDistance` 48 (16..96), `gauntSpawnHeight` 24 (8..64), `gauntHealth` 30.0 (1..1024), `gauntFlySpeed` 0.5 (0.05..3, blocks per tick), `gauntCarrySpeed` 0.9 (0.05..3), `gauntGrabReach` 1.5 (0.5..6), `gauntCarryHeight` 18 (6..20, blocks above the ground; changed by a later decision), `gauntCarryMinDistance` 120 (8..1000), `gauntCarryMaxDistance` 220 (min..1000), `gauntDropHeight` 9 (0..19; changed by a later decision), `gauntReleaseDamage` 10.0 (1..1024), `gauntPatienceSeconds` 30 (1..600), `gauntHideMin` 0 (0..64), `gauntHideMax` 2 (min..64), `gauntLanternRadius` 12 (1..48). Added by a later decision: `gauntCapRadius` 96 (16..256), `gauntApproachHeight` 8 (2..64), `gauntSwoopDistance` 16 (4..64), `gauntCircleHeight` 12 (4..64), `gauntCircleRadius` 10 (2..48), `gauntLeaveDistance` 64 (16..256), `gauntLeaveSeconds` 10 (1..120), `gauntLandingSearch` 8 (1..32), `gauntGraceSeconds` 60 (0..3600).
  - `static boolean GauntRules.mayTake(int groupStage, boolean night, boolean overworld, boolean openSky, boolean asleep, boolean gliding, boolean creativeOrSpectator, boolean alreadyCarried, boolean recentlyCarried, boolean nearLantern, boolean screecherVisitNear, boolean peaceful, HorrorConfig c)`: true only if the stage is at least `gauntFromStage`, it is night in the Overworld with open sky above the player, and every other flag is false. `recentlyCarried` is true for `gauntGraceSeconds` after a release (changed by a later decision).
  - `static int GauntRules.howMany(int groupStage, HorrorConfig c)`: 2 from `gauntPairFromStage`, else 1.
  - `static boolean GauntRules.givesUp(int ticksWithoutATarget, boolean dawn, HorrorConfig c)`.
  - `enum GauntFlight.Phase { CLIMB, CRUISE, DESCEND, DROP }`, `record GauntFlight.Plan(double dirX, double dirZ, double distance)`, `static Plan GauntFlight.plan(double random01ForAngle, double random01ForDistance, HorrorConfig c)` (unit direction; distance between the min and max), `static Phase GauntFlight.next(Phase now, double heightAboveGround, double travelled, Plan plan, boolean safeBelow, double damageTaken, HorrorConfig c)`:
    - anything → DROP when `damageTaken >= gauntReleaseDamage`;
    - CLIMB → CRUISE at `gauntCarryHeight`;
    - CRUISE → DESCEND when `travelled >= plan.distance` and `safeBelow`; it flies on until the ground is safe and never drops over unsafe ground;
    - DESCEND → DROP at `gauntDropHeight` or lower; DESCEND → CRUISE if the ground below stops being safe.
  - `static boolean GauntDropPoint.isSafeBelow(ServerLevel, double x, double y, double z)`, scanning down from the given height: the first block a falling player would meet is any block with a solid top (leaves included) or water at least two deep, with two blocks of air above it, and neither it nor any block touching that landing space is lava, fire, a campfire, magma, cactus, a berry bush or powder snow; false if the column is empty down to the bottom of the world. `static double GauntDropPoint.groundHeight(ServerLevel, double x, double y, double z)`.
- Validation relationship: `gauntDropHeight < gauntCarryHeight`.

- [ ] **Step 1:** Unit tests: `mayTake` true for the plain case and false for each flag alone (parameterised); stage 2 false; `howMany` at stages 3, 5 and with `gauntPairFromStage` 8; `plan` at the ends of both randoms gives a unit direction and the min and max distance; one test per `next` rule; a fall from the default `gauntDropHeight` costs `gauntDropHeight - 3 = 6` points, less than 20 (Review Focus 2, stated as a unit test on the default). Settings tests as in Task 1. Game tests for `isSafeBelow`: grass true; lava pool false; a campfire false; a one-block hole to the void (a test structure with no floor, using a column cleared to the world's bottom) false; deep water true; shallow water over stone true (it is a sturdy floor); a tree canopy true; an overhang judged from above and from below.
- [ ] **Step 2:** Run; fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Add the night-gaunts' settings and rules".

### Task 6: The night-gaunt

**Files:**
- Create: `entity/NightGauntEntity.java`, `world/GauntDirector.java`
- Modify: `entity/ModEntities.java`, `item/ModItems.java` (`gaunt_hide`), `EldritchHorror.java`, `command/EldritchCommand.java`, `lang/en_us.json`, loot or drop code, `GameTestSetup.java`, a mixin only if the game offers no other way to stop a carried player dismounting
- Test: `src/gametest/.../NightGauntGameTest.java`, `GauntDirectorGameTest.java`, `CommandGameTest.java`

**Interfaces:**
- Consumes: Task 5; `GroupStage.effectiveStage(level, pos, config)`; `NightTracker.hasOpenSky`, `NightTracker.isNight`; `ScreecherDirector.isVisitNear`; `SanityTicker.markSeeingHorror`; `WardingLanterns.isNear` (Task 8 supplies the real one; here create `world/WardingLanterns.java` with `static boolean isNear(ServerLevel, BlockPos, int radius)` returning false).
- Produces:
  - `ModEntities.NIGHT_GAUNT`: `NightGauntEntity`, 0.9 wide and 2.2 high, never saved (by overriding `saveAsPassenger`, as the game lets nobody ride a type with `.noSave()`; changed by a later decision), a flying monster that is removed in Peaceful, with `gauntHealth`, no attack damage and no sounds. It implements `GeoEntity` with animation names `fly`, `swoop` and `carry` (the files arrive in Task 7; until then a client would show nothing, which server tests do not mind).
  - `static NightGauntEntity GauntDirector.summon(ServerPlayer target)` (one gaunt at the spawn distance and height, out of the target's view where possible), `GauntDirector.register()`, `GauntDirector.tick(ServerPlayer)`, `static boolean GauntDirector.isCarried(ServerPlayer)`.
  - A saved per-player countdown in ticks to the next night-gaunt (optional codec field). It runs only while `GauntRules.mayTake` is true for the player.
  - `ModItems.GAUNT_HIDE`. A night-gaunt killed by a player drops `gauntHideMin` to `gauntHideMax` of it; killed otherwise, nothing.
  - `/eldritch gaunt summon <player>`: `A night-gaunt is coming for <name>`. `/eldritch status` gains the seconds until that player's next night-gaunt.

**Behaviour:**
- It approaches at `gauntFlySpeed`, staying at least `gauntApproachHeight` above the ground until it is within `gauntSwoopDistance` of the target (changed by a later decision), then swoops. It takes the target only while `GauntRules.mayTake` holds, rechecked every tick with the group's stage at the target's position. When it comes within `gauntGrabReach` the target is pulled off anything they ride and becomes its passenger, hanging below it. The carried player cannot dismount by sneaking.
- While carrying it follows `GauntFlight`: a plan drawn at the snatch, speed `gauntCarrySpeed`, height measured with `GauntDropPoint.groundHeight`. At DROP the player is released and the gaunt climbs away and is removed once no player is within `gauntLeaveDistance` or after `gauntLeaveSeconds` (changed by a later decision). It never flies into a block with the player: if its way is blocked it climbs.
- Damage from the carried player counts toward `gauntReleaseDamage` and also hurts it normally. A carried player takes no suffocation or fly-into-wall damage, and `SanityTicker.markSeeingHorror` is called for them each second.
- If the target stops being takeable before the snatch (they get under a roof, near a lantern, and so on) it circles at `gauntCircleHeight` above them (changed by a later decision). It leaves when `GauntRules.givesUp` says so, and always at dawn; if it is carrying at dawn it finishes the carry first.
- **Endings other than the drop (Review Focus 1).** If the carried player dies, the gaunt leaves. If the carried player logs out, the gaunt is removed, and when that player next joins they are placed standing at `GauntDropPoint.groundHeight` below where they were (or at the nearest safe column within `gauntLandingSearch`, or else at their respawn point), with fall distance cleared (changed by a later decision). If the gaunt is removed while carrying for any other reason (killed, Peaceful, server stop), the player simply falls from where they are, and any fall that begins with a release counts as no more than `gauntCarryHeight` blocks (changed by a later decision); on a server stop the same login rule applies. A carried player who changes dimension (an operator's teleport) is released and the gaunt leaves.
- **Spawning.** When a player's countdown ends and `mayTake` holds, `GauntRules.howMany` gaunts are summoned, unless `gauntMaxNearPlayer` night-gaunts are already within `gauntCapRadius` of that player (changed by a later decision). A second gaunt does not take a player another is carrying.

- [ ] **Step 1:** Game tests (mock players; set time to night; a flat open area unless stated):
  - `takesAPlayerUnderOpenSky`: after `summon`, within 30 seconds the player is carried.
  - `armourMakesNoDifference`: the same in full netherite.
  - `aRoofIsProtection`: a player under a one-block roof is never carried in 40 seconds, the gaunt circles, and it is gone after `gauntPatienceSeconds`.
  - `carriesFarAndSetsDownAlive`: with `gauntCarryMinDistance` and `Max` set to 40 for the test, the player ends at least 35 blocks from the start, on the ground, alive, having lost no more than 7 health at default drop height.
  - `neverDropsIntoLava`: the planned drop column is a lava pool; the player is released over safe ground (Review Focus 2).
  - `sneakingDoesNotFreeYou`; `hittingItFreesYouEarly` (`gauntReleaseDamage` dealt in one blow releases at once, from above `gauntDropHeight`).
  - `killedByAPlayerDropsHide`, `killedOtherwiseDropsNothing`.
  - `newcomerBesideAVeteranIsSafe`: two players within `groupRadius`, stages 2 and 5: `summon` for the veteran takes nobody and the countdown spawns none; alone, the veteran is taken (Review Focus 4).
  - `pairsFromStageFive`, `neverMoreThanTheCap`.
  - `loggingOutWhileCarried`: disconnect the carried mock player and reconnect: standing on the ground, not in a block, no gaunt within 96 blocks (Review Focus 1). `dyingWhileCarried`: the gaunt leaves and the respawned player is not carried. `teleportedAwayWhileCarried`.
  - `leavesAtDawn`, `notInPeaceful`, `notTheScreechersQuarry`, `notASleepingPlayer`.
  - `changesNoBlocks`: snapshot a 24×24×12 volume around a hut during a circle-and-leave and a full carry; identical afterwards.
  - Command replies and status line.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Find how 26.4.1 handles a player riding an entity and dismount requests by reading the decompiled sources; prefer an entity-side hook to a mixin. `GameTestSetup` holds every test player's night-gaunt countdown out of reach.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten times in a row and report the count honestly.
- [ ] **Step 5:** Commit: "Add the night-gaunt".

### Task 7: The night-gaunt's look

**Files:**
- Create: `client/NightGauntRenderer.java`, `client/NightGauntModel.java`, `tools/make_night_gaunt_assets.py`, generated model, animation and textures, `docs/art/night-gaunt/*.png` and `README.md`
- Modify: `client/EldritchHorrorClient.java`, `tools/render_creature.py` if a flying pose needs it
- Test: `src/test/.../client/NightGauntAssetsTest.java`

**Interfaces:**
- Consumes: Task 6's entity and animation names; Task 4's `tools/creature_assets.py` and `render_creature.py`.
- Produces: a faceless, horned, winged figure (thin body, long tail, bat-like wings spanning about 4 blocks, a smooth blank head, long hands) after the mockup `docs/superpowers/specs/mockups/2-night-gaunt.jpg` in idea only. Animations: `fly` (slow wingbeat, looping), `swoop` (wings half folded, arms reaching down), `carry` (wingbeat with the arms held down and together). Three texture variants: `oil-black` (in use), `deep-blue`, `ash-grey`. Pictures: `views-oil-black.png` (front, side, three-quarter, with a player figure for scale), `variants.png`, `pose-carry.png` (with a player figure held below), and an in-game screenshot if a client can be run.

- [ ] **Step 1:** Unit test `NightGauntAssetsTest`: the model parses; bones `head`, `body`, `left_wing`, `right_wing`, `tail` exist; texture areas are inside the texture; the three animations exist and name only bones the model has; the model's bounds are no more than 1.5 blocks wider than the hitbox on either side apart from the wings.
- [ ] **Step 2:** Run; fails.
- [ ] **Step 3:** Write the script, generate, write the model and renderer classes. The carried player must hang below the body in the `carry` pose, not inside it: set the passenger attachment point on the entity to match the model and check it in the picture. A client mixin draws the carried player hanging straight and facing the night-gaunt's heading (changed by a later decision).
- [ ] **Step 4:** Render the pictures and look at each. Run a real client if possible: `/eldritch gaunt summon @s` at night, screenshot to `docs/art/night-gaunt/in-game.png`. Say honestly in the report what was and was not seen.
- [ ] **Step 5:** `./gradlew build` passes. Commit: "Give the night-gaunt its look".

### Task 8: The warding lantern

**Files:**
- Create: `block/ModBlocks.java`, block state, block and item model files, textures from `tools/make_item_textures.py`, a recipe, a loot table
- Modify: `world/WardingLanterns.java`, `item/ModItems.java`, `EldritchHorror.java`, `lang/en_us.json`
- Test: `src/gametest/.../WardingLanternGameTest.java`

**Interfaces:**
- Consumes: `GauntRules.mayTake(… nearLantern …)`, `gauntLanternRadius`, `ModItems.GAUNT_HIDE`.
- Produces: `ModBlocks.WARDING_LANTERN` (placed like a lantern on a floor or hanging, light level 10, breaks at once and drops itself) with its block item; a shaped recipe of one vanilla lantern ringed by four gaunt hide (hide above, below, left and right) giving one; `WardingLanterns.isNear(ServerLevel, BlockPos, int radius)` true when a placed warding lantern is within `radius` blocks. Use a point-of-interest type for the block so the lookup does not scan blocks.

- [ ] **Step 1:** Game tests: `holdsNightGauntsBack` (a player in the open 5 blocks from a placed lantern is not taken in 40 seconds; the gaunt circles and leaves); `onlyWithinItsRadius` (at radius + 4 the player is taken); `carryingOneDoesNothing` (lantern in the off hand, none placed: taken); `breakingItEndsTheProtection`; `theRecipeMakesOne` (craft through the game's recipe lookup); `dropsItselfWhenBroken`.
- [ ] **Step 2:** Run; fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes. Commit: "Add the warding lantern".

### Task 9: Playtest notes and full check

**Files:**
- Create: `docs/playtest-step-2.md`, `docs/step-2-decisions.md`
- Modify: `README.md`, `CREDITS.md` if anything was added, `docs/dev/api-notes-26.4.1.md` (append what this step learned)

- [ ] **Step 1:** Run `./gradlew clean build`, then `./gradlew runGameTest` twenty times in a row. Fix the cause of any failure; never skip or disable a test. Report the counts.
- [ ] **Step 2:** Write `docs/playtest-step-2.md` for a player, in plain words, in the shape of `docs/playtest-step-1.md`: what this build adds; what to expect and when (the stranger from the first day, about every 20 to 45 minutes on the surface; night-gaunts from stage 3); a ten-minute walkthrough with exact commands (`/eldritch stranger appear @s` near trees, `/eldritch stranger window @s` inside a hut with a glass block, `/eldritch stage set @s 3`, `/time set night`, `/eldritch gaunt summon @s`, under a roof, beside a warding lantern); the new settings with defaults; what is a proposal awaiting approval (all three stranger forms, the night-gaunt, the six page lines); a "Not verified" list; "Known quirks". Every command and number must match the code.
- [ ] **Step 3:** Write `docs/step-2-decisions.md`: the "Decisions made for this plan" list above, every decision made while building, what is open for Levi, and what was not verified.
- [ ] **Step 4:** Update `README.md` to describe steps 1 and 2 and link both playtest notes.
- [ ] **Step 5:** `./gradlew build` passes. Commit: "Write the step 2 playtest notes".
