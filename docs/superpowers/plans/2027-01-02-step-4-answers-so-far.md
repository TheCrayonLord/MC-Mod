# Step 4: The Owner's Answers So Far Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build what Levi has asked for about the creatures that are already in the Eldritch Horror mod: the screecher crawls, climbs, burns, steps and looks; the stranger and the night-gaunt change their look by place; torn pages go into a journal; the sea idol can be placed; there is a blade and arrows against the sea; and the whisper and footsteps are real recordings.

**Architecture:** As in steps 1 to 3: decisions live in pure Java under `core`, and thin adapters in `world`, `entity`, `net`, `item`, `block`, `command` and `client` apply them to the game. The settings record is split first, as it uses 232 of the 255 slots that Java allows a constructor and every later task adds settings. Looks that depend on place are chosen on the server, by biome tags that belong to the mod, and are synced as a variant, as the Deep Ones' already are. The journal's contents belong to the player and not to the book.

**Tech Stack:** Minecraft 26.4.1 (Java 25), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib 5.6, JUnit 5, Fabric game tests. Python 3 with numpy and Pillow for generated models, textures and pictures; ffmpeg for cutting recordings.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (step 4 in section 6; creatures in 5.3; Nether and End in 5.1; false sounds in 5.2; banes in 5.4; 5.6; 5.9; journal in 5.12; sea weapon in 5.13; standing rules in 3.1). Earlier decisions: `docs/step-1-decisions.md`, `docs/step-2-decisions.md`, `docs/step-3-decisions.md`. API names found so far: `docs/dev/api-notes-26.4.1.md`.

## Global Constraints

- Mod id `eldritchhorror`; base package `io.github.thecrayonlord.eldritchhorror`.
- `core` imports nothing from `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Every gameplay number is a setting with validation in `sanitized()` (lower and upper limits; a bad value falls back to its default; a broken relationship between settings resets that group) and a test. No gameplay number is a literal in an adapter. Steering and smoothing constants may be named constants.
- New fields in saved data use optional codec fields, so worlds saved by steps 1 to 3 load. A settings file written by an earlier step gains the new settings at their defaults and keeps its existing values. A new setting goes at the end of its group, so the old keys keep their order.
- Server-authoritative. Nothing ever tells a player their sanity, their stage, their night count or their grudge, except the operator-only `/eldritch status`. A modified client gains nothing.
- The common source set references no client-only class. The mod must start on a dedicated server.
- No creature breaks, places or changes a block, opens a door, or picks up items. The one block placed in this step is the sea idol, by the player's own hand.
- A world query never loads or generates land; unloaded land counts as unsuitable.
- The stranger's sightings stay private: only the player who is watched is sent anything.
- On Peaceful, no creature of this mod comes.
- Dying only loses items. Night count, sanity, grudge and the journal's contents survive death.
- Nothing from any other mod is copied: no code, model, texture or sound. Vanilla textures and sound files are not copied into this mod either. A recording is added only if its source page was opened and says CC0, and `CREDITS.md` names the page and the author.
- Models stay as GeckoLib/Blockbench JSON written by a script in `tools/`, so they can be regenerated and adjusted by hand. Each creature's pictures go in `docs/art/<creature>/` for Levi's approval; what is in the game before that approval is a proposal and says so in the notes.
- No model name or identifier of any AI system in code, comments, commit subjects or docs.
- `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` before Gradle. `./gradlew test` runs unit tests, `./gradlew runGameTest` the game tests, `./gradlew build` both. A new game-test class must be listed in `src/gametest/resources/fabric.mod.json`. **Only one Gradle build runs in the tree at a time**, and a real client counts as one.
- Game tests must not depend on the natural schedule: `GameTestSetup` holds every natural countdown off for the test world, and each test that changes shared state (time, weather, difficulty, world border) restores it.
- The tasks are done one after another, in this order. Most of them touch `EldritchHorror.java`, `en_us.json` or `ModItems.java`, so no two run at once.

## Review Focus

1. **The settings file and the world from step 3.** A file with `"screecherMaxAdaptations": 4` and changed numbers keeps every one of them and gains the new keys; a world with resistances saved as a count per kind, sea idols in chests and torn pages in pockets loads with all of them. Tests in Tasks 1, 3, 8 and 10.
2. **The gap closes while it crawls.** A player puts a block behind or before the screecher in a low tunnel, or it is driven off in there. It must not stand up into the ceiling, be pushed into the wall, suffocate or hang for ever. Test in Task 4.
3. **Renewing an idol by moving it.** Taken up before dawn and put down again each dusk, or broken by an explosion, an idol must not last longer than one left alone; and its line of writing must survive. Test in Task 8.
4. **Winning by clicking or swapping.** Fast clicks with the sea blade, a swap to another weapon after the arrow has left the bow, or a swap to the blade after a plain arrow has left it must gain nothing. Test in Task 9.
5. **Two friends and one book.** One hands the other their journal, or both read the same one: each sees and fills only their own. Losing the book loses nothing. Test in Task 10.

## Decisions made for this plan

Each is a call made on Levi's behalf and goes into `docs/step-4-decisions.md` in Task 12, with what it costs if wrong.

**Fixes from step 3**

- **No way of leaving the kraken's warning by magic earns safe time.** A pearl or chorus fruit during the warning now counts as it does once held. Only an operator's teleport still earns it. Reason: step 3 already said so for the hold, and the difference was an accident.
- **Whoever a night-gaunt takes out of a boat gets no safe time from the kraken.** Reason: Levi's own rule for night-gaunt drops.
- **A Deep One that never had water stays until it is killed, by day too.** One whose water is drained away still counts as stranded, and goes. Reason: only an operator can put one inland, and its vanishing after half a minute looks like a fault.
- **A Deep One turns on an attacker only if that attacker is near enough for it to hunt.** Reason: otherwise one arrow from afar calls it off its prey.

**The screecher**

- **Its colour goes by the land where it appears:** grave-pale in snow and cold, ash-black in swamps, dark forest, jungle, desert and badlands, bone-grey everywhere else. Reason: each stands out least, or looks most at home, there. It keeps its colour for the whole visit, and the hallucination of it uses the same rule.
- **Two resistances of the same kind may both be among the five.** Reason: always fighting it in the same way should go on getting harder. A sixth pushes out the oldest, whatever its kind.
- **Any fire counts towards driving it off, at a quarter of its strength:** fire, lava, magma and burning, whoever lit it. Lava alone then takes over a minute, and burning alone ten. Nothing else from the world hurts it. Reason: "fire helps, but many more hits". If fire did it the most harm, it comes back resistant to fire.
- **The night is a quarter as strong in the Nether and the End**, the same share as those nights already count for the stages: the drain on sanity, false screeches and hallucinations. The Overworld's clock says when it is night. The screecher itself does not go there. Reason: Levi asked for the effects of night, not for its visits.
- **It fits through gaps two blocks high stooped, and one block high crawling, one block wide.** So an open doorway or a crawlway no longer keeps it out; a closed door, a wall and glass still do. It is slower down there, and stands up only where there is room. Reason: "crawl into smaller spaces", taken at its word. One setting limits it to two blocks, or stops it altogether.
- **It climbs any solid wall, when no way on foot leads to its prey and the prey is higher up or under the open sky.** An overhang above it stops it. So a pillar or a walled yard is no longer safe, and a closed house still is. Reason: otherwise it would sit on the roof of every house instead of waiting at the door.
- **Its head and claws can be hit as separate small targets.** A blow there is a blow to its body: same harm, same wear on the weapon. Blasts count once. Reason: widening the body would get it stuck.

**Looks by place**

- **The stranger's three skins go by where the player stands.** The Mourner within 12 blocks of water, in swamps and in rain; otherwise Branch Crown in forests and taiga; otherwise Stitched Hide. Water wins over forest. When the tall one comes at all does not change: at night, or at low sanity. Reason: this is the proposal in the design.
- **The night-gaunt's colour goes by the land under its prey:** deep-blue at oceans, beaches and rivers, ash-grey on mountains and in snow, oil-black elsewhere. Reason: "by location or type", and location is what a player can learn. It changes nothing else about them.

**The sea idol**

- **A placed idol keeps Deep Ones out of 24 blocks for 3 nights, then cracks at dawn.** No raid comes for anyone inside, none walks in, and those inside leave. In its last night it looks worn. Reason: as far as Deep Ones go inland, so one covers a house by the shore.
- **Every night that it stands in the dark counts, even if it is taken up again.** It keeps its count as an item. Reason: otherwise it would never run out.
- **A cracked idol can still be taken up and read, and wards nothing.** It cannot be mended. It does not touch the grudge or the kraken. Reason: it is a respite, and the lantern and the float have their own creatures.

**The sea weapon**

- **The blade is an iron sword bound in three deep scales and a kraken tendon.** Tendons come from cut tentacles, so it can be made before the kraken has ever been killed, but not before both have been met. It strikes as hard as iron and lasts 300 blows.
- **Against Deep Ones and tentacles each full blow does 8 more.** A Deep One then dies in two blows, and a tentacle is cut in two. **At the beak it does no more than iron, but the tentacles no longer protect it** (0.15 of the harm becomes all of it). Reason: this makes the kraken a fight that can be won from the first moment, in about 45 seconds alone, and not a quick one. A weak, hurried blow gains only its share.
- **A kraken's beak makes a worn blade whole again, and keeps its enchantments.** Reason: the kraken's own kill should pay for the next one. Nothing else mends it, neither anvil nor Mending; a new one needs fresh drops.
- **The arrows do 6 more to Deep Ones and tentacles and treat the beak as the blade does.** They fly nearly unslowed through water, and cannot be picked up again. Four arrows, a scale and a tendon make four; seven arrows, a scale and a kraken's ink make seven. Reason: used up, as the design says, with a use for the ink.
- **What it does to Dagon is left to step 7**, where he is designed. Until then the bonus names its creatures one by one.

**The journal**

- **It is made from a book, an ink sac and string**, from the first torn page on. Using it puts every torn page that the player carries into it, doubles too, and notes the lines of sea idols they carry, which they keep. Then it opens.
- **What is in it belongs to the player, not to the book.** Reason: nothing is lost on death, a lost book is cheaply replaced, and friends keep their own.
- **Each creature has a page of two halves.** The first, how one meets and survives it, is there once the player has seen it. The second, what works against it and what its drops are for, is added when they open the journal with something of its in hand: strange sinew, a torn page for the stranger, gaunt hide, a deep scale, a kraken tendon. Reason: that teaches the bane to whoever can begin to make it. Hallucinations do not count.
- **Gaps show as gaps**, so a player can tell how much is missing but not what. The screecher's, the stranger's and the night-gaunt's pages do not speak of a bane yet: those come in step 11.

**Sounds**

- **The whisper is the first half of B, whole** (about 17 seconds, faded at its end). The footsteps are B's six steps. The old footsteps become a third false sound, a knock, and each of the three comes as often as the others. The screech stays until Levi has picked one.

## File Structure

```
src/main/java/io/github/thecrayonlord/eldritchhorror/
  core/HorrorConfig.java        (modify) a record of groups
  core/settings/                NightSettings, SanitySettings, FalseSenseSettings, ScreecherSettings, StrangerSettings,
                                GauntSettings, DeepOneSettings, KrakenSettings, WardingFloatSettings, KrakenFightSettings,
                                later SeaIdolSettings, SeaWeaponSettings; Limits (shared checks)
  core/SettingsFile.java        the flat keys of the groups, and their Gson adapter
  core/ConfigIO.java            (modify) asks SettingsFile instead of the record
  core/Adaptations.java, ScreecherAdaptation.java   (modify) an ordered list
  core/ScreecherColour.java, ScreecherPosture.java, ScreecherBody.java
  core/StrangerPlace.java, StrangerForm.java (modify), GauntColour.java
  core/SeaIdolRules.java, SeaBane.java, JournalEntry.java
  entity/ScreecherPart.java, SeaArrow.java; ScreecherEntity, NightGauntEntity, ModEntities (modify)
  entity/ai/ScreecherNavigation.java, ScreecherClimb.java
  world/Lands.java              which of the mod's biome tags a place has
  world/SeaIdols.java, Journals.java
  block/SeaIdolBlock.java, SeaIdolBlockEntity.java, ModBlocks.java (modify)
  item/SeaBladeItem.java, SeaArrowItem.java, MendSeaBladeRecipe.java, JournalItem.java, ModItems.java (modify)
  net/JournalPayload.java, PhantomPayload.java (modify)
