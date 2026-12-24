# Code Guide
*By Crystelle Villanueva*

All code is in `src/BaristaGame.java`, using only the Java standard library.

| Part | Role |
|---|---|
| `C`, `Screen` | Colors, frame drawing, input |
| `Canvas`, `Particles` | Character canvas, transitions, bursts |
| `Art` | ASCII art and everyday cutscenes |
| `Story` | Choices, ending rules, ending cutscenes |
| Enums, `Customer`, `Profile` | Game data |
| `SaveData` | Profile storage |
| `Game` | Menus and the day loop |

## Extending
- New drink: add a line to the `Drink` enum.
- New story choice: add a day to `Story.chapter`, returning money and reputation changes.
- New ending: add to `Story.End`, then update `judge`, `keepsShop` (it depends on enum order), `cutscene` and the "of 8" text.
