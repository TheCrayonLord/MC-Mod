# The kraken's look

**A proposal, waiting for Levi's approval.** On 2027-01-02 Levi asked for two changes: the tentacles must come out of
its arm end and not its side, and it gets a beak. Both are in these pictures, and the whole body was made again for
them. Nobody has approved it yet.

Each tentacle is a thick, tapering arm that stands 4 to 5 blocks out of the water. Its back is dark red, ridged and
wet, with barnacles near the waterline. Its underside is pale, with two rows of suckers, and its tip is curled. When
it grips, it arches over and lays its end on the near side of the boat. Under water it goes on, without a gap, down to
the crown of the body.

The body is a dark squid, about 14 blocks from its beak to the end of its mantle. Its eight arms have pale suckers on
the side of the mouth. In the middle of them is a fleshy ring with **a dark beak of two hooked halves**, which opens as
a swimmer is dragged near and snaps at every bite. Two small eyes without lids sit far apart on its head. They were not
asked for, and are easily left out.

It swims past below its prey, mantle first and arms trailing. Then it turns and comes back, and lies with its crown right
below them, its arms spread and its mantle hanging away to one side. Only then do the tentacles rise, up out of the middle
of the crown. For a diver who is deeper than that it lies above them, with its crown down.

From above the water it is a shadow: a blunt, dark shape about 22 blocks long, with its arms behind it while it swims and
spread out once it has come. The beak cannot be seen from there.

Nothing of it pops up or vanishes. The shadow and the body fade in over a second and a half, and fade out as long. The
tentacles grow out of the crown and go back into it, and fade in and out in about a third of a second.

**Once all its tentacles are cut** it lies there for 20 seconds with its arms fallen apart and its beak wide open. That is
the time to strike it. At each blow the two halves of the beak jerk back and nearly shut, for a third of a second.
**When it dies** it starts up, draws its arms together, rolls over and goes down with its arms trailing, and fades. That
takes four and a half seconds. Its beak, ink and tendons float up at the surface above it.

**The warding float** is a small lantern under a bent frame, hung at the stern of the boat. Its light is bright while it is
new, duller once a third of it is used, and nearly out in the last third. That is the only sign of how much is left.

Like the rest, all of this is a proposal. The pictures of the float, the beak and the ink as items are placeholders.

To change it, edit `tools/make_kraken_assets.py` and run it, then `python3 tools/render_creature.py kraken`. The first
script writes the files that the game loads, and the second draws the pictures below. The float has a script of its own,
`tools/make_warding_float_assets.py`. The written files are ordinary
GeckoLib files and pictures. All can be edited by hand, but running the script again overwrites what was changed by
hand.

## What you see is not all that you can hit

**While a tentacle grips, the half of it that hangs over the boat cannot be hit.** A blow has to land on the part that
stands in the water. Its hitbox is 1.8 blocks wide and 4 high, and can be struck from up to 1 block outside that.
The end of the tentacle lies about 2.8 blocks outside the hitbox, nearer to the player than the part that counts.

**With a swimmer** the tentacle comes up from the crown beside them, bends over at the height of their waist, and winds
once round them. It gets shorter as they are dragged in. All of it from the crown up to where it bends over can be hit,
from any side. The coil round the swimmer cannot. The hitbox is 1.8 blocks wide and goes from the beak to the swimmer's
waist, and never less than 3 blocks. It can be struck from up to half a block outside that, and no more, so that a friend
who aims past the swimmer hits the tentacle and one who aims at the swimmer does not. `TentacleShapeTest` checks that
whatever is drawn farther than 0.8 blocks from the swimmer lies within that, while it sways.

**Of the body only the beak can be hit**, and only once the tentacles have begun to rise. The box for that is 2.6 blocks
wide and goes from 0.6 blocks behind the ring of the mouth to 1.8 in front of it. `KrakenAssetsTest` checks that the beak,
open or shut, is never more than 0.3 blocks outside it. While it flinches it may be.

`KrakenAssetsTest` checks how far what is above the water stands out from its hitbox, in blocks at most:

| While it | To the sides and back | Towards the boat | Above |
| --- | --- | --- | --- |
| rises | 0.45 | 2.3 | 2.5 |
| sways | 0.45 | 1.7 | 1.4 |
| grips, its standing part | 0.45 | 0.45 | 0.5 |
| grips, the rest of it | not limited | 2.8 at the usual distance, and none of that can be hit | not limited |
| sinks | 0.45 | 1.9 | 0 |
| thrashes once cut | 0.9 | 3.2 | 3 |

