# Playtest notes: step 3

These notes are for trying the third playable build. The earlier notes are in [step 1](playtest-step-1.md) and
[step 2](playtest-step-2.md), and everything there still works. What was decided along the way, and the questions
waiting for you, are in [the step 3 decisions](step-3-decisions.md).

## What this build adds

- **Deep Ones.** Fish-people who come out of the water in groups at night, from stage 2. Each blow drags you towards
  their water and takes some of your air. They can be killed, but the sea remembers who did it.
- **The kraken.** On deep ocean, by day and by night and from the first day, it comes for your boat: the boat slows,
  something huge passes underneath, and four tentacles rise and crush it unless you cut them. **It comes for swimmers
  and divers too, drags them to its beak and eats them** unless they cut themselves free.
- **The warding float**, which hangs on a boat and keeps the kraken away from it and from swimmers close by.
- **The kraken can be killed.** It is tough, and only its beak can be hurt. It leaves that, and **ink**.
- **Deep scales**, **kraken tendons** and, rarely, a **sea idol** with a line of writing. The first two go into the
  warding float. The idol, the beak and the ink have no use yet.
- New `/eldritch deepone` and `/eldritch kraken` commands, and two new lines in `/eldritch status`.
- **The kraken sounds that you picked**, in place of the made-up ones. Nobody has heard them in the game yet: this
  machine has no sound.
- Night-gaunts leave you alone for 30 seconds after a carry, where it was 60.

The journal, a use for the idol, the Long Dark, Dagon and the rest that you approved on 2027-01-01 are not in yet. Nor
are the changes to the screecher, and the new colours of the night-gaunt.

**Of what you asked for on 2027-01-02, this is in:** the tentacles come up out of the kraken's crown of arms, right
below its prey. It has a beak. Swimmers are bitten until they break free or die, divers are fair game, and the deeper
one is the longer it takes to find them. There is an item that wards off krakens, and the kraken can be killed.

## What you need

