# Shared console blocks: design

2026-12-24, branch `corner-consoles`. Decisions marked **(author)** are the user's; **(Claude)** marks calls made for them, open to correction. Approved by the author on 2026-12-24; nothing is built yet.

## Intent

Two half consoles can stand in one block. Half corners can't share a block with anything, which the author finds incomplete: "corners can't occupy the same block as a half slab or as another half corner block". Any half pieces that fit together should share a block, up to four of them **(author)**, without bloating the block logic **(author)**.

Success: a player fills whatever part of the block is free with whichever half piece fits, and each piece goes on behaving like a console of its own.

Goals:
- Half consoles and half corners share a block in any mix that fits, one to four pieces.
- One mechanism for all of it, replacing today's special case for a second half console.
- Fewer block states than now, not more.

Not goals:
- Whole consoles, whole corners and cabinets sharing a block.
- Regular and copycat pieces in one block (not possible for double halves today either) **(Claude, told to the author)**.
- Pieces on different surfaces (floor and ceiling) in one block: at steep angles they would run into each other **(Claude)**.
- Cables, wires and the add-on API seeing more than the block's first console: unchanged from double halves **(Claude, told to the author)**.
- New blocks, items or recipes.

Anti-goals:
- Anything that changes or loses consoles already placed in released worlds.
- A placement that gives a player something they didn't aim at.

## What fits

Seen from above, a block is four 8 x 8 px quarters. Every half piece covers whole quarters, checked against `CornerGeometry` for both kinds, all sizes, floor and ceiling:

| Piece | Quarters |
|---|---|
| Short corner | 1 |
| Half console | 2, side by side |
| Offset corner | 2, side by side |
| Long corner | 3 |

Pieces share a block when no quarter is used twice. The mixes that fill it:

```
long + short     half + half      half + 2 short     4 short
  L L              A A              A A                1 2
  L S              B B              1 2                3 4
```

An offset corner can stand in for a half console in any of these. Partly filled blocks are fine. On a wall only half consoles exist, so two is the most: top and bottom.

## Approaches

1. **Any two pieces per block.** Covers 208 pairs with less work, but leaves gaps that only a third piece can fill. Claude's recommendation.
2. **Up to four pieces per block.** No gaps; everything that says "the second console" handles a list. **Picked (author).**
3. **A block or state per combination.** Ruled out: it multiplies block states, the mod's largest memory cost.

## What the player sees

**Placing.** Click the surface the pieces stand on, in a free quarter. The new piece always covers the quarter clicked. **(Claude)**

1. First choice: exactly what the item would do in an empty block, from the same aim and standing place.
2. If that doesn't fit, a half corner tries its other sizes, facing the same way, largest first.
3. If none fits, it tries the other facings: a quarter turn clockwise, a quarter turn the other way, then a half turn; at each, sizes largest first. A half console tries the facings along the free half, the one nearest to where the player looks first.
4. If nothing covers the quarter clicked without touching a taken one, nothing is placed.

A corner item with parts or paint never changes size, and stays on the floor or ceiling it was designed for. For two half consoles, all this gives the same result as today.

**Taking and breaking.** Sneak-wrench takes the piece aimed at and leaves the rest. Breaking the block drops every piece as its own item with its design. Pick-block copies the piece aimed at.

**Using.** Clicking, dragging, the wrench's angle step, casings, dyes, copycat blocks, blueprints, Reset Console and the designer all act on the piece aimed at. A point in an empty quarter (a handle leaning over it, say) belongs to the nearest piece.

**Joining.** Each piece joins its neighbours in other blocks on its own, as now. Pieces inside one block don't join each other: a half piece's joining edges always lie on the block's border.

**Computers.** Every piece in the block is in the group. A console table carries `slot` = 2, 3 or 4 for pieces other than slot 1, replacing `second`, which was never released. A table without `slot` means the block's first console.

**Schematics and contraptions.** The Schematicannon asks for each piece's own item. Rotated and mirrored copies keep the arrangement. On a contraption every piece works.

## How it is built

### Block entity: a list instead of a twin

- The block entity in the world is the **first piece**, and the world's block state is that piece's state. It owns a list of up to three more `PanelBlockEntity` pieces, which are not in the world themselves, as `twin()` is today.
- Each extra piece has **its own complete block state** (block, facing, half or size, joins). Today's is worked out from the first, which only works for the opposite half. `twinState`, `SameWay` and `Twin` go away.
- Each piece has a **slot**, 1 to 4: the lowest one free when it was placed. It keeps it for as long as it stands there. Edits, the designer and computers name a piece by slot. Parts are still found by id, unique across the whole block.
- `consoles()` returns the first piece and then the others by slot; on an extra piece it returns only itself, as now. Code that loops over it keeps working.
- Extra pieces are saved in a `Pieces` list, each with its slot, block state and usual console data. A console alone in its block saves exactly as before, apart from its slot when that isn't 1.

### When the first piece is taken

The lowest remaining slot becomes the first piece. Its block may differ (a half corner taking over from a half console), and then the game removes the old block entity and makes a new one. So one path covers every case: save the remaining pieces, set the new block state, load the pieces into whatever block entity is there now. Computer-driven signals end, as they do today.

### Quarters

