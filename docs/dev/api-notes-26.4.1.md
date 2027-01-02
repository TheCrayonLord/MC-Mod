# Notes on Minecraft 26.4.1, Fabric and GeckoLib 5.6, gathered while building steps 1 to 3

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
  - Controller `movement` loops `idle`, `walk`, `run`, `flee`, `stoop`, `crawl` and `climb`, chosen by
    `ScreecherGait` from posture, climbing, `isLeaving()` and speed. Controller `action` plays `attack` and `screech`, set
    off by the server with `triggerAnim`.
  - Renderer (client source set): extend `com.geckolib.renderer.GeoEntityRenderer<ScreecherEntity, R>`, whose constructor
    takes `(context, entityType)` or `(context, geoModel)`. `DefaultedEntityGeoModel(entityType)` resolves model and
    animation ids to `eldritchhorror:entity/screecher`. `ScreecherModel` picks the texture by its colour.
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

---

# From step 2

By subject, from all of its tasks. Names of the mod's own classes are as they stand at the end of step 2.

## The stranger

- `StrangerPayload` carries the whole sighting every time, and only the action differs. `form` is the `StrangerForm` ordinal. `form().height()` and `halfWidth()` are what the sight checks assume, so a model must not be larger.
- A sighting at a window does not go through `StrangerSighting.next` but `nextAtWindow`, so `strangerVanishDistance` does not apply there.
- In tests: `TestPlayers.takeStrangersSentTo(player)`. `StrangerScene` has `withPlayer`, `configWith(json)` (changed settings for one test), `setSanity` and `startVisit`, for any test that needs a player on open land by day.

## Night-gaunts

- `NightGauntEntity`: `beginHunt(player, config)` before it is added, `isLeaving()`, `isSwooping()` (synced), `course()` (null unless carrying). Animations `fly`, `swoop`, `carry`.
- `GauntDirector`: `summon`, `tick`, `mayTake(player, config)`, `isCarried`, `onTaken(player)`, `onReleased(player, config)`, `ticksUntilNext`, `setTicksUntilNext`. A test that wants a player taken twice needs `gauntGraceSeconds` 0, or must let the grace run out through `tick`.
- It moves by what its AI last set as its movement. A tick of AI that sets none repeats the last one, so set it to zero where it should stop.
- `GauntDropPoint.isSafeBelow(level, x, y, z)` and `groundHeight(level, x, y, z)` look down from `y`. Pass the carried player's feet. Neither loads land.
- In tests: `GauntScene` runs a night on land of its own within one server tick.

## Entities

- **Riding:** on the server, `Entity.startRiding` refuses a vehicle whose type has `.noSave()`. To keep a rideable entity from being saved, override `saveAsPassenger(ValueOutput)` to return false. Do not override `shouldBeSaved()`: when land unloads, the game removes only entities that it means to save, and others stay behind.
- **Sneaking off a mount** is handled just after the vehicle's tick. Clearing the rider's shift key at the start of that tick prevents it, without a mixin.
- **Where a rider hangs:** `EntityType.Builder.passengerAttachments(y)`. A player rides 0.6 above their feet, so their feet are at the vehicle's y + attachment - 0.6. Nobody can aim at what they ride unless their eyes are in its pick box: `canBePickedFromInside()`, `getPickRadius()`.
- **Falls:** `fallDistance` grows with each movement packet, and the landing packet adds its own stretch and deals the damage at once. So a clamp each tick misses the last stretch. `ServerLivingEntityEvents.ALLOW_DAMAGE` can catch it. The tip of a `SpeleothemBlock` adds 2.5 blocks, doubles the damage and deals `DamageTypes.STALAGMITE`, not `FALL`.
- **Blows in a row:** `LivingEntity.damageCooldownTime` (20 after a blow) makes a second one count only for what it exceeds the first by. Set it to 0 between blows in a test.
- **Eyes under water:** `entity.isEyeInFluid(FluidTags.WATER)`, worked out once a tick, so let one pass in a test.
- **Client-only entity:** `entity.setId(id)`, `ClientLevel.addEntity(entity)` (replaces one with the same id), `ClientLevel.removeEntity(id, Entity.RemovalReason.DISCARDED)`. Ids in use: `Integer.MIN_VALUE` (phantom), `Integer.MIN_VALUE + 1` (stranger). `noSummon()` on the type keeps `/summon` from making one.
- An entity type with no renderer crashes a client that sees it (`EntityRenderDispatcher.shouldRender`; read from the source).

