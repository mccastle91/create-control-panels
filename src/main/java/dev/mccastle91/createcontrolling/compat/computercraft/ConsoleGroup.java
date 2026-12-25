package dev.mccastle91.createcontrolling.compat.computercraft;

import dev.mccastle91.createcontrolling.panel.FrequencyPair;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a computer sees through one console: that console and every console
 * joined to it, each told apart by its name (set in the designer) or its
 * position. Free of CC: Tweaked's classes, so tests can run it without the
 * mod; bad requests throw {@link IllegalArgumentException} with the message
 * the computer should see.
 */
public final class ConsoleGroup {

    /** The most consoles one peripheral reaches, however large the joined group. */
    public static final int MAX_CONSOLES = 64;

    private ConsoleGroup() {
    }

    /**
     * The console a computer touches, then the consoles joined to it, nearest
     * first. Consoles sharing a block belong together, so the group goes on
     * along whatever any of them is joined to: it is the same group from each
     * console in it, which is how a change finds the computers to tell.
     */
    public static List<PanelBlockEntity> of(PanelBlockEntity attached) {
        if (attached.getLevel() == null || attached.isRemoved())
            return List.of();
        List<PanelBlockEntity> group = new ArrayList<>(List.of(attached));
        for (int i = 0; i < group.size(); i++) {
            PanelBlockEntity console = group.get(i);
            if (attached.getLevel().getBlockEntity(console.getBlockPos()) instanceof PanelBlockEntity first)
                addTo(group, first.consoles());
            addTo(group, PanelBlock.joinedTo(attached.getLevel(), console));
        }
        return group;
    }

    private static void addTo(List<PanelBlockEntity> group, List<PanelBlockEntity> more) {
        for (PanelBlockEntity console : more)
            if (group.size() < MAX_CONSOLES && !group.contains(console))
                group.add(console);
    }

    /** Whether {@code console} is in the group reached through {@code attached}. */
    public static boolean reaches(PanelBlockEntity attached, PanelBlockEntity console) {
        return attached.getLevel() == console.getLevel() && of(attached).contains(console);
    }

    /**
     * The console a selector names: nil for the attached console, a string
     * for the console with that name, or a table with {@code x}/{@code y}/{@code z}
     * (such as an entry of {@code getConsoles()} or an event's console table)
     * for the console at that position, in a block that several share the
     * one with that {@code slot}; a table with only {@code name} goes by the
     * name.
     */
    public static PanelBlockEntity select(PanelBlockEntity attached, Object selector) {
        if (selector == null)
            return attached;
        if (selector instanceof String name)
            return byName(attached, name);
        if (selector instanceof Map<?, ?> table) {
            Object x = table.get("x"), y = table.get("y"), z = table.get("z");
            if (x instanceof Number nx && y instanceof Number ny && z instanceof Number nz)
                return byPosition(attached, new BlockPos(nx.intValue(), ny.intValue(), nz.intValue()),
                        table.get("slot") instanceof Number slot ? slot.intValue() : null);
            if (table.get("name") instanceof String name)
                return byName(attached, name);
            throw new IllegalArgumentException("Console table needs x, y and z, or a name");
        }
        throw new IllegalArgumentException("Expected a console name, a console table or nil");
    }

    private static PanelBlockEntity byName(PanelBlockEntity attached, String name) {
        PanelBlockEntity found = null;
        for (PanelBlockEntity console : of(attached)) {
            if (!console.name().equals(name))
                continue;
            if (found != null)
                throw new IllegalArgumentException("More than one console is named '" + name
                        + "'; give them different names or pick one by position");
            found = console;
        }
        if (found == null)
            throw new IllegalArgumentException("No joined console is named '" + name + "'");
        return found;
    }

