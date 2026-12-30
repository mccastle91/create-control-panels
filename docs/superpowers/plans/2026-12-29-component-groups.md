# Component Groups Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The designer's part list shows its 44 parts in nine titled groups.

**Architecture:** `PaletteGroup` says which group a part is in and in what order. `PaletteList` turns that and the search text into titles and tiles with positions, and answers what is under a point; it draws nothing, so unit tests cover it. `PanelDesignerScreen` draws what `PaletteList` holds and drops its own index arithmetic.

**Tech Stack:** Java 17 source, Stonecutter (1.20.1-forge / 1.21.1-neoforge), JUnit 5 in `src/test` (1.21.1 only).

**Spec:** `docs/superpowers/specs/2026-12-29-component-groups-design.md`

## Global Constraints

- Shared code compiles at Java 17: no switch patterns, no record patterns.
- Titles only, no description. English titles exactly: Buttons, Switches, Dials, Levers & Sliders, Lamps, Meters, Text Displays, Labels, Contraptions, Add-ons.
- French titles exactly: Boutons, Interrupteurs, Commandes rotatives, Leviers et curseurs, Voyants, Indicateurs, Afficheurs de texte, Étiquettes, Contraptions, Extensions.
- Part ids, registration order (`PanelElements`) and the add-on API do not change.
- Branch `component-groups`. Keep each file's line endings. Nothing is merged or pushed.
- Run from `Create Controlling` with `export JAVA_HOME="C:/Users/mccle/.jdks/jdk-21.0.11+10"`.
- Commit messages end with `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.

## Review Focus

1. **A click between groups or on a title** must hit no part, and one after an odd group must hit the right part. Pinned by `aPointFindsTheTileUnderIt` (Task 2).
2. **A new part nobody grouped** must still be in the list, and the tests must say so. Pinned by `everyPartOfTheModHasOneGroup` and `aPartWithoutAGroupIsStillShown` (Task 1).
3. **Searching "lever"** must not bring the sliders along because of the title. Pinned by `aWordOfATitleBringsItsGroup` (Task 2).
4. **French "et"** in "Leviers et curseurs" must not bring that group. Pinned by the same test.
5. **A search typed after scrolling down** must not leave the list scrolled past its end. The search box already resets the offset and `ScrollBar.size` clamps it; Task 3 keeps both, and its in-game list checks it.

## Files

| File | Responsibility |
|---|---|
| `client/PaletteGroup.java` (new) | the groups, their parts and titles |
| `client/PaletteList.java` (new) | search, positions, what is under a point |
| `client/PanelDesignerScreen.java` | draws the list; loses `shownTypes`, `tileX`, `tileY`, `tileAt`, `matches` |
| `lang/en_us.json`, `lang/fr_fr.json` | ten titles each |

Java paths are under `src/main/java/dev/mccastle91/createcontrolling/`, tests under `src/test/java/dev/mccastle91/createcontrolling/`, lang files under `src/main/resources/assets/create_controlling/`.

---

### Task 1: The groups

**Files:**
- Create: `client/PaletteGroup.java`
- Modify: `lang/en_us.json`, `lang/fr_fr.json` (after `gui.create_controlling.search_none`)
- Test: `client/PaletteGroupTest.java`

**Interfaces:**
- Produces: `enum PaletteGroup` (package-private) with `BUTTONS, SWITCHES, DIALS, LEVERS, LAMPS, METERS, TEXT, LABELS, CONTRAPTIONS, ADD_ONS`; `List<PanelElementType<?>> parts()` (empty for `ADD_ONS`); `static PaletteGroup of(PanelElementType<?> type)`; `String titleKey()`.

- [ ] **Step 1: Write the failing tests.** `@BeforeAll`: `SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); PanelElements.init();` and `stray = PanelElementType.register("grouptest:part", ButtonElement::new, 3, 3, 1)`.

```java
@Test
void everyPartOfTheModHasOneGroup() {
    for (PanelElementType<?> type : PanelElementType.all()) {
        if (type.id().contains(":"))
            continue; // an add-on's
        long groups = Arrays.stream(PaletteGroup.values()).filter(group -> group.parts().contains(type)).count();
        assertEquals(1, groups, type.id() + " belongs in one group of PaletteGroup");
    }
}

@Test
void aPartWithoutAGroupIsStillShown() {
    assertEquals(PaletteGroup.ADD_ONS, PaletteGroup.of(stray));
    assertEquals(PaletteGroup.BUTTONS, PaletteGroup.of(PanelElements.EMERGENCY_STOP));
    assertEquals(PaletteGroup.SWITCHES, PaletteGroup.of(PanelElements.MOMENTARY_TOGGLE));
    assertEquals(PaletteGroup.DIALS, PaletteGroup.of(PanelElements.ROTARY_SELECTOR));
}

