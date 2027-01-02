# Eldritch horror mod: design

**Status:** approved by Levi on 2027-01-01. Revised on 2027-01-02 to match what he has decided since. Steps 1 to 3 are built.
**Date:** 2027-01-01, revised 2027-01-02
**Name:** Eldritch Horror. (Decided: "something simple like Eldritch Horror".)

**What changed in this revision**

- Every creature can now be beaten, each with its own bane. Great ones are banished for a long time, and return. See 5.4.
- The sections on the screecher, the stranger, night-gaunts, Deep Ones and the kraken say what is built and what Levi has decided since. See 5.3.
- New content, none of it built: the journal, the sea weapon, the Long Dark, Dagon and his temple, Atlach-Nacha, Ithaqua and the ice manor, serpent people, zoogs. See 5.12 to 5.21.
- The one dream place has become five dreams in one realm, with a draught that leads there for certain. See 5.7.
- The tie-in with the arthropod mod is dropped. What is held for later or dropped is listed in 5.23.
- There is a new build order (section 6), and the standing rules are in one place (3.1).

**Later on 2027-01-02**

- The kraken's wounds last and heal, the screecher comes in through open gaps and climbs walls, and the stranger's three skins are confirmed. See 5.3.
- Levi picked how the sounds go. The Deep Ones' voice stays as it is. See 5.2 and 5.3.
- With the sea blade, the kraken's tentacles no longer guard its beak (5.13).
- More things to make, so that no creature material has only one use. See 5.4.
- The player sleepwalks too (5.15).
- A new finale of two great ones, Shub-Niggurath and then Yog-Sothoth, makes up the last two steps of the build order. See 5.22.
- Later steps are built without a test build in between. Steps 4 to 8 have plans. See section 6.

How to read the markings:

- **Decided** marks something Levi chose in conversation. Where no date is given, it was before the approval on 2027-01-01.
- **Built** marks what is in the mod now. Numbers given with it are the defaults in the settings file.
- **Not built** marks what is decided but still to come.
- **Proposal** marks a call that Levi has not confirmed in detail, or an unbuilt detail from the first version of this document.
- **To be designed in that step's plan** marks a gap left open on purpose.

Every number is a default and must be adjustable in the settings file. What was decided while building, and why, is in the notes of [step 1](../../step-1-decisions.md), [step 2](../../step-2-decisions.md) and [step 3](../../step-3-decisions.md).

## 1. Intent

A Minecraft mod that turns the familiar Overworld into an eldritch horror setting.
The horror is in the player's own world, not behind a portal, and it gets worse the longer they play.

The feeling to protect above all: **a player 20 hours in is still afraid and still cannot take on everything.**
Minecraft normally lets players out-gear every threat. This mod must not.

Beside it stands a second aim (Decided, 2027-01-02): the player should slowly earn some strength. In Levi's words: "what if we make everything killable, just very difficult? Like the weapon needs a special enchantment or ... a specially crafted tool ... so the player eventually does feel a little bit stronger, instead of always having to run". Section 5.4 says how the two aims fit together.

Inspirations named by Levi: the "Arthropod Phobia Expansions + Horror Bosses" mod (ArPhEx) for its rare stalker bosses and creature detail, and Lovecraft for eeriness and the unknowable. They are inspirations only: nothing is copied.

## 2. Goals, non-goals, anti-goals

**Goals**

- Fear that lasts into the late game.
- Every creature can be beaten in the end, with much effort and the right tool. (Decided, 2027-01-02)
- Days are playable and mostly safe; dusk and night are very dangerous. (Decided)
- A very rare stalker that screeches from far away, arriving rarely enough to stay special. (Decided)
- Players keep meeting new things the longer they play. (Decided)
- Eerie, Lovecraft-style atmosphere, not only bugs and not only jump scares. (Decided)
- Lore that is discovered in fragments and gives the mod depth. (Decided)
- Works alone and with friends; built for friends from the start. (Decided)

**Non-goals for the first version**

- Cthulhu awake, as a creature in the player's world. He is hinted at (dreams, carvings) and seen asleep in one dream; he arrives in a later update. (Decided)
- A portal dimension the player chooses to enter. (Decided: dropped. The dream realm is no such place: it is reached only by sleeping.)
- Copying any ArPhEx creature, model, texture, sound or code into this mod (see Constraints).
- Permanent night. The Long Dark (5.14) has longer nights, but it ends.

**Anti-goals (would make the mod a failure even if it works)**

- A player can become immune to the horror through gear.
- One weapon that works against everything.
- Monsters that are just zombies with more health.
- The whole story explained outright.
- A sanity meter on screen.
- A player returns from a long caving trip to a world that jumped several stages without them.
- Losing items to a random event the player did not choose, such as a dream.
- A new friend joining and immediately facing late-stage horrors.

## 3. Constraints

- **ArPhEx is "All Rights Reserved"** (stated on its Modrinth page, checked 2027-01-01). Nothing from it may be copied without its author's permission, and nothing of it is used.
- **Newest Minecraft** at the time of writing is 26.4.1 (2026-12-17). The mod is built for it, with GeckoLib 5.6 for the creatures' animation.
- **Build environment:** the mod is built and tested in a cloud environment. It has no sound and no graphics card, so sounds, smoothness and feel can only be judged by playing.

### 3.1 Standing rules