    /** Without a slot the console in slot 1, whose table carries none, or the block's first if that slot is empty. */
    private static PanelBlockEntity byPosition(PanelBlockEntity attached, BlockPos pos, @org.jetbrains.annotations.Nullable Integer slot) {
        PanelBlockEntity first = null;
        for (PanelBlockEntity console : of(attached)) {
            if (!console.getBlockPos().equals(pos))
                continue;
            if (console.slot() == (slot == null ? 1 : slot))
                return console;
            if (slot == null && !console.isExtra())
                first = console;
        }
        if (first != null)
            return first;
        throw new IllegalArgumentException("No joined console " + (slot == null ? "" : "in slot " + slot + " ") + "at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
    }

    /** {@code name} (absent when unnamed), {@code x}/{@code y}/{@code z} and {@code slot} (absent when 1; consoles sharing a block have others): what tells a console apart. */
    public static Map<String, Object> describe(PanelBlockEntity console) {
        Map<String, Object> table = new HashMap<>();
        if (!console.name().isEmpty())
            table.put("name", console.name());
        BlockPos pos = console.getBlockPos();
        table.put("x", pos.getX());
        table.put("y", pos.getY());
        table.put("z", pos.getZ());
        if (console.slot() != 1)
            table.put("slot", console.slot());
        return table;
    }

    /**
     * One component's table in {@code getComponents()} (see
     * {@link ConsolePeripheral#getComponents}), {@code index} counting from 0
     * here and from 1 in the table. On a corner ({@code corner}) it also
     * says which half the part is on: {@code side}, 1 or 2 (absent on any
     * other console, whose table is as before).
     */
    public static Map<String, Object> componentEntry(PanelElement element, int index, boolean corner) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("index", index + 1);
        entry.put("type", element.type().id());
        if (!element.name().isEmpty())
            entry.put("name", element.name());
        entry.put("direction", element.isTransmitter() ? "transmit" : "receive");
        entry.put("linked", !element.frequency().isEmpty());
        entry.put("value", PanelBlockEntity.signalOf(element));
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.AnalogElement analog) {
            entry.put("min", analog.min());
            entry.put("max", analog.max());
        }
        if (element.invertible())
            entry.put("inverted", element.inverted());
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.LampElement lamp) {
            entry.put("mode", lamp.mode().id());
            entry.put("cycle", lamp.cycle());
        }
        element.describe(entry);
        entry.put("frequency", frequencyTable(element.frequency()));
        entry.put("x", element.x());
        entry.put("y", element.y());
        if (corner)
            entry.put("side", element.side() + 1);
        return entry;
    }

    /** A console's components a computer can work: every one with a Redstone Link role, in mounting order. */
    public static List<PanelElement> components(PanelBlockEntity console) {
        List<PanelElement> components = new ArrayList<>();
        for (PanelElement element : console.getLayout().elements())
            if (element.isTransmitter() || element.isReceiver())
                components.add(element);
        return components;
    }

    /** Component {@code index} (from 1) of a console. */
    public static PanelElement component(PanelBlockEntity console, int index) {
        List<PanelElement> components = components(console);
        if (index < 1 || index > components.size())
            throw new IllegalArgumentException("No component " + index + " (console has " + components.size() + ")");
        return components.get(index - 1);
    }

    /**
     * The component a computer asks for: by its index (from 1), or by the
     * name it was given in the designer. Names needn't be unique, but one
     * that two components of the console share can't be asked for.
     */
    public static PanelElement component(PanelBlockEntity console, Object selector) {
        if (selector instanceof Number number) {
            double index = number.doubleValue();
            if (index != Math.rint(index))
                throw new IllegalArgumentException("Expected a whole number for the component's index");
            return component(console, (int) index);
        }
        if (!(selector instanceof String name))
            throw new IllegalArgumentException("Expected a component's index or its name");
        PanelElement found = null;
        for (PanelElement element : components(console)) {
            if (name.isEmpty() || !element.name().equals(name))
                continue;
            if (found != null)
                throw new IllegalArgumentException("More than one component is named '" + name
                        + "'; give them different names or use the index");
            found = element;
        }
        if (found == null)
            throw new IllegalArgumentException("No component is named '" + name + "'");
        return found;
    }

    /**
     * What a program's picture of a console rests on: its components in
     * order, each with its name. While this stays the same, every index and
     * every name still means the same component.
     */
    public static List<String> componentSignature(PanelBlockEntity console) {
        List<String> signature = new ArrayList<>();
        for (PanelElement element : components(console))
            signature.add(element.id() + " " + element.name());
        return signature;
    }

    /** Likewise for the group reached through a console: which consoles are in it, and what each is called. */
    public static List<String> groupSignature(PanelBlockEntity attached) {
        List<String> signature = new ArrayList<>();
        for (PanelBlockEntity console : of(attached))
            signature.add(console.getBlockPos().asLong() + " " + console.slot() + " " + console.name());
        return signature;
    }

    /**
     * A frequency from two item ids, either of which may be nil for an empty
     * slot; both nil unlinks the component.
     */
    public static FrequencyPair frequency(Object first, Object second) {
        return FrequencyPair.of(frequencyItem(first, 1), frequencyItem(second, 2));
    }

    private static ItemStack frequencyItem(Object id, int slot) {
        if (id == null)
            return ItemStack.EMPTY;
        if (!(id instanceof String text))
            throw new IllegalArgumentException("Frequency slot " + slot + ": expected an item id or nil");
        ResourceLocation key = ResourceLocation.tryParse(text);
        Item item = key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
        if (item == null || item == Items.AIR)
            throw new IllegalArgumentException("Frequency slot " + slot + ": no item '" + text + "'");
        return new ItemStack(item);
    }

    /** {@code first}/{@code second} item ids of a frequency, a blank slot absent. */
    public static Map<String, Object> frequencyTable(FrequencyPair frequency) {
        Map<String, Object> table = new HashMap<>();
        putItem(table, "first", frequency.first());
        putItem(table, "second", frequency.second());
        return table;
    }

    private static void putItem(Map<String, Object> table, String key, ItemStack stack) {
        if (!stack.isEmpty())
            table.put(key, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
}