@Test
void everyTitleIsTranslated() throws IOException {
    for (String language : new String[] { "en_us", "fr_fr" })
        try (Reader file = new InputStreamReader(PaletteGroup.class.getResourceAsStream(
                "/assets/create_controlling/lang/" + language + ".json"), StandardCharsets.UTF_8)) {
            JsonObject words = JsonParser.parseReader(file).getAsJsonObject();
            for (PaletteGroup group : PaletteGroup.values())
                assertTrue(words.has(group.titleKey()), language + " has no " + group.titleKey());
        }
}
```

- [ ] **Step 2: Run them.** `./gradlew :1.21.1-neoforge:test --tests '*PaletteGroupTest' --console=plain`. Expected: compile error, `PaletteGroup` not found.
- [ ] **Step 3: Write `PaletteGroup`.** Each constant takes its parts as varargs of `PanelElements` constants, in the order of the spec's table. `titleKey()` is `"gui.create_controlling.group." + name().toLowerCase(Locale.ROOT)`. Add the ten keys (`group.buttons` … `group.add_ons`) to both lang files with the titles above.
- [ ] **Step 4: Run them again.** Expected: 3 tests pass.
- [ ] **Step 5: Commit** the four files: `Component groups: which part belongs where`.

### Task 2: The list's layout and search

**Files:**
- Create: `client/PaletteList.java`
- Test: `client/PaletteListTest.java`

**Interfaces:**
- Consumes: `PaletteGroup.values()`, `parts()`, `of(type)`, `titleKey()`.
- Produces: `final class PaletteList` (package-private), positions in px from the list's top left before scrolling:
  - constants `TILE_WIDTH = 54`, `TILE_HEIGHT = 36`, `TILE_PITCH = 38`, `TITLE_HEIGHT = 12`, `GROUP_GAP = 4`
  - `record Title(PaletteGroup group, int y)`, `record Tile(PanelElementType<?> type, int x, int y)`
  - `void fill(Collection<PanelElementType<?>> types, String query, UnaryOperator<String> translate)`
  - `List<Title> titles()`, `List<Tile> tiles()`, `int height()`
  - `@Nullable PanelElementType<?> typeAt(double x, double y)`

Layout: each group with a part left puts its title at `y`, its tiles from `y + TITLE_HEIGHT` in two columns (`x` 0 and 56), rows `TILE_PITCH` apart. The next title is `GROUP_GAP` below the last row's pitch. `height()` ends at the last tile's bottom edge, 0 when empty.

Search, on the trimmed query in lower case (`Locale.ROOT`): a part is shown if the query is empty, or its `add.` or `element.` name (keys with `type.langId()`) contains it, or the query equals its group's title or a word of it. Words are the title split on `[^\p{L}]+`, of three letters or more. Within a group the order is `parts()`; under `ADD_ONS` it is the order of `types`.

- [ ] **Step 1: Write the failing tests.** Same `@BeforeAll` as Task 1, with the id `listtest:part`. `ENGLISH` reads `en_us.json` into a map and returns the key itself when there is no entry. `fill(query, types...)` makes a list filled with those types.

```java
@Test
void groupsStandUnderTheirTitles() {
    PaletteList list = fill("", KNOB, BUTTON, TOGGLE_SWITCH, LARGE_BUTTON, LATCHING_BUTTON);
    assertEquals(List.of(new Title(BUTTONS, 0), new Title(SWITCHES, 92), new Title(DIALS, 146)), list.titles());
    assertEquals(List.of(new Tile(BUTTON, 0, 12), new Tile(LARGE_BUTTON, 56, 12), new Tile(LATCHING_BUTTON, 0, 50),
            new Tile(TOGGLE_SWITCH, 0, 104), new Tile(KNOB, 0, 158)), list.tiles());
    assertEquals(194, list.height());
    assertEquals(0, fill("no such part", KNOB).height());
}

@Test
void aPointFindsTheTileUnderIt() {
    PaletteList list = fill("", BUTTON, LARGE_BUTTON, LATCHING_BUTTON, TOGGLE_SWITCH);
    assertEquals(BUTTON, list.typeAt(0, 12));
    assertEquals(LARGE_BUTTON, list.typeAt(109, 47));
    assertEquals(TOGGLE_SWITCH, list.typeAt(10, 104));
    assertNull(list.typeAt(10, 5), "a title");
    assertNull(list.typeAt(55, 20), "between the columns");
    assertNull(list.typeAt(60, 60), "the empty place after an odd one");
    assertNull(list.typeAt(10, 95), "the next title");
}