- **Fabric only.** (Decided)
- **It works alone, but is built for friends.** (Decided)
- **The server decides.** What happens is worked out on the server, so that it holds in multiplayer and a changed game cannot get out of it.
- **Every number is a setting**, in one settings file.
- **Sound is royalty-free**, CC0 preferred, with a credits file that lists every source and licence. (Decided)
- **Levi approves each creature's look from pictures.** (Decided)
- **Nothing is copied** from other mods, or from Minecraft's own assets.
- **No creature destroys what players have built**, unless Levi says so. (Decided.) So far he has said so for one thing only: the kraken crushes boats.

## 4. Approaches

Four ways to build it were considered.

| | Approach | For | Against |
|---|---|---|---|
| A | Forge, Minecraft 1.20.1 | ArPhEx's most-downloaded version; huge mod ecosystem | Old Minecraft. Levi asked for a newer version |
| B | NeoForge, Minecraft 26.3 | Newest version on which ArPhEx runs, so both mods can be played together | One release behind the newest; misses the 26.4 "Deep Freeze" ice caves |
| C | Fabric, Minecraft 26.4.1 | Newest Minecraft; Fabric stable there | ArPhEx cannot run alongside until its author updates |
| D | Datapack, no loader | Friends install almost nothing | Cannot do tentacles, gap-squeezing, per-player hallucinations. Rejected |

**Decision: C, Fabric on Minecraft 26.4.1.** (Decided by Levi.) The cost was accepted: ArPhEx cannot be played alongside, as it has no version for 26.4. The tie-in with it has since been dropped (5.8).

**Also (Built):** Java mod; GeckoLib for creature animation; all tunable numbers in one settings file; server-authoritative logic so it works in multiplayer.

## 5. The design

### 5.1 The night count

**Built**, except where marked.

Each player has their own count of nights experienced. (Decided: per player.)

| How the night was spent | Counts as |
|---|---|
| On the surface | 1 |
| Slept through | 1 (Decided: otherwise sleeping would switch the horror off) |
| Underground | 0.25 (Decided) |
| In the Nether or End | 0.25 |

A night split between surface and underground is weighted by time spent in each. "Underground" means below sea level with no open sky above.

**Stages** unlock at counts 5, 10 and 20 (Decided: timeline approved), and after that at 35, 50 and 75 (see 5.11).

| Stage | Count | What is new |
|---|---|---|
| 1 | 0 to 4 | Mostly normal Minecraft. Small wrong details by day. The stranger, far away |
| 2 | 5 to 9 | Deep Ones on coasts. First distant screech; nothing comes. Ghouls and sleepwalkers inland (not built) |
| 3 | 10 to 19 | Night-gaunts. The screecher's first real visit |
| 4 | 20 to 34 | Larger Deep One raids. The screecher returns changed each time |
| 5 | 35 to 49 | Night-gaunts come in pairs. The blight (not built) |
| 6 | 50 to 74 | The hounds (not built) |
| 7 | 75+ | The sleeper stirs (not built) |

The stage at which each of the other new creatures appears, if it has one, is to be designed in that step's plan.

Rules (Decided):

- A new stage only begins while the player is on the surface. If it comes due underground, it waits.
- Every stage begins with an omen night: warning signs, and nothing new appears until the night after.
- Stages never skip. A player always meets them in order.

The shoggoth and the kraken are not gated by stage. They guard places (deep caves, open ocean) and exist from the start. (Decided) The shoggoth is rare, and not built yet.

**The Nether and the End** (Decided 2027-01-01, not built): the effects of night are felt there too, at a slower rate. For now, what depends on night there simply follows the Overworld's clock.

**Groups** (Decided): where players are together, that area uses the lowest count among them. "Together" means within 128 blocks.
Known trade-off, accepted: bringing a newcomer along makes things easier for veterans.

### 5.2 Hidden sanity

**Built**, except where marked.

Each player has a hidden sanity value, from 100 down to 0. There is no meter and no message telling them its level. (Decided)

- **Lowered by:** seeing horrors, being outdoors at night, long stretches in darkness underground. Still to come: some dreams, the dreamer's draught, and the Long Dark, which makes it fall faster.
- **Restored by:** sleep, firelight, daylight.
- **Effects, in order as it falls** (below 70, 40 and 20): faint false sounds (footsteps, whispers); false screeches and figures at the edge of vision; creatures that are not there and vanish when struck.
- Effects are shown only to the affected player. A friend standing beside them sees and hears nothing. (Decided in spirit: "a screech your friend swears never happened".)
- Low sanity never kills by itself.
- Low sanity lets the player read carvings (see 5.6), so knowledge has a cost. (Decided, not built)
- **The false sounds** (Decided 2027-01-02, not built): the whisper becomes the first half of candidate B, cut into a few short whispers ("Cut into few shorter"), and the footsteps candidate B. The old footsteps sounded like knocking, and stay in the mod as a knock. The omen drone stays as it is.

### 5.3 The six creatures

Five of the six are built: all but the shoggoth. The sketches in `mockups/` came first; pictures of what was built are in `docs/art/`.

**The screecher** (stalker; our own name and design, so it cannot be looked up)

Built:

- It arrives every 8 to 15 counted nights, on an uneven schedule so players cannot plan around it. (Decided)
- The screech is heard long before anything is seen, giving a short time to decide what to do. (Decided)
- In stage 2 the player only hears it. From stage 3 it comes.
- A hard, costly fight drives it off, and it drops strange sinew. It returns, and returns changed: each time it resists more the kind of damage that hurt it most, and it is a little faster. (Decided)
- Half of each strike ignores armour, and a shield that stops a strike is out of use for five seconds.
- It leaves at dawn. It does not break blocks, but it reaches through openings and waits. Crawling into houses through them is decided, and not built (below).
- **Sleep** (Decided): if the screecher is nearby, the player cannot sleep. If it is still far off, they can rush to a bed and sleep. Going to bed at dusk dodges a visit; that is fine as it is (2027-01-01). A visit dodged comes back sooner.
- **With friends** (Decided for now, to be revisited): there is one screecher, shared by everyone in the world.

Decided on 2027-01-01, **not built** (step 4):

- **Three colours by area:** bone-grey, ash-black and grave-pale. It is always bone-grey for now. Which area has which colour is to be designed in that step's plan.
- It **crawls** into low spaces, and through open gaps into houses (Decided 2027-01-02). An open doorway no longer stops it; a closed door, a wall or glass does.
- It **climbs** any solid wall when it cannot reach the player on foot (Decided 2027-01-02), so a pillar is no longer safe.
- **Fire** helps to drive it off, but only after many more hits, and it then adapts to fire. For now, only damage traced to a player counts.
- It keeps **five adaptations**. Once it is full, the oldest drops out to make room for the new one. For now it stops adapting after four.
- Its **legs step** as it walks, and its **head looks at the player**.
- Its **head and claws can be hit** (his own answer, 2027-01-02). For now, swings at them miss.
- **The screech** stays for now (Decided 2027-01-02: "Leave it for now"). It sounds robotic, and so did all the replacements that he heard. A better sound may be looked for later, among recordings of real animals.

**It can be killed with its bane, and only with that** (Decided in principle 2027-01-02, not built). Without the bane it is driven off as now. Proposal: the bane is forged from its five adaptations, so that whoever makes it has first driven it off again and again. How long the world is without a screecher after a kill is to be designed in that step's plan.

**Night-gaunts** (the night sky, from stage 3)

Built:

- Silent, faceless, winged. They snatch the player, carry them off and drop them somewhere else. (Decided)
- They work whatever armour the player wears. (Decided) They do no damage themselves: the harm is the fall, which is kept survivable, and being lost at night.
- A roof overhead is protection, and so is being under water. So is a placed warding lantern, for the place it stands in.
- They choose safe ground to drop the player on, or deep water.
- **They may drop a player on deep ocean, and that gives no safe time from the kraken** (Decided 2027-01-02): "Leave in that night gaunts can drop you in open water with no safe timer". Whoever is dropped there is a swimmer like any other.
- After a carry, nobody is taken again for 30 seconds. (Decided 2027-01-01; to be asked again after he has played.)
- Killable, at a price. (Decided for ordinary night monsters) They sometimes drop gaunt hide, which makes the warding lantern.

Decided on 2027-01-01, **not built** (step 4): all three colours are used (oil-black, deep-blue, ash-grey), by location or type. They are all oil-black for now. Which goes where is to be designed in that step's plan.

Still to be asked after he has played: whether they should be drawn brighter than the night, as they are now.

**Deep Ones** (coasts and riverbanks at night, from stage 2)

Built:

- Fish-people who come ashore in groups of three or four, and from stage 4 in raids of six to eight. (Decided) Three variants: grey-green, pale-belly and dark-brine. Their look is approved (2027-01-01).
- They are most dangerous at the waterline: a blow drags the player towards their water and takes some of their air.
- They go no farther than 24 blocks from their water, so inland is safe from them. Doors stop them: they gather outside, and go back at dawn. Boats and piers are safe (Decided 2027-01-01: yes, for now).
- **The grudge** (Decided 2027-01-01): each one killed makes the next raid on the killer larger and sooner, up to a limit. A night without a kill lowers it. That is the price of killing them.
- They attack without being provoked from stage 2. They never go for a player below stage 2, unless that player hurt them first.
- One that is hit by someone other than its prey turns on the attacker.
- In the lore they worship the sleeper. (Decided)
- They drop deep scales and, rarely, a sea idol with one line of writing.

Decided on 2027-01-01, **not built** (step 4): **the sea idol can be placed.** It wards off Deep Ones for a few nights, and then cracks.

Their voice: the croak stays. (Decided 2027-01-02: "Current deep ones sound is fine for now")

Their bane is the sea weapon (5.13).

**The shoggoth** (deepest caves, always present): not built. See 5.20.

**The kraken** (open ocean, day and night, always present)

Built:

- **Where:** ocean with at least 20 blocks of water below the boat. Rivers, lakes and the shallows are safe.
- **Boats:** the boat slows, something huge passes underneath, tentacles rise. (Decided) Reaching the shallows before they rise ends it. Once risen they grip the boat and crush it. A crushed boat is lost; its riders are unharmed (Decided 2027-01-01).
- **Cutting free:** cutting every tentacle ends it. An iron sword can do it, but it is close (Decided 2027-01-01).
- **Swimmers** are fair game, and it comes for them much sooner than for boats, so that nobody swims across an ocean (Decided 2027-01-01). A tentacle drags them down to its beak, where they are bitten again and again until they are cut free or dead (Decided 2027-01-02). It never lets go by itself. Logging out while held ends the hold but earns no safe time (Decided 2027-01-02).
- **Divers** are fair game too, but the deeper they are the longer it takes to find them, as it finds people by their shape against the sky (Decided 2027-01-02).
- **The warding float** (Decided 2027-01-02): hung on a boat, it keeps the kraken from that boat and from anyone within 6 blocks. It wears out after 20 minutes of guarding at sea. It is made of a lantern, kraken tendons and deep scales. Its look is approved.
- **It can be killed, but is tough** (Decided 2027-01-02). Only its beak can be hurt, and little while it has a tentacle left. Once all are cut, the beak lies exposed for 20 seconds; then it sinks away.
- **Drops:** its beak, ink and tendons. Whoever was near when it died is left alone for five days.
- Its look is approved (2027-01-02), and his picks of sounds are in.