## World, light and sight

- **Line of sight:** `level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()))`. `VISUAL` passes through glass. It loads the land it crosses, so check `level.hasChunksAt(x0, z0, x1, z1)` first. `state.isSolidRender()` is a whole, opaque block.
- **Blocks on a line:** `BlockGetter.traverseBlocks(from, to, context, (context, pos) -> resultOrNull, context -> missResult)`.
- **Glass:** `ConventionalBlockTags.GLASS_BLOCKS`, `GLASS_PANES` (`net.fabricmc.fabric.api.tag.convention.v2`). The game has no glass tag of its own.
- **Heights:** `level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z)` is the first free y, and `level.getMinY()` for an unloaded chunk. `level.isLoaded(pos)` is false outside the world's bounds. `level.hasChunk(x, z)` loads nothing. `level.isPositionEntityTicking(pos)` says whether entities move there.
- **Block questions:** `state.canBeReplaced()`, `state.getCollisionShape(level, pos).max(Direction.Axis.Y)`, `fluidState.getHeight(level, pos)`. Hazards: `BlockTags.FIRE`, `BlockTags.CAMPFIRES`, `FluidTags.LAVA`, `Blocks.LAVA_CAULDRON`, `Blocks.MAGMA_BLOCK`, and `SpeleothemBlock` for pointed dripstone, icicles and sulfur spikes. Coloured blocks: `Blocks.STAINED_GLASS.blue()`.
- **World border:** `level.getWorldBorder()` with `getMinX()` and so on, `setCenter`, `setSize`. `noBlockCollision` ignores it. A box flush with it can count as outside by rounding.
- **Villages:** `level.getPoiManager().getInRange(type -> type.is(PoiTypeTags.VILLAGE), pos, radius, PoiManager.Occupancy.IS_OCCUPIED)`; `take(...)` claims one in a test. `level.isCloseToVillage` only goes by chunk sections, up to 6.
- **Small helpers:** `Util.toShuffledList(stream, random)`, `Mth.degreesDifferenceAbs`, `player.getAttachedOrCreate(type, supplier)`. `RandomSource.create(seed)` with small seeds in a row gives nearly equal first draws: take the seeds from `nextLong()`. `player.getLookAngle()` uses the body's yaw, which tests set with `setYRot`.

## Items and blocks

- **Data component:** `Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, DataComponentType.<T>builder().persistent(codec).networkSynchronized(streamCodec).build())`.
- **Tooltip:** override `Item.appendHoverText(stack, context, TooltipDisplay, Consumer<Component>, flag)` (deprecated, but what the game calls). In tests: `stack.getTooltipLines(Item.TooltipContext.of(level), null, TooltipFlag.NORMAL)`.
- **Block:** `BlockBehaviour.Properties.of()...setId(ResourceKey<Block>)` before construction. Sounds: `net.minecraft.world.level.block.sounds.BlockSoundSets.LANTERN`. Popped off by pistons: `PushReaction.POPPED`.
- **Block item:** `new BlockItem(block, properties)` with `Item.Properties.useBlockDescriptionPrefix()`, so that its name is `block.<mod>.<name>`.
- **Tags matter:** a new solid block needs a tag that leads to `minecraft:blocks_motion_no_leaves`, or height maps ignore it. `minecraft:lanterns` does.
- **See-through pixels** in a block's texture need no registration.
- **Point of interest:** Fabric API 0.170.1 has no helper class, but makes `PoiTypes.register(key, states, maxTickets, validRange)` accessible. Query with `level.getPoiManager().getInRange(predicate, center, radius, PoiManager.Occupancy.ANY)`. The game keeps the record up to date however the block comes or goes.
- **Recipe JSON:** `"key": {"#": "minecraft:lantern"}`, `"result": {"id": ...}`. In code: `server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, items), level)`, then `recipe.value().assemble(input)`.
- **Recipe unlock:** an advancement under `data/<mod>/advancement/recipes/<group>/`, with parent `minecraft:recipes/root`. In a test: `player.getInventory().add(stack)`, `player.inventoryMenu.broadcastChanges()`, `player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, id))`.
- **Loot table JSON:** a pool takes one `"condition": {"type": ...}`, and entries use `"type"` and `"name"`.

