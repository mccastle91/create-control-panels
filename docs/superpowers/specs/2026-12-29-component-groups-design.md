# Component groups: design

The nine groups and "titles only" were approved in conversation on 2026-12-29. Items marked **(call)** are Claude's, for the user to correct.

## Why

The user passed on a request for groups in the designer's part list. It holds 44 parts in one run, mostly in the order they were added, so related parts sit far apart (Toggle near the top, Rocker well below it).

## Goals

- The part list shows nine groups, each under a title saying what kind of part it holds.
- Every part of the mod is in exactly one group, and no part can go missing from the list.

Not goals: a description under the title (the user turned it down), folding groups, new parts, new names, letting add-ons pick a group.

It has failed if a part is harder to find than before, or a click lands on another part than the one under the pointer.

## The groups

In this order, and the parts in this order within them:

| Title | Parts |
|---|---|
| Buttons | Push Button, Large Button, Latching Button, Large Latching Button, Start-Stop Buttons, Emergency Stop |
| Switches | Toggle, Momentary Toggle, Rocker, Selector, Guarded, Key, Knife, Pull Handle, T-Handle, Bar-Handle |
| Dials | Knob, Rotary Switch, Handwheel, Thumbwheel |
| Levers & Sliders | Analog Lever, T-Handle Lever, Bar-Handle Lever, Horizontal, Vertical, T-Handle and Bar-Handle Slider |
| Lamps | Indicator Lamp, Large Lamp, Rotating Beacon |
| Meters | Needle Gauge, Horizontal and Vertical Bar Meter, Nixie Readout, Segmented Display |
| Text Displays | Nixie Strip, Segmented Readout, Display Board |
| Labels | Label, Placard |
| Contraptions | Floor Button, Floor Readout, Floor Gauge, Actor Switch |

Parts from other mods come last, under **Add-ons**, in the order they were registered. The title shows only when there are any. A part of the mod that nobody gave a group would land there too, rather than vanish; a test keeps that from happening.

## What the player sees

```
 [ Search...           ]
 Buttons
 [ Button  ][Big Button]
 [Latch Btn][ Big Latch]
 [Start/Stop][ E-Stop  ]

 Switches
 [ Toggle  ][Spring Sw.]
```

- The title is one line of text at the left, in the casing's accent colour, like "Materials" on a blueprint **(call)**. It scrolls with the list and does nothing when clicked.
- A group with an odd number of parts leaves its last place empty; the next group starts on a new row.
- **Search** finds parts by name as today, and shows only the titles that have a part left. Typing a title, or a whole word of one ("text displays", "dials"), shows that whole group as well **(call)**. Only whole words of three letters or more count, so "lever" still finds the levers alone, not the sliders beside them. If nothing matches at all, the start of a title or of a word in it is enough ("text d", "contraption"), so a group doesn't vanish while its title is being typed.
- The list gets about a quarter longer to scroll.

Clicking, dragging, tooltips, costs, saved consoles, blueprints and computers stay as they are.

## Approaches

1. **A table of groups in the designer's code (picked, call).** One small file lists the groups and their parts. The order is easy to read and change, and nothing outside the designer is touched. Someone who adds a part has to add it there; a test fails if they forget.
2. **A group on every part's registration.** The part carries its own group, but all 44 registrations change, the order within a group still depends on the order of registration, and it becomes part of what add-ons see.
3. **Worked out from the kind of part.** No table, but wrong for some: in code the Emergency Stop is a switch and the Momentary Toggle a button, the opposite of the approved groups.

Add-ons choosing a group can be added later on top of the first.

## Words

English titles as in the table, and "Add-ons". French, by Claude, for the contributor to review: Boutons, Interrupteurs, Commandes rotatives, Leviers et curseurs, Voyants, Indicateurs, Afficheurs de texte, Étiquettes, Contraptions, Extensions.

## Checking

Unit tests cover the groups, the layout, what is under the pointer and the search. How it looks, in each casing's colour and in French, is the user's to check in-game on 1.21.1 and 1.20.1.
