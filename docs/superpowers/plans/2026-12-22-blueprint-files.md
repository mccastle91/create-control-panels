# Blueprint Files Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Save a Console Blueprint's design to a named file and load it onto a blueprint in any world.

**Architecture:** `BlueprintFile` (server-safe) turns a `PanelLayout` into file bytes and back, doing all checking. The client's `BlueprintLibrary` stores those bytes in a folder. Loading sends the same bytes to the server as a new `load` op in the existing `BlueprintEditPayload`, and the server decodes them again.

**Tech Stack:** Java 17-compatible source, Stonecutter (Forge 1.20.1, NeoForge 1.21.1), Create 6, JUnit 5, Minecraft game tests.

**Spec:** `docs/superpowers/specs/2026-12-22-blueprint-files-design.md`

## Global Constraints

- Work on a new branch `blueprint-files` cut from `main`. Do not push, merge or release.
- Shared code compiles at Java 17: no switch patterns. Version differences go through `util/McCompat` or Stonecutter comments.
- `BlueprintFile` and `PortableStacks` must not reference client classes.
- Folder `console_blueprints` in the game directory; extension `.nbt`; `Format` is `1`; at most 30,000 bytes on disk and 2 MiB (2,097,152) unpacked.
- Names: letters, digits, spaces, `_`, `-`; at most 64 characters.
- Stacks are written as `{id, Count: 1b, count: 1}`.
- Every new text goes in both `en_us.json` and `fr_fr.json`.
- Set `JAVA_HOME` to the JDK in `~/.jdks` before running Gradle, from the `Create Controlling` folder.

## Review Focus

1. A file cut short or not NBT at all (a bad download): refused with a message, drawing unchanged. Task 1.
2. A small file that unpacks to something huge: refused without using the memory. Task 1.
3. A design saved with mods the other player lacks: the rest loads, and the missing parts and items are counted. Task 1.
4. A name differing only in case from an existing file, on Windows: treated as taken. Task 3.
5. The blueprint leaves the player's hand while a window is open: the window closes and nothing is loaded. Task 4, checked in game.

---

### Task 1: File format and checked loading

**Files:**
- Create: `src/main/java/dev/mccastle91/createcontrolling/panel/PortableStacks.java`
- Create: `src/main/java/dev/mccastle91/createcontrolling/panel/BlueprintFile.java`
- Modify: `src/main/java/dev/mccastle91/createcontrolling/util/McCompat.java`
- Test: `src/test/java/dev/mccastle91/createcontrolling/panel/BlueprintFileTest.java`

**Interfaces:**
- Consumes: `PanelLayout.save/load/addElement/isAreaFree/faceDepth/maxElements`, `KeySwitchElement.renew()`, `ActorSwitchElement.acceptsFilter(ItemStack)`.
- Produces:
  - `McCompat.nbtAccounter(long maxBytes) -> NbtAccounter` (`NbtAccounter.create` on 1.21, the constructor on 1.20.1)
  - `PortableStacks.normalize(CompoundTag root) -> int`: edits in place, returns how many stacks were removed
  - `BlueprintFile.FORMAT = 1`, `MAX_FILE_BYTES = 30_000`, `MAX_UNPACKED_BYTES = 2_097_152L`
  - `BlueprintFile.encode(PanelLayout, HolderLookup.Provider) throws BlueprintFile.BadFile -> byte[]`
  - `BlueprintFile.decode(byte[], HolderLookup.Provider) throws BlueprintFile.BadFile -> Loaded`
  - `BlueprintFile.partCount(byte[]) throws BadFile -> int`: elements listed in the file, without building them
  - `record Loaded(PanelLayout layout, int partsLeftOut, int itemsLeftOut)`
  - `class BadFile extends Exception` with `Reason reason()`; `enum Reason { UNREADABLE, NEWER, TOO_LARGE }`

- [ ] **Step 1: Write the failing tests**

Bootstrap as `PanelLayoutSerializationTest` does. Build raw files in the tests with a local helper `gzip(CompoundTag)`.