## Models and drawing

- **New creature:** use `Builder`, `lay_out`, `Painter`, `keys` and `animate` from `tools/creature_assets.py`, add a scene to `tools/render_creature.py`, and test the files with `CreatureFiles`. Its `pose(animation, seconds)` and `corners(geometry, pose, bones)` give where a model's corners are at a moment.
- **GeckoLib:** a positive Z rotation in an animation file leans the creature to its own left. Keyframes: `ActorBoneAnimation.rotationKeyframes()` and `positionKeyframes()` give an `ActorBoneAnimationEntry`, null if the file has none.
- **Least light:** `EntityRenderer.getBlockLightLevel(T, BlockPos)` and `getSkyLightLevel(T, BlockPos)` are protected and can be overridden.
- **How a player is drawn:** change the render state at the end of `AvatarRenderer.extractRenderState` in a client mixin (`AvatarRendererMixin`, listed in `eldritchhorror.client.mixins.json`). `bodyRot` is the body's heading, `yRot` the head against the body, and `isPassenger` only sets the sitting pose.

## Tests

- `@GameTest(skyAccess = true)` leaves out the barrier ceiling over a test area. Anything that looks at a column from above needs it.
- **Light within one tick:** loop `level.getChunkSource().getLightEngine().tryScheduleUpdate()` until `waitForPendingTasks(chunkX, chunkZ)` is done, for **every** chunk that was changed (`Hut.settleLight` in `StrangerWindowGameTest`). Needed before anything that uses `hasOpenSky` after a roof changes.
- **Test players:** `ServerPlayConnectionEvents.JOIN` fires for them. They cannot be hurt until `ServerboundPlayerLoadedPacket`. After a teleport, movement is ignored until it is accepted (`TestPlayers.acceptTeleport`). One position packet is allowed per client tick (`handleClientTickEnd` resets that), and a second disconnects them. `helper.makeMockServerPlayer(GameType)` gives a `ServerPlayer` that never joined.
- **Blocks:** `helper.placeAt(player, stack, against, side)` places one; the player's `setXRot` decides floor or hanging for a lantern. `player.gameMode.destroyBlock(pos)` breaks one. Leaves placed in a test must be persistent, or they decay.
- **Real client:** a class implementing `FabricClientGameTest`, listed under `fabric-client-gametest`, with `enableClientGameTests = true`, run by `xvfb-run ./gradlew runClientGameTest`. It needs `VK_ICD_FILENAMES=/opt/lavapipe/lvp_icd.json`, and `-Drenderpearl.vulkan.allowcpudevice=true` in `JAVA_TOOL_OPTIONS`.
- In that test: `context.worldBuilder().create()`, `getServer().runCommand(...)` (run from the server, so `@p` and not `@s`), `context.takeScreenshot(name)`, `getInput().resizeWindow(w, h)`, `m.options.fov().set(30)` to zoom (values under 30 are ignored), `m.gui.hud.toggle()`, `m.options.setCameraType(CameraType.THIRD_PERSON_FRONT)`. Turn the player with `setYRot`, `setXRot`, `yRotO` and `xRotO`.

---

# From step 3

By subject, from all of its tasks. Names of the mod's own classes are as they stand at the end of step 3.

## Settings

- `HorrorConfig` has 183 settings, and its constructor takes 232 of the 255 slots that Java allows (a double takes two). **Split it into nested records, with the same settings file, before adding many more.**
- Do not trust a settings file in `build/run` to have the new defaults: `runGameTest` deletes the one of the game tests, and nothing deletes that of the client.

## Deep Ones

