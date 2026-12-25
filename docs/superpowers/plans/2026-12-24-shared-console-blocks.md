# Shared Console Blocks Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Up to four half pieces (half consoles and half corners, in any mix that fits) share one block, with a third of today's block states.

**Architecture:** The block entity in the world is the *first piece*; it owns up to three *extra* `PanelBlockEntity` pieces, each with its own full block state and a slot number. This replaces the `twin()` special case. One helper, `Quarters`, says which 8 px quarters a state covers; placement, aiming and the fit check all ask it. Joins and aiming compare piece with piece.

**Tech Stack:** Java 17 source, Stonecutter (1.20.1-forge / 1.21.1-neoforge), Registrate, Create 6.0.8/6.0.10, JUnit 5 (`src/test`), game tests (`gametest/`, found by their `@GameTestHolder` annotation, no registration needed).

**Spec:** `docs/superpowers/specs/2026-12-24-shared-console-blocks-design.md`. Read it first; this plan does not repeat its reasons.

## Global Constraints

- Shared code compiles at Java 17: no switch patterns, no record patterns. Only Create APIs present in 6.0.8.
- Version/loader differences use Stonecutter comments (`//? if neoforge {` … `//?} else {` … `//?}`; inactive blocks `/* */`, nested comments `/^ ^/`); vanilla differences go through `util/McCompat`.
- No new blocks, items or recipes. Regular and copycat pieces never share a block, nor pieces with different `FACE`; whole consoles, whole corners and cabinets never share.
- A console alone in its block saves exactly as before, plus `Slot` only when it isn't 1.
- `Twin`, `SameWay`, `Joins` and `double` are unreleased: remove them, convert nothing.
- Final states per block: half console 192, half corner 1,536, whole corner 192, whole console 3,072, cabinet 6,144.
- Source files are CRLF in the working copy; keep each file's line endings.
- Run from `Create Controlling` with `export JAVA_HOME="$HOME/.jdks/jdk-21.0.11+10"`.
- **Unit tests:** `./gradlew :1.21.1-neoforge:test --console=plain`. Never with `-Pcables` (a known failing null-level test).
- **Full check**, at the end of every task before its commit: `./gradlew build :1.21.1-neoforge:runGametest :1.20.1-forge:runGametest --console=plain`. Passed means `BUILD SUCCESSFUL` and "All N required tests passed" twice, N never lower than in the task before.
- Commit messages end with `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`. Nothing is pushed.

## Review Focus

1. **A half corner next door taken for a half console.** `matchAt` compares only `FACE`, `FACING` and `zStart`, and a corner's `zStart` is 0 like a back-half console's. In mixed blocks it would link groups that don't touch. Pinned by `SharedBlockGameTests.aGroupDoesNotLeakThroughAMixedBlock` (Task 4).
2. **The first piece is taken and a different block takes over.** The game replaces the block entity; designs, names, frequencies and later saves must survive. Pinned by `takingTheFirstPieceKeepsTheRest` (Task 7).
3. **A piece taken out on the server must vanish on clients.** An update tag without a piece has to remove it, not leave it. Pinned by `aTagWithFewerPiecesDropsThem` (Task 2).
4. **Clicking a full or unfitting block** must not use up the item or change anything. Pinned by `nothingIsPlacedWhereNothingFits` (Task 6).
5. **One design placed four times** gives parts with the same ids; clicks would reach the wrong piece. Pinned by `fourCopiesOfADesignKeepTheirPartsApart` (Task 6).

## Files

| File | Responsibility |
|---|---|
| `panel/Quarters.java` (new) | which quarters of its block a state covers |
| `panel/PiecePlacement.java` (new) | which state a clicked item becomes in a shared block |
| `panel/PanelBlock.java` | properties, joins per piece, adding and taking pieces, mirroring |
| `panel/PanelBlockEntity.java` | the list of pieces: owning, saving, syncing, aiming |
| `panel/ConsolePicker.java` | the "another piece is in the way" test for any body |
| `client/model/ConsoleBakedModel.java`, `client/CreateControllingClient.java` | drawing and tinting every piece |
| `gametest/SharedBlockGameTests.java` (new) | mixed blocks in the world |

