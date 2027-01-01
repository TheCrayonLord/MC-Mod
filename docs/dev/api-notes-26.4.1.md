# Notes on Minecraft 26.4.1, Fabric and GeckoLib 5.6, gathered while building step 1

Real class and method names found in the jars, by area. Check them against the jars again before relying on them in a later game version.

---

## From task 4


- Attachments: `AttachmentRegistry.create(Identifier, builder -> builder.persistent(codec).copyOnDeath())`; on entities `getAttached`, `getAttachedOrGet(type, supplier)`, `setAttached`, `removeAttached`, `hasAttached`. Return from the End keeps them (tested).
- Ticks: `ServerTickEvents.END_SERVER_TICK` (also `START_SERVER_TICK`, `START_LEVEL_TICK`, `END_LEVEL_TICK`).
- Sleep: `EntitySleepEvents.STOP_SLEEPING (entity, bedPos)`. It fires before the sleeping state is cleared, so `isSleepingLongEnough()` still works, and after the clock has moved to morning. `ALLOW_SLEEPING` and `ALLOW_NEARBY_MONSTERS` exist for the screecher's bed rule.
- Time: `level.getOverworldClockTime()`. There is no `getDayTime`. `level.clockManager()` has `setTotalTicks`, `addTicks`, `moveToTimeMarker`, `isAtTimeMarker`. `/time set <number>` is absolute and can go backwards; `/time set night` moves to a time marker.
- Time in a test: `helper.setTime(ticks)`. It is global, and tests in one environment run side by side: change it and put it back within one tick (`keepingTime` in `NightTrackerGameTest`), or give the test its own environment file in `src/gametest/resources/data/eldritchhorror-gametest/test_environment/` and name it in `@GameTest(environment = ...)`.
- Mock players: `TestPlayers.join(helper)`, `joinOnSurface`, `moveTo`, `leave` (new helper in the gametest package; always `leave`). They are on the real player list and load saved data. They do not run their own tick; call `player.doTick()` for that, for example to fall fully asleep. Vanilla's `makeMockServerPlayerInLevel()` is deprecated for removal; `makeMockServerPlayer(GameType)` is not added to the level.
- The test world is flat: ground top at y 3, sea level -63, so "below sea level" is only the lowest layer.
- `helper.spawn` appears to skip normal spawn setup: a spawned goat had no charge cooldown and charged at once.
- Blocks and entities: `Blocks.BED.red()`, `EntityTypes.COW`. AI: `mob.getGoalSelector()` is public; goats and some others use `getBrain()` instead of goals.

## Files changed

`EldritchHorror.java`, `core/HorrorConfig.java`, `world/{PlayerHorror,NightTracker,Omens,GroupStage}.java`, `HorrorConfigTest.java`, `gametest/{NightTrackerGameTest,TestPlayers}.java`, gametest `fabric.mod.json`, `test_environment/{bed_night,omen_night}.json`.

## Self-review

Read the diff; no numbers outside the settings file except the vanilla day's own times, the 20-tick intervals and the goal priority. Game test logs contain "Services are unavailable" warnings: the sandbox has no route to Mojang's login service; unrelated to the mod.

---

# Fix report: surface rule

Replaces "Behaviour to confirm" item 1 and the first "Not covered by a test" item above.

**Change.** Underground now means below sea level *and* no open sky. Everything else in the Overworld is surface. The decision is the pure helper `NightTally.isUnderground(openSky, y, seaLevel)`; `NightTracker.isOnSurface` calls it, and both the sampling and the dusk check go through that method.

**Tests**
- `NightTallyTest.undergroundNeedsBothARoofAndDepth`: roofed below sea level is underground; roofed at sea level, roofed above it, an open pit and open ground are not.
- `noAdvanceUnderground`: eyes at the bottom layer of the world, below sea level and roofed. No omen, night weighs 0.25.
- `roofedHouseCountsAsSurface` (new): no open sky, above sea level. Count 5 gives an omen, and the full night counts 1.0. The roof is the test world's own ground rather than a built house, because that needs no light update.
- The open pit is covered by the unit test only, because sky light in a deep shaft was unreliable in the test world.

**RED:** `./gradlew runGameTest` before the change to `isOnSurface`:
`roofed_house_counts_as_surface failed: Expected omen pending to be true: was false`, `1 required tests failed`.

**GREEN:** `./gradlew build`:
`All 21 required tests passed :)`, unit tests 34/34, `BUILD SUCCESSFUL`. `./gradlew runGameTest` five more times: 21/21 each time.