- `DeepOneDirector`: `raid(player)`, `canCome`, `grudge`, `setGrudge`, `ticksUntilNext`, `setTicksUntilNext`. The wait is saved as it was drawn, and the grudge is applied on reading.
- **Spawning one:** `ModEntities.DEEP_ONE.create(level, EntitySpawnReason.EVENT)` (null in Peaceful), `snapTo`, `setHomeWater(surface)`, `setTarget(player)`, `addFreshEntity`. It may come up farther off than it notices anyone, so give it its target.
- `Shoreline`: `isNear` is cheap by the water, and costs (2 x shore distance + 1)^2 columns where there is none. `findEntry` takes some 10 ms at worst, so call it only when a raid is due. `surfaceOver` is one look at the height map.
- In tests: `DeepOneScene` with `pool`, `lake`, `inLake`, `passUntil`.

## The kraken

- `KrakenDirector.visits(level)` are all encounters, and `attacks(level)` only those for boats. `rise`, `end`, `ticksUntilNext`, `ticksUntilTaken`, `graceLeft`.
- `KrakenEncounter` and `KrakenGrab` are the rules for a boat and for a swimmer. `KrakenAttack` and `SwimmerAttack` carry them out, `BoatTether` and `SwimmerTether` are what the server does about clients that do not do as told.
- **The body:** `KrakenShadowEntity` stands where its beak is, and its yaw is the way its mantle points. `KrakenShade` moves it, and `KrakenBody` has the room that it takes. `shade.beak()` is the place for anything at the beak.
- `KrakenTentacleEntity` is as tall as what can be struck. `TentaclePlace` says where one that holds a swimmer stands, for the server and for the drawing.
- `TentacleShape` in the client is the whole line of a tentacle from the crown to its tip, for a boat, for a swimmer and in between. The renderer only lays the bones along it.
- `SwimmerAttack.BEAK` is the damage of a bite. `KrakenRules` has the rate at which a diver is found.
- `TentacleReach` in the client and `reach` in `tools/make_kraken_assets.py` must stay the same sum. So must `BOAT_SIDE` and `BOAT_RIM`.
- **Its life:** `KrakenLife` belongs to the `KrakenShade`, and so to one encounter. `KrakenShadowEntity` only says where it can be struck (`isStrikable`) and passes each blow on (`whenStruck`). `KrakenDirector.tickAttacks` hands a visit whose kraken is dead to `KrakenDeath`. `KrakenExposed` is a visit too, for no player. So `visits(level)` is not empty while one lies exposed.
- **A plain `Entity` has no pause between blows**, as only a `LivingEntity` has `invulnerableTime`. A blow that is not charged still does a fifth of its damage, so fast clicking adds up. `KrakenKill.Blow` is that pause, for each player by themselves.
- `KrakenDirector.health(player)`, `quietLeft`, `setQuiet`. The quiet is a game time, and not a countdown.
- **Aiming at two things in one place:** `KrakenShadowEntity.aimedAt` leaves out either the beak or the tentacles, as the game's pick radius makes a tentacle be hit from beside it wherever one looks.
- `WardingFloats` keeps what is left of a float as an attachment of the boat, and syncs only how brightly it shines. `isGuarded(player, c)` is the question to ask before sending anything from the deep. `WardingFloatRenderer` is a `GeoObjectRenderer` that is drawn from a mixin in `AbstractBoatRenderer`.
- **What is dropped under water sinks.** A new `ItemEntity` or `ExperienceOrb` leaps up at 0.2 blocks a tick or more, falls back in and
  plunges for many blocks, and water lifts it again only slowly. Set its movement to zero if it is to stay at the surface.
- **A new animation begins only when the blend before it is over**, and not during it. What must start at once needs a short blend
  (`setTransitionTicks` in the handler), and what ends with the entity must count the blend in.
- **Impaling** counts only against what is in `#minecraft:sensitive_to_impaling`. The body is in it, and the tentacles are not.
- In tests: `KrakenScene` is a pool of ocean within one tick. Its `Rower` and `Swimmer` play clients with a delay, obedient or not. `aimAndStrike` aims as a client does. `isOver` is true while it lies exposed, and `sitOut` waits for the end of that.

## Entities