Java paths below are under `src/main/java/dev/mccastle91/createcontrolling/`, unit tests under `src/test/java/dev/mccastle91/createcontrolling/`.

---

### Task 1: Drop the joins that can never be

**Files:**
- Modify: `panel/PanelBlock.java` (properties, constructor, `withConnections`, `joinMask`, `withJoins`, `joinedConsoles`, `mirror`), `client/model/ConsoleMesh.java` (`Connections.of`), `panel/CabinetGeometry.java` (`Joins.of`), `panel/FacePaint.java` (`Edges.of`, `Edges.forSide`), `client/ConsolePreview.java`, and the readers in `gametest/CornerGameTests.java` (`flag`, `edges`) and `gametest/HalfPanelGameTests.java:203`
- Test: `panel/StateCountTest.java` (new unit test), `gametest/SharedBlockGameTests.java` (new)

**Interfaces:**
- Produces: `static boolean PanelBlock.connected(BlockState state, BooleanProperty join)`: the value, or false where the block lacks the property. Every reader of `CONNECT_*`/`DIAG_*` uses it. Writers skip a property the state lacks.

- [ ] **Step 1: Write the failing unit test**

```java
private static int states(Block block) {
    return block.getStateDefinition().getPossibleStates().size();
}

@Test
void consolesKeepOnlyTheStatesTheyUse() {
    assertEquals(3072, states(CCContent.CONTROL_PANEL.get()));
    assertEquals(6144, states(CCContent.SURFACE_CABINET.get()));
    assertEquals(192, states(CCContent.OUTER_CORNER_PANEL.get()));
    assertEquals(192, states(CCContent.HALF_CONTROL_PANEL.get()));      // with DOUBLE; Task 8 trades it for MIRRORED
    assertEquals(768, states(CCContent.HALF_OUTER_CORNER_PANEL.get())); // 1536 from Task 8
}
```

- [ ] **Step 2: Run it.** `./gradlew :1.21.1-neoforge:test --tests '*StateCountTest' --console=plain`. Expected: FAIL, 3072 instead of 192.
- [ ] **Step 3: Write the old-world game test** (both versions, unlike the unit tests) `SharedBlockGameTests.consolesFromOlderWorldsLoad`: for `HALF_CONTROL_PANEL` and `COPYCAT_HALF_CONTROL_PANEL`, build the state NBT 0.3.1 wrote (`Name`; `Properties` with `face=floor`, `facing=east`, `half=bottom`, `connect_n/s/e=false`, `connect_w=true`, all four `diag_*=false`). Read it with `BlockState.CODEC.parse(NbtOps.INSTANCE, tag)` and with `NbtUtils.readBlockState`. Assert for both: same block, `FACING` east, `HALF` bottom, `CONNECT_W` true; and that the codec's `error()` is empty.
- [ ] **Step 4: Trim the properties.** In `createBlockStateDefinition`: `DIAG_*` only when neither `BUILDING_HALF` nor `BUILDING_CORNER` is set; `CONNECT_N`/`CONNECT_S` on everything except half consoles (`BUILDING_HALF` without `BUILDING_CORNER`). The constructor's defaults follow. Add `connected` and convert every reader and writer listed under Files.
- [ ] **Step 5: Run the unit tests**, then the full check. Expected: all pass, existing tests' expectations untouched.
- [ ] **Step 6: Commit** "Consoles drop the block states they never use".

---

### Task 2: A list of pieces in place of the twin

Only two half consoles can still be placed together after this task. The behaviour is unchanged.