The test also checks that it lies on a boat that is 2 to 6 blocks away. Beyond about 8 blocks it is too short. That
can only happen if the reach is set higher than its usual 6.

## How the shadow is seen

A dark body drawn where the kraken really is, 8 blocks down, **can hardly be seen from a boat**, even at noon. Almost
no light gets that deep, so the water there is as dark as the body. What could be seen of it is mostly under the boat.

So for anyone above the water, the shadow is laid on the surface right above the kraken, at its full size. It is cut
out where boats are, or it would lie over their floors. The setting for its depth does not change how it looks from
above. Anyone under water sees the body itself, at its true depth.

The darker squares on the water near the horizon are not the kraken's. They are there before it comes as well, at the
same places (`in-game-no-kraken.jpg`), and elsewhere each time the game is started. So the game's own drawing of the sea
makes them, at least in this client.

## Its sounds

Recordings that Levi picked: a deep rumble as the warning begins, water breaking as a tentacle rises, a wet blow when one
is struck or cut (one of seven, at random), and wood breaking as the boat does (one of five). Each has a subtitle. All are
CC0, and [the credits](../../../CREDITS.md) say where each comes from. Nobody has heard them in the game yet.

The rumble is 8 seconds long and is played once, so it lasts about as long as the warning.

## Drawn from the game's files

`tools/render_creature.py` draws these from the same model, animation and texture files that the game loads. They are
not screenshots. The blocky figure is as tall as the game draws a player. In the boat it stands through the floor, so
that as much of it shows as of someone seated. The script makes them no wider than 1600 pixels and with 256 colours,
so they take up little room.

| Picture | Shows |
| --- | --- |
| `views-tentacle.png` | A tentacle from the front, the side, the back and three-quarter |
| `close.png` | The suckers, and the back at the waterline |
| `pose-rise.png`, `pose-sway.png` | Coming up, and swaying over the boat |
| `pose-grip.png` | Gripping the boat |
| `pose-cut.png` | Thrashing and going down once it is cut |
| `pose-sink.png` | Letting go and sinking when the encounter ends |
| `ring.png` | Four of them round a boat |
| `body.png` | The body swimming, and come for a swimmer: from the side, from above and from below |
| `beak.png` | The beak in the middle of its crown, closed and open. The tentacles are left out |
| `exposed.png` | The body while it still has tentacles, and exposed once they are cut. The tentacles are left out |
| `throe.png` | Dying, at six moments |
| `warding-float.png` | The float, new, a third used and nearly used up |
| `shadow.png` | The shadow as it is laid on the water, while it swims and once it has come |

## Taken in the game

These are from Minecraft 26.4.1, from a client with no graphics card, drawing in software, on a deep ocean. The kraken
was sent by `/eldritch kraken rise`. They were made smaller afterwards, to at most 1600 pixels wide. In those from outside the boat, the camera was moved farther back than usual. The
day is noon and the night is midnight, at the default brightness.