**Consequences of the rule**
- A cave inside a mountain, above sea level, counts as surface.
- A player diving counts as underground: water dims the sky light, so the game reports no open sky, and their eyes are below sea level.

---

# Fix report: review round 1

**1. Open water counted as underground. Fixed, but not with the suggested vanilla method.**
`canSeeSkyFromBelowWater` rejects any block that dims light and is not marked `liquid()`. Read from the source: kelp and seagrass dim light by 1 (they contain water) and are not marked `liquid()`, so a player under kelp would still have been underground. `NightTracker.hasOpenSky` instead climbs from the eyes until it finds full sky light. It passes air, glass, and water without a collision shape (so water plants too), and stops at anything else that dims light. Ice therefore still counts as a roof: a diver under ice is underground.

`SanityTicker`'s "outdoors" called `canSeeSky` directly rather than the shared helper, so it would have missed the fix. It now uses `hasOpenSky` too: a player in open water at night is outdoors, and by day gets daylight's restore.

**2. Storm sleep used up the omen. Fixed.** That branch now only marks the night as the current one, so it is counted with full weight and sanity is restored. The omen, stage advance and drone wait for the next dusk the player sees.

**3. Test cleanup.** The two death tests and the rejoin test now run through `withPlayer`, and `groupUsesLowestStage` uses `finally`. `TestPlayers.leave` removes whoever is on under that player's id, so it is safe to call twice and works after a respawn. The two live tests (bed, omen night) and `SanityGameTest` still clean up only on success; they were not in the finding.

**Tests**
- `openWaterCountsAsSurface` (new): eyes at the bottom of the world, below sea level, under a full column of water, then of kelp: omen, count +1. With a stone lid on the water: no omen, +0.25.
- `stormSleepDoesNotUseUpTheOmen` (new): count 5, storm sleep: night counted, no omen pending. Next dusk: active omen. A second storm sleep with the omen pending: still stage 1. Next dusk: stage 2.
- `surroundingsChangeSanity`: added the night drain under open water.
- `roofedHouseCountsAsSurface`: its spot was inside the topmost ground block, so nothing was over it. Moved one block down, so there is now a real roof.

**RED:** `./gradlew runGameTest` before the fixes, `2 required tests failed`:
`open_water_counts_as_surface: Expected omen pending to be true: was false`
`storm_sleep_does_not_use_up_the_omen: Expected omen pending to be false: was true`

**GREEN:** `./gradlew build`: `All 32 required tests passed :)`, unit tests 44/44, `BUILD SUCCESSFUL`. `./gradlew runGameTest` 20 more times: 32/32 each time.

While writing the water test, its first version failed every time: I had the shaft start above the ground, so the lid sat in open air. That was a mistake in the test, not in the rule.

---

# Fix report: review round 2

**Slab and stair roofs counted as open sky. Fixed with the inversion**, not the face-occlusion check: it is shorter and does not depend on how each block happens to stop light. `NightTracker.hasOpenSky` still returns true wherever full sky light reaches the spot. Otherwise it climbs only through air, and through blocks that hold water and have no collision shape (water, bubble columns, kelp, seagrass). Any other block is a roof. Sanity's "outdoors" uses the same method.

Consequences:
- Dry rooms under glass are still open sky, because full light reaches them. Under water *and* glass is roofed.
- A swimmer whose eyes are in the water directly below a lily pad counts as roofed, so as underground if that is below sea level.
- `hasOpenSky` is now public so that the game tests can call it.

**Tests**
- `slabsAndStairsAreARoof` (new): bottom slab, top slab, stairs and upside-down stairs directly over the player's head, in an open shaft, above and below sea level. None is open sky. Above sea level the night is still a surface night (omen, +1); below it is underground (no omen, +0.25). It checks within the tick in which the blocks are placed, so it tests the climb, not the game's settled light.
- The open water, kelp and stone-lid cases are unchanged and pass.

**Cleanup.** The single-tick tests in `SanityGameTest` use `try`/`finally`. The three tests that run over several ticks (bed, omen night, `serverAppliesSanity`) cannot use one `finally`, so steps that can fail go through `TestPlayers.step`, which removes the player on failure, and `TestPlayers.leaveBeforeTimeout` covers a wait that never ends. Checked by temporarily breaking all three: 52 joins, 52 leaves, nobody left on.

**RED:** `./gradlew runGameTest` before the fix: `slabs_and_stairs_are_aroof failed: Block{minecraft:stone_slab}[type=bottom,waterlogged=false] should be a roof`, `1 required tests failed`.