**Files:**
- Modify: `panel/PanelBlockEntity.java`, `panel/CreatePanelBlockEntity.java`, `panel/PanelBlock.java`, `panel/PanelEditOps.java`, `client/model/ConsoleBakedModel.java`, `client/CreateControllingClient.java`, `client/CCClientHooks.java`, `client/PanelBlockEntityRenderer.java`, `client/PanelDesignerScreen.java`, `compat/create/WrenchablePanelBlock.java`, `compat/computercraft/ConsoleGroup.java`
- Test: `gametest/DoubleHalfPanelGameTests.java`, `gametest/ContraptionGameTests.java`, `gametest/CornerGameTests.java` (names only), `gametest/SharedBlockGameTests.java`

**Interfaces:**
- Produces, on `PanelBlockEntity`:
  - `int slot()`: 1 to 4; a console starts at 1.
  - `boolean isExtra()`: owned by another piece (was `isTwin`).
  - `List<PanelBlockEntity> consoles()`: on the first piece itself, then the extras by slot; on an extra only itself.
  - `@Nullable PanelBlockEntity piece(int slot)`: the piece with that slot, this one included.
  - `@Nullable PanelBlockEntity addPiece(BlockState state)`: a new extra in the lowest free slot, or null with four pieces. No checks on whether it fits.
  - `void removePiece(PanelBlockEntity extra)`.
  - `void pieceStateChanged(PanelBlockEntity extra, BlockState state)` (was `twinStateChanged`).
  - `holding(UUID)`, `addressedBy(CompoundTag)` and `keepPartsApart()` cover all pieces.
  - `TAG_PIECES = "Pieces"`: list of compounds with `TAG_SLOT = "Slot"` (int), `TAG_STATE = "State"` (`NbtUtils.writeBlockState`) and the piece's own `writeData`.
- Produces: `PanelEditOps.KEY_PIECE = "Piece"` (int slot; absent means the first piece). Not `"Slot"`: the frequency ops use that key.
- Produces: `CCClientHooks.OPEN_DESIGNER` as `BiConsumer<BlockPos, Integer>` (position, slot); `OPEN_TWIN_DESIGNER` goes. `new PanelDesignerScreen(BlockPos, int slot)`; the screen finds its console with `piece(slot)` and always sends `KEY_PIECE`.
- Produces: `CreatePanelBlockEntity.PIECES_PROPERTY`, a `ModelProperty<List<PieceModel>>` with `record PieceModel(int slot, BlockState state, ModelData data)`, extras only. `ConsoleBakedModel.SLOT_TINT = 1 << 16`: an extra's copied-block tint index is `slot * SLOT_TINT + index`, the first piece's stays `index`.
- Produces: `PanelBlock.takePiece(Level, BlockPos, PanelBlockEntity taken): ItemStack` (was `takeTwin`), `PanelBlock.addPiece(Level, Player, InteractionHand, BlockHitResult): boolean` (was `addTwin`).

- [ ] **Step 1: Convert the existing tests by name only:** `twin()` → `piece(2)`, `addTwin` → `addPiece`, `takeTwin` → `takePiece`, `PanelBlock.isDouble(state)` → `consoles().size() == 2`, `KEY_TWIN` true → `KEY_PIECE` 2, `TAG_TWIN` → `TAG_PIECES`. Two need more:
  - `theWrenchTakesOutOnlyTheConsoleAimedAt`: the console left keeps slot 2, so the one added after it is `piece(1)`.
  - `aSchematicPaysForBothConsoles`: `ItemRequirement.of(state, blockEntity)` with a real double's block entity instead of the state property.
  - `aCarriedSecondConsoleLosesALinkOutOfRange`: make the second with `carried.addPiece(state)` after `setHost`, `HALF` bottom.
- [ ] **Step 2: Write the new failing tests** in `SharedBlockGameTests`:
  - `aTagWithFewerPiecesDropsThem`: a first piece with two extras; save it; `removePiece` one and save again; load the second tag into an entity loaded from the first. Assert `consoles().size() == 2`, the right slots left, and the surviving piece is the same object as before the load.
  - `slotsAreKeptAndReused`: add extras (slots 2, 3, 4), assert a fifth gives null; remove slot 3; assert `piece(4)` is unchanged and the next `addPiece` returns slot 3.
  - `aLoneConsoleSavesAsBefore`: `saveConsole` of a single half console has neither `Pieces` nor `Slot`.
