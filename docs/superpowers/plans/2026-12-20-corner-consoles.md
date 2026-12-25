# Corner Consoles Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Outer and inner corner consoles (full, and half in long/short sizes, each also copycat) whose two halves continue the runs beside them, with parts on either half that never cross or cut through the crease.

**Architecture:** A pure-math `CornerGeometry` describes a corner in model space as two *sides*, each an ordinary console face (a `ConsoleShape` frame, rotated for side 1) cut to a plan polygon by the crease. Every spatial user (mesh, renderer, picker, outline, collision, cables, layout fit) asks for the face of a part's side through `PanelFaceGeometry.of(state, shape, side)`, so they agree by construction. Corners are new `PanelBlock` instances flagged at construction like halves and cabinets.

**Tech Stack:** Java 17 source, Stonecutter (1.20.1-forge / 1.21.1-neoforge), Registrate, Create 6.0.8/6.0.10, JUnit 5 unit tests (`src/test`), NeoForge/Forge game tests (`gametest/`).

**Spec:** `docs/superpowers/specs/2026-12-20-corner-consoles-design.md` — read it first; this plan does not repeat its reasons.

## Global Constraints

- Shared code compiles at Java 17: no switch patterns, no record patterns. Only Create APIs present in 6.0.8.
- Version/loader differences: Stonecutter comments (`//? if neoforge {` … `//?} else {` … `//?}`), inactive blocks `/* */` with nested comments `/^ ^/`; vanilla differences via `util/McCompat`, client rendering via `client/ClientCompat`.
- Per-version data in `src/versioned/<mc>/resources/`: 1.20.1 plural folders (`recipes`, `loot_tables`) and `"item"` in results; 1.21.1 singular (`recipe`, `loot_table`) and `"id"`.
- Everything spatial derives from `ConsoleOrientation` + `PanelFaceGeometry`.
- A console that is not a corner loads, saves and renders exactly as before (no new NBT keys written for it).
- Corners on floors and ceilings only; no wall corners, no cabinet corners.
- Parts never cross the crease, on any slope including flat; no part's box may go below the corner's surface on the other side.
- Recipes take only blank consoles: no parts, no paint, andesite casing, standard plate, no copied block. Shape and name don't count.
- Many files are CRLF; keep each file's line endings.
- Build commands run from `Create Controlling` with `JAVA_HOME` set to the JDK 21 in `~/.jdks` (`export JAVA_HOME="$HOME/.jdks/jdk-21.0.11+10"`).
- Unit tests: `./gradlew :1.21.1-neoforge:test`. Game tests: `./gradlew :1.21.1-neoforge:runGametest` and `./gradlew :1.20.1-forge:runGametest` (both must pass at the end of every task that adds one).

## Review Focus

1. **Ceiling corners.** Ceiling shapes are reversed in model space; a corner on a ceiling must still have each side equal its run's face along the joined edge, and the front point toward the player. Pinned by `CornerGeometryTest.eachSideIsItsRunsFace` run for FLOOR and CEILING (Task 1) and `CornerGameTests.ceilingCornerJoinsItsRuns` (Task 4).
2. **A corner next to a corner** (S-bend, U-turn of two outer corners): joins by the same plane test, no seam frame, no crash. Pinned by `CornerGameTests.twoCornersJoinWhereTheirFacesMeet` (Task 4).
3. **Resizing a part with an option (API v3 resizable parts, bar meter length, label width) next to the crease** must be refused like a move. Pinned by `CornerLayoutTest.aResizeAcrossTheCreaseIsRefused` (Task 3).
4. **Old saves and blueprints:** a console layout saved before this change loads with every part on side 0 and no corner key; a console blueprint never pastes on a corner. Pinned by `CornerLayoutTest.oldLayoutsLoadUnchanged` (Task 3) and `CornerGameTests.blueprintsPasteOnlyOnTheirOwnKind` (Task 9).
5. **A designed half corner placed with the aim pointing at the other size** keeps its saved size. Pinned by `CornerGameTests.aDesignedHalfCornerKeepsItsSize` (Task 8).

---

### Task 1: Corner geometry (pure math)

**Files:**
- Create: `src/main/java/dev/mccastle91/createcontrolling/panel/CornerKind.java`
- Create: `src/main/java/dev/mccastle91/createcontrolling/panel/CornerSize.java`
- Create: `src/main/java/dev/mccastle91/createcontrolling/panel/CornerGeometry.java`
- Test: `src/test/java/dev/mccastle91/createcontrolling/panel/CornerGeometryTest.java`