| Test | Asserts |
|---|---|
| `aDesignComesBackAsItWasDrawn` | A half-panel layout (`setFaceDepth(8)`) with paint, a named cyan button at (1,1), a label and a lamp: same types, positions, colours, name, label text, paint cells and `isHalf()`; both left-out counts 0 |
| `aFileOwnsNoItemsAndNoIds` | A button with `setPaid(List.of(new ItemStack(Items.STONE_BUTTON)))`: loaded `paid()` is empty, and its id differs from the original's |
| `stacksAreReadableByBothVersions` | After `normalize`, a frequency saved from a renamed gold ingot equals exactly `{id:"minecraft:gold_ingot", Count:1b, count:1}`, with `Count` a `ByteTag` and `count` an `IntTag`; `McCompat.loadStack` of it is a gold ingot |
| `missingItemsAreLeftOutAndCounted` | First frequency item `nomod:thing`, second redstone: `itemsLeftOut` 1, first slot empty, second is redstone |
| `unknownPartsAreLeftOutAndCounted` | Types `nomod:dial` and `lamp`: one lamp, `partsLeftOut` 1 |
| `partsThatDoNotFitAreLeftOut` | Two buttons at (1,1): one kept, one left out. On a half-panel file, a lamp at y 12: left out. A part with `X` NaN never ends up outside 1..15 px |
| `partsOverTheLimitAreLeftOut` | `CCConfig.maxElementsPerPanel` set to 1 (restored in `finally`), two parts that fit: one kept, one left out |
| `aKeySwitchGetsANewCut` | A key switch with a cut and its key out: loaded `cut()` is null and `keyIn()` true |
| `badFilesAreRefused` | Empty array, random bytes, and a valid file cut in half: `UNREADABLE`. `Format` 2: `NEWER`. No `Format` or no `Layout`: `UNREADABLE`. 30,001 bytes: `TOO_LARGE` |
| `aFileThatUnpacksHugeIsRefused` | A gzipped tag holding an 8 MiB byte array is under 30,000 bytes and throws `BadFile` |

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :1.21.1-neoforge:test --tests "*BlueprintFileTest"`
Expected: compilation fails, `BlueprintFile` not found.

- [ ] **Step 3: Implement `PortableStacks.normalize`**

Walk compounds and lists recursively. A compound counts as a stack if it has a string `id` and a numeric `Count` or `count`. If `BuiltInRegistries.ITEM` has the id, replace the contents with the portable form; otherwise remove the compound from its parent and count it. Don't descend into a stack.

- [ ] **Step 4: Implement `BlueprintFile`**

- `encode`: save the layout, remove `Paid` and `Id` from every element, normalize, wrap with `Format`, gzip. Over 30,000 bytes throws `TOO_LARGE`.
- `decode`: check the byte length, then read with `NbtIo.read(DataInput, NbtAccounter)` through a `GZIPInputStream`. Any `IOException` or `RuntimeException` while reading becomes `UNREADABLE`.
- Strip `Paid` and `Id` and normalize again on decode: a file can be edited by hand.
- Load the layout with an empty `Elements` list for its depth and paint. Then run each element tag through `PanelLayout.load` in a one-element copy, which keeps the old bar meter conversion. Keep the part only if it loaded, the layout is under `PanelLayout.maxElements()`, and `isAreaFree` accepts it. A part whose loading throws a `RuntimeException` is left out. Once the layout is full, count the rest without loading them.
- Call `renew()` on key switches. Clear an Actor Switch filter that `acceptsFilter` refuses, and count it as an item left out.

- [ ] **Step 5: Run the tests**

Run: `./gradlew :1.21.1-neoforge:test --tests "*BlueprintFileTest"`
Expected: PASS, 10 tests.

- [ ] **Step 6: Commit**

`git commit -m "Blueprint file format, checked on loading"`

### Task 2: Loading on the server

**Files:**
- Modify: `src/main/java/dev/mccastle91/createcontrolling/panel/PanelEditOps.java` (constants)
- Modify: `src/main/java/dev/mccastle91/createcontrolling/item/PanelBlueprintItem.java` (`edit`)
- Test: `src/main/java/dev/mccastle91/createcontrolling/gametest/BlueprintGameTests.java`

**Interfaces:**
- Consumes: `BlueprintFile.encode/decode` from Task 1.
- Produces: `PanelEditOps.OP_LOAD = "load"`, `PanelEditOps.KEY_FILE = "File"` (a byte array holding the file).

- [ ] **Step 1: Write the failing game tests**

- `blueprintLoadsAFileForFreeAndStillChargesToBuild`: encode a lamp and a large lamp, apply `OP_LOAD` with `PanelBlueprintItem.edit` to a blueprint already holding a button. It returns true and `partCount` is 2. A sneak-click on a console with no lamps in the inventory builds nothing; with 3 redstone lamps it builds and takes all 3.
- `blueprintRefusesABadFile`: `OP_LOAD` with 20 junk bytes returns false, and the blueprint still holds its button.
- `blueprintFileStacksLoadOnThisVersion`: a hand-built file whose lamp has `First` `{id:"minecraft:redstone", Count:1b, count:1}` loads with redstone as its first frequency. This is the cross-version check, since the suite runs on both.

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :1.21.1-neoforge:runGametest`
Expected: compilation fails, `OP_LOAD` not found.