- [ ] **Step 3: Run the 1.21.1 game tests.** Expected: does not compile (`piece`, `addPiece` missing).
- [ ] **Step 4: Implement the list** in `PanelBlockEntity`. Every method that forwards to `twin` today forwards to each extra: host, level, removed/cleared, ports, position change, ticks, shapes, light, `buildUpdateTag`. Extras load into the existing object with the same slot, so nothing holding it goes stale. On a client, any change in the set of pieces or in a piece's state calls `requestModelDataUpdate()` and `sendBlockUpdated(..., 8)`; this replaces the refresh that hung on `DOUBLE`. An item never carries `Pieces` or `Slot`.
- [ ] **Step 5: Remove `DOUBLE`, `isDouble`, `twinState`** and everything named twin. `addPiece` works out the second half console's state as today (half opposite the first; facing along the first's line, the way the player looks) and hands it to `PanelBlockEntity.addPiece`. `fallbackShape` describes the first piece alone (a known limit in the spec). Set the half console's count in `StateCountTest` to 96 until Task 8.
- [ ] **Step 6: Post the place event.** No world state changes any more, so before adding anything on the server, `PanelBlock.addPiece` calls `EventHooks.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, pos), hit.getDirection())` on NeoForge, `ForgeEventFactory.onBlockPlace` with the same arguments on Forge, and returns false when it returns true. `aClaimKeepsASecondConsoleOut` proves it.
- [ ] **Step 7: Convert the model, tint handler, renderer, designer, wrench and `ConsoleGroup`** to the interfaces above. The mesh cache key holds the slot only when a copied block is drawn, 0 otherwise. `ConsoleGroup` keeps its `second` field for now (`slot() != 1`); Task 9 changes it.
- [ ] **Step 8: Check nothing is left:** `grep -rniE "twin|isDouble" src/main/java src/test/java` prints nothing.
- [ ] **Step 9: Full check, then commit** "Consoles in one block are a list, not a twin".

---

### Task 3: Quarters

**Files:**
- Create: `panel/Quarters.java`
- Test: `panel/QuartersTest.java`

**Interfaces:**
- Produces:
  - `static int Quarters.of(BlockState state)`: 4-bit mask in world directions. On a floor or ceiling bit 0 = (x low, z low), 1 = (x high, z low), 2 = (x low, z high), 3 = (x high, z high). On a wall the same with y in place of z, and the horizontal axis along the wall in place of x. 15 for whole consoles, whole corners and cabinets.
  - `static int Quarters.at(BlockState state, Vec3 local)`: the single bit of the quarter holding a block-local point; a coordinate of exactly 0.5 counts as high.
  - `static Vec3 Quarters.centre(BlockState state, int bit)`: that quarter's block-local centre, 0.5 on the third axis.
  - `static double Quarters.distance(BlockState state, Vec3 local)`: blocks from the point to the nearest covered quarter in that plane, 0 inside.

- [ ] **Step 1: Write the failing tests:**
  - `aHalfConsoleCoversTheHalfItStandsIn`: for floor, ceiling and wall, every facing, both halves: `Integer.bitCount` is 2, and the covered quarters' centres are exactly those inside `ConsoleShapes.collision(state, flat fitted shape).bounds()`.
  - `aHalfCornerCoversItsPlan`: for both kinds, floor and ceiling, all facings, all four sizes: bit counts SHORT 1, OFFSET and OFFSET_MIRRORED 2, LONG 3, and the same check against the collision boxes (any box holding the centre).
  - `wholeBlocksCoverEverything`: 15.
  - `everyMixOfTheDesignFits`: count unordered pairs of floor placements (8 half consoles, 32 half corners) with `(a & b) == 0`: 208, of which 88 have `(a | b) == 15`.
