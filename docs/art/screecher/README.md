# The screecher's look

**In use: `bone-grey`.** Levi chose all three colours on 2027-01-01, a different one for each area. That is not built yet. The others are `grave-pale` and `ash-black`. To change it, set `VARIANT` in
`tools/make_screecher_assets.py` and run that script, then `tools/render_screecher.py`.

## Drawn from the game's files

`tools/render_screecher.py` draws these from the same model, animation and texture files that the game loads.

| Picture | Shows |
| --- | --- |
| `views-bone-grey.png`, `views-grave-pale.png`, `views-ash-black.png` | Front, side and three-quarter views. The figure is as tall as a player. |
| `variants.png` | The three textures side by side |
| `head.png` | The head at rest and screeching |
| `pose-screech.png`, `pose-attack.png`, `pose-run.png`, `pose-walk-flee.png` | Moments of the animations |
| `night.png` | Running, in the dark |

`textures/` holds the texture of each version.

## Taken in the game

`in-game.png` and `in-game-screech.png` are screenshots of Minecraft 26.4.1 at night with night vision, and
`in-game-dark.png` is without it. They come from a client with no graphics card, drawing in software.

`phantom-in-game.png` is a hallucination: a screecher 21 blocks away that only this client has, with none on the
server. The view is zoomed in and has night vision.

`in-game-doorway.jpg`, `in-game-doorway-inside.jpg` and `in-game-climbing.jpg` show it going through a doorway two blocks
high and up a wall. Its body bends low for the doorway, but the figure is still drawn upright and so goes through the
roof: the movements for stooping, crawling and climbing are not made yet.

Seen in the game: `idle`, `screech`, `attack`, `run` and `flee`.
Not verified on a client: `walk`, sound (that machine has no sound device), how smoothly the movements run
into each other, and any real graphics card.
