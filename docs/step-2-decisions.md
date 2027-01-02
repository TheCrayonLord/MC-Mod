# Step 2: decisions made while building, and what is left open

Levi was away while step 2 was built, and answered most of the open questions on 2027-01-01. These are the calls made on Levi's behalf, each with what it costs if it is wrong. Everything here can be changed. What was decided in step 1 is in [the step 1 decisions](step-1-decisions.md), and how to try this build is in [the playtest notes](playtest-step-2.md).

## Waiting for your answer

Both are to be asked again once you have played.

1. **Should the night-gaunt be drawn brighter than the night?** It is now: it is always drawn as if in light of at least 10 (out of 15). It lights nothing around it. Without this it was black on a black sky, and could hardly be seen 20 blocks away. Being hard to see may be just what you want. Cost if wrong: one number in the code that draws it.
2. **Is half a minute of grace after a carry right?** It was 60 seconds and is now 30, as you asked. It is one setting, `gauntGraceSeconds`; 0 turns it off. A settings file written by an earlier build keeps 60 until you change it there.

## Answered by Levi (2027-01-01)

1. **The stranger's three looks** (hat and coat, almost a villager, tall and pale): approved. Pictures: `docs/art/stranger/`.
2. **The six lines on the torn pages.** You were shown them together with the four lines on the sea idols of step 3, and wrote "The rest looks good". So they are accepted, and still yours to change:
   1. "We counted the nights at first. Then we stopped wanting to know."
   2. "It is not coming. It was always here. We are only now loud enough to wake it."
   3. "Aldous says the tall one in the field is a scarecrow. We have no scarecrow."
   4. "Do not go to look. It wants you to go and look."
   5. "The sound came from the hills again. The dogs would not come out from under the house."
   6. "If you are reading this, someone stood where you are standing, and watched you, and left it."
3. **Private sightings.** "Keep it private": only the player who is being watched sees the stranger.
4. **The night-gaunt's colour.** All three (`oil-black`, `deep-blue`, `ash-grey`), by location or type. **Not built yet**: all of them are `oil-black` for now. Pictures: `docs/art/night-gaunt/`.
5. **Its brightness.** Ask again after you have played. See above.
6. **The grace after a carry.** "Make it 30 and ask me again after a test." Built: 30 seconds.

## Decisions made before building

- **A sighting belongs to one player.** Friends standing together do not see each other's stranger. This fits hidden sanity, and lets the form follow that player's own sanity. Cost if wrong: sightings would have to be sent to nearby players too, and someone's sanity chosen to pick the form.
- **The stranger also appears at night**, in its tall pale form, as your mapping gives it a night form. It never comes while a screecher visit is near. Cost if wrong: one rule.
- **"Low sanity" for the tall pale form** means below 40 out of 100 (the second of the three sanity steps). Cost if wrong: one setting.
- **What the stranger leaves** is a torn page with one short line. Pages are the first piece of the story told in the game. The journal that collects them comes later. Cost if wrong: another item in its place.
- **Night-gaunts do not hurt you directly.** Being taken ignores armour because it is not damage. The harm is the fall, and being lost. Cost if wrong: an attack would have to be added.
- **Hitting it while it carries you makes it let go early**, from higher up. That is the price of fighting back. Cost if wrong: one rule.
- **The lantern protects a place, not a person.** Night-gaunts will not swoop at anyone near a placed one. In the hand it does nothing, so nobody becomes immune by gear. Cost if wrong: one more check.
- **Night-gaunts leave the screecher's prey alone** while a visit is near. They do not take players who are asleep, gliding, in creative or spectating. Cost if wrong: one condition for each.
- **The looks went into the game before you approved the pictures**, as with the screecher in step 1. You have approved the stranger since, and chosen all three colours for the night-gaunt. Cost if wrong: the models are made again from their scripts.

## Decisions made while building

### The stranger's look

- **The tall pale form was drawn a second time, smooth and blank.** The first version read as a skeleton, which was too close to the screecher. Cost if wrong: the model is made again from its script.

### The stranger behind cover