- [ ] **Step 2: Run them.** Expected: does not compile.
- [ ] **Step 3: Implement**: take each quarter's centre through `ConsoleOrientation.of(state).unapply` and test the model point against the half's span (`PanelBlock.fitShape(state, ConsoleShape.FLAT)`, `zStart`/`zEnd`) or the corner's `planPolygon`s. Make `PanelBlock.insidePolygon` package-private and reuse it.
- [ ] **Step 4: Run the unit tests.** Expected: PASS.
- [ ] **Step 5: Full check, then commit** "Which quarters of its block a console covers".

---

### Task 4: Joins go piece by piece

**Files:**
- Modify: `panel/PanelBlock.java` (`joins`, `matchAt`, `joinedConsoles`, `toggleEdge`, `updateShape`, `refreshConnections`), `compat/create/CopycatConsoleBlock.java` (`getAppearance`)
- Test: `gametest/SharedBlockGameTests.java`

**Interfaces:**
- Consumes: `PanelBlockEntity.addPiece(BlockState)`, `consoles()`; `PanelBlock.connected`.
- Produces:
  - `private Placed partner(BlockGetter level, Placed me, BlockPos pos, int mx, int mz)`: the console `me` joins across that model step, or null. For each neighbouring piece: the corner rule if either of *the two* is a corner (no diagonals), else the ordinary rule. `joins` is `partner(...) != null`; `joinedConsoles` follows an edge flag to `partner`.
  - `static PanelBlockEntity PanelBlock.pieceMeeting(BlockGetter level, BlockPos pos, BlockState queryState, @Nullable BlockPos queryPos)`: the piece at `pos` whose face continues the asking console's: same placement for two half consoles, equal `edgeFace` where either is a corner; the first piece if none does.
- Test helper produced: `static PanelBlockEntity mixed(GameTestHelper, BlockPos, BlockState first, BlockState... extras)`: places the first, adds the extras directly, all at 15 degrees with front 2, refreshes connections, returns the first.