**GREEN:** `./gradlew build`: `All 41 required tests passed :)`, unit tests 44/44, `BUILD SUCCESSFUL`. `./gradlew runGameTest` 12 more times: 41/41 each time. Built again after the commit with the same result.

---

## From task 5


- Sound registration: `Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id))` gives the `Holder<SoundEvent>` that packets need. Add new sounds to `ModSounds`, `sounds.json`, `en_us.json`, the script and `CREDITS.md`.
- One player only: `ModSounds.playTo(player, sound, source, pos)`. It sends `ClientboundSoundPacket` with `player.connection.send`, and raises the volume with distance so the sound is always heard: range is 16 blocks times volume, for volume above 1.
- Everyone nearby: `level.playSeededSound(...)` and the other `playSound` methods broadcast within that range.
- Screecher: call `SanityTicker.markSeeingHorror(player)` each tick it is in sight; checking line of sight and `screecherSightRange` is the caller's job. For a false screech to pass as real, the real distant one should use `SCREECH_FAR` with `SoundSource.HOSTILE`, at a similar distance.
- Unsaved per-player state: `AttachmentRegistry.create(id)`, or with `builder -> builder.copyOnDeath()` to outlive death.
- Packets in tests: `TestPlayers.takeSoundsSentTo(player)` returns and clears what was sent. The server holds packets back until the end of its tick, so the helper flushes first. Read other packet types, such as the phantom payload, from the same channel.
- Light: `level.getBrightness(LightLayer.BLOCK, pos)`, `level.getMaxLocalRawBrightness(pos)`.

## Self-review

Read the diff. The remaining constants are the tick interval and the audibility ratio in `ModSounds`. No damage, message or HUD element is involved.

---

## From task 6

- Registration: `CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> ...)` (`net.fabricmc.fabric.api.command.v2`).
- Permission: `.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))`. `requires` only accepts this kind of check; a plain lambda throws when commands load. Test permissions: `LevelBasedPermissionSet.MODERATOR` / `GAMEMASTER`.
- Arguments: use `net.minecraft.commands.arguments.{IntegerArgument, DoubleArgument, EntityArgument}`. Plain Brigadier number types crash command loading.
- Running a command in a test: there is no `getDispatcher()`. Use `server.getCommands().performPrefixedCommand(source, command)`; it runs at once. A `source.withCallback(..)` callback fires only if the command ran (parse and permission failures never call it). Source: `server.createCommandSourceStack().withSource(..).withPermission(..)` or `player.createCommandSourceStack()`. See `CommandGameTest`.
- Test players are all named "test-player"; give a unique `GameProfile` name to target one by command.

---

## From task 7

- Saved data on 26.4.1: `new SavedDataType<>(Identifier, Supplier<T>, Codec<T>, DataFixTypes)`; the data-fix type
  may be `null` with Fabric. `SavedData` has only `setDirty`/`isDirty`; there is no save/load method to override.
- `level.getDataStorage().computeIfAbsent(TYPE)` is per dimension; `server.getDataStorage()` is the world-global one.
- Use `WorldHorror.get(server)` and its setters. Each setter marks the data dirty.
- Reload in a test: `server.overworld().getDataStorage().saveAndJoin()`, then
  `new SavedDataStorage(DimensionType.getStorageFolder(Level.OVERWORLD, server.getWorldPath(LevelResource.ROOT))
  .resolve("data"), server.getFixerUpper(), server.registryAccess()).get(WorldHorror.TYPE)`.
- `WorldHorror` is shared by all game tests, which run side by side: set and check within one tick, or use a
  separate test environment.

---

## From task 8

- **Registration:** `Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(...).build(key))`;
  `noSave()` stops saving. Attributes: `FabricDefaultAttributeRegistry.register(type, builder)`, after the settings load.
- **Spawning:** `ModEntities.SCREECHER.create(level, EntitySpawnReason.EVENT)`, `snapTo(pos)`, `beginVisit(player,
  adaptations)`, `level.addFreshEntity(entity)`. Call `beginVisit` before its first tick, or it leaves.
- **End of a visit:** `ScreecherEntity.VISIT_ENDED.register(screecher -> ...)`, a Fabric event registered once at startup.
  It fires once per visit, on the server, when the entity is removed for any reason (vanished, void, chunk unloaded).
  `isDrivenOff()` and `damageThisVisit()` (after resistance) are still readable.
  - It fires when the screecher vanishes, up to 10 seconds after the drive-off.
  - From reading the source, a server stop does not remove entities in loaded chunks, so expect no event then. Use
    the saved `visitActive` flag on restart. If a stop during the flight should still count as a drive-off, check
    `isDrivenOff()` on the live entity each tick.
