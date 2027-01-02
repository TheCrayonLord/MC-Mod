# The kraken's look

**A proposal, waiting for Levi's approval.** Levi was shown its body while that still looked like a fish, and it has been drawn again since. On 2027-01-02 Levi asked for two more changes: the tentacles must come out of its arm end and not its side, and it gets a beak. **Neither is built yet**, so these pictures will be made again. Only its arms are ever seen, and below them a shadow.

Each tentacle is a thick, tapering arm that stands 4 to 5 blocks out of the water. Its back is dark red, ridged and
wet, with barnacles near the waterline. Its underside is pale, with two rows of suckers, and its tip is curled. When
it grips, it arches over and lays its end on the near side of the boat.

The shadow is a dark shape about 27 blocks long and 9 wide, blunt in front, with arms trailing behind. It has no face.
Whoever is under water sees the solid body, with fourteen arms that spread to all sides. The tentacles come out of it: it
passes under its prey first, and is back below it by the time they rise. If the warning, 8 seconds by
default, is set to much less than 5, it comes back too late for that.

Nothing of it pops up or vanishes. The shadow and the body fade in over a second and a half, and fade out as long. The
tentacles fade in and out in about a third of a second, and go under the surface before they are seen to fade.

To change it, edit `tools/make_kraken_assets.py` and run it, then `python3 tools/render_creature.py kraken`. The first
script writes the files that the game loads, and the second draws the pictures below. The written files are ordinary
GeckoLib files and pictures. All can be edited by hand, but running the script again overwrites what was changed by
hand.

## What you see is not all that you can hit

**While a tentacle grips, the half of it that hangs over the boat cannot be hit.** A blow has to land on the part that
stands in the water. Its hitbox is 1.8 blocks wide and 4 high, and can be struck from up to 1 block outside that.
The end of the tentacle lies about 2.8 blocks outside the hitbox, nearer to the player than the part that counts.

**With a swimmer** the tentacle goes down beside them, and is drawn out the longer. It only comes where the water is
clear down to there, and never stands in rock. Its trunk runs up to the surface, it bends over there, and its end comes
down to the swimmer. The trunk can be hit from beside their feet up to the surface, so someone in a boat can strike it.
Three parts cannot be hit: what runs on below the swimmer's feet to the body, the bend, which stands a block or two out
of the water, and what comes down from there to the swimmer.

One that takes somebody who jumped out of a boat can go down past the body, which stays below the boat. Then there is
nothing below for it to come from, and it ends beside the swimmer's feet.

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
above. Anyone under water sees a solid black shape at its true depth instead.

The darker squares on the water near the horizon are not the kraken's. They are there before it comes as well, at the
same places (`in-game-no-kraken.png`), and elsewhere each time the game is started. So the game's own drawing of the sea
makes them, at least in this client.

## Its sounds

Recordings that Levi picked: a deep rumble as the warning begins, water breaking as a tentacle rises, a wet blow when one
is struck or cut (one of seven, at random), and wood breaking as the boat does (one of five). Each has a subtitle. All are
CC0, and [the credits](../../../CREDITS.md) say where each comes from. Nobody has heard them in the game yet.

The rumble is 8 seconds long and is played once, so it lasts about as long as the warning.

## Drawn from the game's files

`tools/render_creature.py` draws these from the same model, animation and texture files that the game loads. They are
not screenshots. The blocky figure is as tall as the game draws a player. In the boat it stands through the floor, so
that as much of it shows as of someone seated.

| Picture | Shows |
| --- | --- |
| `views-tentacle.png` | A tentacle from the front, the side, the back and three-quarter |
| `close.png` | The suckers, and the back at the waterline |
| `pose-rise.png`, `pose-sway.png` | Coming up, and swaying over the boat |
| `pose-grip.png` | Gripping the boat |
| `pose-cut.png` | Thrashing and going down once it is cut |
| `pose-sink.png` | Letting go and sinking when the encounter ends |
| `ring.png` | Four of them round a boat |
| `shadow.png` | The shadow as it is laid on the water, and the solid shape that is seen under water |

## Taken in the game

These are from Minecraft 26.4.1, from a client with no graphics card, drawing in software, on a deep ocean. The kraken
was sent by `/eldritch kraken rise`. In those from outside the boat, the camera was moved farther back than usual. The
day is noon and the night is midnight, at the default brightness.

| Picture | Shows |
| --- | --- |
| `in-game-stirring.png` | The shadow all round the slowed boat, seen by its rider |
| `in-game-stirring-above.png` | A little later, from above |
| `in-game-stirring-night.png` | The shadow seen by the rider at night |
| `in-game-risen.png`, `in-game-risen-night.png` | The tentacles risen round the boat |
| `in-game-risen-rider.png` | The same, as the rider sees it |
| `in-game-gripped.png`, `in-game-gripped-night.png` | Gripping the boat |
| `in-game-cut.png` | One of them cut and thrashing while the others hold on |
| `in-game-under-water.png`, `in-game-under-water-below.png` | The body seen under water, from the side and from below, with night vision |
| `in-game-under-water-risen.png`, `in-game-under-water-risen-below.png` | The same once the tentacles are up |
| `in-game-crush.png` | The boat is crushed and the tentacles let go, over about three quarters of a second |
| `in-game-fading.png` | Fading in and out: two rows from above the water, and two from under it |
| `in-game-swimmer-warned.png` | The shadow under a swimmer, with night vision |
| `in-game-swimmer-held.png` | A swimmer held 12 blocks down |
| `in-game-swimmer-jumped.png` | One who jumped out of a boat, held below the body |
| `in-game-swimmer-view.png` | As the swimmer sees it: pulled down, held, looking down, cutting it, and free as it goes |
| `in-game-no-kraken.png` | Two views with no kraken, and the same with its shadow: the dark squares are in both |

In this client the boat went 4.5 blocks a second before the kraken came, 1.8 while it stirred and 0 once the tentacles
were up. After all of them were cut it went 4.5 again. The client did not crash.

A swimmer was pulled down by exactly the same 0.25 blocks every tick, and then kept still. Holding the jump key or
swimming aside did not move the view at all. Three blows with an iron sword from where they were held freed them, and
they swam up at once. One who did nothing was let go after 15 seconds with 6 of 300 ticks of air left, 12 blocks down.
So they begin to drown on the way up.
Whoever runs out of air sooner is let go at once. That is tested, but was not watched in this client.

The fading was seen from under water with the "improved transparency" video setting on as well, which draws water in
another way. There, the water surface is not drawn behind a body that is half faded, so plain blue shows through it. With
the setting off, the surface shows through it as it should.

Not verified: how smoothly it all looks at full speed, as the pictures are stills; a second player who watches or who
strikes from a boat, in a real client; its sounds, which this client could not play; and any real graphics card.