@Test
void everyPartIsListedOnceAndAddOnsComeLast() {
    PaletteList list = new PaletteList();
    list.fill(PanelElementType.all(), "", ENGLISH);
    assertEquals(PanelElementType.all().size(), list.tiles().size());
    assertEquals(new HashSet<>(PanelElementType.all()), list.tiles().stream().map(Tile::type).collect(Collectors.toSet()));
    assertEquals(ADD_ONS, list.titles().get(list.titles().size() - 1).group());
}

@Test
void searchKeepsOnlyTitlesWithAPart() {
    PaletteList list = fill(" KNIFE ", KNOB, KNIFE_SWITCH, BUTTON);
    assertEquals(List.of(SWITCHES), list.titles().stream().map(Title::group).toList());
    assertEquals(List.of(KNIFE_SWITCH), shown(list));
}

@Test
void aWordOfATitleBringsItsGroup() {
    assertEquals(List.of(KNOB, HANDWHEEL), shown(fill("dials", KNOB, HANDWHEEL, BUTTON)));
    assertEquals(List.of(ANALOG_LEVER), shown(fill("lever", ANALOG_LEVER, SLIDER_H)));
    assertEquals(List.of(ANALOG_LEVER, SLIDER_H), shown(fill("levers", ANALOG_LEVER, SLIDER_H)));
    // French: "et" is in the title, but too short to stand for it
    PaletteList french = new PaletteList();
    french.fill(List.of(ANALOG_LEVER, SLIDER_H), "et",
            key -> key.equals(LEVERS.titleKey()) ? "Leviers et curseurs" : "x");
    assertEquals(List.of(), shown(french));
}
```

- [ ] **Step 2: Run them.** `./gradlew :1.21.1-neoforge:test --tests '*PaletteListTest' --console=plain`. Expected: compile error, `PaletteList` not found.
- [ ] **Step 3: Write `PaletteList`** to the interface and rules above.
- [ ] **Step 4: Run them again.** Expected: 5 tests pass.
- [ ] **Step 5: Commit** both files: `Component groups: layout and search`.

### Task 3: The designer shows them

**Files:**
- Modify: `client/PanelDesignerScreen.java` (fields at 160-173; `filterPalette` to `tileAt`, 700-734; the carried part, 783; `renderPalette`, 820-838; the click, 1852; the wheel, 2005; the tooltip, 2247)
- Modify: `README.md` (the part-list bullet), `ARCHITECTURE.md` (**Screen look**), `docs/api.md` (the palette tile bullet), `docs/feature-list.md` (**After 0.3.2**), `CLAUDE.md` (Status)

**Interfaces:**
- Consumes: all of `PaletteList` from Task 2; `ScrollBar.size(content, view)`; `ConsoleGui.cutToFit(font, text, width)`, which always adds an ellipsis.

- [ ] **Step 1: Replace the list.** A `private final PaletteList palette` replaces `shownTypes` and the `TILE_` constants; remove `tileX`, `tileY`, `tileAt` and `matches`. `filterPalette()` fills it from `PanelElementType.all()` and `searchText`, translating with `key -> Component.translatable(key).getString()`, then calls `paletteBar.size(palette.height(), listHeight)`.
- [ ] **Step 2: Add `@Nullable PanelElementType<?> partAt(double mouseX, double mouseY)`:** null outside `listY` to `listY + listHeight`, else `palette.typeAt(mouseX - paletteX, mouseY - listY + Math.round(paletteBar.offset))`. The hover, click and tooltip use it.
- [ ] **Step 3: Draw.** Inside the scissor, titles first: `graphics.drawString(font, title, paletteX, listY + y - offset + 2, accent)`, with `theme.accent`, or `StyleColor.TEXT.argb()` when `theme` is null; a title wider than `COLUMN - 2 - BAR_WIDTH` goes through `cutToFit`. Tiles are drawn as now. Skip what is wholly outside the list.
- [ ] **Step 4: Docs.** README: parts are in groups, and a group's name can be searched. ARCHITECTURE: the two classes, and that a new part goes into `PaletteGroup`. `docs/api.md`: an add-on's tile is under "Add-ons", last. Feature list and CLAUDE.md: built on branch `component-groups`, not merged, not seen in-game, French titles for review.
- [ ] **Step 5: Full check,** the two versions at the same time and 1.20.1 from a copy of the tree, so the builds don't wait for each other: `./gradlew :1.21.1-neoforge:test :1.21.1-neoforge:runGametest --continue --console=plain` and `./gradlew :1.20.1-forge:runGametest --console=plain`. Expected: `BUILD SUCCESSFUL` and "All 143 required tests passed" twice; 244 unit tests, none failing.
- [ ] **Step 6: Commit** the files above: `The designer's part list is in groups`.
- [ ] **Step 7: Hand over for the in-game look:** titles readable in each casing's colour; scrolling to the end; clicking and dragging a part from the first, a middle and the last group; searching "lever", "levers" and "dials" after scrolling down; a blueprint's designer; French; both Minecraft versions.