src/client/java/.../client/     JournalScreen, ScreecherPartRenderer, SeaArrowRenderer; creature models (modify)
src/main/resources/             biome tags, recipes, block states, textures, sounds
tools/                          screecher, stranger, night-gaunt, item and sound scripts (modify), make_journal_assets.py
docs/                           art/, playtest-step-4.md, step-4-decisions.md, the three earlier decisions files
```

---

### Task 1: Split the settings into groups

**Files:**
- Create: `core/settings/*.java` (the ten existing groups and `Limits`), `core/SettingsFile.java`, `src/test/resources/settings-step-3.json`
- Modify: `core/HorrorConfig.java`, `core/ConfigIO.java`, every caller of a setting in `src/main`, `src/client`, `src/gametest` and `src/test`
- Test: `SettingsFileTest.java` (new), `HorrorConfigTest.java`, `ConfigIOTest.java`, `TestConfigs.java`

**Interfaces:**
- Produces `HorrorConfig(nights, sanity, falseSenses, screecher, stranger, gaunt, deepOne, kraken, wardingFloat, krakenFight)`, in this order, which is the order of the file today. `defaults()` and `sanitized()` stay. Each group is a record with its own `defaults()` and `sanitized()`; `HorrorConfig.sanitized()` asks each, and itself settles only what reaches across groups.
- A group has a prefix, and a component's key in the file is the prefix and its name: `c.screecher().driveOffDamage()` is `screecherDriveOffDamage`. Prefixes: `screecher`, `stranger`, `gaunt`, `deepOne`, `kraken`, `wardingFloat`, and `kraken` again for `krakenFight` (from `krakenHealth` on, which stands after the float's two keys). `nights` (to `omenRadius`), `sanity` (to `fireLightLevel`) and `falseSenses` (to the last `phantom…`) have none, and their components keep their full names.
- `SettingsFile.keys()` gives an ordered map from key to type; `SettingsFile` holds the Gson adapter, which `HorrorConfig` names with `@JsonAdapter`, so that `new Gson()` reads and writes it flat as before. A missing or null key reads as the type's zero, as it did, and `ConfigIO` fills in the default.
- No behaviour changes in this task, and no setting is added.

- [ ] **Step 1:** Before anything else, let the present build write its default file and keep it, byte for byte, as `settings-step-3.json`. Tests: `SettingsFileTest.defaultsAreWrittenAsBefore` (the bytes that `ConfigIO.load` writes for a missing file equal that file, until a later task adds keys; from then on `oldKeysKeepTheirOrderAndValues` compares the 183 old keys in order); `everySettingHasOneKey` (183 keys, none twice); `aFileFromStepThreeLoadsToTheSameValues` (each of the 183 set to a legal value other than its default, one at a time through `TestConfigs.with`, read back under its key); `noGroupIsNearTheLimit` (each record's constructor takes at most 200 slots, a double or long counting two). `HorrorConfigTest` and `ConfigIOTest` keep every assertion they have; only how a value is read from the record changes.
- [ ] **Step 2:** Run `./gradlew test`; the new tests fail to compile.
- [ ] **Step 3:** Implement. Move each rule of `sanitized()` with its comment into its group. Where a rule reads another group's setting, it stays in `HorrorConfig.sanitized()`.
- [ ] **Step 4:** `./gradlew build` passes with at least the 609 unit and 471 game tests there were. Compare the lists of test names before and after: none is gone.
- [ ] **Step 5:** Commit: "Split the settings into groups".

### Task 2: Fixes carried over from step 3

**Files:**
- Modify: `world/SwimmerAttack.java`, `world/KrakenAttack.java`, `entity/DeepOneEntity.java`, `docs/playtest-step-3.md`, `docs/step-3-decisions.md`, `docs/art/deep-one/` (four in-game pictures and `README.md`)
- Test: `KrakenSwimGameTest`, `KrakenGameTest`, `CrossFeatureGameTest`, `DeepOneGameTest`, `DeepOneDirectorGameTest`

**Interfaces:**
- `SwimmerAttack`: leaving by any move within the world that is not an operator's teleport gives no grace in any phase. Standing on dry ground is judged by the box of whatever the swimmer rides, if they ride.
- `KrakenAttack`: a rider for whom `GauntDirector.isCarried` holds is taken off the list of those who get grace, also if they were put on it as the tentacles rose. The others in the boat keep theirs.
- `DeepOneEntity`: remembers whether it has ever had water of its own; only one that had counts as stranded. It makes an attacker its target only within the reach at which `forgetLostTarget` would keep them.

- [ ] **Step 1:** Game tests: `aPearlInTheWarningEarnsNoGrace` and `chorusFruitInTheWarningEarnsNoGrace` (the encounter ends, and the countdown runs at once); `anOperatorsTeleportInTheWarningStillEarnsGrace`; `aRiderTakenByANightGauntEarnsNoGrace` (two riders, one taken while the boat is gripped: that one has none, the other has `krakenGraceSeconds`); `aRiderInADryRoomUnderTheSeaIsOnDryGround` (on a horse, in the warning: the encounter ends); `oneCalledFarFromWaterStays` (by day, 40 blocks from any water, still there after `deepOnePatienceSeconds` and 10 more); `oneWhoseWaterIsDrainedStillGoes`; `aFarArcherDoesNotDrawItOffItsPrey` (hit from beyond its reach it keeps its target; hit from within it turns).
- [ ] **Step 2:** Run; they fail, except `anOperatorsTeleport…` and `oneWhoseWater…`, which guard what works.
- [ ] **Step 3:** Implement. In `DeepOneDirectorGameTest`, move the comment "Shallows with a hole three blocks long…" (above `comesFromTheFarthestPlaceThatCounts`, which has two) to `noTwoComeOutInOnePlace`, which it describes. In `docs/playtest-step-3.md`, in "Diving is safer, not safe", say "a swimmer who is still under the roof" for "you are still under it". Take out of `docs/step-3-decisions.md` what is now fixed.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Run the real client and take `in-game.png`, `in-game-group.png`, `in-game-swim.png` and `in-game-attack.png` of the Deep One again, as the present ones show its old fin and pupil; look at each.
- [ ] **Step 4b (added 2027-01-02, the owner: "Kraken wounds persist a little and it heals"):** The harm a player has done to the kraken is remembered for that player and heals back over time. Settings in the kraken group: `krakenWoundHealDays` 3.0 (0..100 in-game days for a full heal from zero health; 0 means it starts every encounter whole, as before), `krakenWoundKeepShare` 0.5 (0..1: the share of the harm done in an encounter that is still there at its end — "a little"). Saved per player as optional fields beside the quiet days (harm owed, game time it was noted); an encounter for that player starts at full health less what is still owed after healing by game time; with several players in one encounter the largest owed harm counts, and at the end each who struck it is noted the kept share of the total harm. A kill clears it. `/eldritch status` shows it to operators. Pure rule in `core` (`KrakenKill` or a new `KrakenWounds`) with unit tests `healsInAStraightLineOverTheDays`, `zeroDaysKeepsNothing`, `keepsOnlyTheShare`; game tests `theNextEncounterStartsWounded`, `aFullHealAfterTheDays`, `aKillClearsIt`, `anOldSaveLoadsWithNone`. State in the report how many encounters in a row a lone iron-sword player and a lone diamond-sword player now need.
- [ ] **Step 5:** Commit: "Fix what step 3 left over".

### Task 3: The screecher's rules

**Files:**
- Modify: `core/Adaptations.java`, `core/ScreecherAdaptation.java`, `core/settings/ScreecherSettings.java`, `core/settings/NightSettings.java`, `world/WorldHorror.java`, `world/SanityTicker.java`, `world/ScreecherDirector.java`, `entity/ScreecherEntity.java`, `net/PhantomPayload.java`, client `PhantomManager.java`, `ScreecherModel.java`
- Create: `core/ScreecherColour.java`, `world/Lands.java`, `data/eldritchhorror/tags/worldgen/biome/screecher_grave_pale.json`, `screecher_ash_black.json`
- Test: `ScreecherAdaptationTest`, `HorrorConfigTest`, `WorldHorrorGameTest`, `ScreecherEntityGameTest`, `ScreecherDirectorGameTest`, `SanityGameTest`, `PhantomGameTest`, `LandsGameTest` (new)

**Interfaces:**
- Settings (default, limits): `screecherMaxAdaptations` now 5 (0..32); `screecherFireFactor` 0.25 (0..1); in `nights`, `otherDimensionNightRate` 0.25 (0..1).
- `Adaptations(List<DamageKind> resisted, int returns)`, oldest first; `stacks(kind)`; `damageMultiplier` and `speedBonus` as before. `ScreecherAdaptation.afterDriveOff` adds the worst kind at the end and then drops from the front until no more than the limit are left. With a limit of 0 it keeps none.
- `WorldHorror` saves `resisted` (optional, a list). Without it, the old `resist_stacks` is read, in the order of `DamageKind`. Only the list is written.
- `ScreecherEntity`: damage of `DamageKind.FIRE` from any source counts, times the factor and the resistance; any other damage not traced to a player still does nothing. A burn never uses up the moment of safety that a blow would meet, or the other way round. It may be driven off by fire alone, with the same drops and adaptation.
- `ScreecherColour` `BONE_GREY`, `ASH_BLACK`, `GRAVE_PALE`, with `of(boolean cold, boolean dark)`, cold first. `Lands.screecherColour(ServerLevel, BlockPos)` asks the two tags. It is set in `beginVisit`, synced, and sent in `PhantomPayload`. The model names the texture `screecher_<colour>.png`; until Task 5 writes those, all three names lead to the present texture.
- `SanityTicker` in any other dimension while `NightTracker.isNight` of the Overworld: the night drain at the rate, whether or not there is a roof; and the countdowns to false screeches and hallucinations run at the rate. Drains of other kinds, and the false sounds, are unchanged.

- [ ] **Step 1:** Unit tests: limits and default of each setting; five drive-offs by different kinds are kept in order, and a sixth drops the first; the same kind five times gives a multiplier of 0.5^5, and five drive-offs by another then restore it to 1; a limit lowered from 5 to 2 keeps the newest two at the next drive-off; colour of each of the four flag pairs. Game tests: `oldSavesKeepTheirResistances` (`{melee: 3, fire: 1}` in the old shape gives the same multipliers, and survives saving in the new shape); `aSettingsFileWithFourKeepsFour` goes to `ConfigIOTest`; `theWorldCannotHurtIt` becomes `onlyFireHurtsItWithoutAPlayer` (fall, drowning, cactus, a zombie: nothing; lava, fire, burning, magma: a quarter); `fireAloneDrivesItOff` (600 points) and `itComesBackResistantToFire`; `aBlowWhileItBurnsCountsInFull` (sword in the same tick as lava: both sums are right); `itsColourGoesByTheLand` and `aHallucinationHasTheSameColour` (the packet); `nightInTheNetherWearsOnTheMindAtItsRate` (Nether and End: a quarter of the Overworld's drain to within rounding, none by day, none at rate 0); `falseScreechesInTheNetherComeMoreSlowly`; `hallucinationsComeInTheEnd`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. The tags list biomes by id or by the game's own biome tags. Grave-pale: every snowy or frozen biome, grove, and the snowy and jagged peaks. Ash-black: swamp, mangrove swamp, dark forest, pale garden, jungles, desert, badlands. A hallucination is placed in the Nether and End by the same search as elsewhere, and is skipped where there is no room.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times.
- [ ] **Step 5:** Commit: "Let the screecher burn, forget its oldest wound and change colour by place".

### Task 4: The screecher crawls and climbs

**Files:**
- Create: `core/ScreecherPosture.java`, `entity/ai/ScreecherNavigation.java`, `entity/ai/ScreecherClimb.java`
- Modify: `core/settings/ScreecherSettings.java`, `entity/ScreecherEntity.java`, `entity/ModEntities.java`
- Test: `ScreecherPostureTest.java` (new), `HorrorConfigTest`, `ScreecherCrawlGameTest.java`, `ScreecherClimbGameTest.java` (new)

**Interfaces:**
- Settings: `screecherLowestGap` 1 (1..5; 5 means it never stoops), `screecherCrawlSpeed` 0.45 (0.1..1, a share of its speed), `screecherClimbSpeed` 0.2 (0.05..1, blocks a tick), `screecherClimbHeight` 64 (0..384 blocks above where it began; 0 means never).
- `ScreecherPosture`: `STANDING` 1.2 × 4.9, `STOOPED` 0.9 × 1.9, `CRAWLING` 0.9 × 0.9, each with the height of its eyes. `tallest(double room, int lowestGap)` gives the tallest that fits, if any. Posture is synced, and drives the entity's size, its pose for Task 5 and its speed (both low ones use the crawl speed).
- `ScreecherNavigation` plans with the size of the lowest posture allowed, and makes a step through a low place dearer than one in the open, so that it crawls only where that is shorter by far or the only way. It changes posture where the path ahead needs it, and rises only when the whole standing box is free. It always appears standing (`ScreecherSpawnPoint` is unchanged).
- `ScreecherClimb`: taken up when no path comes within reach of the quarry, and the quarry is higher than it can strike or has open sky above (`NightTracker.hasOpenSky`). It goes to the nearest wall on the straight way to them, straight up it as a spider does, over the edge, and on. It stops to strike whenever `canStrike` holds. Synced `CLIMBING`. Falling does not harm it, as now.
- Strikes go by its box and eyes in the posture it has. `LEAVING` uses the same navigation; the time limit on fleeing still removes it wherever it is. A phantom only ever stands.

- [ ] **Step 1:** Unit tests: `tallest` at room 5, 4.9, 4.8, 2, 1.9, 1.8, 1, 0.9 and 0.8, with lowest gap 1, 2 and 5; settings' limits. Game tests, crawl: `crawlsThroughAOneHighTunnel` and `stoopsThroughADoorway` (each five blocks long, one wide; it strikes the player beyond, and stands again outside); `doesNotStandUpUnderACeiling`; `aClosedDoorAndAWallStillStopIt`; `walksRoundRatherThanCrawling` (an open way four blocks longer is taken); `neverStuckWhenTheGapCloses` (a block put in front, behind, and on both sides while it crawls: no suffocation, its box never overlaps a block, it goes on when one is taken away, and it is gone in time after `leave(true)`); `lowestGapOfFiveKeepsItOut`. Climb: `climbsAPillar` (30 high; it strikes); `climbsIntoAWalledYard`; `waitsOutsideAClosedHouse` (never on the roof in 30 seconds); `anOverhangStopsIt`; `doesNotClimbWhereItCanWalk`; `climbHeightOfZeroKeepsItDown`; `breaksNothing` (the blocks of every one of these scenes are as they were).
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. The existing tests of `ScreecherEntityGameTest` that count on a low gap keeping it out (`strikesOnlyThroughOpeningsInReach`, `reachesThroughGap`) get openings too small to crawl through, such as a gap half a block high, and keep what they assert. If a plan through low places takes more than twice as long as before in `huntsThroughWoodland`, limit how far ahead it plans low and report the figures.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times, as path-finding is where tests come and go.
- [ ] **Step 5:** Commit: "Let the screecher crawl and climb".

### Task 5: The screecher's body

**Files:**
- Create: `core/ScreecherBody.java`, `entity/ScreecherPart.java`, client `ScreecherPartRenderer.java`
- Modify: `entity/ScreecherEntity.java`, `entity/ModEntities.java`, client `ScreecherModel.java`, `ScreecherRenderer.java`, `PhantomManager.java`, client entry point, `tools/make_screecher_assets.py`, `tools/render_screecher.py`, generated files, `CREDITS.md`, `docs/art/screecher/`
- Test: `ScreecherBodyTest.java`, `ScreecherPartGameTest.java` (new), `ScreecherAssetsTest`

**Interfaces:**
- `ScreecherBody.parts(posture, x, y, z, bodyYaw, headYaw)` gives three boxes: head, left claw, right claw. `ScreecherPart` is an entity for each, which both sides place from that every tick. It is never saved, is solid to nothing, pushes nothing, cannot be ridden, leashed or named, and goes when its owner goes. A player's attack on it is done to its owner, on the server and the client, by `AttackEntityCallback`; a projectile's harm is passed on; blasts, fire and sweeps at it do nothing, as they reach the body by themselves. Its renderer draws nothing.
- `PhantomManager` aims at the body's box and the same three.
- Animations added: `stoop`, `crawl`, `climb` (each loops, and is the resting pose at a standstill). `walk` and the three are played at the real speed over the ground or the wall divided by the speed they are made for. The head bones turn to the synced head yaw and pitch: up to 75 degrees to a side and 45 up or down, split between `neck`, `neck_upper` and `head`; not while `screech` plays.
- Textures `screecher_bone_grey.png`, `screecher_ash_black.png`, `screecher_grave_pale.png` from the script's `VARIANTS`. `screecher.png` and `VARIANT` go.

- [ ] **Step 1:** `ScreecherBodyTest`: in each posture, at yaws 0, 90 and 215, the head box holds the middle of the `head` bone's cubes in the resting pose from the model file, and each claw box that of its hand, to within 0.35 blocks. `ScreecherAssetsTest`: the exact set of animations now has nine; over one `walk` cycle a foot on the ground slides at most 0.1 blocks a tick at 0.5, 1 and 2 times its speed; in `stoop` and `crawl` no cube is higher than 1.95 and 1.0 blocks or, but for head and claws, wider than 1.2; all three textures paint every face. Game tests: `aBlowAtTheHeadCountsAsOneAtTheBody` (same damage, same wear, same kind; also for a claw and for an arrow); `aBlastCountsOnce`; `aSweepCountsOnce`; `partsDoNotBlockOrPush` (a player walks through one; the screecher still fits its tunnel); `partsGoWithIt` (after drive-off, `discard` and the chunk unloading none is left, and none is in the saved chunk); `itTurnsItsHeadToItsQuarry`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Claws are boxed where they hang, not where a strike swings them. Draw `views-*.png` for the three colours from the new files, and `pose-stoop.png`, `pose-crawl.png`, `pose-climb.png`, `pose-look.png` with a player for scale and the height of the gap marked; look at each.
- [ ] **Step 4:** `./gradlew build` passes. Run the real client: one walking, its head following the player, one in a one-high tunnel, one on a pillar's side, and one of each colour; take `in-game-walk.png`, `in-game-crawl.png`, `in-game-climb.png`, `in-game-colours.png`; hit its head with the crosshair off the body and see it hurt. Say in `README.md` that the colours and the new poses wait for approval of their details.
- [ ] **Step 5:** Commit: "Let the screecher step, look and be hit where it is seen".

### Task 6: The stranger's three skins

**Files:**
- Create: `core/StrangerPlace.java`, biome tags `stranger_water.json` and `stranger_forest.json`
- Modify: `core/StrangerForm.java`, `core/settings/StrangerSettings.java`, `world/StrangerDirector.java`, `world/Lands.java`, `tools/make_stranger_assets.py`, `tools/render_creature.py`, generated files, `CreatureFiles.java`, `CREDITS.md`, `docs/art/stranger/`
- Test: `StrangerFormTest`, `HorrorConfigTest`, `StrangerAssetsTest`, `StrangerGameTest`, `StrangerWindowGameTest`

**Interfaces:**
- Setting: `strangerWaterDistance` 12 (1..48).
- `StrangerPlace` `WATER`, `FOREST`, `ELSEWHERE`, with `of(boolean nearWater, boolean wetLand, boolean rain, boolean forest)`. `StrangerForm`: `TALL_PALE` is replaced by `MOURNER`, `BRANCH_CROWN`, `STITCHED_HIDE`, each 2.9 high and 0.4 wide to a side; `choose(night, dusk, nearVillage, sanityTier, place, c)` gives one of them where it gave `TALL_PALE`, and otherwise what it gave.
- `Lands.strangerPlace(ServerPlayer, HorrorConfig)`: the surface water nearest to the player within the distance (a pool at least three blocks across; loaded land only), the two tags, and rain falling at their spot. Snow is not rain.
- Files `stranger_mourner`, `stranger_branch_crown`, `stranger_stitched_hide` (`.geo.json`, `.png`), from `tools/make_stranger_assets.py`; the files of `tall_pale` go. They share `stranger.animation.json`.

- [ ] **Step 1:** Unit tests: place for each flag alone and for water with forest; `choose` at night, at low sanity, at dusk, near a village and by day, for each place; the old assertions on the two other forms unchanged. `StrangerAssetsTest` for all five forms; `everyFaceIsPainted` accepts clear pixels only on the Mourner's cloth, where at least half of every face must be painted, and every pixel elsewhere must be solid; no pixel is half clear. Game tests: `eachSkinHasItsPlace` (by a lake; in a swamp; in rain on a plain; in a forest; in a forest by a pond; on a plain), `aPuddleIsNotWater`, `placeIsJudgedWithoutLoadingLand`, `onlyTheWatchedPlayerIsSentTheForm`; the two window tests run for each of the three.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Bring the concepts in `/tmp/claude-0/s/229794238845/scratchpad/stranger-reskin/` (`tools/reskins.py`, and the results under `assets/`) into the script: the shapes `mourner()` and `branch()`, which have more boxes than the old form, and `plain("stitched")`; the painters `Mourner`, `Branch` and `Stitched`; their own texture density of 2. `Porcelain` was not chosen and stays out. If that folder is gone, build them from `stranger-reskins.png`, or from the design's descriptions if that is gone too, and say so in the report. Draw `forms.png`, `views-*.png`, `heads.png`, `peeking.png`, `slip.png` and `at-the-window.png` again, and compare the three with the concept pictures that Levi chose from.
- [ ] **Step 4:** `./gradlew build` passes. Real client: take each of the three at a tree, slipping away, and at the window, by night and with night vision. **The Mourner's torn edges:** look at them in front of sky, water, leaves and glass and at 30 blocks: no clear pixel may draw black, or hide what is behind it. The stranger does not fade today, so draw it once through `FadingBody` at half strength for the same check, as a later step may fade it, and say in the report how that looks.
- [ ] **Step 5:** Commit: "Give the stranger three skins by place".

### Task 7: The night-gaunt's three colours

**Files:**
- Create: `core/GauntColour.java`, biome tags `gaunt_deep_blue.json`, `gaunt_ash_grey.json`
- Modify: `entity/NightGauntEntity.java`, `world/Lands.java`, client `NightGauntModel.java`, `tools/make_night_gaunt_assets.py`, `tools/render_creature.py`, generated textures, `CREDITS.md`, `docs/art/night-gaunt/`
- Test: `GauntColourTest.java` (new), `NightGauntGameTest`, `NightGauntAssetsTest`, `LandsGameTest`

**Interfaces:**
- `GauntColour` `OIL_BLACK`, `DEEP_BLUE`, `ASH_GREY`, with `of(boolean byWater, boolean highOrCold)`, water first. Set in `beginHunt` from the biome at the prey, synced, and kept until it is gone. Texture `night_gaunt_<colour>.png`; `night_gaunt.png` and the script's `VARIANT` go.

- [ ] **Step 1:** Unit test: the four flag pairs. Assets test: all three textures paint every face. Game tests: `itsColourGoesByTheLandUnderItsPrey` (ocean, beach, snowy slopes, plains), `carryingSomeoneElsewhereDoesNotChangeIt`, `itsColourReachesTheClient` (the synced value in the entity's data packet).
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Tags: deep-blue has all oceans, beaches and rivers; ash-grey all mountains, windswept hills and snowy biomes.
- [ ] **Step 4:** `./gradlew build` passes. Real client: take the other two at midnight at the default brightness, about 18 blocks away (`in-game-deep-blue.png`, `in-game-ash-grey.png`), and say whether each can be told from the sky. The brightness itself stays as it is: Levi is asked about it after he has played.
- [ ] **Step 5:** Commit: "Colour the night-gaunts by place".

### Task 8: The placed sea idol

**Files:**
- Create: `core/SeaIdolRules.java`, `core/settings/SeaIdolSettings.java`, `block/SeaIdolBlock.java`, `block/SeaIdolBlockEntity.java`, `world/SeaIdols.java`, block state, models, textures, `loot_table/blocks/sea_idol.json`
- Modify: `block/ModBlocks.java`, `item/ModItems.java`, `item/SeaIdolItem.java`, `core/HorrorConfig.java`, `core/DeepOneRules.java`, `world/DeepOneDirector.java`, `entity/DeepOneEntity.java`, `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`
- Test: `SeaIdolRulesTest.java`, `SeaIdolGameTest.java` (new), `DeepOneRulesTest`, `HorrorConfigTest`

**Interfaces:**
- Settings: `seaIdolNights` 3 (1..64), `seaIdolRadius` 24 (4..64).
- `SeaIdolRules.Wear(int nights, long lastNight)`; `after(wear, nightIndex, isNight)`: a night in which it stands is counted once, when it has begun; nights passed while its land was unloaded are counted too; a clock set back counts one night at most. `isCracked(wear, isNight, c)`: as many nights as the setting have begun and the last is over. `isWorn`: the last has begun.
- The item `eldritchhorror:sea_idol` keeps its id, its line component and its stack size of 1, and becomes a block item. New component `idol_wear` (absent means new) for the wear. The block has `facing` and `state` (`whole`, `worn`, `cracked`), breaks by hand at a touch, and always gives back itself with its line and its wear, also from an explosion. Pistons do not move it. It can stand under water. Using it shows its line to the user above the hotbar.
- `SeaIdols.isWarded(ServerLevel, BlockPos, HorrorConfig)`: looks up points of interest, as `WardingLanterns` does, and then asks the block entity. `DeepOneRules.mayRaid` gains the flag `warded`: no raid comes and the countdown stands still. A Deep One does not choose a target inside, drops one who goes in, plans no path in, and one already inside goes to its water or, without any, straight out.

- [ ] **Step 1:** Unit tests: three nights from a dusk; placed by day and at midnight (that night counts); `takingItUpEachMorningGainsNothing` (ten placements over three nights: cracked after the third); five nights unloaded; the clock set back; a setting lowered below what is used cracks it. Game tests: `noRaidComesInsideItsRadius` (and one comes a block outside); `aRaidUnderWayLeaves`; `itCracksAtTheThirdDawnAndWardsNoMore`; `itKeepsItsLineAndWear` (broken by hand, by TNT, and through saving and loading); `anIdolFromStepThreeCanBePlaced` (an item with only its line); `itDoesNotKeepTheKrakenOrTheScreecherAway`; `theGrudgeIsUntouched`; `looksUpNoUnloadedLand`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement, with a model from the script: a squat carved figure about half a block high, with hairline cracks when worn and split with a piece fallen off when cracked. It must read as the same thing as the item's picture.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client: `docs/art/sea-idol/in-game-states.png` with the three side by side, and a short `README.md` that calls the look a proposal.
- [ ] **Step 5:** Commit: "Let the sea idol be placed to ward off Deep Ones".

### Task 9: The sea blade and arrows

**Files:**
- Create: `core/SeaBane.java`, `core/settings/SeaWeaponSettings.java`, `item/SeaBladeItem.java`, `item/SeaArrowItem.java`, `item/MendSeaBladeRecipe.java`, `entity/SeaArrow.java`, client `SeaArrowRenderer.java`, recipes `sea_blade.json`, `sea_arrow_from_tendon.json`, `sea_arrow_from_ink.json`, `mend_sea_blade.json` with their advancements, item models and textures
- Modify: `item/ModItems.java`, `entity/ModEntities.java`, `core/HorrorConfig.java`, `core/KrakenKill.java`, `world/KrakenLife.java`, `entity/DeepOneEntity.java`, `entity/KrakenTentacleEntity.java`, the game's item tags for swords and arrows, `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`
- Test: `SeaBaneTest.java`, `SeaWeaponGameTest.java` (new), `KrakenKillTest`, `KrakenKillGameTest`, `HorrorConfigTest`

**Interfaces:**
- Settings: `seaBladeDurability` 300 (1..10000), `seaBladeDamage` 6 (1..100), `seaBladeBonus` 8 (0..100), `seaArrowBonus` 6 (0..100), `seaBaneGuardedFactor` 1.0 (0..1; the larger of this and `krakenGuardedFactor` applies).
- `SeaBane.withBonus(double damage, double fullDamage, double bonus)`: the bonus times `damage / fullDamage`, at most once whole. `SeaBane.guardedFactor(boolean bane, c)`. What struck is told by the source: a sea arrow by the entity that hit, whatever is held now; the blade only if it is the weapon of a direct blow. Applied in the `hurtServer` of `DeepOneEntity` and `KrakenTentacleEntity` and in `KrakenLife.strike`, and nowhere else: to all others they are an iron sword and a plain arrow.
- `sea_blade`: speed and reach of an iron sword; takes a sword's enchantments except Mending; no repair on an anvil or grindstone, or by putting two together. Recipe, shaped: ` S `, `S#S`, ` T ` (S deep scale, # iron sword, T kraken tendon). `MendSeaBladeRecipe`: a worn blade and a kraken beak give the same blade unworn.
- `sea_arrow` ×4, shapeless: 4 arrows, a deep scale, a kraken tendon. ×7, shaped: `AAA`, `ASA`, `AIA` (S deep scale, I kraken ink). Flies from bows, crossbows and dispensers (a dispenser's hurt as plain arrows do; the kraken still heeds only players). Keeps at least 0.95 of its speed a tick in water. Cannot be picked up again.

- [ ] **Step 1:** Unit tests: bonus at full, half and no charge, and above full; factor with either setting the larger; limits. Game tests: `twoBlowsKillADeepOne` and `twoBlowsCutATentacle` (a boat's and a swimmer's, at the default healths); `hurriedBlowsGainOnlyTheirShare` (ten seconds of a click each tick do no more than full blows do); `swappingWeaponsGainsNothing` (bow to blade after a plain arrow is loosed; sea arrow loosed, then bare hands: the arrow alone decides); `onOthersItIsAnIronSword` (zombie, player, screecher, night-gaunt); `theBeakIsNotGuardedFromIt` (blade and arrow, with tentacles left: as an iron sword's and a plain arrow's blow on an exposed beak); `itWearsOut`; `aBeakMendsItAndKeepsItsEnchantments`; `nothingElseMendsIt`; `anArrowFliesThroughWater` (20 blocks down it still hits; a plain one does not); `arrowsAreUsedUp`; the recipes, and that each is learned with its first ingredient from the sea.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Add both weapons to `howLongEachWeaponTakes` in `KrakenKillGameTest`, and to the hunt of `isToughButNotTooTough`.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. **The report gives these measured figures**, in the form of step 3's, for the blade, the blade with Sharpness V, and a bow with sea arrows without and with Power V, next to step 3's iron and netherite swords: seconds to kill a kraken exposed and guarded; blows and seconds to cut a boat's and a swimmer's tentacle and to kill a Deep One; health left after such a hunt alone in iron and in the best armour, and for two players; blades used up by one kill. They must show: no lone player in iron armour kills a guarded kraken without healing; two with plain blades in the best armour do; a swimmer with the blade is free before the first bite. If one fails, change `seaBladeBonus`, `seaArrowBonus` or `seaBaneGuardedFactor`, not the kraken, and report the old and new figures.
- [ ] **Step 5:** Commit: "Add the sea blade and arrows".

### Task 9b: More things to make (added 2027-01-02; the owner: "All, we will later come up with more as well")

So that no creature's material serves one recipe only. Every number is a setting in the group of the creature the material comes from; every item has a texture from `tools/make_item_textures.py`, a tooltip saying what it does in plain words, a recipe unlocked by holding its rarest ingredient, and durability where it is worn or swung. Materials that do not exist yet (spinner silk) wait for their creature: the muffled boots are NOT in this task.

**Files:**
- Create: `item/ScaleMailItem.java` (or armour material registration as 26.4.1 has it), `item/TendonBowItem.java`, `item/InkFlaskItem.java`, `entity/InkFlaskEntity.java`, `item/BeakPickItem.java`, `item/GauntCloakItem.java`, `item/WardScrollItem.java`, recipes and advancements under `data/eldritchhorror/`, models and textures
- Modify: `item/ModItems.java`, `en_us.json`, the settings groups, `world/SanityTicker.java`, `world/ScreecherDirector.java`/`GauntDirector.java`/`DeepOneDirector.java` (ward scroll hooks), `tools/make_item_textures.py`
- Test: `MoreItemsGameTest` (new), `HorrorConfigTest`, `ItemAssetsTest`

**Interfaces (defaults, limits):**
- Scale-mail (four pieces; each: leather piece + 4 `deep_scale`; armour as chainmail, durability as iron): per piece worn, sanity drain from rain and from being at sea or in water is reduced by `scaleMailDrainReliefPerPiece` 0.15 (0..0.25), and swim speed rises by `scaleMailSwimBonusPerPiece` 0.05 (0..0.25). It does nothing against any creature.
- Tendon bow (bow + 2 `kraken_tendon`; durability 500): arrows leave it `tendonBowSpeedFactor` 1.25 (1..2) times as fast; sea arrows (Task 9) shot from it keep their full bonus at any range, from another bow only within `seaArrowPlainBowRange` 16 blocks (4..64).
- Ink flask (glass bottle + `kraken_ink`, makes 1; thrown): where it breaks, creatures of this mod within `inkFlaskRadius` 4 blocks (1..16) lose their target and cannot gain one for `inkFlaskSeconds` 6 (1..60); players in it get Blindness for 2 s; under water the radius is doubled. It does not end a kraken's hold or a screecher's visit; the screecher resumes after the time. Counts as "driven off" for nothing.
- Beak pick (`kraken_beak` + 2 sticks; iron-level pickaxe, durability 400): mining speed under water is not slowed (as if Aqua Affinity) and is `beakPickWaterFactor` 1.5 (1..4) times the iron pick's there; on land it is an iron pick. A second use for the beak besides mending the blade: say so in both tooltips.
- Gaunt cloak (chest slot, 6 `gaunt_hide` + string; durability 120): a wearer dropped or falling more than `gauntCloakMinFall` 8 blocks (3..64) falls slowly for the rest of that fall (no fall damage on landing), costing 1 durability per block fallen slowly; it does not stop a night-gaunt from taking them.
- Ward scroll (1 `torn_page` + 1 of a creature's drop, made at a crafting table: strange sinew → screecher, gaunt hide → night-gaunt, deep scale → Deep Ones; one use): read (used) it sends that one creature away from the reader now — the screecher's visit ends as "driven off" WITHOUT counting as an adaptation source and without loot; night-gaunts hunting the reader give up for `wardScrollGauntSeconds` 120 (10..1800); a Deep One raid on the reader turns home. It has no effect on the stranger or the kraken and is not consumed if there is nothing of its creature near (message in the action bar).

- [ ] **Step 1:** Settings tests (defaults, both limits); game tests: `scaleMailSlowsTheDrainInRainByThePiecesWorn`, `scaleMailSwimsFaster`; `theTendonBowShootsFaster`, `seaArrowsLoseTheirBonusBeyondRangeFromAPlainBow`; `theInkFlaskMakesADeepOneLoseItsPrey`, `theInkFlaskDoesNotFreeAHeldSwimmer`, `theInkFlaskReachesFartherUnderWater`; `theBeakPickMinesUnderWaterAtItsFactor`; `theGauntCloakSlowsALongFallAndWears`, `aShortFallIsNotSlowed`; `aWardScrollSendsTheScreecherOffWithoutLootOrAdaptation`, `…TurnsARaidHome`, `…MakesGauntsGiveUp`, `isKeptWhenNothingIsNear`, `doesNothingToTheKrakenOrTheStranger`; recipes and unlocks; `ItemAssetsTest` for the new textures.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Pictures of each item's icon in `docs/art/items/` with a README; proposals for the owner.
- [ ] **Step 4:** `./gradlew build` passes; `runGameTest` five more times. State in the report the measured figures (drain with 0/2/4 pieces; arrow speed; pick times).
- [ ] **Step 5:** Commit: "Add more things to make from what the creatures leave".

### Task 10: The journal

**Files:**
- Create: `core/JournalEntry.java`, `world/Journals.java`, `item/JournalItem.java`, `net/JournalPayload.java`, client `JournalScreen.java`, `tools/make_journal_assets.py`, its textures, `recipe/journal.json` with its advancement
- Modify: `item/ModItems.java`, `world/SanityTicker.java`, `world/StrangerDirector.java`, the directors or entities where a horror is seen, `command/EldritchCommand.java`, entry points, `en_us.json`, `CREDITS.md`
- Test: `JournalEntryTest.java`, `JournalGameTest.java`, `JournalPagesTest.java` (client, new), `CommandGameTest`

**Interfaces:**
- `JournalEntry`: an id for each of the 6 torn pages (`page.1`…), the 4 idol lines (`idol.1`…), and two for each of `screecher`, `stranger`, `night_gaunt`, `deep_one`, `kraken` (`kraken.met`, `kraken.known`). `all()` in reading order; `of(String)`, empty for an unknown id.
- `Journals`: the player's entries as an attachment, saved, copied on death; `note(player, entry)`; `file(player)` (takes every torn page out of the inventory and notes it; notes idols' lines; notes the `known` half for each drop carried); `has`. Ids it does not know are kept and not sent.
- `met` is noted where the creature is really seen, with or without a journal: `SanityTicker.markSeeingHorror` gains what is seen, for the screecher, Deep Ones, night-gaunts and the kraken; the stranger when a sighting ends in which the player had it in view (`strangerSeenAngle`). A hallucination or a friend's sighting notes nothing.
- `journal`: stacks to 1, shapeless from a book, an ink sac and string, learned with the first torn page. Using it does `file`, then sends `JournalPayload(List<String> entries)` to that player alone.
- `JournalScreen`: an open book of two sides, turned with arrows, keys and the wheel, closed with Escape; creatures first, one to a spread (left `met`, right `known`), then pages and carvings. What is missing shows as "A page is missing here." without a name. The text wraps within the page at every GUI scale and is read by the narrator. It knows nothing but the ids it was sent.
- `/eldritch journal fill <player>` and `/eldritch journal clear <player>`, operators only.
- **Draft texts, for Levi's review:**

| Entry | Text |
| --- | --- |
| `screecher.met` | We hear it a long while before it comes. A far cry is time enough to reach a bed or shut a door. A near one is not. |
| `screecher.known` | Hurt it enough and it goes, until the next time. What hurt it most will hurt it less. It forgets only its oldest wound. Fire is slow, but it counts. A wall is a stair to it, and a hole is a door. |
| `stranger.met` | There was a tree, and then there was a tree and someone. It has not come nearer. I have not gone to look. |
| `stranger.known` | It leaves paper where it stood, as if we had asked it something. It has never touched anyone. By the water it grieves, and under the trees it has branches. I think it is one and the same. |
| `night_gaunt.met` | No sound, and no face. It took the lamb out of the open field, and then the shepherd. Nobody has been taken from under a roof. |
| `night_gaunt.known` | The hide drinks light. Four pieces round a lantern, and the place where it stands is left alone. They do not hurt those they carry. The ground does that. |
| `deep_one.met` | They come up after dark, three or four together. Keep out of the shallows. They do not go far from their water, and they do not open doors. |
| `deep_one.known` | The sea counts its dead and sends more. One of their own carvings, set down by the house, turns them away until it cracks. Their scales will edge a blade, with a tendon from the great one to bind it. |
| `kraken.met` | The boat grew heavy. Something passed beneath us, and went on passing. We turned for the shallows, and that is why I can write this. |
| `kraken.known` | Cut the arms and it lets go. Only its mouth is soft, and the arms guard it from plain iron. Not from scale and tendon, on a blade or behind an arrowhead. A lantern bound with the same, hung on a boat, and it passes by. |

- [ ] **Step 1:** Unit tests: ids are unique, each has its text in `en_us.json`, and every page and idol line in `ModItems` has an entry. `JournalPagesTest`: what each spread shows for no entries, for one half, and for all; an unknown id changes nothing. Game tests: `tornPagesGoIn` (three pages with two alike: all gone from the inventory, two entries); `idolsAreNotedAndKept`; `seeingACreatureNotesItsFirstHalf` (each of the five) and `aHallucinationNotesNothing`; `aDropInHandTeachesTheSecondHalf` (each of the five, and not from a chest); `friendsSeeOnlyTheirOwn` (one book, two players: each is sent their own list, and nobody else gets a packet); `deathAndALostBookLoseNothing`; `aWorldFromStepThreeHasAnEmptyJournal` (and its torn pages can be filed); `nothingHiddenIsSent` (the payload holds ids only); both commands and their refusal to others.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. The book's picture comes from the script, drawn from nothing of the game's. The same words stand in the screen and in the tooltips of pages and idols: reuse their language keys.
- [ ] **Step 4:** `./gradlew build` passes, and the mod starts on a dedicated server. Real client: `docs/art/journal/in-game-empty.png`, `in-game-creature.png`, `in-game-pages.png` at GUI scales 2 and 4; check that no line is cut off.
- [ ] **Step 5:** Commit: "Add the journal".

### Task 11: The false sounds

**Files:**
- Create: `sounds/false_knock.ogg`
- Modify: `sounds/whisper.ogg`, `sounds/false_footsteps.ogg`, `sounds.json`, `sound/ModSounds.java`, `world/SanityTicker.java`, `tools/make_placeholder_sounds.py`, `en_us.json`, `CREDITS.md`, `docs/step-1-decisions.md`
- Test: `SanityGameTest`, `SoundFilesTest.java` (new)

**Interfaces:**
- `ModSounds.FALSE_KNOCK`. A due false sound is the whisper, the footsteps or the knock, each with a chance of one in three.
- Sources in `/tmp/claude-0/s/229794238845/scratchpad/audio/candidates/`: `whisper-B_ghost-voice-pack-sampler.ogg` is from "Ghost Voice Pack" (`opengameart.org/content/ghost-voice-pack`; the saved page names Sorth as its author and CC0); `footsteps-B_stone-six-steps.ogg` is the six stone steps of "Fantozzi's Footsteps (Grass/Sand & Stone)" (`opengameart.org/content/fantozzis-footsteps-grasssand-stone`; Fantozzi, submitted by qubodup, CC0).

- [ ] **Step 1:** Tests: `SoundFilesTest` (every sound in `sounds.json` has a file, every file is Ogg Vorbis with one channel, every file is in `CREDITS.md` and no line there lacks a file, and every event has a subtitle); `eachFalseSoundComes` in `SanityGameTest` (in 300 sounds each of the three comes at least 60 times); `falseSoundsAreNearAndAudible` and `effectsArePrivate` also cover the knock.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Open both source pages and check the licence and the author on the page itself; the copies in `audio/pages/` are a help, not proof. **If a page cannot be opened or does not say CC0, that file is not added**: its placeholder stays, and the report and the decisions file say so. Move the old `false_footsteps.ogg` to `false_knock.ogg` unchanged. Cut the whisper to seconds 0 to 16.9 with the last half second faded out, and make both recordings one channel; bring them to the loudness of the files they replace, to within 2 dB. Take the two replaced sounds out of the script, and let it write the knock. `CREDITS.md` gets a line for each in the form of the kraken's.
- [ ] **Step 4:** `./gradlew build` passes. In `docs/step-1-decisions.md`, replace "You have picked none of these yet" with what was picked, say that the screech is still open as all five candidates sounded robotic, and mark as built what is. The screech files are not touched.
- [ ] **Step 4b (the owner, 2027-01-02: "Cut into few shorter"):** The whisper is not one 17-second sound: cut the first half of B at its silences into its separate whispers (three to six files, each about 2–5 s, faded at both ends, mono), `whisper_1.ogg`… listed as variants of the one whisper event in `sounds.json`; the assets test checks the list, mono Vorbis and a length of at most 6 s each. This replaces "whole" in the decision above.
- [ ] **Step 5:** Commit: "Replace the whisper and the footsteps with recordings".

### Task 12: Playtest notes and the full check

**Files:**
- Create: `docs/playtest-step-4.md`, `docs/step-4-decisions.md`
- Modify: `README.md`, `docs/step-1-decisions.md`, `docs/step-2-decisions.md`, `docs/step-3-decisions.md`, `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (what is built), `docs/dev/api-notes-26.4.1.md`

- [ ] **Step 1:** Write `docs/playtest-step-4.md` in the shape of `docs/playtest-step-3.md`: what is new; a walkthrough with the real commands and replies (the screecher through a doorway, a crawlway and up a pillar; lava; its head; its three lands; each of the stranger's skins; the night-gaunts' colours; an idol from dusk to its last dawn; the blade on a Deep One, a tentacle and the beak; the arrows under water; the journal from empty; the three false sounds; the Nether at night; two players); every step-4 setting with default and limits read from `core/settings/`; the measured figures of Task 9; and what was not verified. Say plainly that **a settings file from an earlier build keeps `"screecherMaxAdaptations": 4`**, to be changed to 5 by hand, and what of a house still keeps the screecher out, now that it crawls and climbs.
- [ ] **Step 2:** Write `docs/step-4-decisions.md` in the shape of `docs/step-3-decisions.md`: questions waiting for Levi (the screecher's new poses; that an open doorway no longer stops it; the three skins in the game; the idol's look, nights and radius; the blade's strength and its recipe; the journal's texts and how its pages are earned; the whisper's length), every decision from this plan and from the work with what it costs if wrong, known small things, not verified. In the three earlier files, mark as built what now is, and move what Levi has answered. In the design, mark the same in 5.1, 5.2, 5.3, 5.12, 5.13 and section 6.
- [ ] **Step 3:** `./gradlew clean build`, then `./gradlew runGameTest` twenty times in a loop that stops on the first failure. A failure is diagnosed, not rerun past. Start the built jar once on a dedicated server with a settings file and a world from step 3, and compare the file before and after: unchanged.
- [ ] **Step 4:** Commit: "Write the step 4 playtest notes".