**Interfaces:**
- Produces:
  - `enum CornerKind { OUTER, INNER }` with `CornerKind other()`.
  - `enum CornerSize { FULL, LONG, SHORT }`.
  - `final class CornerGeometry`, all in **corner model space** (a floor corner facing north as `ConsoleOrientation` defines it; px 0–16 for x, z, height):
    - `static CornerGeometry of(CornerKind kind, CornerSize size, ConsoleShape shape, boolean turned)`; `shape` is the corner's fitted shape (angle, front, reversed; its depth/offset are ignored); `turned` = the corner hangs on a ceiling (`face == AttachFace.CEILING`), which turns the plan 180° (as built in Task 1: ceiling outer corners join e/s, inner w/n, front point model (0,0)). `boolean turned()`. **Always derive joined edges and the front point from `joinedEdge()`/`sideTouching()`/the geometry, never from the floor table.**
    - `static final int SIDES = 2;`
    - `ConsoleShape sideShape(int side)`: the shape of that side's strip (`withSpan(depth, offset)` in that side's own frame: FULL → 16/0; half strips → 8 with offset 0 or 8 per the table below).
    - `Vec3 sideToModel(int side, Vec3 p)` / `Vec3 sideDirToModel(int side, Vec3 d)`: side 0 is identity; side 1 is a quarter turn about the vertical axis through the block centre mapping model north (−z) to west (−x).
    - `PanelFaceGeometry modelFace(int side)`: `PanelFaceGeometry.model(sideShape(side))` carried through `sideToModel`.
    - `float[][] planPolygon(int side)`: vertices `{x, z}` px, counter-clockwise seen from above.
    - `float[] creaseLine(int side)`: `{a, b, c}` with `a·x + b·y + c >= 0` for design points (side's design px) on this side.
    - `int joinedEdge(int side)`: model edge index of `PanelBlock`'s EDGES order (0 n, 1 s, 2 w, 3 e).
    - `int sideTouching(int edge)`: the side owning that model edge as a joined edge, or −1.
    - `float surfaceHeight(float x, float z)`: face height at that plan point, `Float.NaN` outside the body.
    - `boolean footprintClear(int side, float x, float y, float w, float d)`: all four corners satisfy the side's crease line (touching allowed, tolerance 1e-3).
    - `boolean boxClear(int side, float x, float y, float w, float d, float height)`: footprint clear **and** every one of the box's 8 corners, mapped to model space, whose plan point is inside the body stands at or above `surfaceHeight` there (tolerance 1e-3 px).

Model-space facts (from the spec) the implementation must reproduce; s = tan(angle), f = front height, unreversed floor:

| Kind / size | Side 0 plan region | Side 1 plan region | Joined edges (side 0, side 1) | Half strips (side 0 z, side 1 x) |
|---|---|---|---|---|
| OUTER FULL | triangle z ≥ x | triangle x ≥ z | w, n | — |
| INNER FULL | triangle z ≤ x | triangle x ≤ z | e, s | — |
| OUTER LONG | z∈[8,16], z ≥ x | x∈[8,16], x ≥ z | w, n | 8–16, 8–16 |
| OUTER SHORT | z∈[0,8] ∩ x∈[0,8], z ≥ x | same square, x ≥ z | w, n | 0–8, 0–8 |
| INNER SHORT | z∈[8,16] ∩ x∈[8,16], z ≤ x | same square, x ≤ z | e, s | 8–16, 8–16 |
| INNER LONG | z∈[0,8], z ≤ x | x∈[0,8], x ≤ z | e, s | 0–8, 0–8 |

Outer surfaces are the lower of the two side planes (a hip), inner the higher (a valley); the crease is plan line x = z. The front point (toward the player) is model (16, 16) for both kinds. Ceilings: the table is the floor's; on a ceiling (turned) the plan is turned 180° about the block centre (Task 1 ruling).

- [ ] **Step 1: Write the failing tests**

```java
// eachSideIsItsRunsFace: for kind in {OUTER, INNER}, size in {FULL, LONG, SHORT}, face in {FLOOR, CEILING},
// angle in {0, 15, 30, 45}: shape = ConsoleShape.defaultFor(face) at that angle, fitted;
// the run beside joinedEdge(side) is a plain console whose shape is sideShape(side).
// For 5 points along the joined edge: modelFace(side).point(...) == neighbour console's
// PanelFaceGeometry.model(sideShape(side)) point, carried by sideToModel and shifted one block across the edge,
// within 1e-4 blocks.
// heightsAtTheCorners (angle 45, front 0, floor):
//   OUTER FULL: surfaceHeight(0,0)=16, (16,16)=0, (16,0)=0, (0,16)=0
//   INNER FULL: surfaceHeight(0,0)=16, (16,16)=0, (16,0)=16, (0,16)=16
// theCreaseMovesWithTheSlope: OUTER FULL, side 0: at angle 0 the crease passes design (8, 8);
//   at 45° it passes neither (0,0) nor (16,16) but the design point mapping plan (8,8).
// aPartAcrossTheCreaseIsRefused: OUTER FULL angle 15: footprintClear(0, 7, 7, 3, 3) == false;
//   footprintClear(0, 2, 12, 3, 3) == true.
// aTallPartCuttingIntoTheValleyIsRefused: INNER FULL angle 45 front 0: a 2x2 footprint touching the crease
//   on side 0 with height 0.5 → boxClear true; same footprint with height 4 → false.
// outerCornersNeverCutIn: OUTER FULL angle 45: any footprint with footprintClear true has boxClear true at height 4.
// halfSizesHaveTheirFootprint: OUTER SHORT → surfaceHeight(12,12) is NaN, (4,4) is not; OUTER LONG → (4,4) NaN, (4,12) not.
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :1.21.1-neoforge:test --tests "*CornerGeometryTest"`
Expected: compilation FAIL (`CornerGeometry` not found).

- [ ] **Step 3: Implement `CornerKind`, `CornerSize`, `CornerGeometry`**

Side planes: side 0 uses `PanelFaceGeometry.model(sideShape(0))`; side 1 the same for `sideShape(1)` through `sideToModel`. `surfaceHeight` = min (OUTER) or max (INNER) of the two planes' heights, restricted to the union of both plan regions; in a half corner's L arms only the owning side's plane counts. `creaseLine` is the crease's plan segment mapped into the side's design px through `modelFace(side).toFace`. Use `ConsoleOrientation`-independent model space only; no `BlockState` here.

- [ ] **Step 4: Run the tests and see them pass**

Run: `./gradlew :1.21.1-neoforge:test --tests "*CornerGeometryTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/dev/mccastle91/createcontrolling/panel/Corner*.java src/test/java/dev/mccastle91/createcontrolling/panel/CornerGeometryTest.java
git commit -m "Corner geometry: two console faces meeting at a crease"
```

---

### Task 2: The eight corner blocks, placement and facing

**Files:**
- Modify: `panel/PanelBlock.java` (flag, `SHORT` property, `cornerKind()`, `cornerSize(state)`, placement, `fitShape`)
- Modify: `registry/CCContent.java` (8 entries, `validBlocks`, `consoles()`, creative tab order after the half consoles)
- Modify: `client/CreateControllingClient.java` (copycat corners in the copycat render list at line ~180)
- Create: blockstates, block and item models for each new id, copied from `half_control_panel` / `copycat_half_control_panel` (same generated model loader)
- Create: loot tables in `src/versioned/1.20.1/.../loot_tables/blocks/` and `src/versioned/1.21.1/.../loot_table/blocks/`, copied from the half console's
- Modify: `assets/create_controlling/lang/en_us.json`, `fr_fr.json` (names)
- Test: `src/main/java/dev/mccastle91/createcontrolling/gametest/CornerGameTests.java` (new `@GameTestHolder` class, pattern of `HalfPanelGameTests`)

**Interfaces:**
- Consumes: `CornerKind`, `CornerSize`, `CornerGeometry.of`.
- Produces:
  - `public static Properties PanelBlock.asCorner(Properties p, CornerKind kind)`: ThreadLocal flag read in the constructor, like `asHalfPanel`; a half corner is `asCorner(asHalfPanel(p), kind)`.
  - `public static final BooleanProperty PanelBlock.SHORT` (`"short"`), on half corners only; default false (long).
  - `@Nullable CornerKind PanelBlock.cornerKind()`; `static CornerSize PanelBlock.cornerSize(BlockState)` (FULL, or LONG/SHORT from `SHORT`); `static @Nullable CornerGeometry PanelBlock.corner(BlockState, ConsoleShape)`.
  - Ids: `outer_corner_panel`, `inner_corner_panel`, `half_outer_corner_panel`, `half_inner_corner_panel`, and `copycat_` + each. English names: "Outer Corner Console", "Inner Corner Console", "Half Outer Corner Console", "Half Inner Corner Console", "Copycat …" for each. French names by Claude in `fr_fr.json`.
  - `CCContent.corners()`: the 8 blocks.

- [ ] **Step 1: Write the failing game tests** in `CornerGameTests`:
  - `aCornerFacesThePlayerByItsNearestCorner`: for each of the 4 player positions diagonal to the block (mock player as in `onAFloorOrCeilingItTakesTheHalfAimedAt`), place `outer_corner_panel` and `inner_corner_panel` on the floor; assert `ConsoleOrientation.of(state).apply(model point (1, y, 1))` is the block corner nearest the player.
  - `aHalfCornerTakesTheSizeAimedAt`: `half_outer_corner_panel` clicked inside the model quarter x,z∈[0,8] → `SHORT` true; clicked at model (12, 12) → false. `half_inner_corner_panel`: inside x,z∈[8,16] → true, at model (4, 4) → false.
  - `cornersRefuseWalls`: placing any corner against a wall face returns no state (null), as placement fails.
- [ ] **Step 2: Run** `./gradlew :1.21.1-neoforge:runGametest` — Expected: FAIL (blocks not registered).
- [ ] **Step 3: Implement** the flag, property, registration, assets and placement. Placement: FACING is the horizontal direction whose orientation maps the geometry's front point (model (16, 16) on a floor, (0, 0) on a ceiling) to the block corner on the player's side (quadrant of the player's eye relative to the block centre); FACE from the clicked face, refusing WALL. `SHORT` from whether the click's model-space point lies in the short square of that kind (floor OUTER: x,z∈[0,8]; floor INNER: x,z∈[8,16]; on a ceiling both turned 180°; read the square from `CornerGeometry.of(kind, SHORT, shape, turned).planPolygon` rather than hard-coding). `fitShape` for a corner keeps depth 16 / offset 0 in the stored shape (sides take their spans from `CornerGeometry.sideShape`).
- [ ] **Step 4: Run** game tests on both versions — Expected: PASS, and the 43 existing ones still pass.
- [ ] **Step 5: Commit** — `git commit -m "Corner console blocks and their placement"`

---

### Task 3: Parts and paint on a side

**Files:**
- Modify: `panel/PanelFaceGeometry.java` (`of(state, shape, side)`)
- Modify: `panel/element/PanelElement.java` (`side`)
- Modify: `panel/PanelLayout.java` (corner key, side-aware fit and overlap, second paint grid, `fitsShape`)
- Modify: `panel/PanelEditOps.java` (`Side` on `add`, `paint`, `clear_paint`; resize options re-checked)
- Modify: `panel/PanelBlockEntity.java` (`setShape` refuses what doesn't fit; sets the layout's corner)
- Modify: `panel/PanelBlock.java` (wrench angle step skips presets that don't fit, line ~516)
- Test: `src/test/java/dev/mccastle91/createcontrolling/panel/CornerLayoutTest.java`

**Interfaces:**
- Consumes: Task 1, Task 2's `PanelBlock.corner(state, shape)`.
- Produces:
  - `PanelFaceGeometry.of(BlockState, ConsoleShape, int side)`: for a corner, `CornerGeometry.modelFace(side)` through `ConsoleOrientation`; for anything else `side` is ignored. The 2-arg `of` stays and means side 0.
  - `int PanelElement.side()`, `void PanelElement.setSide(int)`; saved as int tag `"Side"` only when 1.
  - `record CornerKey(CornerKind kind, CornerSize size)` (in `panel/`), saved by `PanelLayout` as compound `"Corner"` (`"Kind"`, `"Size"` strings) only on corners.
  - `PanelLayout`: `@Nullable CornerKey corner()`, `void setCorner(@Nullable CornerKey key, @Nullable CornerGeometry geometry)`, `boolean fits(int side, float x, float y, float w, float d, float height)`, `boolean isAreaFree(int side, float x, float y, float w, float d, float height, UUID ignoreId, boolean movingIsLabel)` (overlaps only within the same side), `FacePaint paint(int side)` (`paint()` stays and is side 0; side 1 saved as `"Paint1"`), `boolean fitsShape(CornerGeometry geometry)` (every element `boxClear` on its side; per the Task 1 ruling `boxClear` reduces to the crease check for perpendicular parts but stays as the guard). The old `fits(x,y,w,d)` / `isAreaFree(x,y,w,d,id,label)` remain and mean side 0, height 0.
  - Edit op key `PanelEditOps.KEY_SIDE = "Side"` (int, default 0).

- [ ] **Step 1: Write the failing unit tests** in `CornerLayoutTest`:
  - `aPartGoesOnEitherSideButNotAcross`: layout with OUTER FULL corner at 15°: add a button (3×3) at side 0 (2, 12) → accepted; at side 0 (7, 7) → refused; at side 1 (2, 12) → accepted, and it doesn't collide with the side-0 button at the same design spot.
  - `aSlopeChangeThatWouldCutAPartInIsRefused`: INNER FULL at 15° with a tall part (Big Latch) touching the crease; `fitsShape(of(INNER, FULL, 45°))` false, `fitsShape(at 15°)` true.
  - `aResizeAcrossTheCreaseIsRefused`: a bar meter on side 0 ending 1 px from the crease; the `set_option` op that lengthens it past the crease leaves its length unchanged.
  - `sidesAndPaintSurviveASave`: element on side 1, a painted cell on side 1, corner key LONG INNER → save → load → same side, same paint cell, same key.
  - `oldLayoutsLoadUnchanged`: a layout tag with no `"Side"` / `"Corner"` / `"Paint1"` loads with every element on side 0, `corner()` null, and saves byte-identical to its input.
- [ ] **Step 2: Run** `./gradlew :1.21.1-neoforge:test --tests "*CornerLayoutTest"` — Expected: FAIL.
- [ ] **Step 3: Implement.** On a corner, `fits` = the existing design-area bounds for that side's face depth **and** `CornerGeometry.boxClear(side, …, element.reach())`. `PanelBlockEntity.setShape`: for a corner, build the new geometry and return false without changing anything if `!layout.fitsShape(newGeometry)`. Wrench step: try successive presets until one fits or the cycle returns to the current one. `move` keeps a part's side; there is no op to move a part between sides.
- [ ] **Step 4: Run** unit tests (all) — Expected: PASS, the 144 existing ones included.
- [ ] **Step 5: Commit** — `git commit -m "Corner sides: parts and paint stay on their half"`

---

### Task 4: Joining corners to runs

**Files:**
- Modify: `panel/PanelBlock.java` (`joins`, `joinedToward`, connection refresh)
- Modify: `panel/FacePaint.java` (`Edges.of(state)` for corners per side)
- Test: `gametest/CornerGameTests.java`

**Interfaces:**
- Consumes: Tasks 1–3.
- Produces:
  - `record EdgeFace(Direction facing, AttachFace face, ConsoleShape shape)` (in `panel/`): the world facing, attach face and span of the face that meets a given world-side of a block, or null where nothing may join.
  - `static @Nullable EdgeFace PanelBlock.edgeFace(BlockGetter level, BlockPos pos, BlockState state, Direction towards)`: for a console, its own (FACING, FACE, shape) on its side-by-side edges, and on N/S edges only when flat and not partial (today's rule); for a corner, the side whose `joinedEdge` points `towards`, with that side's world facing and `sideShape`, else null.
  - `joins` becomes: both `edgeFace`s non-null and equal, same casing and copied block, edge not sealed (existing `sealedBetween`), cabinet door rule unchanged. Corners report every `DIAG_*` false.
  - `FacePaint.Edges forSide(BlockState state, int side)`: on a corner, a side's joined edge maps to the matching design edge of that side; free edges and the crease show no frame paint beyond the crease (the crease clips paint, it doesn't show frame).

- [ ] **Step 1: Write the failing game tests:**
  - `anOuterCornerJoinsBothRuns` / `anInnerCornerJoinsBothRuns`: an L of floor consoles at 15° with the corner in the elbow; the corner's two joined-edge `CONNECT_*` flags are true and each run's flag toward the corner is true; free edges false.
  - `aHalfCornerJoinsOnlyRunsInTheMatchingHalf`: LONG OUTER joins front-half runs and not back-half ones; SHORT OUTER the reverse.
  - `aCornerWithAnotherSlopeDoesNotJoin`: corner at 30°, runs at 15° → no joins.
  - `twoCornersJoinWhereTheirFacesMeet`: outer then inner corner side by side forming an S → the shared edge joins.
  - `ceilingCornerJoinsItsRuns`: the outer-corner test on a ceiling.
  - `aPartedCornerEdgeStaysParted`: sneak-click with the casing at the joined edge parts it; the flag stays false after a neighbour update.
- [ ] **Step 2: Run** game tests — Expected: FAIL.
- [ ] **Step 3: Implement** `EdgeFace`, `edgeFace`, the new `joins`, and corner `Edges`. Keep `joins` returning exactly today's answers for two consoles (the existing join game tests pin that).
- [ ] **Step 4: Run** game tests on both versions — Expected: PASS, all existing included.
- [ ] **Step 5: Commit** — `git commit -m "Corners join the runs they continue"`

---

### Task 5: The corner body: mesh, collision, outline

**Files:**
- Create: `client/model/CornerMesh.java`
- Modify: `client/model/ConsoleMesh.java` (make the quad-emitting helpers it shares package-private; dispatch to `CornerMesh` for corners)
- Modify: `panel/ConsoleShapes.java` (collision/selection for corners)
- Modify: `client/ConsoleOutline.java` (per side)
- Test: `src/test/java/dev/mccastle91/createcontrolling/panel/CornerShapesTest.java`

**Interfaces:**
- Consumes: Tasks 1, 3, 4 (`CornerGeometry`, `PanelFaceGeometry.of(…, side)`, `FacePaint.Edges forSide`).
- Produces: `static VoxelShape ConsoleShapes.cornerCollision(BlockState state, CornerGeometry g)`: columns on a 4 × 4 px plan grid, each as tall as the highest `surfaceHeight` sampled in it, merged per row; empty where the body isn't.

- [ ] **Step 1: Write the failing unit test** `CornerShapesTest.collisionFollowsTheSurface`: for OUTER/INNER × FULL/LONG/SHORT at 0° and 45°: at the centre of every 4 px plan cell the collision top is ≥ `surfaceHeight` and ≤ `surfaceHeight + 4·tan(angle)·√2 + 1e-3`; cells outside the body have no box.
- [ ] **Step 2: Run** `./gradlew :1.21.1-neoforge:test --tests "*CornerShapesTest"` — Expected: FAIL.
- [ ] **Step 3: Implement** `cornerCollision`, then `CornerMesh`: each side's face quads cut to `planPolygon(side)` (triangles as quads with two coincident corners), plate tiling via `ConsoleMesh.plateTiles` rules, the 1 px frame on free edges only, plate over joined edges as `ConsoleMesh.face()` does, no frame on the crease; side walls under every free edge from the floor to the surface, in the casing texture with its border; a bottom face. Every quad through `vanillaStart`. Copycat corners through the same `SkinMapping` path as copycat consoles. Outline: each side's face polygon plus the side walls' tops, through `BlockSpace` as today.
- [ ] **Step 4: Run** unit tests — Expected: PASS. Then `./gradlew :1.21.1-neoforge:runClient` is **not** run by the implementer; state that the look is unverified.
- [ ] **Step 5: Commit** — `git commit -m "Corner body: mesh, collision and outline"`

---

### Task 6: Drawing and clicking parts on corners

**Files:**
- Modify: `client/PanelBlockEntityRenderer.java` (parts and paint per side)
- Modify: `panel/ConsolePicker.java` (both sides)
- Modify: `compat/drivebysable/ConsoleCables.java`, and any other `PanelFaceGeometry.of` caller found by `grep -rn "PanelFaceGeometry\.of" src/main/java` (Display Link/name-tag aim, contraption/Sable/VS picks reuse `ConsolePicker`)
- Test: `gametest/CornerGameTests.java`

**Interfaces:**
- Consumes: Task 3's `PanelFaceGeometry.of(state, shape, side)`, `PanelLayout.paint(side)`, Task 4's `Edges forSide`.
- Produces: `ConsolePicker.pick` unchanged in signature; on a corner it tests each side's face and returns the nearest hit with its element.

- [ ] **Step 1: Write the failing game test** `aClickLandsOnAPartOnEachSide`: OUTER FULL corner at 15° with a toggle switch on side 0 and one on side 1; a click ray aimed at each switch's centre (computed from `PanelFaceGeometry.of(state, shape, side).point(...)`) toggles that switch only. Same for INNER FULL.
- [ ] **Step 2: Run** game tests — Expected: FAIL.
- [ ] **Step 3: Implement.** Renderer: each element drawn in its side's face; paint drawn per side, cells outside the side's polygon (in design px, from `creaseLine` and the face bounds) skipped. Picker: loop over sides for corners.
- [ ] **Step 4: Run** game tests on both versions — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Parts on both halves of a corner draw and take clicks"`

---

### Task 7: The designer on a corner

**Files:**
- Modify: `client/PanelDesignerScreen.java` (Side button, crease, shading, side-aware drop/move/paint, slider limits)
- Modify: `client/FrontSlider.java`, `client/AngleSlider.java` if the limit needs a hook (find them under `client/`)
- Modify: `assets/create_controlling/lang/en_us.json`, `fr_fr.json`
- Test: `src/test/java/dev/mccastle91/createcontrolling/panel/CornerLayoutTest.java` (limit search)

**Interfaces:**
- Consumes: Task 3 (`fits(side,…)`, `fitsShape`, `paint(side)`, `KEY_SIDE`).
- Produces:
  - `static float PanelLayout.limitAngle(PanelLayout layout, CornerKind kind, CornerSize size, ConsoleShape from, float wanted)` → the value nearest `wanted` on the way from `from.angle()` at which `fitsShape` still holds, in steps of 0.5°; and `limitFront(…, float wantedFront)` in steps of 0.5 px. (Pure; used by both sliders.)
  - Lang keys: `gui.create_controlling.side` = "Side: %s", `gui.create_controlling.side.left` = "Left", `gui.create_controlling.side.right` = "Right"; side 0 is "Left" as seen standing at the corner's front point.

- [ ] **Step 1: Write the failing unit test** `CornerLayoutTest.theSliderStopsWhereAPartWouldCutIn`: INNER FULL with a tall part near the crease that fits up to some angle A < 45°; `limitAngle(..., wanted 45)` returns A ± 0.5 and `fitsShape` holds there and fails 1° above.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement** `limitAngle`/`limitFront`, then the screen: a footer Side button only on corners (and corner blueprints); the canvas shows the current side's face with its parts, the crease line drawn from `creaseLine`, everything beyond it shaded; palette drops, drags and paint strokes go to the current side and send `KEY_SIDE`; parts of the other side are not drawn or hit; the 3D preview unchanged (it draws the whole block).
- [ ] **Step 4: Run** unit tests — Expected: PASS. Screen unverified in a client; say so.
- [ ] **Step 5: Commit** — `git commit -m "Designer: one side of a corner at a time"`

---

### Task 8: Console items: blank, tooltip, icon mark, size memory

**Files:**
- Create: `item/ConsoleBlockItem.java` (BlockItem with tooltip)
- Create: `panel/ConsoleItemContents.java` (what an item carries)
- Create: `client/ConsoleItemDecorator.java` (icon mark; registered from `CreateControllingClient` through the loaders' `RegisterItemDecorationsEvent`, Stonecutter-branched)
- Modify: `registry/CCContent.java` (every console, half and corner item, copycats included, uses `ConsoleBlockItem` instead of `.simpleItem()`; cabinets keep theirs)
- Modify: `panel/PanelBlockEntity.java` (static reader of an item's stored data, next to `writeToItem`, same Stonecutter branches)
- Modify: `panel/PanelBlock.java` (placement reads a designed half corner's saved size)
- Modify: lang files
- Test: `src/test/java/dev/mccastle91/createcontrolling/panel/ConsoleItemContentsTest.java`, `gametest/CornerGameTests.java`

**Interfaces:**
- Produces:
  - `record ConsoleItemContents(int parts, boolean painted, ConsoleCasing casing, @Nullable DyeColor plate, boolean copiedBlock, @Nullable CornerKey corner)` with `static ConsoleItemContents of(ItemStack stack, HolderLookup.Provider registries)` and `boolean blank()` = parts == 0 && !painted && casing == andesite && plate == null (standard) && !copiedBlock.
  - Lang: `tooltip.create_controlling.blank` = "Blank", `tooltip.create_controlling.carries` = "Carries: %s", pieces `…parts` = "%s parts", `…painted` = "painted", `…casing` = "%s casing", `…plate` = "%s plate", `…copied` = "a copied block", `tooltip.create_controlling.blank_only` = "Only blank consoles can be crafted into halves or corners", `tooltip.create_controlling.size.long` = "Long", `…size.short` = "Short".

- [ ] **Step 1: Write the failing tests:**
  - Unit `ConsoleItemContentsTest`: a fresh item → blank; item data with one part → not blank, parts 1; brass casing only → not blank; gray plate → blank (standard); a copied block → not blank; shape and name only → blank.
  - Game `aDesignedHalfCornerKeepsItsSize`: a SHORT half outer corner with one part is broken; its drop placed with the aim on the long area comes down SHORT with its part. A blank one placed the same way comes down LONG.
- [ ] **Step 2: Run** unit and game tests — Expected: FAIL.
- [ ] **Step 3: Implement.** Tooltip: "Blank" in gray when blank; otherwise "Carries: …" in yellow listing the non-default pieces, then `blank_only` in gray; on half corners with parts or paint, "Long"/"Short". Decorator: a small mark in the icon's top-right corner on items that aren't blank (look is the implementer's; one 3×3 px glyph in the mod's GUI texture folder). Placement: a half corner item whose contents are not blank and carry a `CornerKey` sets `SHORT` from it and ignores the aim.
- [ ] **Step 4: Run** tests on both versions — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Console items say whether they are blank; half corners remember their size"`

---

### Task 9: Recipes, blueprints, computers

**Files:**
- Create: `recipe/BlankConsoleIngredient.java` (NeoForge `ICustomIngredient` + `IngredientType` / Forge `AbstractIngredient` + `IIngredientSerializer`, Stonecutter-branched; registered in the mod's existing registration entry point)
- Create/modify recipe JSONs under both `src/versioned/*/` trees (list below)
- Modify: `item/PanelBlueprintItem.java` (paste rule at line ~151), `client/PanelDesignerScreen.java` (blueprint Side button — reuses Task 7), `compat/computercraft/*` (`side` field)
- Test: `gametest/CornerGameTests.java`

**Interfaces:**
- Produces: ingredient type id `create_controlling:blank_console`, JSON `{"type": "create_controlling:blank_console", "item": "<id>"}`; matches the item when `ConsoleItemContents.of(stack).blank()`.

Recipes (each in both versions, every console input through the blank ingredient; copycat versions mirror each with `copycat_` ids):
- Crafting shaped `["C ", "CC"]`: `control_panel` → 3 `outer_corner_panel`; `half_control_panel` → 3 `half_outer_corner_panel`.
- Crafting shapeless 1 → 1: outer ↔ inner, half outer ↔ half inner.
- Existing `half_control_panel.json` / `copycat_half_control_panel.json`: input becomes the blank ingredient.
- Stonecutting: `control_panel` → 2 `half_control_panel`, → 1 `outer_corner_panel`, → 1 `inner_corner_panel`; `half_control_panel` → 1 `half_outer_corner_panel`, → 1 `half_inner_corner_panel`; outer ↔ inner; half outer ↔ half inner.
- `create:cutting`, the same cuts as the stonecutting list, `processingTime`/`processing_time` 50, format checked against Create 6.0.8 (1.20.1) and 6.0.10 (1.21.1) source.

- [ ] **Step 1: Write the failing game tests:**
  - `cornerRecipesTakeOnlyBlankConsoles`: the L recipe through `RecipeManager` with 3 fresh consoles → 3 outer corners; with one console carrying a part → no match. Same check for the half-console shapeless recipe and one stonecutting recipe.
  - `blueprintsPasteOnlyOnTheirOwnKind`: a blueprint copied from an OUTER FULL corner pastes onto another OUTER FULL corner; refused on an INNER corner, on a console, and a console blueprint refused on a corner.
  - CC field: covered by a unit assertion that `getComponents()`'s map for a side-1 part has `side` = 2 (in an existing CC test helper if one exists; otherwise a unit test on the map builder).
- [ ] **Step 2: Run** game tests — Expected: FAIL.
- [ ] **Step 3: Implement** the ingredient, the JSONs, the blueprint rule (compare `PanelLayout.corner()` of design and target; both null passes the old depth rule), and the CC `side` field (1-based, corners only).
- [ ] **Step 4: Run** unit and game tests on both versions — Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Corner recipes from blank consoles; blueprints keep to their kind"`

---

### Task 10: Docs and full verification

**Files:**
- Modify: `README.md` (corner consoles, blank tooltip, recipes), `ARCHITECTURE.md` (new "Corner consoles" section: `CornerGeometry`, sides, joins via `EdgeFace`, blank ingredient), `docs/feature-list.md` (corner row → built, not seen in-game), `CLAUDE.md` (status entry)

- [ ] **Step 1: Update the four docs** in the project's voice, saying what is and isn't verified (no client was run).
- [ ] **Step 2: Run the full check**

```bash
./gradlew build
./gradlew :1.21.1-neoforge:runGametest
./gradlew :1.20.1-forge:runGametest
./gradlew :1.21.1-neoforge:runGametest -Pcables
./gradlew :1.20.1-forge:runGametest -Pships
```

Expected: BUILD SUCCESSFUL; every unit and game test passes in each run.

- [ ] **Step 3: Commit** — `git commit -m "Docs: corner consoles"`