- **GeckoLib 5.6:** package `com.geckolib`. The entity implements `com.geckolib.animatable.GeoEntity`, with
  `registerControllers(AnimatableManager.ControllerRegistrar)` and `getAnimatableInstanceCache()` from
  `GeckoLibUtil.createInstanceCache(this)`. Handlers take an `AnimationTest` and return a `PlayState`.
  - Controller `movement` loops `idle`, `walk`, `run`, `flee`, chosen from movement, `isLeaving()` and `isAggressive()`
    (both synced). Controller `action` plays `attack` and `screech`, set off by the server with `triggerAnim`.
  - Renderer (client source set): extend `com.geckolib.renderer.GeoEntityRenderer<ScreecherEntity, R>`, whose constructor
    takes `(context, entityType)` or `(context, geoModel)`. `DefaultedEntityGeoModel(entityType)` resolves model and
    animation ids to `eldritchhorror:entity/screecher` and the texture to `textures/entity/screecher.png`. Not tried.
  - Do not call `triggerAnimation` on a controller on the server; it uses client classes. `triggerAnim` is safe.
- **Tests:** use environment `eldritchhorror-gametest:screecher_night`. Test players join in creative and cannot be hurt
  until `player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket())`; see `joinPrey`. Their immunity
  after a hit never runs out. Each test area is fenced with barriers. `setNoAi(true)` keeps a screecher still while its
  visit rules still run.

## Files
New: `entity/{ModEntities,ScreecherEntity}.java`, `item/ModItems.java`, `items/`, `models/item/` and `textures/item/`
`strange_sinew`, `data/minecraft/tags/entity_type/does_not_break_brittle_ice.json`, `tools/make_placeholder_textures.py`,
`ScreecherEntityGameTest.java`, `test_environment/screecher_night.json`.
Changed: `EldritchHorror.java`, `HorrorConfig.java`, `HorrorConfigTest.java`, `ModSounds.java`, `SanityTicker.java` (comment),
`en_us.json`, `CREDITS.md`, game test `fabric.mod.json`.

## Self-review
`ScreecherEntity.java` is 533 lines, as the plan names one file for it. The two goals are nested classes and could
move out if it grows.

## Fix report, round 1 (commit 8f9cf06, on top of ad9ea65)
**Changed**
- `HuntGoal.tick` returns at once when the hunt is over: it is leaving, or the target has died, logged out or left the
  dimension. `FleeGoal.start` drops any path still being followed.
- `screecherReach` above 16 falls back to its default, 4.5. 16 itself is accepted.
- `ENDED` in `ScreecherEntityGameTest` is now a `WeakHashMap` of counts, so removed entities are not kept. Clearing a
  list could have wiped an entry that another test, running side by side, was about to check.

**New tests:** `doesNotStrikeOnceDrivenOff` and `doesNotApproachOnceDrivenOff`. Each lets it hunt and strike, makes a
strike or a new path due, makes it leave, then checks 10 ticks for damage and approach, on both tick parities. They call
`leave(true)`, as a drive-off does, rather than landing a last blow: the knockback lifts it off the ground, where it
cannot set off on a path, and that hid the approach fault in the first version of the test.

**RED**
- `./gradlew test` before the cap: `HorrorConfigTest > sanitizedReplacesBadValues() FAILED`
- `./gradlew runGameTest` with the old `ScreecherEntity.java`:
  - `does_not_approach_once_driven_off: it should not come closer`
  - `does_not_strike_once_driven_off: Expected health after the drive-off to be 20.0: was 11.0`

**GREEN:** `./gradlew build` (covers ScreecherEntityGameTest, HorrorConfigTest and ScreecherDirectorGameTest)
- 57 unit tests, 0 failures
- `87 GAME TESTS COMPLETE`, `All 87 required tests passed :)`, `BUILD SUCCESSFUL`

---

## From task 9

- `ScreecherDirector.startVisit/summon(server, player)` return a `Start` value; `dismiss(server)` returns false if there was no visit;
  `blocksSleep(player)`; `tick(server)` moves the director on by one tick; `recover(server)` is the restart rule.