- [ ] **Step 3: Handle `OP_LOAD` in `PanelBlueprintItem.edit`**

Beside the `OP_CLEAR` case. On `BadFile`, return false and leave the stack alone. Keep it out of `applyToLayout`, so a console can never be loaded onto directly without paying.

- [ ] **Step 4: Run on both versions**

Run: `./gradlew :1.21.1-neoforge:runGametest`, then `./gradlew :1.20.1-forge:runGametest`
Expected: all game tests pass on both.

- [ ] **Step 5: Commit**

`git commit -m "Load a blueprint file onto a held blueprint"`

### Task 3: The folder

**Files:**
- Create: `src/main/java/dev/mccastle91/createcontrolling/client/BlueprintLibrary.java`
- Test: `src/test/java/dev/mccastle91/createcontrolling/client/BlueprintLibraryTest.java`

**Interfaces:**
- Consumes: `BlueprintFile.partCount`, `MAX_FILE_BYTES`, `BadFile`.
- Produces:
  - `new BlueprintLibrary(Path folder)`; the class uses no Minecraft client classes, so tests can run it on a temp folder
  - `static String cleanName(String typed)`: the usable name, or `""` if there is none
  - `boolean exists(String name)`, `void save(String name, byte[] file) throws IOException`
  - `List<Entry> list() throws IOException`, `byte[] read(Entry) throws IOException, BadFile`
  - `Path folder() throws IOException`: creates it if missing
  - `record Entry(String name, Path path, int parts)`, with `parts` -1 if the file can't be read

- [ ] **Step 1: Write the failing tests** (JUnit `@TempDir`)

