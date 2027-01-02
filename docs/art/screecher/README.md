# The screecher's look

Levi chose all three colours on 2027-01-01, a different one for each area. Which one it has goes by the land where it
appears: `grave-pale` where it is cold, `ash-black` where it is dark, and `bone-grey` elsewhere.

**Waiting for approval of the details:** the three colours as they are on the body, and the movements made on
2027-01-02: stooping, crawling, climbing, its longer steps when it walks, and how it turns its head to the player.

To change them, edit `tools/make_screecher_assets.py` and run it, then `tools/render_screecher.py`.

## Drawn from the game's files

`tools/render_screecher.py` draws these from the same model, animation and texture files that the game loads.

| Picture | Shows |
| --- | --- |
| `views-bone-grey.png`, `views-grave-pale.png`, `views-ash-black.png` | Front, side and three-quarter views. The figure is as tall as a player. |
| `variants.png` | The three colours side by side |
| `head.png` | The head at rest and screeching |
| `pose-screech.png`, `pose-attack.png`, `pose-run.png`, `pose-walk-flee.png` | Moments of the animations |
| `pose-stoop.png`, `pose-crawl.png` | Bent low. The frames are one block wide and as high as the gap: two blocks, and one. |
| `pose-climb.png` | On a wall |
| `pose-look.png` | Its head turned to a player, to the other side as far as it goes, and up |
| `night.png` | Running, in the dark |

## Taken in the game

All are screenshots of Minecraft 26.4.1, from a client with no graphics card, drawing in software. Those at night have
night vision, except `in-game-dark.png`.

| Picture | Shows |
| --- | --- |
| `in-game-walk.jpg` | Walking past the player, who stands to its left, with its head turned to them. The test moved it. |
| `in-game-look.jpg` | Standing, with its head turned and bent down to the player |
| `in-game-run.jpg` | Hunting over open ground |
| `in-game-stoop.jpg`, `in-game-crawl.jpg` | Hunting through a passage two blocks high, and one. The near wall is of blocks that cannot be seen. |
| `in-game-climb.jpg` | Hunting a player on top of a pillar |
| `in-game-colours.jpg` | One of each colour |
| `in-game-head-hit.jpg` | A blow at its head, with the crosshair off its body, before and after |
| `in-game.png`, `in-game-screech.png`, `in-game-dark.png` | From 2027-01-01, before it turned its head |
| `phantom-in-game.png` | A hallucination 21 blocks away that only this client has, with none on the server. Zoomed in. |

Not verified on a client: sound (that machine has no sound device), how smoothly the movements run into each other, and
any real graphics card.
