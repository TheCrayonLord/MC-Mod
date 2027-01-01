# The kraken's look

**A proposal, waiting for Levi's approval.** Only its arms are ever seen, and below them a shadow.

Each tentacle is a thick, tapering arm that stands 4 to 5 blocks out of the water. Its back is dark red, ridged and
wet, with barnacles near the waterline. Its underside is pale, with two rows of suckers, and its tip is curled. When
it grips, it arches over and lays its end on the near side of the boat.

The shadow is a dark shape about 24 blocks long and 9 wide, with arms trailing behind. It has no face.

To change it, edit `tools/make_kraken_assets.py` and run it, then `python3 tools/render_creature.py kraken`. The first
script writes the files that the game loads, and the second draws the pictures below. The written files are ordinary
GeckoLib files and pictures. All can be edited by hand, but running the script again overwrites what was changed by
hand.

## What you see is not all that you can hit

**While a tentacle grips, the half of it that hangs over the boat cannot be hit.** A blow has to land on the part that
stands in the water. Its hitbox is 1.8 blocks wide and 4 high, and can be struck from up to 1 block outside that.
The end of the tentacle lies about 2.8 blocks outside the hitbox, nearer to the player than the part that counts.

**With a swimmer it is the other way about.** The tentacle that holds one goes down with them, and is drawn beside them
far under the surface. What can be hit reaches from there up to the surface, higher than what is drawn, so that someone
who looks down at it from a boat can strike it.

`KrakenAssetsTest` checks how far what is above the water stands out from its hitbox, in blocks at most:

| While it | To the sides and back | Towards the boat | Above |
| --- | --- | --- | --- |
| rises | 0.45 | 2.3 | 2.5 |
| sways | 0.45 | 1.7 | 1.4 |
| grips, its standing part | 0.45 | 0.45 | 0.5 |
| grips, the rest of it | not limited: it has to reach the boat | | |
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

## Its sounds

Four placeholders made by `tools/make_placeholder_sounds.py`: a rumble while the boat is slowed, water breaking as the
tentacles rise, a wet blow when one is struck or cut, and wood splintering as the boat breaks. Each has a subtitle.
Nobody has listened to them yet.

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
| `in-game-stirring-above.png` | The same from above |
| `in-game-stirring-night.png` | The shadow seen by the rider at night |
| `in-game-risen.png`, `in-game-risen-night.png` | The tentacles risen round the boat |
| `in-game-risen-rider.png` | The same, as the rider sees it |
| `in-game-gripped.png`, `in-game-gripped-night.png` | Gripping the boat |
| `in-game-cut.png` | One of them cut and thrashing while the others hold on |
| `in-game-under-water.png` | The shadow seen from under water, with night vision |

In this client the boat went 4.5 blocks a second before the kraken came, 1.8 while it stirred and 0 once the tentacles
were up. After all of them were cut it went 4.5 again. The client did not crash.

The shadow was seen with the "improved transparency" video setting on as well, which draws water in another way.

Not verified: how smoothly it all moves, as the pictures are stills; its sounds, which this client could not play; and
any real graphics card.
