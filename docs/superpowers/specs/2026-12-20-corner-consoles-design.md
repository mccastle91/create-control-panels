# Corner consoles: design

2026-12-20, branch `corner-consoles` (cut from `main` at 0.3.1). Decisions marked **(author)** are the user's; **(Claude)** marks calls made for them, open to correction.

## Intent

Players asked for corner consoles: a run of sloped consoles that turns 90°. They want two things: a desk wrapping round the operator (an **inside** corner) and a console turning round the outside of a corner (an **outer** corner). Today only flat consoles join in an L. Sloped consoles join side by side only, so a run that turns has a gap where one slope points into the air. The author wants corners that "make sense and not be funky", and wants the player always to know what they will get when they place one down.

Success means a run of consoles can turn a corner and read as one panel: the slope, plate, paint and frame carry round the corner, and the corner holds parts like any console.

Anti-goals:
- A corner whose face is funky: parts floating over a fold, or a face that doesn't meet its neighbours.
- Anything that changes consoles already placed in a world.
- A placement that loses or mangles a design.

## The shape (Claude's geometry, accepted by the author)

A corner's face is two ordinary console faces, each one exactly the face of the run it meets, carried on until they cross. The line where they cross is the **crease**, like a roof's hip or valley:

- **Outer corner:** a hip. The ridge runs down from the high inner corner to the low outer point. In model space (a floor console facing north, player at +z), with plane A at `h = f + (16 - z)·s` and plane B at `h = f + (16 - x)·s`, the surface is the lower of the two. The free edges are the fronts (low). The two joined edges meet at the back corner, at `f + 16·s`.
- **Inside corner:** a valley, the higher of the two planes. The joined edges meet at the low inner point. The free edges are the backs, and the back corner stands at `f + 16·s`.

