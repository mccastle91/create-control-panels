# Pistol-Grip Switch: design

Approved in conversation on 2026-12-29. Items marked **(call)** are Claude's, for the user to correct.

## Why

A player asked for the turning handles on a nuclear control room's desk (a screenshot of plates with a name strip, two lamps and a black handle). The user wants the handle as a part of its own; labels and lamps are placed beside it with the parts that exist.

## What it is

- An on/off switch: a click turns the handle, it stays there, and it sends 0 or 15. Invert, a name, a dye, cables and computers work as on the Toggle Switch.
- The handle points down when off and to the right when on, as in the screenshot.
- 4 × 4 px, 2.5 px high **(call)**: the Selector Switch's iron plate and collar in the casing's trim metal, and on a short stem a slim grip that narrows towards its end. The handle starts black **(call)**. The first version had a black collar, a screw in each corner and a thicker, flared grip; after seeing it in-game the user asked for this one.
- Costs one lever, like the other plain switches **(call)**.
- "Pistol Grip" on its tile, "Pistol-Grip Switch" elsewhere **(call)**, id `pistol_grip`. In the group Switches, after the Selector Switch.

Not goals: a label, lamps, a third position, springing back.

## Approaches

1. **`SwitchElement` in another body (picked, call).** As the Selector Switch and five others: only the drawing is new, and everything that knows switches knows this one.
2. **A look to choose on the Selector Switch.** No new entry in the list, but harder to find, and the footprint would have to change with the look.
3. **The whole plate as one part, with name strip and lamps.** Proposed first; the user chose separate parts.

## Checking

Unit tests: it switches, is saved, fits the face, costs something and has a group. The look is the user's to check in-game.
