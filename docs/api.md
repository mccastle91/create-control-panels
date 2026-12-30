# Add-on API

For mods that add their own components to consoles, or that read and work the consoles in a world. API version 5. Version 1 first shipped in Create Controlling 0.2.8, version 2 (cabinets) in 0.3.0, version 4 in 0.3.2, and version 5 in the release after it; add-ons written for an earlier one work unchanged.

## What is stable

- The packages `dev.mccastle91.createcontrolling.api` and `api.client`.
- The classes they hand out, to the extent listed in the `ConsoleApi` class comment: `PanelElement` and its `ReceiverElement`, `AnalogElement` and `ColorableElement` relatives, `PanelElementType`, `ComponentCosts.Cost`, `PartSound`, `ComponentPainter`, and a handful of methods on `PanelBlockEntity`.
- For blocks that hold several consoles (version 5): `PanelBlock.piecesShareFace()`, `PanelBlock.MIRRORED`, and `consoles()`, `addPiece(BlockState)` and `setShape(ConsoleShape)` on `PanelBlockEntity`, the last with `ConsoleShape.FLAT` and `ConsoleShape.of(angle, frontHeight)`. See [Several consoles in one block](#several-consoles-in-one-block-version-5).

Anything else can change between versions. `ConsoleApi.VERSION` goes up when something here changes in a way an add-on could notice.

## Setting up

Depend on the mod's jar at compile time (CurseMaven or a local file both work) and declare `create_controlling` as a required dependency ordered before your mod. There is no separate API jar.

## A component, start to finish

A component is a subclass of `PanelElement` and a type registered for it. This one is a key switch: it sends a signal while on, and the designer can set whether it springs back.

```java
public class KeySwitch extends PanelElement {
    private boolean on;
    private boolean springs;

    public KeySwitch(PanelElementType<KeySwitch> type) { super(type); }

    // it sends on its frequency; it doesn't read one
    @Override public boolean isTransmitter() { return true; }
    @Override public boolean isReceiver() { return false; }
    @Override public int transmittedStrength() { return on ? 15 : 0; }

    // a click, on the server; true means the state changed
    @Override public boolean click(float localX, float localY, boolean sneaking) {
        on = !on;
        sound(PartSound.lever(on));
        return true;
    }

    // what a computer's setValue() does
    @Override public boolean operate(int strength) {
        if (on == strength > 0) return false;
        on = !on;
        return true;
    }

    // survives a restart while it is on
    @Override public boolean hasPersistentState() { return true; }

    // what the designer shows when it is selected
    @Override public List<PartOption> options() {
        return List.of(PartOption.toggle("springs",
                Component.translatable("gui.mymod.springs"), springs));
    }
    @Override public boolean setOption(String key, int value) {
        if (!key.equals("springs")) return false;
        springs = value != 0;
        return true;
    }

    @Override protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("On", on);
        tag.putBoolean("Springs", springs);
    }
    @Override protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
        on = tag.getBoolean("On");
        springs = tag.getBoolean("Springs");
    }

    public boolean isOn() { return on; }
}
```

Register it during mod construction, on both sides:

```java
public static final PanelElementType<KeySwitch> KEY_SWITCH =
        ConsoleApi.registerComponent("mymod:key_switch", KeySwitch::new, 3, 3, 1.5f);

static {
    ConsoleApi.setCost(KEY_SWITCH, "minecraft:lever", 1, "#minecraft:wooden_buttons", 1);
}
```

The three numbers are the footprint across and down the 16 px face and how far the part stands off it. The id is saved with every such part, so it must never change.

On the client, during client setup, say how it is drawn:

```java
ConsoleClientApi.registerRenderer(MyMod.KEY_SWITCH, new ComponentRenderer<KeySwitch>() {
    @Override public void render(KeySwitch part, PartRenderContext c) {
        ComponentPainter p = c.painter();
        // a trim-metal base, 0.5 px tall, over the whole footprint
        p.box(0, 0, 0, part.width(), part.depth(), 0.5f, c.trim(), 0xFFFFFFFF, c.light());
        // a barrel that turns a quarter when on
        p.push();
        p.translate(part.width() / 2, part.depth() / 2, 0.5f);
        p.rotateZ(part.isOn() ? 90 : 0);
        p.box(-0.3f, -1, 0, 0.3f, 1, 1, c.plain(), 0xFF202020, c.light());
        p.pop();
    }

    @Override public int designerColor(KeySwitch part) {
        return part.isOn() ? 0xFFB08850 : 0xFF6E5A3C;
    }
});
```

Coordinates are face pixels from the part's far-left corner: x right, y towards the player, z out of the face. A part with no renderer shows as a flat grey plate, so you can test the server side first.

Add three translations:

```json
"gui.create_controlling.add.mymod.key_switch": "Key",
"gui.create_controlling.element.mymod.key_switch": "Key Switch",
"gui.mymod.springs": "Springs back"
```

The first is the name on the palette tile (54 px wide, so keep it short); the second is the part's name everywhere else.

## What you get without doing anything

- A palette tile showing the part as your renderer draws it, with the cost in its tooltip, under the "Add-ons" title at the end of the list, in the order parts were registered. A part can't choose another group. The search field above the palette finds it by either name.
- Placing, dragging, selecting and removing in the designer; the cost charged and refunded; blueprints.
- Frequency slots, the click ray, the outline under the crosshair (`pickBoxes()` if the part has more than one click zone).
- Saving, syncing to clients, the dropped console keeping its design.
- CC: Tweaked: the part is listed by `getComponents()` under its id, with whatever `describe()` adds, and works with `getValue`/`setValue`.
- Drive-By-Sable: a transmitter is a cable source and a receiver a cable sink.

## Options

`options()` is asked every frame while the part is selected, so build it from the part's current state. Up to five rows show at a time, fewer below settings the part gets from its class (color, limits). With more, they scroll.

- `PartOption.toggle(key, label, on)` is one button that reads `label` and is green while on.
- `PartOption.stepper(key, label, value, min, max, step)` is `label` between a - and a + button. Put the value in the label ("Delay: 5 t").
- `PartOption.choice(key, label, choices, current)` (version 4) is a dropdown: a button that reads `label` and opens the list of `choices`. The value is the index of the picked one, and the server refuses any other.

A click sends the new value to the server, which calls `setOption(key, value)`. Clamp it there. A part that implements `ColorableElement` also gets the Color button.

Three more kinds (version 3) arrive as text, in `setTextOption(key, value)`. The server only passes on what the option accepts (`PartOption.accept`): a text without control or formatting characters, cut to its `maxLength`; a picture or sound id that parses as a resource id. Whether that picture or sound exists, only a client can tell.

- `PartOption.text(key, label, current, maxLength)`: a text box (`label` is its hint) with an Apply button, two rows.
- `PartOption.picture(key, label, currentId, folder, allowsNone)`: steps through the textures under `textures/<folder>/` of every namespace. Stitch the folder into the block atlas yourself (a `directory` source in `assets/minecraft/atlases/blocks.json`).
- `PartOption.sound(key, label, currentId, prefix, allowsNone)`: steps through the sound events whose path starts with `prefix`.

`PackMedia.clean` checks an id's form; `PackMedia.displayName` gives the name the designer shows (lang key `gui.create_controlling.media.<namespace>.<path with dots>`, else the last word of the path).

For an option that resizes the part, return the new size from `footprintFor(key, value)` and let `width()`/`depth()` follow. The console checks for room before it calls `setOption`.

## Extra links (version 3)

Up to two frequencies besides the part's own: `inputCount()`, `inputFrequency`/`setInputFrequency` (save them in `saveOptions`), `extraLinkSends`/`extraLinkStrength` for one that sends, `receiveInput` for one that listens (note the value, act on it in `tick()`). The designer shows a pair of slots for each, named by `linkName`/`linkHint`.

Only the designer knows them. Computers (`getComponents`, `getValue`/`setValue`, `setFrequency`), `ConsoleApi.signal`/`setSignal`, the clipboard, Drive-By-Sable cables and Drive-By-Wire wires see the part's own frequency and signal only.

## Ticks, sounds and left clicks (version 3)

- `tickInWorld(PartWorld world)` runs on the server after `tick()`, for parts whose type was registered with `ConsoleApi.setTicksInWorld(type)`; consoles without such a part do no work for it. `PartWorld` gives the console's position in the world (also on contraptions, Sable sub-levels and Valkyrien Skies ships) and its face axes. `otherVehicles` reports Sable sub-levels and Valkyrien Skies ships nearby; `aboard` knows Create contraptions and their passengers, whoever a Sable sub-level carries, and whoever is mounted to or stands on a Valkyrien Skies ship. A Create contraption's rotation is not applied to `toConsole`. Return true when the part changed.
- `takeUnsavedTick()`: true once after a tick changed saved state.
- `ConsoleClientApi.registerTicker(type, ticker)`: a client tick per part of that type.
- `PartSound.of(event, volume, pitch)`: any sound event.
- `stepsBackOnLeftClick()`: true makes a left click (the client's Operate Part key or left-click option) a sneaking click on this part, as on knobs and sliders, where it steps the value down.

## Reading and working consoles

```java
ConsoleApi.console(level, pos).ifPresent(console -> {
    for (PanelElement part : ConsoleApi.components(console)) {
        int signal = ConsoleApi.signal(part);          // 0-15, sent or shown
        ConsoleApi.setSignal(console, part, 15);       // server only
    }
});

ConsoleApi.addSignalListener((console, part, strength) -> { /* server only */ });
```

`setSignal` works a control the way a hand would; on a lamp or meter it makes the console send on that part's frequency, or show the value directly if the part has none. `ConsoleApi.release(console)` ends that.

## Several consoles in one block (version 5)

A block can hold up to four consoles. The one the game knows, and `ConsoleApi.console` returns, is the first; `consoles()` on it lists them all, itself included:

```java
ConsoleApi.console(level, pos).ifPresent(first -> {
    for (PanelBlockEntity console : first.consoles())
        for (PanelElement part : ConsoleApi.components(console))
            ConsoleApi.setSignal(console, part, 0);    // on the console that has the part
});
```

The mod's own half consoles and half corners share a block only on the same face. A console block of your own, extending the mod's, can put its consoles on different ones, such as the floor and two walls of a cockpit:

```java
public MyConsoleBlock(Properties properties) {
    super(properties);
    registerDefaultState(defaultBlockState().setValue(MIRRORED, false));
}

@Override
protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
    super.createBlockStateDefinition(builder);
    builder.add(MIRRORED);
}

@Override
protected boolean piecesShareFace() {
    return false;
}
```

- **`MIRRORED`** is required on every block whose consoles share a block: they are saved with it, and can't be saved or loaded without. Set it to false in the default state, as above.
- **`piecesShareFace()`** says whether the other consoles always lie on the first one's face. The default, true, moves them there whenever they are loaded or turned. With false each keeps the face it was given, also when the block is turned or mirrored, or its first console is taken out. If a contraption tips the block onto another face, the others are not tipped with it: that is up to your block.
- **`addPiece(state)`**, called on the first console on the server, adds a blank one that stands as `state` says (its `FACE` and `FACING`) and returns it, or null if the block is full. It does not check whether the new console runs into the others: flat ones on different faces only meet at their edges, sloped ones don't fit. When a player places a block it is made to hold one console, so in `setPlacedBy` add the others after calling `super`.
- **`setShape(shape)`**, called on any of the consoles on the server, sets its slope, saves it and sends it to players. A new console on a floor or ceiling starts at 15 degrees and one on a wall flat, so a cockpit's need `ConsoleShape.FLAT` (2 px thick). `ConsoleShape.of(angle, frontHeight)` makes any other: 0 to 45 degrees, and the height of the front edge in px, both held to what fits in the block. It returns false if nothing changed: the console has that shape already, is a cabinet, or is a corner with a part that would end up over the crease.

```java
first.addPiece(state.setValue(FACE, AttachFace.WALL));    // flat from the start
first.setShape(ConsoleShape.FLAT);
```

Only these are promised. The rest of the block classes can change between versions, as before.

## Cabinets and locks (version 2, mod 0.3.0)

```java
if (ConsoleApi.VERSION >= 2 && ConsoleApi.isCabinet(console)) {
    boolean reachable = ConsoleApi.isOpen(console);    // false behind shut doors
    boolean locked = ConsoleApi.isLocked(console);
    boolean mayOpen = ConsoleApi.hasKey(player, console);
}
```

These only read. `setSignal` still works behind shut or locked doors, as a computer does: a lock keeps hands out, not signals. A Key Switch takes `setSignal` only while its key is in it.

## Blueprint files

A saved blueprint file holds what your part writes in `saveOptions`. Save item stacks the way `ItemStack` does. Files take every compound with a text `id` for a stack: they rewrite it to one plain item that both game versions read, and leave out items the reader doesn't have. Don't use the key `id` for text in any other compound, or a file will lose it. Your part can then be loaded with a stack missing, and from a file someone edited, so hold every value to its limits in `loadOptions`.

## Not in the API yet

- Options with widgets of their own.
- New casings and designer themes.
- A dial window for add-on analog parts (hold-and-drag works; the optional popup window draws only the mod's own knobs, sliders and levers).
- Costs from data packs.