| Picture | Shows |
| --- | --- |
| `in-game-stirring.jpg` | The shadow all round the slowed boat, seen by its rider |
| `in-game-stirring-above.jpg` | A little later, from above |
| `in-game-stirring-night.jpg` | The shadow seen by the rider at night |
| `in-game-risen.jpg`, `in-game-risen-night.jpg` | The tentacles risen round the boat |
| `in-game-risen-rider.jpg` | The same, as the rider sees it |
| `in-game-gripped.jpg`, `in-game-gripped-night.jpg` | Gripping the boat |
| `in-game-cut.jpg` | One of them cut and thrashing while the others hold on |
| `in-game-crush.jpg` | The boat is crushed and the tentacles let go and go back down |
| `in-game-body-swimming.jpg` | The body passing under the boat, seen under water |
| `in-game-rising.jpg` | The tentacles growing out of the crown, under the boat |
| `in-game-body-side.jpg`, `in-game-body-below.jpg`, `in-game-body-above.jpg` | The body below the boat with the tentacles up, from the side, from below, and from just under the surface |
| `in-game-crown.jpg`, `in-game-under-water-gripped.jpg` | Where the four join the crown, and on their way up to the boat that they grip |
| `in-game-swimmer-dragged.jpg` | A swimmer as the tentacle rises, takes hold and drags them to the crown |
| `in-game-beak.jpg` | The same swimmer at the open beak, from four sides |
| `in-game-swimmer-view.jpg` | What the swimmer sees: looking down during the warning, twice; the beak on the way down; and three looks at the beak |
| `in-game-swimmer-free.jpg` | Cutting the tentacle at the beak, free, and swimming up as the body sinks away |
| `in-game-eaten.jpg` | Eaten, with the game's message |
| `in-game-diver.jpg` | A diver taken from the sea bed, and dragged up to the beak |
| `in-game-swimmer-jumped.jpg` | One who jumped out of a gripped boat, dragged down between the other tentacles |
| `in-game-float.jpg` | The float on a boat, new, a third used and nearly used up: by day, from behind, and at night |
| `in-game-exposed.jpg` | The beak of an exposed kraken, as a diver from the boat sees it on the way down and beside it |
| `in-game-strike.jpg` | A player who strikes that beak: from behind, and two blows as they see them |
| `in-game-throe.jpg` | The kraken dying, from just after the last blow, each picture a third of a second after the one before |
| `in-game-drops.jpg` | What it leaves, at the surface: from above and from under it |
| `in-game-fading.jpg` | Fading in and out: two rows from above the water, and two from under it |
| `in-game-no-kraken.jpg` | Two views with no kraken, and the same with its shadow of an earlier build: the dark squares are in both |

The pictures from under water are with night vision, and most of those of swimmers were taken with much more health than
a player has, so that there was time to look.

What was seen in this client:

- **The boat**, from the first rumble until it broke, and its rider put in the water with full health.
- **A swimmer who did nothing** was dragged from the surface to the beak and bitten every second. With 20 health they
  died, the message was `... was eaten by the kraken`, and the five diamonds and the sword that they carried floated
  above the place.
- **A swimmer with an iron sword** cut the tentacle with five blows that landed, and was bitten twice in that time. They
  had 10 health left. A sixth blow, the first, had missed, as the view was still being turned.
- **A diver on the sea bed**, 24 blocks down, was taken from there and dragged up to the beak.
- **One who jumped** out of a gripped boat was taken at once and dragged to the beak. One who only got up and stood on the
  boat was not taken, as they were not in the water, and fell in when it broke.

- **A warding float** was hung from inside the boat with the use key. In 5 seconds without it the time until the kraken
  comes ran from 20 to 15 seconds. In 15 seconds of rowing with it, it stayed at 15, and nothing came. Beside the boat the
  time of a swimmer stood still as well, and it ran on once they had swum 10 blocks away. When the float was used up it was
  gone. To see its steps, the time used was set by the test and not waited for.
- **A kraken that had hold of a boat** was cut free of it and lay exposed. The rider got out and dived to its beak in 4
  seconds. Their Sharpness V netherite sword took 11 of its 350 health at each blow, as `/eldritch kraken health` showed.
  They got in 18 blows, and then it sank away with about 152 left. They were not bitten.
- **A kraken killed**, in the same way, but with a Sharpness 32 sword, which no player can make: one alone is meant to fall
  short otherwise. Its health went down from 350 by 24 at a time, and the fifteenth blow killed it. The advancement came up,
  and the status said that no kraken comes for 5 more days. Its beak, 3 ink and 5 tendons floated at the surface, and the
  player picked up such things in the run before. To take the pictures the boat was removed, as some of them come to lie
  in it otherwise.
- In both of these fights the four tentacles were cut by a command, and not by hand. The kraken had 350 health then and lay
  exposed for 15 seconds. It has 430 now, and 20 seconds.
- **With those new numbers, and a Sharpness 255 sword from a command,** all four tentacles were cut by hand from the boat, with
  one blow each. The boat had to be turned for those behind. The dive to the beak took 5 seconds, and four blows killed it.
- **Clicking as fast as it goes** with a Sharpness V sword took only 69 of its 430 health in all the time it lay there.

The client did not crash.

Not verified: how smoothly it all looks at full speed, as the pictures are stills; a real player who fights for their life with it; a second player who watches or who
strikes from a boat, in a real client; its sounds, which this client could not play; and any real graphics card.