- **Summoned with a command:** `/summon` always loads the entity from a tag, and calls `finalizeSpawn` after that only if no extra data was given.
- **A tall entity** is found only if its feet are within 4 blocks below the searched box, as the game looks entities up by 16-block sections. `ProjectileUtilMixin` adds the kraken's.
- **Height that clients know of:** a synced value, `getDefaultDimensions(Pose)`, and `refreshDimensions()` in `onSyncedDataUpdated`.
- **Aiming at an entity:** if the eye is inside its box grown by its pick radius, something behind it can be picked in its place. So the pick radius of a tentacle that holds a swimmer is small.
- **Why somebody died:** the combat tracker is cleared at death. In a test read `ClientboundPlayerCombatKillPacket`.
- **Frozen game:** players are never frozen by `/tick freeze`, and go on losing air.
- **Velocity to a player:** set `entity.syncVelocity = true`. `needsSync` reaches only those who track them.
- **Air:** `getAirSupply` and `setAirSupply`. At -20 the game deals drowning damage and sets it to 0. Respiration is `Attributes.OXYGEN_BONUS`. Nothing slows blows under water.
- **Amphibious:** `AmphibiousPathNavigation` with a `MoveControl` of one's own for the water. Swimmers find a path only onto a bank that is level with the surface block.
- **`NearestAttackableTargetGoal(mob, type, false)`** still needs sight to notice a target. Call `targetConditions.ignoreLineOfSight()` in a subclass.
- **Deaths:** `ServerLivingEntityEvents.AFTER_DEATH`. `source.getEntity()` is the shooter of an arrow, `getDirectEntity()` the arrow.
- `PushReaction` has `IGNORE_ENTITY`, not `IGNORE`.

## Moving a player or a boat

- A boat with a rider is moved by the rider's client. `ServerTickEvents.END_LEVEL_TICK` fires after entities and before the connections, so a vehicle put back there gives no "moved wrongly".
- `Player.travel(Vec3)` is called from `LivingEntity.aiStep`, and `LocalPlayer` does not override it.
- `player.connection.teleport(PositionMoveRotation, Set<Relative>)` with `Relative.ROTATION` and no turn moves a player and keeps their view. It does not go through `ServerPlayer.teleport`, `teleportTo(DDD)` or `teleportRelative`, which commands, pearls and chorus fruit use.
- `/tp` uses `Entity.teleportTo(ServerLevel, ...)`. Afterwards a teleport looks like any other jump.
- `ServerPlayerEvents.LEAVE` fires before the player is saved.
- `TickRateManager.setFrozen` shows in `runsNormally()` only after the manager's own `tick()`.

## World

- **Do not read a block through the level every tick**, even after a check that its chunk is loaded: that keeps the chunk loaded. Take the chunk with `level.getChunkSource().getChunkNow(x, z)` and read from it, as `DeepWater` does.
- `LevelChunk.getHeight(type, x, z)` is the highest block itself. `level.getHeight` is the one above it.
- `BiomeTags.IS_OCEAN`. `level.getBiome(pos)` loads nothing. To set a biome in a test: `FillBiomeCommand.fill(level, from, to, holder)`, 8 blocks round the place asked about, as biomes are stored per 4 x 4 x 4 blocks and blurred.
- **Flood fill:** `BlockPos.breadthFirstTraversal(start, maxDepth, maxCount, neighbours, pos -> BlockPos.TraversalNodeStatus.ACCEPT)`.
- Water in a test without flow or updates: `Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE`.

## Sounds

- A sound must have one channel, or the game cannot place it in the world. `sounds.json` may list several files for one event, and the game picks one at random. `KrakenAssetsTest` checks both for the kraken's.
- `ModSounds.playAround` plays a sound once. Nothing here loops.

## Tests

- **The world of the game tests is kept between runs**, in `build/run/gameTest/world`. A command that changes blocks in a test (`/fill`) leaves them there and breaks later runs. Use the scene's own `set` and `fill`, which put everything back. `./gradlew clean` mends it.
- Time stands still for the game clock in a scene, so what waits by it does not go on. A player's `damageCooldownTime` runs down only in `ServerPlayer.tick`, which `DeepOneScene.tick` makes up for.
- `startSleeping(pos)` returns false unless there is a bed there.
- Attachments that are saved are under `fabric:attachments` in the player's tag. `saveWithoutId(output)` and `load(input)` make a round trip.