- [ ] **Step 1: Write the failing tests:**
  - `eachPieceOfAMixedBlockJoinsItsOwnRun`: a long and a short outer corner filling one block, with the four half-console runs they meet, two per joined side. Assert each corner piece's joined flags are true, and `joinedConsoles` from each run holds exactly the pieces of its own ring (3 consoles).
  - `aRunGoesPastTheFirstPiece`: a block whose first piece is a half corner and whose extra is a half console, beside another half console in line with the extra. Assert the two half consoles join both ways (this fails today: the neighbour's first piece decides the rule).
  - `aGroupDoesNotLeakThroughAMixedBlock`: a neighbour block with, first, a half corner that has the same `FACING` as the asking half console and does not meet it, then the half console that does. Assert the group holds the half console and not the corner.
  - `aMixedBlocksEdgeCanBeParted`: `toggleEdge` aimed at the extra parts that pair only; again joins it.
  - `eachPieceShowsItsOwnCopiedBlock`: copycat corner (planks) and half console (glass) in one block; `getAppearance` asked by each one's neighbour gives its own block.
- [ ] **Step 2: Run them.** Expected: FAIL on the second, third and fifth at least.
- [ ] **Step 3: Implement.** `matchAt` skips corners and other blocks. A piece's connections are always computed by the piece's own block (`(PanelBlock) piece.getBlockState().getBlock()`), never by `this`. `toggleEdge` takes its corner rule from the aimed piece's block and each candidate piece, not from the world's states.
- [ ] **Step 4: Full check, then commit** "Consoles sharing a block join piece by piece".

---

### Task 5: Aiming at any piece

**Files:**
- Modify: `panel/PanelBlockEntity.java` (`consoleAt`), `panel/ConsolePicker.java` (`entersBody`)
- Test: `panel/ConsolePickerBodyTest.java` (new unit test), `gametest/SharedBlockGameTests.java`

**Interfaces:**
- Consumes: `Quarters.at`, `Quarters.distance`.
- Produces: `static double ConsolePicker.entersBody(BlockState state, ConsoleShape shape, Vec3 eye, Vec3 direction)` (package-private): the ray parameter at which the ray enters the body, infinity if it misses or starts inside. A body is one convex prism per side: the plan polygon, from the floor of the block up to that side's sloped face; the nearest entry wins. A half console is one prism with a rectangular plan.

- [ ] **Step 1: Write the failing unit tests:**
  - `aHalfConsolesBodyIsHitAsBefore`: keep today's method in the test as `oldEntersBody`. For floor, ceiling and wall, both halves, angles 0/15/45: 2,000 rays from a fixed-seed `Random`, eyes 1 to 3 blocks from the block centre, aimed at random points in the block. Results equal within 1e-6, infinity included.
  - `aCornersBodyIsHitWhereItsSurfaceIs`: for every half corner kind and size at 30 degrees, a ray straight down over each 1 px cell centre enters at `CornerGeometry.surfaceHeight` there, and misses where that is NaN.
- [ ] **Step 2: Write the failing game tests:**
  - `aPointBelongsToThePieceStandingThere`: four short corners; `consoleAt` over each quarter's centre returns that piece.
  - `aPointOverAnEmptyQuarterBelongsToTheNearestPiece`: two short corners in diagonal quarters; a point 1 px into an empty quarter beside one of them returns that one.
  - `clicksReachThePartsOfEveryPiece`: long + short; a switch on each side of each piece; clicking from in front of each turns on exactly that switch.
- [ ] **Step 3: Implement.** `consoleAt`: with one piece, itself. Otherwise the pieces within `PanelBlock.BETWEEN` of the smallest `Quarters.distance`; if several, the only one whose body reaches the point, else the one covering `Quarters.at`.
- [ ] **Step 4: Full check** (`theTallerConsolesBackWallIsItsOwn` and `theNearConsoleHidesThePartsBehindIt` must pass unchanged), then **commit** "Aiming finds the right piece in a shared block".

---

### Task 6: Placing

**Files:**
- Create: `panel/PiecePlacement.java`
- Modify: `panel/PanelBlock.java` (`addPiece`), `registry/CCContent.java` (the four half corner blocks take `HalfConsoleItem::new`), `item/HalfConsoleItem.java` (comment)
- Test: `panel/PiecePlacementTest.java` (new unit test), `gametest/SharedBlockGameTests.java`

**Interfaces:**
- Consumes: `Quarters.of`, `Quarters.centre`.
- Produces: `static @Nullable BlockState PiecePlacement.find(BlockState fresh, int taken, int quarter, boolean keepsSize, Vec3 look)`: the state that covers `quarter` without touching `taken`, or null. `fresh` is what the item would become in an empty block. First match wins:
  1. **Half console on a floor or ceiling:** the four facings by how far each points along `look`, most first; for each, the `HALF` that covers `quarter`. **On a wall:** `fresh`'s facing only.
  2. **Half corner:** `fresh`; then `fresh`'s facing with sizes LONG, OFFSET, OFFSET_MIRRORED, SHORT; then facings clockwise, counter-clockwise and opposite, each with the sizes in that order. With `keepsSize`, only `fresh`'s size at every facing.

- [ ] **Step 1: Write the failing unit tests:**
  - `aFreeBlockGivesTheFreshState`: `taken` 0 returns `fresh` for every half corner state whose quarters hold `quarter`.
  - `aHalfConsoleFillsTheOtherHalf`: with a north-facing back half taken, a look 30 degrees off south gives south, 30 degrees off north gives north, always in the free half (today's rule); a look due east still gives a state in the free half.
  - `aCornerShrinksBeforeItTurns`: `fresh` LONG with one of its other quarters taken gives an OFFSET size with the same facing.
  - `aCornerTurnsWhenNoSizeFits`: three quarters taken always gives a SHORT covering the fourth.
  - `aDesignedCornerKeepsItsSize`: LONG with `keepsSize` and any quarter it would need taken at every facing gives null.
  - `whateverIsFoundFits`: for every `fresh`, `taken` and free `quarter`, a non-null result covers `quarter` and has `(Quarters.of(result) & taken) == 0`.
- [ ] **Step 2: Implement `find`**, run the unit tests. Expected: PASS.
- [ ] **Step 3: Write the failing game tests**, placing only with `ItemStack.useOn` on the supporting block:
  - `everyMixCanBeBuiltByClicking`: long + short; half + half; half + 2 short; 4 short; offset + half. On a floor and on a ceiling. Assert each block's masks add up to 15 and one item was used per click.
  - `nothingIsPlacedWhereNothingFits`: a click in a taken quarter; any click on a full block; a designed long corner beside a half console; a copycat half into a regular block; a whole console and a whole corner into a free half. Assert the item count, `consoles().size()` and the block are unchanged.
  - `aClaimKeepsEveryLaterPieceOut`: with a claim on the block, the second, third and fourth short corner are each refused and not used up.
  - `fourCopiesOfADesignKeepTheirPartsApart`: one designed short corner item placed four times: four parts, four different ids, and the first piece's id is the original.
- [ ] **Step 4: Implement `PanelBlock.addPiece`.** Accept half consoles and half corners. Conditions: the held block has the same class as the block there and both are half pieces; the click is on the supporting surface; the clicked quarter is free; the player may build. `fresh` comes from `block.getStateForPlacement(new BlockPlaceContext(player, hand, stack, hit))`, null refuses; `look` is mapped by `BlockSpace.direction` as today; `keepsSize` is `ConsoleItemContents.rememberedSize() != null`. The event goes out only once a state is found, before anything changes. A wall piece starts flat, as today.
- [ ] **Step 5: Full check** (all of `DoubleHalfPanelGameTests` unchanged), then **commit** "Half corners share a block with whatever fits".

---

### Task 7: Taking, breaking, copying

**Files:**
- Modify: `panel/PanelBlock.java` (`takePiece`, `getDrops`, `getCloneItemStack`), `compat/create/WrenchablePanelBlock.java` (`getRequiredItems`, `onSneakWrenched`)
- Test: `gametest/SharedBlockGameTests.java`

**Interfaces:**
- Consumes: `consoles()`, `slot()`, `removePiece`, `saveConsole`, `loadDesign`.
- Produces: `takePiece` works for any slot, including when another block takes over.

- [ ] **Step 1: Write the failing tests** on half console + short outer + short inner corner, each with a named, linked switch:
  - `anyPieceCanBeTaken`: for each slot, on a fresh block, sneak-wrench that piece. Assert the item is that piece's own block with its design, and the others keep slot, state, name and parts.
  - `takingTheFirstPieceKeepsTheRest`: take slot 1. Assert the world's block is the corner from slot 2; its slot is still 2; switching it still lights a lamp on its frequency; and the block saves and loads with both pieces. Then take slots 2 and 3: the block is empty.
  - `aBrokenBlockDropsEveryPiece`: `destroyBlock` drops one of each item, each with its own design.
  - `pickingCopiesThePieceAimedAt`: the clone stack for each piece is its own item with its design.
  - `aSchematicPaysForEveryPiece`: the requirement lists one of each item.
- [ ] **Step 2: Run them.** Expected: FAIL (wrong items; pieces lost when the first is taken).
- [ ] **Step 3: Implement.** Taking the first piece has one path whatever the blocks: save the remaining pieces, set the world's block to the lowest remaining slot's state, then load them into the block entity found there afterwards. Taking the last piece removes the block. Items come from each piece's own block, never `asItem()` of the block in the world.
- [ ] **Step 4: Full check, then commit** "Every piece of a shared block comes out as itself".

---

### Task 8: Rotating and mirroring

**Files:**
- Modify: `panel/PanelBlock.java` (`MIRRORED`, `mirror`), `panel/PanelBlockEntity.java` (saving, loading, `setBlockState`)
- Test: `panel/StateCountTest.java`, `gametest/SharedBlockGameTests.java`, `gametest/ContraptionGameTests.java`

**Interfaces:**
- Produces:
  - `PanelBlock.MIRRORED`, a boolean property `mirrored`, default false, on half consoles and half corners only. `mirror()` flips it for any mirror but `NONE`. Nothing reads it except the next method.
  - `static BlockState PanelBlock.carried(BlockState piece, BlockState before, BlockState after)`: `piece` turned the way the first piece went from `before` to `after`. Different `MIRRORED`: mirror `piece` with `LEFT_RIGHT`, then rotate both by the turn that brings the mirrored `before` to `after`'s `FACING`. Same `MIRRORED`: only the rotation.
  - Saved with `Pieces`, only when there are extras: `PiecesFacing` (the first piece's `FACING` name) and `PiecesMirrored`.

- [ ] **Step 1: Set `StateCountTest`** to 192 for half consoles and 1536 for half corners. Run it. Expected: FAIL.
- [ ] **Step 2: Write the failing game tests:**
  - `aTurnedOrMirroredCopyKeepsItsArrangement`: for the mixes long + short, half + 2 short and offset + half, on floor and ceiling, for every `Mirror` and `Rotation`: turn only the world state with `state.mirror(m).rotate(r)` (the order structures use), load the untouched saved data under it, and compare with each piece's own `mirror(m).rotate(r)` applied by hand. Assert equal `FACING`, `SIZE` or `HALF`, and quarters.
  - `aBlockTurnedInPlaceTurnsItsPieces`: `setBlock` with the state rotated a quarter; the extras' quarters turn with it.
  - `mirroringTwiceChangesNothing`.
  - `ContraptionGameTests.everyPieceRidesAlong`: half console + 2 short corners on the test elevator, a switch on each; click each on the ride; after disassembly all three are on and in their quarters.
- [ ] **Step 3: Implement**, on load and in `setBlockState`, both through `carried`.
- [ ] **Step 4: Full check, then commit** "Shared blocks turn and mirror whole".

---

### Task 9: Computers and documents

**Files:**
- Modify: `compat/computercraft/ConsoleGroup.java`, `cc-tests/ccmirror.lua:31`, `cc-tests/ccunlinked.lua:46`, `README.md` (lines 69, 132, 138, 144), `ARCHITECTURE.md` ("Double half consoles", "Corner consoles"), `docs/feature-list.md`, `CLAUDE.md`
- Test: `gametest/SharedBlockGameTests.java`

**Interfaces:**
- Produces: console tables carry `slot` (a number) when it isn't 1; `second` is gone. Selecting by `x`, `y`, `z` with `slot` finds that piece, without it the block's first console. An unknown slot fails with `No joined console in slot 3 at 1, 2, 3`.

- [ ] **Step 1: Write the failing test** `aComputerTellsEveryPieceApart`: four short corners; `select(first, describe(piece)) == piece` for each; a table without `slot` gives the first piece; slot 3 after taking it out throws with the message above.
- [ ] **Step 2: Implement**, and change the two Lua programs from `second` to `slot`.
- [ ] **Step 3: Documents.** README: the "Two half consoles in one block" entry becomes "Half pieces share a block", with what fits, how the clicked quarter decides, and what taking and breaking do; `slot` in the computer tables. ARCHITECTURE: the pieces list, slots, `Quarters`, `PiecePlacement`, taking the first piece, `MIRRORED`, and the known limits from the spec. CLAUDE.md: one dated status entry with what was and wasn't seen in-game.
- [ ] **Step 4: Full check, plus the optional mods,** as separate runs: `:1.21.1-neoforge:runGametest -Pcables`, `:1.20.1-forge:runGametest -Pships`, and both versions with `-Pcurios`. Expected: all pass.
- [ ] **Step 5: Commit** "Computers and docs for shared console blocks".

---

## For the author to look at afterwards

No test draws anything. In the dev client: every filling mix on a floor and a ceiling; seams and walls between pieces; copycat pieces with different blocks, tinted ones (grass, leaves) in slots 2 to 4; a piece appearing and disappearing at once when added or taken; the designer opened on each piece; and whether the new piece lands where you expected, above all when it had to turn or change size to fit.