Both stay inside the block for every slope and front height a console allows, so a corner takes the same shape limits as a console. (A single flat face can't do it: on an inside corner it would rise to `f + 32·s`, and on an outer corner it would dip below the block.)

Because each half is its neighbour's plane, parts and paint line up with the run beside them pixel for pixel, at any angle.

## What gets built

### Blocks (author)

Each corner is its own block. Corners never form automatically, so consoles already standing in an L never change.

| Block | Footprint | Halves of the face |
|---|---|---|
| Outer Corner Console | whole block | two triangles |
| Inner Corner Console | whole block | two triangles |
| Half Outer Corner Console | long or short (see below) | two pieces cut by the crease |
| Half Inner Corner Console | long or short | two pieces cut by the crease |

Each also comes as a **Copycat** version, made the same way from the copycat console, for 8 blocks in all **(Claude, from the author's "rather have more options")**.

Corners go on floors and ceilings only. There are no wall corners: on a wall, a "corner" would be a run turning up the wall, which is a different shape **(Claude)**. Cabinets get no corners.

### Half corners: long and short

Half consoles take the front or back half of the block. Where two runs of halves meet, which half they sit in decides the corner's footprint:

- **Long:** an L covering three quarters of the block. Each half of the face is the run's strip carried into the corner as far as the crease. Outer corners of front-half runs and inner corners of back-half runs are long.
- **Short:** one quarter of the block (8 × 8 px), split by the crease into two triangles. Outer corners of back-half runs and inner corners of front-half runs are short.

**One block per kind, and the item remembers its size (author, "start with the item remembering its size; if that feels odd or cumbersome we can look at the alternative").**
- A blank half corner takes its size from where it is aimed, as half consoles do: the half of the block clicked picks the corner that joins runs in that half.
- A half corner picked up with parts or paint keeps its size. It is placed as that size wherever it is clicked, so its parts always fit.
- Its tooltip says Long or Short (see the blank tooltip under Recipes).
- To change a designed corner's size, clear its parts and paint in the designer first.

The fallback, if the author finds this awkward in play, is separate Long and Short blocks. Keep the size logic in one place, so swapping to that later stays a registry and recipe change.

### Placement (Claude's picks, approved by the author)

- An outer corner and an inner corner are each symmetric about their diagonal, so the four horizontal facings cover all four corner positions.
- **Facing:** the block corner nearest the player becomes the corner's front point: the outer point of an outer corner, the inner point of an inside corner, so the player places it standing where they would work it. FACING is therefore picked from the player's position relative to the block's centre, by quadrant, not from the straight-on look; how that maps onto the property is the builder's.
- **Half corner size:** aim at the quarter of the block where a short corner of that kind would sit and it is short; anywhere else it is long (click where the body will be). A half corner item with parts or paint ignores the aim and keeps its size.

### Joining

- A corner joins at its two **joined edges**: the edges each half of its face shares with the run it continues. It joins a console there when the face across the edge is the same plane, with the same shape (angle, front height, depth and offset), casing and copied block. The same test lets a corner join another corner's joined edge, so an S-bend of corners works **(Claude)**.
- The neighbouring consoles' join test must recognise a corner as a neighbour by the same rule.
- An edge a player has parted (sneak-click with the casing) stays parted, as on consoles.
- Free edges keep the 1 px frame. **The crease has no frame line:** the plate and its paint fold over it like bent sheet metal **(Claude, unchallenged by the author)**.
- On joined edges the frame is covered by plate and paint shows there, exactly as `FacePaint.Edges` and `ConsoleMesh` do between consoles today.
- Diagonal neighbours do not affect a corner. The frame pixel where a joined edge meets a free edge or the crease follows the existing inner-corner-of-an-L rule **(Claude)**.

### Parts (author)

- Parts go on either half of the face, never across the crease: the designer refuses a part whose footprint would cross it, big parts such as the Big Lamp and Big Latch included. This holds on a flat corner too, so the rule never changes with the slope **(Claude)**.
- Each part sits flat on its half, facing that half's run.
- **No part may cut into the other half (author: "we shouldn't allow parts to clip through the other side").** On an inside corner the other half rises beside the valley, so a tall part near the crease could poke into it on a steep corner even with its footprint clear. The check is geometric, per part, at the corner's current slope: the part's box (its footprint, up to its height off the face) must stay on its own side of the other half's plane. No fixed zones or wider border: those waste room where nothing could clip (flat or gentle corners, outer corners) and would leave a short half corner almost empty **(Claude, preferred by the author over a wider border)**.
- **Changing the slope or front height re-checks every part.** The crease's line on the canvas moves with the slope (design y runs along the slope) and the valley deepens, so a change that would leave any part crossing the crease or cutting into the other half is refused: the designer's angle and front sliders stop at the last value where every part fits, as the Min/Max slider's handles stop at each other, and the wrench's angle step skips presets that don't fit. Outer corners need the same crease check; their other half falls away, so the cut-in check never fails there.

### The designer (author: one side at a time)

- The canvas shows one half of the corner as a normal console face, in that half's own design coordinates (the same frame as the run it meets). The crease is drawn across it, and the other half is shaded out.
- A **Side** button in the footer switches to the other half. The 3D console beside the window shows the whole corner.
- On a steep corner the crease is not a 45° line in design space, because design y runs along the slope. Draw it from the geometry, not as a fixed diagonal.
- The palette, dragging, slope and front sliders, paint mode, names, frequencies and every part option work as on a console. Paint is clipped to the shown half; paint on the shaded half is not drawn.
- The slope and front height are the corner's own, set in the designer like a console's. Both halves share them.

### Recipes (author; ratios and stonecutter entries Claude's)

- **Crafting:**
  - 3 consoles in an L make 3 Outer Corner Consoles.
  - 1 Outer Corner Console makes 1 Inner Corner Console, and the reverse (shapeless, one item).
  - The same three recipes from half consoles make half corners.
  - Copycats follow the same rules from copycat consoles.
- **Stonecutter:**
  - A console makes 2 half consoles, 1 outer corner or 1 inner corner.
  - A half console makes 1 half outer or 1 half inner corner.
  - Outer and inner swap 1 : 1.
  - Copycat versions likewise.
- **Mechanical saw:** the same cuts as `create:cutting` recipes, so the saw cuts them even on a server that turns off stonecutter recipes on the saw. Where the saw then lists a cut twice in JEI (its own recipe and the stonecutter's), that is cosmetic and acceptable **(Claude)**.
- **Only blank consoles go into these recipes, the existing half-console recipe included (Claude's pick, approved by the author).** A placed-and-mined console's item always carries its data (`PanelBlock.getDrops` → `PanelBlockEntity.writeToItem`: layout, shape, casing, plate colour, name, a copycat's block). **Blank** means: no parts, no paint, the standard andesite casing, the standard plate, no copied block. Shape and name don't count (outputs start with the default shape; a name is dropped). Every recipe above (crafting, stonecutter, saw) refuses anything not blank, so nothing is ever lost; the player strips it first (andesite casing, gray dye, Take Block, clear in the designer). A custom ingredient shared by all three is one way to do it.
- **The player can see whether a console is blank (author: "it isn't obvious that the panel isn't blank").** Every console, half console and corner item (copycats included) gets a tooltip: "Blank" when it is, otherwise what it carries (for example "4 parts, painted, brass casing, red plate") and a line saying only blank consoles can be crafted into halves or corners. An item that isn't blank also gets a small mark on its inventory icon, so it can be spotted in a crafting grid or JEI without hovering **(Claude; the mark's look is the builder's; item decorators exist on both Forge 47 and NeoForge 21.1)**. A half corner's Long/Short line goes in the same tooltip.
- Recipes are per-version data files (`src/versioned/<mc>/resources/`): 1.20.1 uses plural folders and `"item"`, 1.21.1 singular folders and `"id"`.

### Blueprints (Claude)

- A blueprint copied from a corner pastes only onto the same block kind (outer, inner, half outer or half inner) and, for halves, the same size.
- Console blueprints never paste onto corners, and corner blueprints never paste onto consoles.
- The blueprint designer opened from a corner blueprint shows the same Side button.

### Everything else rides along

Computers, cables, wires, contraptions, Sable and Valkyrien Skies aiming, Display Links, name tags, sounds, the clipboard and the Operate Part key all work as on a console. They work because every spatial question goes through the side-aware face geometry (below), not through anything corner-specific.

For computers, a corner is one console with one list of components. `getComponents()` adds a `side` field (1 or 2) **(Claude)**.

## Constraints

- Shared code compiles at Java 17 with no switch patterns, and uses only Create APIs present in 6.0.8. Version differences go through Stonecutter comments, `util/McCompat` or `client/ClientCompat`.
- Everything spatial derives from `ConsoleOrientation` + `PanelFaceGeometry`. Body mesh, renderer, click ray (`ConsolePicker`), outline, collision and cables must all agree by construction.
- `PanelFaceGeometry.of`/`model` are called from about a dozen places: `ConsoleOutline`, `PanelBlockEntityRenderer`, `ConsoleMesh`, `ConsoleCables`, `ConsolePicker`, `ConsoleShapes`, `PanelBlock`, Ponder and game tests. Each needs the half a part or point belongs to.
- Saved data: a console without corners must load and save exactly as before. A part's side is saved only on corners.
- Smooth lighting: `ConsoleMesh.vanillaStart` corner ordering applies to every new quad, triangles included. Model a triangle as a quad with two coincident corners, as the knife-edge sides already are.

## Approaches considered (for the designer; the 3D side has one sensible way)

1. **One side at a time (chosen by the author: "that is how I imagined it").** Each half is a normal console face in its own frame. The designer reuses almost everything, and the 3D preview gives the whole picture. You never see both halves on the canvas together.
2. **Both halves on one canvas seen from above.** You see the whole corner at once. On steep slopes each half is foreshortened differently, so the crease leaves its diagonal and parts look squashed, and much of the designer would need redoing. Rejected.

For the 3D side, the alternative of mapping one flat design square onto the fold from above was dropped. It stretches parts differently from the neighbouring runs, so nothing lines up across the seam, and every part would face one way, wrong for an outer corner's second half.

## Left to the builder

- How a side is stored: a field on `PanelElement` saved only on corners, or something else. The same goes for a second `FacePaint` grid per side.
- Data layout for the corner kind and size: a block property, a field in the shape, or separate classes on `PanelBlock`'s constructor arguments, as cabinets and halves are done.
- Collision and selection shapes: a stepped approximation in a few boxes, as long as it doesn't snag players walking past.
- Body sides under the free edges, including the triangular and trapezoid side walls, in the casing texture with its border, as consoles have.
- Block, item and lang names. Suggested ids: `outer_corner_panel`, `inner_corner_panel`, `half_outer_corner_panel`, `half_inner_corner_panel`, plus `copycat_` versions. French lines by Claude, flagged for Coslevan's review.
- Which half is Side 1 and which Side 2, consistently, with labels the player can tell apart (for example Left / Right as seen from the corner's front).
- Item models and icons, and the creative tab order (after the half consoles).
- Tests: unit tests for the crease geometry (each half equals its run's plane along the joined edge, heights at all four corners, the design-space crease line, the refusal of a part across it) and the item size rule. Game tests for placement and facing, joins with runs on both sides (full and half, both sizes), parted edges, recipes refusing designed consoles, and a click landing on a part on each side, on both versions.
- Docs: README, ARCHITECTURE ("Corner consoles"), `docs/feature-list.md`, CLAUDE.md.

## Not in this round

- Wall corners, cabinet corners, and Ponder scenes for corners.
- Separate Long and Short blocks: only if the author asks after trying the remembered size.