- **Tests with a visit:** take a `WorldState.of(world)`, `dismiss` first and last, and `restore`. See `isolated` and `withTarget`.
- **Land in game tests:** the server loads almost nothing around test players. Use a ticket of your own `TicketType` plus
  `level.getChunk` (see `loadLandAround`). `TicketType.FORCED` and `setChunkForced` are saved with the test world, which is
  kept between runs.
- **Clock in game tests:** it runs while chunks load, so call `helper.setTime` at the start of a test that needs night.
- New test players look in a random direction: `snapTo` turns the body only, so call `setYHeadRot` too.
- `EntityType.create` returns null for a monster in Peaceful.

## Files
New: `world/{ScreecherDirector,ScreecherSpawnPoint}.java`, `gametest/{ScreecherDirectorGameTest,WorldState}.java`,
`test_environment/{director_night,director_sleep}.json`.
Changed: `EldritchHorror`, `EldritchCommand`, `HorrorConfig`, `HorrorConfigTest`, `ScreecherEntity`, `NightTracker`, `en_us.json`, game test
`fabric.mod.json`, `CommandGameTest`, `WorldHorrorGameTest`, `NightTrackerGameTest`, `ScreecherEntityGameTest`.

## Self-review
Read the diff. The stages at which it is heard (2) and comes (3) are named constants in the director, like the sanity tiers in
`SanityTicker`; they are what those stages mean rather than tuning numbers.

---

## From task 10

- **Files:** for an entity `mod:name`, `DefaultedEntityGeoModel` uses `assets/mod/geckolib/models/entity/name.geo.json`,
  `assets/mod/geckolib/animations/entity/name.animation.json` and `assets/mod/textures/entity/name.png`. The ids that
  it gives for the first two are `mod:entity/name`, without folder or suffix.
- **Registration:** `EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, TYPE, Renderer::new)` in
  `onInitializeClient`. It takes a registry in 26.4; `net.minecraft.client.core.registries.BuiltInClientRegistries`.
- **Renderer:** extend `GeoEntityRenderer<E, LivingEntityRenderState>` and pass a `GeoModel` to `super`.
- **Model format:** Bedrock geometry 1.12.0. -Z is the front and +X the creature's left. Positive X rotation tips an
  upright bone forwards and swings a hanging one backwards. Rotations in animations add to the bone's own.
- **Texture:** use a `uv` and `uv_size` for each face, so that cubes need not have whole-number sizes.
- **Animations:** plain numbers with straight lines between keys; `tools/geckolib_model.py` reads only that kind. A later
  controller replaces all of a bone's pose, not only what it changes, so an action should leave out the legs.
- **`AnimationController(name, handler)` does not blend.** Pass a number of ticks as the second argument.
- **Next creature:** `geckolib_model.py` works as it is. The layout, painting and drawing code sits in the two screecher
  scripts and should move to a shared file when a second creature needs it.
- **Client run:** `enableClientGameTests = true` in `build.gradle`, a `fabric-client-gametest` entry point, then
  `xvfb-run ./gradlew runClientGameTest` with the variable and the switch above (the switch through
  `JAVA_TOOL_OPTIONS`, added to what is there). Takes under a minute. Use `getInput().resizeWindow`, not the
  screenshot's `withSize`, which spoils the picture.

---

## From task 11

- **Payload:** a record implementing `CustomPacketPayload`, with a `Type` and a `StreamCodec<RegistryFriendlyByteBuf, T>`. Register with
  `PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC)` in the common entry point, which runs on both sides (`serverboundPlay()`
  for the other direction). Send with `ServerPlayNetworking.send(player, payload)`. Receive with
  `ClientPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> ...)`.
- **In game tests:** `TestPlayers.takePhantomsSentTo(player)`. Payloads arrive as `ClientboundCustomPayloadPacket`. Each `take...`
  call drops the packets of other types.
- **Client-only entity:** call its constructor, then `setId` (a negative one), `snapTo`, set `yBodyRot`, `yHeadRot` and their `O`
  twins, then `clientLevel.addEntity`. Remove with `clientLevel.removeEntity(id, DISCARDED)`. Override `isPickable` to keep
  it out of the crosshair. Forget it when the level changes or on `ClientPlayConnectionEvents.DISCONNECT`.
- **Ticking on the client:** `ClientTickEvents.END_LEVEL_TICK` stops while the game is paused; `END_CLIENT_TICK` does not.
- **Attack key:** `ClientPreAttackCallback` also fires while the key is held; `clicks > 0` means a new press.

## Self-review
Read the diff. No gameplay number outside `HorrorConfig`. `core` has no Minecraft imports. Nothing tells the player their sanity.