The same as before: see [what you need](playtest-step-1.md#what-you-need). The file to install still has the same
name, `eldritchhorror-0.1.0.jar`, so replace the old one. Everyone who plays together needs the new one, and so does
the server.

## The settings file

It is `config/eldritchhorror.json` in your Minecraft folder. It is read only at startup, so **restart the game after
changing it**.

**A file from an earlier build keeps its old numbers.** The game never rewrites it. So the easiest way to get this
build's numbers is to **delete the file** (or move it away) and start the game once, which writes a complete new one.
If you keep yours, look for these two lines and change them by hand:

- `"gauntGraceSeconds": 60` should now be 30.
- `"krakenCrushSeconds"`, if it is there at all, should be 14.

`krakenPullDepth` and `krakenHoldSeconds` are no longer used. If they are in your file, they do nothing.

A setting that is not in your file uses the default below. A value outside its allowed range is ignored and the
default is used, with one warning in the log.

### For a quick look

With the commands below you need no changes at all. To see the creatures come **by themselves** without waiting, put
these in the file, with a new world:

```json
{
  "deepOneMinSeconds": 20,
  "deepOneMaxSeconds": 40,
  "krakenMinSeconds": 20,
  "krakenMaxSeconds": 40,
  "krakenGraceSeconds": 30
}
```

Everything that is not named keeps its default. In a world that you have played already, a wait that has begun keeps
its old length, and only the next one is short. Take the lines out again before you play for real.

### Deep Ones

| Setting | Default | Allowed | What it does |
| --- | --- | --- | --- |
| `deepOneFromStage` | 2 | 1 to 7 | The stage from which they come |
| `deepOneRaidFromStage` | 4 | 1 to 8 | The stage from which they come in larger raids (8 means never) |
| `deepOneMinSeconds`, `deepOneMaxSeconds` | 300, 900 | 10 to 7200 | Time between raids, counted only while one could come for you |
| `deepOneRetrySeconds` | 10 | 1 to 600 | How soon a raid that found no way ashore is tried again |
| `deepOneGroupMin`, `deepOneGroupMax` | 3, 4 | 1 to 12 | How many come at first |
| `deepOneRaidMin`, `deepOneRaidMax` | 6, 8 | 1 to 16 | How many come in a larger raid |
| `deepOneMaxNearPlayer` | 12 | 1 to 32 | How many can be near one player at once |
| `deepOneCapRadius` | 64 | 16 to 256 | How near counts for that, in blocks |
| `deepOneShoreDistance` | 20 | 8 to 96 | How near the water you must be for them to come |
| `deepOneSpawnMinDistance`, `deepOneSpawnMaxDistance` | 20, 40 | 8 to 64, 12 to 96 | How far from you they come up |
| `deepOneMinWaterSize` | 200 | 16 to 1024 | How many blocks of open surface make a coast or a river |
| `deepOneMinWaterWidth` | 5 | 1 to 16 | How wide the water must be where they come up |
| `deepOneLandRange` | 24 | 8 to 96 | How far from their water they go |
| `deepOneHealth` | 24 | 1 to 1024 | Health of one (a player has 20) |
| `deepOneDamage` | 5 | 0 to 100 | What one blow does, on Normal and without armour |
| `deepOneLandSpeed` | 0.23 | 0.05 to 1 | The game's own number for how fast they walk |
| `deepOneSwimSpeed` | 1.6 | 0.1 to 5 | How many times as fast they swim |
| `deepOneFollowRange` | 32 | 8 to 96 | How far off they notice you, also through walls |
| `deepOnePull` | 0.5 | 0 to 2 | How hard a blow pulls you towards their water, in blocks per tick |
| `deepOneAirDrainSeconds` | 4 | 0 to 15 | How much air a blow takes, in seconds (you have 15) |
| `deepOneScaleMin`, `deepOneScaleMax` | 0, 2 | 0 to 8 | How many deep scales one drops |
| `deepOneIdolChance` | 0.05 | 0 to 1 | The chance that one drops a sea idol |
| `deepOneGrudgePerKill` | 1 | 0 to 8 | How much each kill adds to your grudge |
| `deepOneGrudgeMax` | 4 | 0 to 16 | The largest grudge |
| `deepOneGrudgeHaste` | 0.15 | 0 to 0.2 | The share of the wait that each point of grudge takes away |
| `deepOneHorrorDistance` | 16 | 0 to 64 | How near one must be, in view, to wear on your mind |
| `deepOnePatienceSeconds` | 30 | 1 to 600 | How long one that hunts nobody waits under water before it is gone |

### The kraken

| Setting | Default | Allowed | What it does |
| --- | --- | --- | --- |
| `krakenMinSeconds`, `krakenMaxSeconds` | 240, 900 | 10 to 7200 | Time in a boat on deep water until it comes |
| `krakenSwimMinSeconds`, `krakenSwimMaxSeconds` | 20, 60 | 5 to 600 | Time swimming on deep water until it comes |
| `krakenGraceSeconds` | 900 | 0 to 7200 | How long it leaves you alone afterwards |
| `krakenMinDepth` | 20 | 6 to 64 | How many blocks of water there must be **below** the one that a boat floats in |
| `krakenSeparation` | 64 | 16 to 256 | It does not come twice at once within this many blocks |
| `krakenStirSeconds` | 8 | 1 to 60 | How long the warning lasts |
| `krakenSlowFactor` | 0.4 | 0.05 to 1 | The share of its speed that a boat keeps during the warning |
| `krakenShadowDepth` | 8 | 3 to 32 | How far below its prey its body passes. It looks the same from above whatever this is |
| `krakenTentacles` | 4 | 1 to 8 | How many tentacles rise round a boat |
| `krakenRingRadius` | 4 | 2 to 4.25 | How far from the boat they rise. From any farther, one in the back seat could not strike them all |
| `krakenReach` | 6 | 2 to 16 | How far one can take hold of a boat |
| `krakenRiseSeconds` | 2 | 1 to 20 | How long they take to rise |
| `krakenGripSeconds` | 3 | 1 to 30 | How long a risen one takes to grip the boat |
| `krakenCrushSeconds` | 14 | 1 to 120 | How much gripping the boat can bear. Each gripping tentacle counts by itself |
| `krakenTentacleHealth` | 16 | 1 to 1024 | Health of one tentacle round a boat |
| `krakenEscapeDistance` | 24 | 4 to 96 | A boat this far from where they rose, and held by none, has got away |
| `krakenLoseSeconds` | 10 | 1 to 120 | So has one that none could hold for this long |
| `krakenPullSpeed` | 0.25 | 0.05 to 1 | How fast a swimmer is dragged to the beak, in blocks per tick (0.25 is 5 a second) |
| `krakenBeakDepth` | 14 | 4 to 48 | How far under the surface its beak waits. It is less deep where its body would be in the sea bed |
| `krakenBiteReach` | 1.5 | 0.5 to 4 | How near to the beak a swimmer is bitten, in blocks |
| `krakenBiteSeconds` | 1 | 0.25 to 10 | Time from one bite to the next |
| `krakenBiteDamage` | 6 | 1 to 40 | Damage of a bite on Normal, where 2 is one heart. Armour lessens it, and a shield does not |
| `krakenSwimTentacleHealth` | 28 | 1 to 200 | Health of the tentacle that holds a swimmer |
| `krakenSilhouetteDepth` | 24 | 2 to 128 | From this far under the surface on, a diver is as hard to find as can be |
| `krakenWoundHealDays` | 3.0 | 0 to 100 | In how many days of the game it would heal from no health at all. With 0 it has all its health each time |
| `krakenWoundKeepShare` | 0.5 | 0 to 1 | How much of the harm that you do to it in an encounter is still there at its end. It adds to what is left of earlier wounds |
| `krakenDeepSwimRate` | 0.1 | 0 to 1 | How fast the time until it comes runs there, compared with the surface. 0 means that it never finds you there |
| `krakenTendonMin`, `krakenTendonMax` | 0, 1 | 0 to 4 | How many tendons a cut tentacle drops |
| `wardingFloatRadius` | 6 | 1 to 32 | How near to a boat with a warding float one is guarded, in blocks |
| `wardingFloatMinutes` | 20 | 1 to 600 | How long a float lasts. Only the time in which it guards somebody on deep ocean counts |
| `krakenHealth` | 430 | 20 to 5000 | The kraken's health. It comes with less if it still has wounds that you gave it |
| `krakenGuardedFactor` | 0.15 | 0 to 1 | The share of a blow on its beak that counts while it has a tentacle left. 0 means none |
| `krakenExposedSeconds` | 20 | 0 to 120 | How long it lies defenceless once all its tentacles are cut. 0 means not at all |
| `krakenInkMin`, `krakenInkMax` | 2, 4 | 0 to 64 | How much ink a dead one leaves |
| `krakenKillTendonMin`, `krakenKillTendonMax` | 4, 8 | 0 to 64 | How many tendons a dead one leaves |
| `krakenKillExperience` | 100 | 0 to 10000 | How much experience it gives |
| `krakenKillRadius` | 64 | 8 to 512 | Who is this near when it dies is left alone for some days, in blocks |
| `krakenKillQuietDays` | 5 | 0 to 100 | For how many days of the game |
| `krakenHorrorDistance` | 24 | 0 to 64 | How near a tentacle must be, in view, to wear on your mind |

### Settings that must be changed together

If one of a group no longer fits the others, **the whole group goes back to its defaults**.

- **Every minimum and maximum pair.** For the quick look above, both numbers of each pair are needed.
- **Where Deep Ones come up:** `deepOneSpawnMaxDistance` must be at least 4 more than `deepOneSpawnMinDistance`, and
  not more than `deepOneCapRadius`.
- **`deepOneShoreDistance` must not be more than `deepOneLandRange`**, or they could not reach those they come for.
- **The kraken's distances:** `krakenReach` must be at least `krakenRingRadius`, and `krakenEscapeDistance` at least 2
  more than `krakenReach`.

## What to expect, and when

| When | What happens |
| --- | --- |
| From the first day | The kraken, after 4 to 15 minutes in a boat on deep ocean, or after 20 to 60 seconds of swimming there. Diving makes that longer, up to ten times |
| Stage 2 (about night 7) | Deep Ones, 3 or 4 at a time, after every 5 to 15 minutes of night that you spend near water |
| Stage 4 (about night 22) | Deep Ones, 6 to 8 at a time |

**Deep Ones** attack without being provoked, once you are at stage 2. They come only at night, in the Overworld, when
you are within 20 blocks of wide open water: a sea, a lake or a river at least 5 blocks across. Ponds and narrow moats
do not count, and nor does water under a roof. Before stage 2 they leave you alone unless you hit one first. With
friends, the lowest stage among players within 128 blocks of each other counts.

A house does not keep them from coming, but **a closed door keeps them out**. They go no farther than 24 blocks from
their water. On a boat or far out on a pier no raid comes, because there is no land for them to cross. None comes while you are
asleep, while a night-gaunt carries you, or while the screecher is on a visit near you. At dawn they go back.

**The kraken** needs an ocean and at least 21 blocks of water, counting the one at the surface. Rivers, lakes and
shallow seas are safe. Every boat, raft and chest boat counts, and a passenger counts as the one who rows.

| Seconds since the first rumble | In a boat |
| --- | --- |
| 0 | The boat slows to less than half its speed, and a shadow fades in and passes under you |
| 8 | Four tentacles rise. The boat is held fast from this moment |
| 13 | They grip it |
| 16.5 | If you do nothing, the boat breaks |

**The ways out:** reach shallow water before the tentacles rise, or cut all four. Each takes three full blows with an
iron sword, so twelve in all. Measured in tests, with no time lost to turning and aiming, this is what is left when
you start that late after they rise:

| You start | 1 s late | 2 s | 3 s | 4 s | 5 s |
| --- | --- | --- | --- | --- | --- |
| Left when the last is cut | 9.6 s | 7.3 s | 4.3 s | 0.9 s | The boat is crushed |

With bare hands it cannot be done. **In a boat you are never hurt by the kraken**, only put in the water. The boat is lost, what
was in it floats, and animals in it swim free. Afterwards it leaves you alone for 15 minutes.

**As a swimmer** you get the same 8 seconds of warning. Then one tentacle takes hold of you and drags you to the beak.
There you are bitten once a second, for three hearts without armour, **until the tentacle is cut or you are dead**. It
never lets go by itself. Your things are left in the water where you died. Taking away the water round you, or putting
blocks in the way, does not help: it holds and bites you where you are. You cannot get into a boat while it holds you. Logging
out, an ender pearl or chorus fruit gets you away, but without any time of peace afterwards.

| Seconds since the first rumble | As a swimmer at the surface |
| --- | --- |
| 0 | The shadow passes below you. Reach shallow water or get into a boat now. A boat gives you no time of peace: the kraken can come for it as for any other |
| 8 | One tentacle comes up, and from here on you cannot swim away |
| 10 | It drags you down |
| 12 | You are at the beak |
| 13 | The first bite, and then one every second |
| 16 | Without armour, and without fighting back, you die of the fourth |

What is left of your 20 health, measured in tests on Normal with full blows that never miss:

| You strike with | From when it grips you | Only once you are at the beak | In iron armour, only at the beak |
| --- | --- | --- | --- |
| An iron sword (5 blows, 2.7 s) | 20, never bitten | 10 | 15.8 |
| A stone sword (6 blows, 3.3 s) | 14 | 4.3 | 13 |
| Bare hands | Dead after four bites | Dead after four bites | Dead after eight bites |

**Diving is safer, not safe.** The kraken finds a swimmer by their shape against the sky. With your eyes within a block
of the surface the 20 to 60 seconds run at full speed. They run slower the deeper you are, and from 24 blocks down at a
tenth, so that it takes 3 to 10 minutes there. Once it has found you, diving changes nothing: you get the same warning,
and it takes you from the sea bed as well. It hangs above you then, with its arms down. Hiding under a roof does not end
the warning, but standing in a dry room under the sea does. Riding an animal in the water does not hide you: you count as
a swimmer, and the tentacle takes you off it. For a swimmer who is still under the roof when the warning is over the
kraken goes away, but the seconds run again at once. So they do after an ender pearl or chorus fruit in the warning.

Whoever jumps into the water from a boat that is held is taken at once, without a warning. Whoever is only put in the
water as the boat breaks is left alone for the 15 minutes.

## Try it step by step

`@s` means you. Commands need a world with cheats allowed, and not on Peaceful. Turn your volume up, and turn
subtitles on if you like.

### Part one: Deep Ones, in a flat world

Make a new **superflat** world in creative mode. Take an iron sword and some armour, and stand on open grass. This
keeps ordinary monsters away, makes a lake 15 blocks east of you, and turns you towards it:

```
/gamerule spawn_mobs false
/fill ~15 ~-2 ~-20 ~40 ~-1 ~20 minecraft:water
/tp @s ~ ~ ~ -90 0
/eldritch stage set @s 2
/time set night
/gamemode survival
```

They do not come for anyone in creative, which is why the last line is there.

`/eldritch status @s` now answers with five lines. The last two are new, for example:

```
...: grudge of the Deep Ones 0, next raid in 512 seconds
...: next kraken after 604 more seconds afloat or 41 more swimming at the surface of deep water, left alone for another 0 seconds, no kraken for 0 more days after a kill, 430 of its 430 health when it next comes
```

**1. A raid**

```
/eldritch deepone raid @s
```

Reply: `3 Deep Ones come for ...` (or 4). Watch the lake. They swim to the bank and climb out, in up to three colours,
hunched, with their heads hanging forward. They croak on land and are silent in water. Below a steep bank they may
wait for 2 to 4 seconds before they climb.

Fight them. Four blows with an iron sword kill one. Each of their blows takes two and a half hearts without armour and
**moves you a little towards the lake**. They drop up to two deep scales each, and very rarely a sea idol.

To look at one in peace, in creative:

```
/summon eldritchhorror:deep_one ~6 ~ ~ {variant:"dark-brine",NoAI:1b}
```

The others are `grey-green` and `pale-belly`. Remove it with `/kill @e[type=eldritchhorror:deep_one]`.

**2. At the waterline**

Call a raid and let them catch you in the lake. Each blow there **pulls you under and takes 4 of your 15 seconds of
air**. Under water you should run out within a few seconds, and armour or Respiration hardly helps. This is where they
are meant to be dangerous, and the land is where you should win.

**3. Run inland**

Call a raid, wait until they are on land, and walk straight away from the lake. You walk faster than they do. Once
they are 24 blocks from the water they should turn round and go back. Hit one on its way back while you are still
within 24 blocks of the lake: it should turn on you again.

**4. Behind a door**

Back where you stood when you made the lake, 15 blocks from it:

```
/fill ~-3 ~-1 ~-3 ~3 ~3 ~3 minecraft:oak_planks hollow
/setblock ~3 ~ ~ minecraft:oak_door[facing=west,half=lower]
/setblock ~3 ~1 ~ minecraft:oak_door[facing=west,half=upper]
/setblock ~3 ~1 ~2 minecraft:glass
/eldritch deepone raid @s
```

Look out through the glass. They should gather outside the door and wait. They should not open it or break anything.
Open it, and they come in.

**5. Dawn**

With some of them still on land:

```
/time set day
```

They should stop fighting, walk back to the lake, and be gone once they are under. If you hit one on the way now, it
should not fight back.

**6. The grudge**

Every Deep One that you kill adds 1 to your grudge, up to 4. Look at it with `/eldritch status @s`. Nothing else in
the game tells you. Each point brings one more in the next raid, and takes 15% off the wait for it. To see the most at
once:

```
/time set night
/eldritch deepone grudge @s 4
/eldritch deepone raid @s
```

Now 7 or 8 should come. For a larger raid, set it to 0 and the stage to 4 (`/eldritch stage set @s 4`): 6 to 8. With
both it is 10 to 12.

It fades by 1 for each night in which you kill none. To watch that, note the grudge at night and type this twice, a
few seconds apart:

```
/time add 24000
```

The first time the night ends in which you did your killing, so it may not fall. The second time it should fall by 1.
(Your night count rises too, and an omen may begin.)

### Part two: the kraken, on a real ocean

It needs more water than a superflat world has. Make an ordinary world, in creative mode, and type:

```
/locate biome minecraft:deep_ocean
```

Click the coordinates in the reply to go there, and fly out over open water. Stay in creative for steps 7 to 11: with
the command, the kraken comes for a boat with a player in creative too. Take an iron sword.

**7. Watch the whole thing once**

Land on the water, put down a boat and get in. Or type:

```
/summon minecraft:oak_boat ~ ~ ~
/ride @s mount @e[type=minecraft:oak_boat,sort=nearest,limit=1]
```

Press F5 to see yourself from outside, and then:

```
/eldritch kraken rise @s
```

Reply: `The kraken rises under ...`. If it is `... is not on deep water`, row farther out and try again. Do nothing
else. You should see and hear, in this order:

- **A deep rumble**, and the boat becoming heavy. Row: it goes at less than half its speed.
- **A shadow on the water**, a squid about 22 blocks long, that fades in, passes under you and comes back with its arms
  spread.
- After 8 seconds, **water breaking** and four tentacles rising round you. The boat stands still, whatever you do.
- They lie down on the boat. Three and a half seconds later **it breaks**, with the sound of wood, and you are in the
  water, unhurt.
- The tentacles go under, and the shadow fades out. **Nothing should pop up or vanish.** You asked for that, so please
  look for it.

**8. Cut free**

Get a new boat and call it again. When the tentacles rise, hit each one **where it stands in the water**, and not the
end that hangs over you: that part cannot be hit. Wait for the sword to be ready between blows. A wet sound comes with
each hit. One that is cut thrashes and goes under, and may leave a tendon floating.

Once all four are cut the boat is free. Then do it again **in survival** (`/gamemode survival`), as in creative you reach
farther than you would in play. Does it feel close, but fair? That is the number to judge: `krakenCrushSeconds`.

**9. Heed the warning**

Get in a new boat. Then put a rock under the water just east of it, and turn that way (F3 shows `Towards positive X`):

```
/fill ~6 ~-8 ~-4 ~12 ~-8 ~4 minecraft:stone
/eldritch kraken rise @s
```

Row east at once. It is 14 blocks at most in the 8 seconds. As soon as the boat is over the rock it should be free and
fast again, the shadow should fade away, and nothing should rise.

**10. What the boat carried**

Away from the rock:

```
/summon minecraft:oak_chest_boat ~ ~ ~ {Items:[{Slot:0b,id:"minecraft:diamond",count:3}]}
```

Get in, call the kraken and let it crush the boat. The diamonds should float up. For an animal, use this and get in
the other seat:

```
/summon minecraft:oak_boat ~ ~ ~ {Passengers:[{id:"minecraft:pig"}]}
```

The pig should swim free.

**11. Send it away**

In the middle of an encounter type `/eldritch kraken end @s`. Reply: `The kraken sinks away`. Everything should fade,
and the boat should be free at once.

**12. Swimming**

**Get out of the boat first**, and swim at least a few blocks from it, or the kraken comes for the boat. It cannot hold
a player in creative, so you need survival here. With night vision you can also look at its body:

```
/gamemode survival
/effect give @s minecraft:night_vision 600
/eldritch kraken rise @s
```

- During the 8 seconds of warning, put your head under and **look down**: the body swims past below you, turns, and
  opens its arms. Does it still look like a fish?
- One tentacle comes up out of the middle of its arms, winds round you and drags you down. Swimming and jumping should
  do nothing, and the view should not shake.
- **The first time, hit the tentacle beside you** with the iron sword, five full blows. You should be free at once. Swim
  up: it leaves you alone now.
- The second time, wait until you are at the beak. **Look down into it**: it opens as you come near and snaps at every
  bite. Then cut yourself free. You should have about half your health left.
- The third time **do nothing**, or use your bare hands. You should be dead after about 16 seconds, with the message
  `... was eaten by the kraken`, and your things should float near the beak.

Is that hard enough, or too hard? The numbers to judge are `krakenSwimTentacleHealth`, `krakenBiteDamage` and
`krakenBiteSeconds`.

Then jump out of a boat (sneak, and walk off it) after the tentacles have risen. One of them should come over and take
you at once. The boat is still crushed.

Last, dive to the sea bed and call it. It should come over you, reach down and take you from there.

**13. The warding float**

In survival, in a boat on deep ocean:

```
/give @s eldritchhorror:warding_float 2
/eldritch status @s
```

Use the float while you sit in the boat, or on the boat from outside. It should hang at the stern and shine. Row about,
and ask for the status again: the seconds afloat should stand still. `/eldritch kraken rise @s` should answer `A warding
float keeps the kraken from ...`. Get out and swim more than 6 blocks away: now the seconds of swimming should run.

It lasts 20 minutes at sea, and does not wear out while you are in creative mode or in a time of peace. It goes dim
after a third and after two thirds of that. To see it sooner, set `wardingFloatMinutes` to 1. Break the boat: you get the float back only if it was never used at sea.

**14. Killing it**

Take a friend, or the best there is, and something to breathe under water:

```
/give @s netherite_sword[enchantments={sharpness:5}]
/effect give @s minecraft:water_breathing 600
/eldritch kraken rise @s
```

Cut every tentacle. For one behind you, turn the boat with the left or right key, as you cannot look over your shoulder
in a boat. The arms should go slack and the beak stay open. **Dive at once** and strike the beak: you have 20
seconds. It should flinch at each blow and not bite. Wait for the sword to be ready each time: clicking faster does not
hurt it more. Ask for its health at any time:

```
/eldritch kraken health @s
```

Then it sinks away. Half of what you did to it is added to what is left of your earlier wounds, and it heals a third of its
full health each day of the game. `/eldritch status @s` tells with how much health it next comes for you, and the next one
should have that much. In the 15 minutes of peace it heals about 110, so alone with a plain sword this helps only a
little: with a diamond sword and the best armour it took 6 encounters in tests, and in plain iron it never died. To see it die alone, use this sword, which
needs one blow for each tentacle and four for the beak. That was tried in a real game, from the boat on:

```
/give @s netherite_sword[enchantments={sharpness:255}]
```

It should roll over, sink and fade, and a beak, ink and tendons should float up above it. The status
should then say `no kraken for 5 more days after a kill`.

While it has tentacles you can strike the beak too, but a blow counts for about a seventh, and it bites you once a second.

Is it too tough, or not tough enough? The numbers to judge are `krakenHealth`, `krakenGuardedFactor` and
`krakenExposedSeconds`. [How long each weapon takes](step-3-decisions.md#killing-the-kraken) was measured.

**15. Both by themselves**

With the quick-look settings above, in survival: take a boat out on deep ocean and wait, then spend a night at stage 2
near the shore.

### Part three: with a friend

- **A newcomer on the beach.** Set one of you to stage 1 and the other to stage 4, and stand near the water together
  at night. With the quick-look settings, no raid should come, as the lower stage counts. The command ignores stages.
- **Whose grudge?** Give one of you a grudge of 4. A raid called for the other should be of the usual size.
- **Two in one boat.** It should go the same for both. If one is pulled out or leaves, it goes on for the other. The days
  of peace after a kill are each player's own: if only one of you has them, the kraken still comes for the other, and
  grips the boat with both of you in it.
- **Hit one that is after the other.** It should turn on whoever hit it last.
- **Two boats side by side.** Only one of them should be attacked. Calling it for the other answers
  `The kraken cannot rise for ... now`.
- **Save a swimmer.** One of you swims, the other sits in a boat beside them. Call the kraken for the swimmer. The one
  in the boat can reach the tentacle only for the first second or two, and must dive after you from then on.

### All the new commands

| Command | Reply if it works | Reply if not |
| --- | --- | --- |
| `/eldritch deepone raid <player>` | `4 Deep Ones come for ...` | `No shore near ...`, or `No Deep Ones can come for ... now` |
| `/eldritch deepone grudge <player> <0 to 4>` | `Set the grudge of the Deep Ones against ... to ...` | |
| `/eldritch kraken rise <player>` | `The kraken rises under ...` | `... is not on deep water`, `A warding float keeps the kraken from ...`, or `The kraken cannot rise for ... now` |
| `/eldritch kraken end <player>` | `The kraken sinks away`, and leaves nothing | `There is no kraken near ...` |
| `/eldritch kraken health <player>` | `The kraken near ... has 240 of 430 health` | `There is no kraken near ...` |

`No Deep Ones can come` means that it is day or Peaceful, that you are in creative, a spectator, dead or outside the
Overworld, or that there are 12 of them near you already. `The kraken cannot rise` means Peaceful, another encounter
within 64 blocks, or a swimmer in creative. The commands ignore your stage, the waits, the
15 minutes of peace and the days of peace after a kill.

## What is a proposal

- **The kraken's look**, with the new body, its eight arms, its crown and its beak. The small eyes are an idea of
  this build, and so are all its colours. Pictures: `docs/art/kraken/`. Start with `in-game-body-side.jpg`,
  `in-game-beak.jpg`, `in-game-swimmer-dragged.jpg` and `in-game-risen.jpg`.
- **The warding float's look**, and how the kraken lies exposed and dies: `in-game-float.jpg`, `in-game-exposed.jpg` and
  `in-game-throe.jpg`. Its dying sound is its rumble and the splash, played much lower, until you pick one.
- **The four lines on the sea idols.** To read one: `/give @s eldritchhorror:sea_idol[eldritchhorror:idol_number=1]`,
  and 2, 3 and 4. Hover over it.

The questions are in [the decisions](step-3-decisions.md#waiting-for-your-answer). The Deep One's look is approved.
Its two sounds, and the icons of the deep scale, the kraken tendon, the sea idol, the warding float, the beak and the ink, are placeholders made by a
script.

## Known faults and quirks

**Deep Ones**
- If their water is drained or freezes over during the night, they have nowhere to go under. They are gone half a minute
  after dawn then, wherever they stand.
- Outside a closed door they wait until dawn, however long that is.
- Players 50 to 100 blocks apart on one shore can each bring a full raid, so more than 12 can be about.
- A friend in creative whose stage is low still counts as a low stage, so they can hold raids off.
- A deep pond more than 24 blocks inland can make one step out and back in again and again.
- If one is sent by `/summon` with extra data that names no `variant`, it is always grey-green.
- Their heads and feet reach outside the area that registers hits, most of all while they swim. A blow at the feet can
  miss.

**The kraken**
- The part of a tentacle that lies on the boat cannot be hit, only the part that stands in the water.
- A friend who is right up against the tentacle that holds you, within about half a block, can hit you in place of it.
- Going down very fast as it takes you (with a riptide trident, or beside a dolphin) may jerk you back up a little.
- Kelp between you and a tentacle stops your blows.
- With `krakenStirSeconds` well below 5, the body turns and comes back in a great hurry.
- With the "improved transparency" video setting, plain blue shows through the body while it fades, in place of the
  surface of the water.
- In a hole or a narrow channel of deep water, where its body has no room whichever way it lies, part of it is in the
  rock. As it passes below you, and while it turns, it can also go through a high reef.
- While you are held under water, others see you standing upright.
- The squares of darker water near the horizon are the game's own, and are there without the kraken too.
- `/tick freeze` stops an encounter with a boat and the waits, but frees a swimmer, because their air would run out.
- From a boat, the way down to the beak takes 4 to 5 of the 20 seconds in which it lies exposed. Two players with the
  best swords have about a quarter of the rest to spare if it takes 4, and slightly less if it takes 5.
- While it flinches, its beak is up to a quarter of a block from where it can be hit.
- The coil of the tentacle round you hides part of the beak from your own eyes.

## Not verified

**Seen working in a real game** (a development copy, drawn in software, without sound): a raid of three coming ashore
and attacking at night; the kraken from warning to crushing, by day and by night; cutting free; a swimmer dragged
to the beak and eaten, with the message and the things left behind; one cut free with an iron sword; a diver taken from
the sea bed; a jump out of a held boat; a boat that a held swimmer cannot get into, and can once the tentacle is cut; a
boat that ends the warning as you get in; everything fading in and out; a warding float hung, used up, and keeping the
kraken away; an exposed kraken struck with a Sharpness V sword until it sank away; and one killed, with a sword that only
a command can make.

**Not verified:**
- **Any sound.** Nobody has listened to any of them in the game. You heard the kraken's as samples, but not as cut,
  nor at the volume at which the game plays them. The Deep One's two were made up by a script.
- How smoothly any of it moves, and how it looks or performs on a real graphics card. Only still pictures were looked
  at.
- Multiplayer with real people, including a friend in a boat cutting a swimmer free. Automated tests do it with
  pretended players.
- **Rafts.** In tests every seat of every raft can reach the tentacles. Nobody has tried one in a real game.
- Deep Ones on natural coasts and rivers. Tests and pictures used dug lakes. How often a raid finds a way ashore on a
  steep coast is not known.
- How all the times feel over a real evening: raids, the grudge, and the kraken's 4 to 15 minutes. Nobody has played
  through several nights.
- **A kraken killed with what players can have**, in a real game. Only tests did that.
- How hard the kraken feels, in a boat and at the beak, and how tough it is. The numbers above are from a test player who never misses.
- A real server that stops and starts again during an encounter. Leaving, dying, changing dimension and unloading land
  are tested.
- A slow connection, other than with pretended delays of up to a quarter of a second each way.
- The built jar in an ordinary launcher, and a separate dedicated server. The automated tests do run on a server
  without a screen.
- The steps above, done by hand in a real game. The long commands for building and summoning were run once in the test
  world and did what they say, and the `/eldritch` commands have tests. Nobody has walked through it all as a player.

## Automated checks

- **609 unit tests** of the rules, the settings, the drawing of the tentacles, and the files of models, pictures and
  sounds. All passed.
- **471 game tests**, which run in a real server world without a screen. After the last change they were run 20 times in
  a row, and all passed every time.

Four of them failed now and then while step 3 was built. For three the reason was found and mended. The test of the
stranger at a broken window did not wait for the light in all the land that its hut stood on. And a night-gaunt flew on for
a moment as it took hold of somebody, which could carry it a quarter of a block too far. In a test of armour against drowning, a Deep
One that was slow to notice its player went for the other one instead. Why a Deep One once did not
notice a player in time was not found. The test that failed then was about its speed, and no longer waits for that.