- **It hides exactly one block behind its cover, in line with you, and peeks out by half the cover's width.** The plan's first version lined it up with the block grid, and at some angles it stood fully in the open or was fully hidden. The next one always stepped 0.6 blocks to the side, and with that, single tree trunks would have worked from only about a quarter of directions. Cost if wrong: one formula.
- **Its cover must be as tall as it is.** That is two blocks for the first two forms and three for the tall one, which would otherwise show over a low wall. Cost if wrong: fewer tall sightings near low walls.
- **If you step aside and would see the rest of it, it slips behind its cover**, and does not vanish in the open. This follows your idea that it "slips fully behind the cover". If you can see right behind the cover, it is gone at once. Cost if wrong: one rule.
- **It is gone at once when you are within 8 blocks**, whatever it is doing. It never peeks at you from nearer than 18 blocks, but you can come closer while it slips away, or you could never watch it do so. Cost if wrong: one setting.
- **A screecher visit that comes near ends a sighting.** Cost if wrong: one rule.
- **So does being taken by a night-gaunt**, and no new one begins until you are let go. Cost if wrong: one rule.
- **The farthest distance must be at least 2 blocks more than the nearest.** The stranger stands about a block beyond its cover, so with less there is no place for it. Otherwise all four distances go back to their defaults. Cost if wrong: one number.
- **Dusk is the first minute of the night.** Without this, night would always come first and "almost a villager" would never be seen at dusk. Cost if wrong: one setting.
- **A page is only left after it has slipped away from you**, one time in four. None is left if you break its cover, come within 8 blocks or let it time out. Cost if wrong: one setting, or one rule.

### The stranger at the window

- **You must see its head or its chest through the glass**, or the window is not used. Cost if wrong: one rule.
- **You have "seen" it once you look within 15 degrees of it.** From then on it goes as soon as a wall hides it from you. Turning your back does not send it away. Cost if wrong: one setting.
- **It stays until you are within 3 blocks.** The first number was 5, and then small starter houses never got a visit at the window. Cost if wrong: one setting.
- **It goes at once if you could see any part of it without glass between you**, such as through a door or a hole in the wall, or if you come out from under your roof. The check uses each form's full width, hat brim and arms included. Cost if wrong: fewer window visits in houses with open doors.
- **Every kind of glass counts**, panes, coloured and tinted glass included. Cost if wrong: one list.

### Night-gaunts

- **They never drop you over dangerous ground by themselves.** The plan had them give up looking after a while and drop you anyway, which went against its own rule. They now fly on until there is safe ground. Cost if wrong: a longer ride over a big lava lake.
- **They turn back after three times the planned distance.** Without an end to the search, one could have carried you away for ever in a world of islands. Now it flies back to above the place where it took you, which is often safe, and looks for safe ground all the way. If that place is not safe either, it flies on past it, and turns back again after as long a way. So the ride itself has no end if there is no safe ground at all, but it stays within reach of where it began, and you can hit it to get free. Over empty space it keeps its height, so that it does not come back underneath the island. Cost if wrong: one setting, `gauntCarryTurnBackFactor`.
- **At the edge of the world they turn round.** The world's border used to count as a wall, and they climb over walls, so one would have climbed for ever with you. Now one that carries you turns back inwards and goes on, and one that hunts you keeps to the inside. You are only set down inside the border. Cost if wrong: one rule.
- **A diver is safe, a swimmer is not.** If your eyes are under water, they cannot take you. They used to dive for players on the sea bed. With your head out of the water you can be taken. Cost if wrong: one rule. Hiding under water may turn out to be too easy, but your breath sets a limit.
- **"Safe" means anything solid, leaves included, or deep water**, with room above and no lava, fire, campfire, magma, cactus, berry bush, powder snow or pointed dripstone touching it. Icicles and sulfur spikes count as dripstone. Magma on the bed of water counts as unsafe. So the search rarely takes long. Cost if wrong: one list.
- **The ground is judged from where you hang, not from the top of the world.** So you can be set down under a cliff or a bridge. Cost if wrong: odd places to land.
- **Falls are kept survivable.** They carry you no higher than 20 blocks and drop you from no higher than 19, whatever the settings say (18 and 9 by default). Cost if wrong: two limits.
- **After any release, however high up, the fall counts as no more than the carry height** (18 blocks, or seven and a half hearts). Otherwise making it let go over a ravine could kill you from full health. The same limit holds if you land on the tip of a pointed dripstone, which adds to a fall and doubles the harm. Cost if wrong: these falls are gentler than they should be.
- **One point of damage is the least that can make it let go.** At 0 it would have let go at once every time. Cost if wrong: one limit.
- **Nobody is taken again within half a minute** of being set down (a minute at first; Levi changed it). From stage 5 they come in pairs, and the second would otherwise have taken you again at once. Cost if wrong: one setting.
- **Eight more of its numbers became settings**, such as how near it swoops and how high it circles. The small numbers of how it steers did not. Cost if wrong: some of them would have to move too.
- **If you leave the game while carried, you come back standing on the nearest safe ground within 8 blocks.** If there is none, you come back at your bed or the world's spawn, with everything you had. Cost if wrong: one rule.
- **An ender pearl, chorus fruit or teleport frees you.** Cost if wrong: one rule.