- `namesAreMadeSafe`: `"../a/b"` gives `"ab"`; `"  Reactor desk "` gives `"Reactor desk"`; `"Poste élec"` is unchanged; `"con"`, `"LPT1"`, `"..."` and `""` give `""`; 80 letters give 64.
- `savesAndReadsBack`: the folder doesn't exist beforehand; the bytes read back equal those saved, and `exists` is true.
- `aNameDifferingOnlyInCaseIsTaken`: after saving `Desk`, `exists("desk")` is true on every system.
- `listsByNameAndMarksBadFiles`: with `b`, `A`, a junk `c.nbt`, `notes.txt` and a subfolder, the list is `A, b, c` and `c` has parts -1.
- `anOversizedFileIsNotReadIn`: a 5 MB `.nbt` lists with parts -1, and `read` throws `BadFile` `TOO_LARGE`.

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :1.21.1-neoforge:test --tests "*BlueprintLibraryTest"`
Expected: compilation fails, `BlueprintLibrary` not found.

- [ ] **Step 3: Implement `BlueprintLibrary`**

Check the size before reading a file. Save to a temporary file in the same folder, then move it into place, so a crash can't leave half a file. When replacing a name that differs only in case, write over the existing file. Sort without regard to case.

- [ ] **Step 4: Run the tests**

Run: `./gradlew :1.21.1-neoforge:test --tests "*BlueprintLibraryTest"`
Expected: PASS, 5 tests.

- [ ] **Step 5: Commit**

`git commit -m "Folder of saved console blueprints"`

### Task 4: Save and Load windows

**Files:**
- Create: `src/main/java/dev/mccastle91/createcontrolling/client/BlueprintSaveScreen.java`
- Create: `src/main/java/dev/mccastle91/createcontrolling/client/BlueprintLoadScreen.java`
- Modify: `src/main/java/dev/mccastle91/createcontrolling/client/PanelDesignerScreen.java` (footer in `init`, `updateVisibility`, `renderMaterials`, `send`)
- Modify: `src/main/resources/assets/create_controlling/lang/en_us.json`, `fr_fr.json`
- Modify: `README.md`, `ARCHITECTURE.md`, `docs/feature-list.md`, `docs/api.md`

**Interfaces:**
- Consumes: everything produced by Tasks 1 to 3.
- Produces: package-private `PanelDesignerScreen.loadFile(byte[] file, BlueprintFile.Loaded preview)`, which sends `OP_LOAD`, clears the selection and sets the left-out notice.

- [ ] **Step 1: Add the texts**

Keys start with `gui.create_controlling.`:

| Key | English | French |
|---|---|---|
| `blueprint_save` | Save | Enregistrer |
| `blueprint_save.tooltip` | Saves this design as a file, for other worlds and players | Enregistre ce design dans un fichier, pour d'autres mondes et joueurs |
| `blueprint_load` | Load | Charger |
| `blueprint_load.tooltip` | Puts a saved design on this blueprint | Place un design enregistré sur ce plan |
| `blueprint_save.title` | Save Blueprint | Enregistrer le plan |
| `blueprint_load.title` | Load Blueprint | Charger un plan |
| `blueprint_file.name` | Name | Nom |
| `blueprint_file.replace` | Replace? | Remplacer ? |
| `blueprint_file.replace_drawing` | Replace drawing? | Remplacer le dessin ? |
| `blueprint_file.cancel` | Cancel | Annuler |
| `blueprint_file.open_folder` | Open Folder | Ouvrir le dossier |
| `blueprint_file.refresh` | Refresh | Actualiser |
| `blueprint_file.parts` | %s parts | %s composants |
| `blueprint_file.none` | No saved blueprints yet | Aucun plan enregistré |
| `blueprint_file.unreadable` | This file can't be read | Ce fichier est illisible |
| `blueprint_file.newer` | Made by a newer version of Create Controlling | Créé par une version plus récente de Create Controlling |
| `blueprint_file.too_large` | This design is too large for a file | Ce design est trop grand pour un fichier |
| `blueprint_file.io_error` | Couldn't use the blueprints folder. See the game log | Impossible d'utiliser le dossier des plans. Consultez le journal du jeu |
| `blueprint_file.left_out` | Left out, missing here or not fitting: %1$s parts, %2$s items | Omis, absents ici ou mal placés : %1$s composants, %2$s objets |

- [ ] **Step 2: Add the footer buttons**

Only on a blueprint: Save at `paletteX + 60`, 58 wide, and Load at `canvasX`, 58 wide, on Clear's row. Save is active only while `!blueprintLayout.isBlank()`.

- [ ] **Step 3: Build the two windows**

- Both take the parent `PanelDesignerScreen` and the `InteractionHand`, use `ConsoleGui.window` with `CasingTheme.BLUEPRINT` and `ThemedButton`, don't pause the game, and go back to the parent on Cancel or Escape.
- Each tick, if that hand holds no `PanelBlueprintItem`, close to the game.
- The library's folder is `Minecraft.getInstance().gameDirectory.toPath().resolve("console_blueprints")`.
- Save: encode when the button is pressed, from the stack in the hand. Enter does what the button does. The button is off while `cleanName` gives `""`. Typing resets **Replace?**.
- Load: 8 rows, scrolled with the wheel (the method's arguments differ by version). Double-click does what the button does. Unreadable rows can't be picked. Changing the selection resets **Replace drawing?**.
- Load decodes the file on the client for the counts, then calls `parent.loadFile`. `BadFile` and `IOException` show their message in the window, and `IOException` is logged.
- Open Folder creates the folder first, then uses `Util.getPlatform().openFile`.

- [ ] **Step 4: Show what was left out**

`loadFile` sets a notice only if either count is above 0. `renderMaterials` draws it in place of the hint. `send` clears it for any other edit.

- [ ] **Step 5: Update the docs**

README: Save, Load, the folder, and that item names and enchantments aren't kept. ARCHITECTURE: format, `load` op, double decode, and the corner merge note from the spec. `docs/api.md`: add-on parts should save stacks with `McCompat.saveStack` or in the same `id` and `count` form, and must not use that form for anything else. Feature list: built, not seen in game.

- [ ] **Step 6: Build and test everything**

Run: `./gradlew build`, then both `runGametest` tasks.
Expected: BUILD SUCCESSFUL and all tests pass on both versions.

- [ ] **Step 7: Commit**

`git commit -m "Save and load blueprints from the designer"`

- [ ] **Step 8: Hand the author this in-game list**

On each version: save a painted design, load it in another world, load over a drawing, replace a file, open the folder, and drop the blueprint with a window open. Then load one file on the other Minecraft version, and check both windows in French at the smallest window size.