Decided on 2027-01-02, **not built** (step 4): **its wounds last, in part.** In Levi's words: "Kraken wounds persist a little and it heals". The harm a player has done is remembered for that player in part, and heals back over in-game days. For now it has its full health again each time it comes.

With the sea blade, its tentacles no longer guard its beak (5.13).

Its bane is the sea weapon (5.13).

**The stranger** (daytime, from stage 1)

Built:

- A figure who appears by day, watches, and is gone when approached. Never attacks and never speaks. (Decided)
- **How it is seen** (Decided, Levi's idea): from a distance it is half hidden behind a tree or a building. As the player gets closer it slips fully behind the cover, and when the player looks behind, nothing is there.
- **Sightings are private** (Decided 2027-01-01: "Keep it private"): only the player who is being watched sees it.
- **Look** (Decided): three forms. Hat and coat by day at normal sanity; almost a villager near villages and at dusk; a tall form at night or at low sanity.
- **At the window** (Decided, Levi's idea): if the player's house has glass, the stranger can come and look in at them through it, and is gone when the player goes to investigate. Mockup: `stranger-at-the-window`.
- Sometimes leaves a torn page where they stood. (Decided)
- Inspired by Nyarlathotep, but not named in the game.

Decided on 2027-01-02, **not built** (step 4): the tall pale form was too plain, and **three skins replace it, used by location**. The other two forms stay as they are. Where each appears (Decided 2027-01-02: "Stranger is right"):

| Skin | Where |
|---|---|
| The Mourner: veiled, in torn hanging cloth stained by water | Near water, in swamps and in rain |
| Branch Crown: like grey wood, with bark on its limbs and a crown of branches | Forests and taiga |
| Stitched Hide: sewn together from different hides, its mouth sewn shut | Everywhere else |

**It can be beaten with its bane** (Decided in principle 2027-01-02, not built). Proposal: the bane works only at low sanity. What the bane is made from, as the stranger drops nothing but pages, and what follows when it is beaten, is to be designed in that step's plan.

### 5.4 Banes, and keeping late-game players afraid

**The rule** (Decided 2027-01-02; not built, except for the kraken's death): every creature can be beaten, and it is very difficult. It replaces the first version's rule, under which a few creatures had no end but running, hiding or driving them off. The banishing and the wear of banes are in Levi's own words below. The other points were put to him the same day, and he let them stand.

- **Each creature has its own bane:** a crafted tool or an enchantment, made from that creature's own drops plus what its journal page teaches. The shoggoth (5.20) and the finale (5.22) are exceptions.
- **Without the bane it behaves as before:** the player runs, hides or drives it off. Creatures that ordinary weapons can already kill, at a price, stay that way.
- **Banes wear out.** They have durability like tools, and are remade from fresh drops. In Levi's words: "Banes wear out like tools".
- **Beating one creature teaches nothing about the next.** The sea weapon is the one bane that more than one creature shares. The bane of Shub-Niggurath takes a piece of every earlier bane (5.22).
- **Great ones are banished, not killed.** Dagon and Ithaqua are gone for a long time and then return: "They should be banished for a long time, not permanent". Shub-Niggurath and Yog-Sothoth are banished too (5.22).
- **How long:** about 30 in-game days for Dagon and Ithaqua, and longer for the two of the finale. (Decided 2027-01-02: "Thats good for now, hard to tell without a test")
- **Dream creatures are not killable.** Whether the hounds are an exception is open.

Proposal: killing a creature draws a little more attention, and moves the timeline on slightly. By how much is to be designed in that step's plan.

To be designed in each step's plan: what each bane is, how hard it is to make, how long it lasts, what it changes for creatures that can already be killed, and, for a creature that leaves nothing until it is beaten, where the first materials come from.

**How this protects the fear**

The first aim stands: a player 20 hours in is still afraid and still cannot take on everything.

- A bane works against one kind of creature. With one in hand, the player is as helpless as ever before all the others.
- Making one means meeting the creature without it first, for its drops and its page.
- It wears out, so no creature is solved for good. Having one is a chance against that creature, not a new level of strength.
- The great ones come back.
- New creatures keep arriving as the nights go on, and the screecher goes on changing.

**What stays from the first version**

Threats get around good gear instead of out-scaling it. (Decided)

Strange materials dropped by the creatures also make tools that help the player survive, never tools that make them immune. Two are built: the warding lantern, which holds night-gaunts back from a place, and the warding float, which keeps the kraken from a boat and wears out. The placeable sea idol (5.3) is the next.
The rest of the list is left to the builder, within that rule.

**More things to make**

Decided on 2027-01-02, **not built**. In Levi's words: "I think we should have more craftable items, also so materials arent only used for one crafting recipe", and "All, we will later come up with more as well". The rule: **every creature material has at least two uses.** All of these stay within the no-immunity rule.

| What | Step |
|---|---|
| Scale-mail armour, from Deep One scales | 4 |
| Tendon bow | 4 |
| Ink flask | 4 |
| Beak pick | 4 |
| Gaunt cloak | 4 |
| Ward scrolls: a torn page plus a creature's drop sends that creature away once | 4 |
| Muffled boots, from spinner silk | 8 |
| Snare, from spinner silk | 8 |
| Silk rope ladder, from spinner silk | 8 |

### 5.5 Daytime

Days are safe but not comforting. (Decided) The open ocean is the exception: the kraken comes by day too.
Small wrong details appear: odd tracks, animals all staring the same way. The full list is left to the builder; each should be cheap to notice and impossible to be sure about.

### 5.6 Lore

**The story** (Decided)

Something vast sleeps beneath the world and is slowly waking. Each night a player lives through, it stirs a little more. The creatures are symptoms, not an invasion: things drawn towards it or shaken loose by it.
A settlement here saw the same signs, tried to stop it, and vanished. The player pieces together what happened from what the settlers left behind.
This is why the world worsens with the night count, why the screecher returns changed, and what the later Cthulhu update pays off.

**How it is found** (Decided). Nothing is explained outright.

- Journal pages in ruins, shipwrecks and abandoned camps, written by a few different settlers who contradict each other.
- The stranger's leavings: torn pages with one line each. (Built. Levi has accepted the six lines.)
- Sea idols, with a line each about the Deep Ones and what they worship. (Built. Levi has accepted the four lines.)
- Carvings on old stones, readable only at low sanity.
- Short, strange messages on sleeping that grow clearer with the night count, and the dreams themselves (5.7).
- The ice manor, and the pages its owner left (5.18).
- A journal that collects what the player has found (5.12).

Later pages only turn up at later stages. With friends, each player finds different pieces.
The settlers' last pages describe the first screech.

The actual text of pages, carvings and dreams is left to the builder, to be reviewed by Levi.

### 5.7 The dreams

**Not built** (step 12). This replaces the single dream place of the first version, the grey shore.

Sometimes, on sleeping, the player wakes somewhere else. (Decided)

**One realm, five dreams** (Decided 2027-01-02). All dreams lie in one dream realm, as Levi suggested, so far apart that nobody can cross from one to another. They share one kind of land, as he pictured it on 2027-01-01: dark, with low light and lots of shallow water. Each dream is a region of it with its own fog, its own colour of water and sky, and its own surface, sounds, structures and creatures. At the edge of a region the fog closes and the player wakes.

| Dream | Who it belongs to |
|---|---|
| **The Drowned Plain** | Cthulhu, asleep |
| **The Sunken City** | Dagon |
| **The Web Between** | Atlach-Nacha |
| **The Yellow Shore** | Hastur, who is found only in dreams for now |
| **The Angles** | The hounds. The only dream that can hurt the player. It is built as a structure |

All five were approved on 2027-01-01. What is found in each is to be designed in that step's plan, and so is where the vanished settlement, which stood in the first version's dream place, now appears.

**What happens there**

- **Pure dread, no fighting** (Decided 2027-01-01), except in the Angles. Nothing in the other four can hurt the player, and nothing in them can be killed.
- **Dying only wakes the player.**
- **The player's real belongings are never at risk.** They arrive empty-handed. (Decided)
- From the first version, and kept: the clearest lore is found in dreams; something notices the player after a while and draws closer the longer they stay; if caught, they wake with a heavy loss of sanity and nothing to show; if they find the way out, they keep one thing they found. How this works in each dream is to be designed in that step's plan.
- **With friends:** dreams are shared between players. Players sleeping close together share one dream (Decided). Otherwise only the dreamer goes, and others see them asleep a little longer (Proposal).
- **The Angles:** how far its hurt goes, and whether the hounds can be killed, is open. Dying there too only wakes the player.

**How one gets there**

- **Rarely, on their own** (Decided): never in the first few nights; then a small chance, higher at later stages and at low sanity; never two sleeps in a row. Proposal for the numbers: none before stage 2, about 3% rising to about 10%.
- **For certain, with the dreamer's draught** (Decided 2027-01-02). Levi wanted "a surefire way to enter dreams".

**The dreamer's draught**

Drunk, it leads into a dream at the next sleep, however long that is in coming. (Decided 2027-01-02) He asked how it is made. The answer is a proposal:

- It is brewed from an awkward potion and a phantom membrane.
- Brewed again with one more ingredient, it picks the dream:

| Ingredient | Dream |
|---|---|
| Kraken ink | The Sunken City |
| Spinner silk | The Web Between |
| Prismarine crystals | The Drowned Plain |
| Amethyst shard | The Angles |
| A yellow relic | The Yellow Shore |

- It costs a little sanity.

Where the yellow relic is found, and which dream the plain draught leads to, is to be designed in that step's plan.

### 5.8 Playing alongside ArPhEx (dropped)

Dropped by Levi on 2027-01-01, as that mod is out of date for this Minecraft version. It is also All Rights Reserved. Nothing of it is used, and this mod does nothing special if it is installed.

### 5.9 Art and sound

- Every creature's look is approved by Levi from rendered pictures, with two or three variants for the important ones.
- Models stay in a format that opens in Blockbench so they can be adjusted by hand.
- Sounds and textures must be easy to swap without code changes.
- Audio: royalty-free, CC0 preferred, altered (slowed, layered, pitch-shifted) so sources are not recognisable. A credits file lists every source and licence.
- Levi listens to candidates and picks. What is picked and what is still open stands with each creature in 5.3, and in 5.2 for the false sounds.

### 5.10 Rules added after a reviewer's read

A reviewer read the first version as a builder would and found gaps. What was settled:

- **Sleeping through danger.** See the screecher in 5.3.
- **Whose screecher.** One, shared, for now. Each visit picks one player to hunt, and anyone nearby sees it and can fight it.
- **What the "lowest count" group rule covers.** Ordinary creature spawns only. Stage starts, omens, sanity and the screecher's schedule stay personal.
- **The dreamer's body** (Proposal, not built). It stays in bed and cannot be harmed or targeted while they dream. The night passes normally for everyone else. A dream lasts a few minutes of real time.
- **Death** (Decided): dying only loses items, as in normal Minecraft. The night count and sanity survive it. This applies everywhere in the Overworld, including after a night-gaunt drop. In dreams, which the player may not have chosen, nothing is lost.

### 5.11 The tree, the blight, the hounds and the sleeper

**Not built** (step 13). Decided before approval: Levi wants all of these. Details beyond the one-line idea are proposals. Ghouls and sleepwalkers, agreed at the same time, are in 5.15.

Since 2027-01-02 the tree and the blight are also the signs of Shub-Niggurath (5.22), spreading as the nights count up.

- **The tree that is not a tree.** One tree in a forest stands still by day and walks at night.
- **The blight** (stage 5, around night 35). Something falls near the player's home. Around it the land turns ashen, trees die, crops wither and animals change. It spreads slowly. It never alters blocks the player placed, only natural land (Decided). When Shub-Niggurath is banished it recedes, until she returns (Decided 2027-01-02); this takes the place of the proposal that it could be stopped at a cost. Mockup: `blight`.
- **The hounds** (stage 6, around night 50). They hunt players who have read too much of the lore, and arrive through the corners of rooms. They also have a dream of their own, the Angles (5.7).
- **The sleeper stirs** (stage 7, around night 75). Tremors, cracks of light in the ground, the stars rearranged, and a shape on the horizon. Leads into the later Cthulhu update. Mockup: `the-sleeper-stirring`.

### 5.12 The journal

**Not built** (step 4). Decided 2027-01-01. Levi found that torn pages and sea idols felt like a hassle with nothing to do with them; this is the answer he agreed to ("Yes that fits").

- **Torn pages go into it**, so they no longer fill the player's pockets.
- **It holds lore and hints for survival.** It shows gaps for what the player has not found. (Decided)
- **It has a page for each creature.** That page also teaches what is needed for the creature's bane (5.4).
- It never explains the story outright, and it does not show sanity.
- With friends, each player's journal is their own, as each finds different pieces.

How a creature's page is earned, and how much it says at first, is to be designed in that step's plan. Levi reviews the text.

### 5.13 The sea weapon

**Not built** (step 4). Decided on 2027-01-01, and on 2027-01-02 as both **a blade** and **special arrows**, for anyone who would rather fight from a distance.

- It is the bane of the sea creatures: Deep Ones and the kraken.
- It is made from Deep One scales and parts of the kraken, so the player must have met both.
- Like every bane it wears out, and is remade from fresh drops. Arrows are used up.
- With the sea blade, the kraken's tentacles no longer guard its beak. (Decided 2027-01-02: "Good, will need a real test")
- It must not make anyone immune to what lives in the sea (5.4).

The recipes, which kraken parts go into which, and how much it does against each creature, are to be designed in that step's plan. So is whether it does anything to Dagon.

### 5.14 The Long Dark

**Not built** (step 5). Decided 2027-01-01: a season of horror that comes back again and again.

- **Signs** warn of it before it begins.
- **Nights are longer and darker**, with fog.
- **Sanity falls faster.**
- **Creatures are bolder.**
- **Something can be found only then**, so there is a reason to go out in it.
- **Calmer days follow.**

It ends: it is a season, not permanent night. It does not work together with seasons mods for now (Decided).

How often it comes, how long it lasts, what the signs are, what "bolder" means for each creature and what is found only then is to be designed in that step's plan.

### 5.15 Ghouls and sleepwalkers

**Not built** (step 6). Decided before approval. They give inland players something to fear from stage 2.

**Ghouls** (stage 2, inland, night)

- Pale, dog-faced packs that come up from below.
- **They must not destroy players' builds** (Decided). Levi dislikes creatures that do.
- The rule (Decided): ghouls tunnel only through natural ground such as dirt, grass, sand, gravel and stone, and the earth closes behind them exactly as it was. They never break or pass through anything a player crafted, such as planks, bricks, cobblestone or glass.
- So a properly floored house is safe from below, a dirt-floored hovel is not, and ghouls surface in the garden and prowl round the walls.

**Sleepwalkers**

- At night villagers leave their beds and walk silently in one direction, towards the sleeper.
- **The player sleepwalks too.** (Decided 2027-01-02: "Yes, have the player sleepwalk too")
- Follow or wake one and it turns on you. Mockup: `sleepwalkers`.

What ghouls drop, their bane, whether a sleepwalker that has turned can be brought back, and when and how the player sleepwalks is to be designed in that step's plan.

### 5.16 Dagon and the drowned temple

**Not built** (step 7). Dagon and the temple were approved on 2027-01-01; that he is banished for a long time, on 2027-01-02.

**The temple**

- A drowned temple on the sea floor. Temples are **rare**.
- It is what the sea idols write about, and the idols point the way to it.
- It holds a relic.

**Dagon**

- One of the great ones, tied to the Deep Ones and their idols.
- **He is banished, not killed.** He is gone for a long time, about 30 in-game days, and then returns.
- While he is banished the **coasts are quiet**, and the **grudge** of the Deep Ones is ended.
- Without his bane he can only be fled from.

How he rises and fights, how the idols point the way, what the relic does, and what his bane is, is to be designed in that step's plan. The Sunken City (5.7) is his dream.

### 5.17 Atlach-Nacha and the web caverns

**Not built** (step 8). Decided 2027-01-01.

**The cavern**

- A cavern of webs underground. Finding one is unlikely, but less rare than finding a temple.
- **Silk blocks** cover it, and carry tremors: she knows when somebody walks on her web. Sneaking makes weaker tremors, and standing still makes none.
- **Fire burns silk.** That clears a way.
- There are cocoons, and lesser spinners.

**Atlach-Nacha**

- A giant spider, and a **mini-boss that can be killed**. She is not one of the great ones who are only banished.
- **She returns after many nights.**

Muffled boots, a snare and a silk rope ladder are made from spinner silk, and come with this step (5.4).

What is in the cocoons, how she fights, what she and the spinners drop (spinner silk among it, which the draught needs), her bane, and whether she notices fire is to be designed in that step's plan. The Web Between (5.7) is her dream.

### 5.18 Ithaqua and the ice manor

**Not built** (step 9). Decided 2027-01-02.

**Ithaqua, the Wind-Walker** (snowy biomes, at night, in snowfall)

- **Signs:** the wind rises, the player's name is whispered, and then comes a whiteout.
- **Look:** a vast, thin shape in the snow, with two red stars for eyes. Pictures are to be approved.
- **Looking at him marks the player.** He takes up whoever is marked, and drops them far away in deep snow. It is a bad night, not a death.
- **What helps:** shelter, and not looking.
- **There is no fight with him until the player holds his bane.** With it he is **banished** for a long time, about 30 in-game days, and then returns.

**The ice manor**

- Levi's words: "Rare, nothing living in it. Lore inside".
- A house in the snow, abandoned in the middle of a meal. Its doors were opened from inside.
- Outside stand frozen figures, all facing the house.
- In the snow are giant footprints that start and stop.
- Inside are its owner's journal pages, and a relic for Ithaqua's bane.
- It makes a good base, and that is the trap: it stands in the snow, where he walks.

What the relic is, how the bane is made from it and how the mark is lost is to be designed in that step's plan. Nothing he does breaks what players have built.

### 5.19 Serpent people

**Not built** (step 10). Approved on 2027-01-01, as a full step after Atlach-Nacha.

- **Vaults** underground, where they live.
- **Impostors:** some villagers are not villagers. The signs that give them away grow clearer the lower the player's sanity is, so seeing the truth has a price.
- **They fight with poison and sorcery.**

What the signs are, what the vaults hold, what the sorcery does, what they drop and what their bane is, is to be designed in that step's plan.

### 5.20 The shoggoth

**Not built** (step 11). Decided before approval, except where marked.

- It lives in the deepest caves, and is there from the start.
- A huge black mass covered in eyes. It squeezes through gaps the player thought were safe.
- **Look:** it fills the tunnel it is in, as a wall of eyes. Where the space is too big to fill, it creeps as a mound with spreading limbs. Mockups B and A.
- **Rare**, so players are not constantly running from the mines.
- **Killable only with something specific:** a weapon made from the strange materials the other creatures drop. Ordinary weapons do nothing useful, so early players cannot swat it away, and late-game players who have faced the rest of the mod are not stuck running from it forever.
- Proposal: slow and relentless; being watched by its eyes lowers sanity.

This weapon is its bane, and an exception to the rule in 5.4, as the bane of Shub-Niggurath is (5.22): it comes from several other creatures' drops, not from the shoggoth's own. It wears out like the rest. Which materials it needs is to be designed in that step's plan.

The same step brings the banes of the older creatures (the screecher, the stranger and night-gaunts), and a balancing pass over everything so far.

### 5.21 Zoogs

**Not built** (step 12). Approved on 2027-01-01, as a light extra that comes with the dreams.

- Small creatures of dark forests at night.
- They watch, and they steal.
- They swarm if one is killed.
- They also appear in the dreams, where they give hints.

What they steal and whether it can be won back is to be designed in that step's plan, within the anti-goal about losing items.

### 5.22 The finale

**Not built** (steps 14 and 15). Decided 2027-01-02. Two late-game great ones, in a chain. In Levi's words: "What if we had 1, like you picked, but then after defeating her it leads to 4, for a ritual style fight? So in order to fight 4 you need to fight 1 and to fight 1 you need the other banes". The one is Shub-Niggurath, and the four is Yog-Sothoth. Both are banished, not killed, for longer than Dagon and Ithaqua (5.4). Cthulhu stays asleep in the dream (5.7), beyond both.

**Shub-Niggurath, the Black Goat of the Woods**

- **Her bane is forged from a piece of every earlier bane.** So she cannot be reached without having beaten or banished everything else.
- **A creature fight** at the heart of the blighted forest.
- **Her signs** are the tree that is not a tree and the blight (5.11), spreading as the nights count up.
- She spawns **Dark Young**.
- Beaten, she is **banished**, and the blight recedes until she returns.
- She leaves **a key**.

**Yog-Sothoth, the key and the gate**

- **A ritual-style fight** at a stone circle under open sky.
- The key is placed and the sky opens.
- The players hold the circle and keep the ritual going, while things come through and the circle is attacked.
- Each phase closes part of the gate. Failing lets him further through.
- Winning **seals the gate** for a long time.

**The reward** for the finale: "Im thinking a unique object as well as calm for a while".

Everything else is to be designed in those steps' plans.

### 5.23 Held for later, and dropped

**Held for later**

- **The Crawling Horizon:** a sixth dream, with an original creature as large as a biome. Levi, 2027-01-02: "Hold off for now, we will come back to it".
- **Bigger boats**, crafted by putting boats together, which are faster. His words: drop it "if that alone adds too much".
- **Still more items**, beyond those listed in 5.4. Levi: "we will later come up with more as well". Others come with each creature's bane and relics.
- **Working together with seasons mods.** Not now.
- **Cthulhu awake.** A later update.

**Dropped**

- **The tie-in with the arthropod mod** (5.8). That mod is All Rights Reserved and out of date, and nothing of it is used.
- **The portal dimension.** Dropped at the start.

## 6. Build order

Each step ends with something playable, and has its own plan. Levi left the order to the builder on 2027-01-02, "for efficiency and accuracy". The finale comes last.

**How it is built** (Decided 2027-01-02): "keep building thru", with no test build between steps for now. The builder uses two build lanes and writes later steps' plans ahead. Plans exist for steps 4 to 8, in `docs/superpowers/plans/`:

- [`2027-01-02-step-4-answers-so-far.md`](../plans/2027-01-02-step-4-answers-so-far.md)
- [`2027-01-02-step-5-the-long-dark.md`](../plans/2027-01-02-step-5-the-long-dark.md)
- [`2027-01-02-step-6-ghouls-sleepwalkers.md`](../plans/2027-01-02-step-6-ghouls-sleepwalkers.md)
- [`2027-01-02-step-7-dagon-drowned-temple.md`](../plans/2027-01-02-step-7-dagon-drowned-temple.md)
- [`2027-01-02-step-8-atlach-nacha-web-caverns.md`](../plans/2027-01-02-step-8-atlach-nacha-web-caverns.md)

1. **Built.** Night count, stages, omens, hidden sanity, the screecher.
2. **Built.** The stranger and night-gaunts, with the warding lantern and torn pages.
3. **Built.** Deep Ones and the kraken, with the warding float.
4. **Answers so far.** What Levi has asked for about the creatures already there:
   - first, the settings record is split into groups, as it has nearly reached the size that Java allows; the settings file keeps its format;
   - the screecher's changes, the stranger's skins and the night-gaunts' colours;
   - the kraken's wounds that last and heal;
   - the journal, the placeable sea idol, and the sea blade and arrows;
   - more things to make: scale-mail armour, the tendon bow, the ink flask, the beak pick, the gaunt cloak and ward scrolls;
   - the replacement sounds: whisper B (first half, cut into a few short whispers) and footsteps B, with the old footsteps kept as a knock. The kraken's picks are already in since step 3. The screech and the Deep Ones' croak stay for now;
   - the small fixes carried over from step 3.
5. **The Long Dark.**
6. **Ghouls and sleepwalkers.**
7. **Dagon and the drowned temple.**
8. **Atlach-Nacha** and the web caverns, with the things made from spinner silk.
9. **Ithaqua** and the ice manor.
10. **Serpent people.**
11. **The shoggoth**, the banes for the older creatures, and a balancing pass.
12. **The dream realm**, the dreamer's draught and zoogs.
13. **The tree that is not a tree, the blight, the hounds**, and the sleeper stirring.
14. **Shub-Niggurath**, whose signs are the tree and the blight of step 13.
15. **Yog-Sothoth** and the ritual.

The Angles, in step 12, needs the hounds of step 13. Which of the two steps makes them is to be designed in step 12's plan.

Lore (pages, carvings, dream messages) grows with each step rather than being its own step.

Later update, out of scope here: Cthulhu awake.

## 7. Left to the builder

- All exact numbers, within the defaults above, exposed in the settings file.
- Creature stats, attack patterns and drops, within the behaviour described.
- The list of daytime "wrong details" and of omen signs.
- The list of strange-material tools, under the no-immunity rule.
- Where ruins, camps, carved stones, temples, web caverns, manors and vaults generate.
- How saved data is stored per player and per world.
- Lore text, for Levi's review.

## 8. Open questions for Levi

1. **The screecher's bane.** Forged from its five adaptations? (Proposal, 5.3)
2. **The stranger's bane.** Should it work only at low sanity? (Proposal, 5.3)
3. **The price of a kill.** Should a kill move the timeline on? (Proposal, 5.4)
4. **The dreamer's draught.** Are the recipe, the ingredients and the small cost in sanity right? (Proposal, 5.7)
5. **The hounds.** May they be killed, as the exception among dream creatures? (5.4)
6. **Dagon.** Are the coasts quiet for the whole world, or only for those who fought? Do his wounds last? What does he look like? (Three concepts to come.)
7. **Atlach-Nacha.** What does she look like?
8. **Cocoons.** Are there people inside them?
9. **The kraken's warning.** Should logging out during it still earn safe time?
10. **The kraken's healing.** Should its wounds heal more slowly, so that they matter without the sea blade?
11. **Sounds.** The kraken's death.

To be asked after he has played: the night-gaunts' brightness and their 30 seconds of grace, and how the fights with the kraken feel. The smaller questions are in the [step 3 notes](../../step-3-decisions.md#waiting-for-your-answer).