### The night-gaunt's look

- **A carried player is drawn hanging from its hands, always facing the way it flies.** Your own view is never turned: being turned at the moment it takes you would feel like the game taking control. So if you look straight back, others see your head turned only part of the way. Cost if wrong: one small piece of drawing code.
- **You hang with straight legs**, and do not sit as on a horse. Cost if wrong: one line.

### The warding lantern

- **Its light is 10, and it breaks at one touch.** An ordinary lantern has light 15 and takes a moment. It resists explosions as well as an ordinary one. Cost if wrong: three numbers.
- **The recipe book shows its recipe once you have gaunt hide**, as the game does for its own recipes. Cost if wrong: one small file.
- **It is in no creative menu**, like the mod's other items. Nothing in the game says yet what it is for. Cost if wrong: a few lines, and perhaps a page that hints at it.

## Known small things, not fixed

**In the game**
- Changing only one of a group of settings can send the whole group back to its defaults. For example, `strangerMinDistance` of 8 to 17 or above 46, `strangerSlipDistance` of 4 to 7 or `strangerMaxDistance` of 25 or less. The playtest notes say which to change together.
- The tall pale one has a darker band under its chin, whiter tops to its shoulders and feet, and hairlines where its parts meet.
- With `gauntApproachHeight` set above `gauntSwoopDistance` (not so by default), a night-gaunt can break off its swoop if you keep walking.
- The cape of a carried player leans after the way their own body is turned, not the way the night-gaunt flies.
- If there is no safe ground anywhere, a carry goes on until you hit the night-gaunt hard enough, or leave the game.
- If you stand outside the world border, a night-gaunt that is after you waits at the edge until dawn.
- In one rare spot (the world border on one side, a wall beside it and a roof right overhead, all at the height it carries you), a night-gaunt carrying you can hover in place until you hit it hard enough.
- When a carry turns back and something blocks its way, it counts its distance afresh from there, so with many overhangs it can drift farther than three times the planned distance.
- Over the void a night-gaunt carrying you can dip a little for a moment before it finds its height again.

**In the code and the tests**
- The place behind cover cannot be worked out if the player stands exactly in the middle of the cover. It is never asked for that near.
- A few numbers of how the night-gaunt steers are written straight into its code.
- No test checks that the cheap questions are asked before the costly ones when a night-gaunt looks for prey.
- One early test run lost a player 3.2 health for a reason that was never found. Wild monsters nearby are suspected. The test now clears them away, and it has not happened since.
- The stranger's width is checked at rest only, not during its sway and its slip.
- The test of the night-gaunt's hands does not notice a hand that is inside the carried player's arm.
- The game test log sometimes says "Can't keep up" while land loads, and once in every run that a test player "moved wrongly". All tests pass.
- For some parts the tests were written after the code, or first failed only because the code was missing. For the night-gaunt, the code was broken on purpose in 35 ways to show that the tests notice.
- The file with the night-gaunt's behaviour is almost 500 lines long.

## Not verified

- Nobody has played this build by hand. The pictures come from a development copy of the game, drawn in software, without sound.
- How smoothly the stranger slips and the night-gaunt flies, and how either looks on a real graphics card.
- Multiplayer with real players, and how a carried player looks to someone else.
- Natural land. All tests use flat or built ground.
- Worlds of islands or with no ground at all, and a real world border in play. The tests use one small island over nothing, and a small border on flat land.
- How a carried player who sneaks looks. Only what the game is told to draw was tested.
- A real server that stops and starts again during a carry. Leaving and rejoining is tested.
- A separate dedicated server started by itself, and the built jar in an ordinary launcher. The game tests do run on a server without a screen.
- That the stranger is cleared away when you leave the world or change dimension was seen once in a real game, and no automated test covers it.
- A lantern removed by a piston or an explosion, and one still working after the world is opened again. Both rest on reading how the game keeps its records.
- The night-gaunt's other two colours in the game, and a carried player in armour or with a cape.