One helper gives a state's quarters as a four-bit mask in world directions, read through `ConsoleOrientation` from the half's span or the corner's plan. On a wall the quarters lie in the wall's plane. Placement, aiming and the "does it fit" check all use it; nothing else works out footprints.

### Block states

Half pieces and corners store joins they can never have: `joins` always refuses them diagonals, and a half console any join at its front or back.

| Block | Properties | States each |
|---|---|---|
| Half console (2) | face, facing, half, connect w/e, `mirrored` | 192 |
| Half corner (4) | face, facing, size, connect n/s/w/e, `mirrored` | 1,536 |
| Whole corner (4) | face, facing, connect n/s/w/e | 192 |
| Whole consoles, cabinets | unchanged | 3,072 / 6,144 |

- The mod goes from **116,736** states to **38,016**. At the 2.1 KB per state measured on 1.21.1 without memory mods, that is about 160 MB less.
- `double` goes: the block entity knows its pieces.
- `mirrored` is new. A schematic turns or mirrors only the world's block state, never the data beside it. From the first piece's facing alone, a mirror image can't be told from a rotation, so `mirror()` flips this flag. The block entity saves the first piece's facing and flag with the pieces; when they differ on loading, it turns or mirrors the other pieces to match. The same happens when the first piece's state is turned while the block stands (`setBlockState`), as the twin follows it today. Nothing else reads the flag.
- Reading a join a block doesn't have gives false, through one helper that the mesh, paint, cabinet and preview code share.

**Old worlds.** Half consoles were released in 0.3.1 with the joins being dropped. The game ignores saved properties a block no longer has and uses the default for ones missing: tested on 1.21.1, both ways the game reads states, no errors. 1.20.1 still needs the same test, as the first step of the build.

**Test worlds.** Double halves were never released, so their format is not converted **(Claude)**: in worlds made with development builds, the second console of each double block disappears when loaded.

### Placing

- `addTwin` becomes `addPiece`, still called from the half console's item so the clicked block has its click first. Half corners get the same item class.
- Adding a piece doesn't change the world's block state, so the loader no longer posts its place event by itself. `addPiece` posts it (`onBlockPlace`, present on both loaders) before changing anything, and stops if a land-claim mod refuses.

### Joining

`joins`, `joinedConsoles` and `toggleEdge` decide between the ordinary rule and the corner rule by looking at the neighbouring block's state. In a mixed block that is only the first piece, so they must decide **per pair of pieces**. This is the change most likely to break something that works today.

### Aiming

- `consoleAt` goes by quarters. On the line between two pieces, the piece whose body reaches the point wins, as today.
- The picker's "is another piece in the way" test only knows straight half consoles. It becomes one test for any piece: the ray against each side's plan polygon under its sloped face. For half consoles it must give today's answers.

### Drawing

- The model data carries a list of (slot, state, data) in place of the twin's two properties.
- Body meshes are cached per piece, not per combination. The slot is in the cache key only where a copied block's colours need it.
- The copied block's tint index carries the slot in its upper bits.
- The client redraws when a piece comes, goes or changes state. That used to follow from `double` changing, and now has to come from the block entity's update.

## Costs

- **Placed blocks:** a block with four pieces costs about what four separate consoles do to draw, tick and save.
- **Network:** any change sends the whole block's data, so a fast-changing readout also resends its neighbours in the block. This happens with double halves today; four pieces make it at most twice as large.
- **Work:** the block, block entity, model, picker, designer, computers, wrench and schematics all change. The new parts are the quarters helper, the placement order and the mirror handling.

## Known limits

- The game keeps one fixed support shape per block state, and it can now only describe the first piece. A block filled with halves no longer counts as a full surface for something that needs one, such as a lantern hung under a floor console. Double halves count today.
- A mirrored corner's two sides trade designs rather than mirroring them, as now.
- Contraption collision uses the first piece's body only, as now.

## Order of work

Each step ends with everything passing on both versions.

1. **State trim.** Drop the unused joins, with the old-world test on both versions. Useful even alone.
2. **List in place of twin.** Only double halves can be placed still, and every existing double-half test passes with its expectations unchanged, apart from names and the state it reads.
3. **Mixed pieces.** Quarters, placement order, per-pair joins, aiming, taking the first piece, mirroring.
4. **The rest.** Computers' `slot`, schematic items, designer, docs (README, ARCHITECTURE, CLAUDE.md, French lines if any text is added).

## Tests

- **Unit:** quarters for every piece, facing and surface; every pair and every filling mix accepted or refused correctly; the general aiming test against today's half-console one; join helper on blocks without the property.
- **In-world, both versions:** each filling mix placed by clicks alone; placement order, including a designed corner that must keep its size; nothing placed when nothing fits; a claim refusing the second, third and fourth piece; taking each slot from a full block, the first included, with designs, names and frequencies kept; breaking drops every piece; joins of each piece in a mixed block, and groups running through it; save and load; rotation and all mirrors; clicks reaching the right piece; four pieces on a contraption; schematic items.
- **Not covered by tests, for the author to look at:** how mixed blocks look, seams between pieces, copycat textures and tints on slots 2 to 4, redraws when a piece is added or taken, and the designer opened on each piece.
