package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import dev.mccastle91.createcontrolling.panel.element.BarMeterElement;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.ColorableElement;
import dev.mccastle91.createcontrolling.panel.element.CoveredSwitchElement;
import dev.mccastle91.createcontrolling.panel.element.LabelElement;
import dev.mccastle91.createcontrolling.panel.element.LampElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.ReadoutElement;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Consumer;

/**
 * Server-side application of designer edits, described as NBT so the
 * networking layer stays a dumb pipe. Every value goes through the elements'
 * own clamping; unknown ops and ids are ignored. Mounting a component charges
 * its cost through the {@link CostPayer}; removing one refunds it.
 */
public final class PanelEditOps {

    public static final String KEY_OP = "Op";
    /**
     * Which side of a corner console an {@code add}, {@code paint} or
     * {@code clear_paint} is for (int, default 0). A part keeps its side: no
     * op moves it to the other one.
     */
    public static final String KEY_SIDE = "Side";
    /**
     * Which console of its block the edit is for, by its slot (int; see
     * {@link PanelBlockEntity#addressedBy}). Not "Slot": that is a part's
     * frequency slot.
     */
    public static final String KEY_PIECE = "Piece";
    public static final String OP_ADD = "add";
    public static final String OP_MOVE = "move";
    public static final String OP_DELETE = "delete";
    public static final String OP_SET_FREQUENCY = "set_frequency";
    public static final String OP_SET_OPTION = "set_option";
    /** Play mode: sneak + scroll nudges a knob or slider by a signed delta. */
    public static final String OP_ADJUST = "adjust";
    /** Play mode: a held drag sets a knob or slider straight to a value. */
    public static final String OP_SET_VALUE = "set_value";
    public static final String OP_SET_SHAPE = "set_shape";
    /** The console's own name, which computers can find it by. */
    public static final String OP_SET_NAME = "set_name";

    /**
     * Paints the face: {@code Cells} (an int array of {@code y * CELLS + x},
     * see {@link FacePaint}) in dye {@code Color}, or rubs them out if
     * {@code Color} is -1. Free, like every designer edit but parts.
     */
    public static final String OP_PAINT = "paint";
    /** Rubs out all the paint on the face. */
    public static final String OP_CLEAR_PAINT = "clear_paint";

    /** A blueprint only: wipes the design it holds. */
    public static final String OP_CLEAR = "clear";

    /**
     * A blueprint only: its design is replaced by the one in a blueprint file
     * ({@link #KEY_FILE}, the file's bytes; see {@link BlueprintFile}). Never
     * a console's op: its parts would come unpaid.
     */
    public static final String OP_LOAD = "load";
    public static final String KEY_FILE = "File";

    /** A copycat console gives its copied block back and goes bare again. */
    public static final String OP_CLEAR_MATERIAL = "clear_material";

    /**
     * Takes a console back to blank, giving back what was paid (see
     * {@link ConsoleReset}). The designer sends it on a sneak-click only, and
     * warns first when the player's inventory can't hold it all.
     */
    public static final String OP_RESET = "reset";

    /** A cabinet's doors: two leaves, or one hinged on either side ({@code Style}, see {@link DoorStyle}). */
    public static final String OP_SET_DOORS = "set_doors";

    /**
     * Play mode: opens or shuts a cabinet's doors ({@code Open}). A click on a
     * door leaf that stands outside its block can't reach the block the usual
     * way, so the client finds it and sends this (see client/CabinetDoors).
     */
    public static final String OP_SET_OPEN = "set_open";
    /**
     * A play-mode click on a part that did not come from the use key (the
     * client's Operate Part key, or its left click; see client/OperatePart):
     * {@code Id}, {@code Zone}, {@code X}, {@code Y} as the block's own click
     * finds them. {@code Reverse} steps a knob or slider down instead of up.
     * It goes through {@link PanelBlockEntity#clickElement}, so shut doors and
     * a key switch's key count as they do for the use key.
     */
    public static final String OP_CLICK = "click";

    private PanelEditOps() {
    }

    public static boolean apply(PanelBlockEntity panel, CompoundTag op, HolderLookup.Provider registries, CostPayer payer) {
        return apply(panel, op, registries, payer, null);
    }

    /** @param actor the player making the edit, if any: they aren't sent the sound of their own drag */
    public static boolean apply(PanelBlockEntity panel, CompoundTag op, HolderLookup.Provider registries, CostPayer payer,
                                @org.jetbrains.annotations.Nullable net.minecraft.world.entity.player.Player actor) {
        if (OP_SET_OPEN.equals(op.getString(KEY_OP))) {
            if (panel.cabinet() == null || panel.getLevel() == null || panel.doorsClosed() != op.getBoolean("Open"))
                return false;
            if (op.getBoolean("Open") && PanelBlock.lockedAt(panel.getLevel(), panel.getBlockPos()))
                return false;
            PanelBlock.setDoors(panel.getLevel(), panel.getBlockPos(), op.getBoolean("Open"));
            return true;
        }
        // behind a cabinet's shut doors nothing is edited, and no hand turns a knob
        if (panel.doorsClosed())
            return false;
        // the doors are no part of the layout: they save and sync on their own
        if (OP_SET_DOORS.equals(op.getString(KEY_OP)))
            return panel.setDoorStyle(DoorStyle.byId(op.getString("Style")));
        // a knob turning is no layout change: it syncs like a click does
        if (OP_SET_VALUE.equals(op.getString(KEY_OP)))
            return op.hasUUID("Id") && panel.setAnalogValue(op.getUUID("Id"), op.getInt("Value"), actor);
        if (OP_CLICK.equals(op.getString(KEY_OP)))
            return click(panel, op, actor);
        // nor is a name: it saves and syncs on its own
        if (OP_SET_NAME.equals(op.getString(KEY_OP)))
            return panel.setName(op.getString("Name"));
        // nor is the copied block
        if (OP_CLEAR_MATERIAL.equals(op.getString(KEY_OP))) {
            if (panel.material() == null)
                return false;
            ItemStack returned = panel.clearMaterial();
            if (!returned.isEmpty())
                payer.refund(List.of(returned));
            return true;
        }
        if (OP_RESET.equals(op.getString(KEY_OP))) {
            ConsoleReset.Result result = ConsoleReset.reset(panel, payer);
            if (result == ConsoleReset.Result.NEEDS_CASING && actor != null)
                actor.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "gui.create_controlling.reset.needs_casing"), true);
            return result == ConsoleReset.Result.DONE;
        }
        PanelLayout layout = panel.getLayout();
        boolean changed = switch (op.getString(KEY_OP)) {
            case OP_ADJUST -> {
                PanelElement element = elementFor(layout, op);
                yield element != null && element.scroll(op.getInt("Delta"));
            }
            // the console's own depth, so a half panel's front is held to its own room, not a whole console's
            case OP_SET_SHAPE -> panel.setShape(ConsoleShape.of(op.getFloat("Angle"), op.getFloat("Front"),
                    op.getBoolean("Reversed"), panel.shape().depth(), panel.shape().offset()));
            default -> applyToLayout(layout, op, registries, payer);
        };
        if (changed)
            panel.markLayoutChanged();
        return changed;
    }

    private static boolean click(PanelBlockEntity panel, CompoundTag op,
                                 @org.jetbrains.annotations.Nullable net.minecraft.world.entity.player.Player actor) {
        PanelElement element = elementFor(panel.getLayout(), op);
        int zone = op.getInt("Zone");
        float x = op.getFloat("X"), y = op.getFloat("Y");
        if (element == null || zone < 0 || zone >= element.pickBoxes().length || Float.isNaN(x) || Float.isNaN(y))
            return false;
        // on most parts a sneak-click means something else (a guard, a key): only those that say so step back
        boolean reverse = op.getBoolean("Reverse") && element.stepsBackOnLeftClick();
        return panel.clickElement(element.id(), zone, Mth.clamp(x, 0, element.width()),
                Mth.clamp(y, 0, element.depth()), reverse, actor);
    }

    /**
     * The edits that only touch the design: add, move, delete, set a
     * frequency, set an option. They work on any layout, so a blueprint is
     * drawn with the same ops as a console. Returns true if the layout changed.
     */
    public static boolean applyToLayout(PanelLayout layout, CompoundTag op, HolderLookup.Provider registries, CostPayer payer) {
        return switch (op.getString(KEY_OP)) {
            case OP_ADD -> add(layout, op, payer);
            case OP_MOVE -> move(layout, op);
            case OP_DELETE -> op.hasUUID("Id") && layout.removeElement(op.getUUID("Id")).map(removed -> {
                payer.refund(removed.paid());
                return true;
            }).orElse(false);
            case OP_SET_FREQUENCY -> withElement(layout, op, element -> {
                ItemStack stack = op.contains("Item")
                        ? McCompat.loadStack(op.getCompound("Item"), registries)
                        : ItemStack.EMPTY;
                int slot = op.getInt("Slot");
                if (element.inputCount() > 0 && slot >= 2) {
                    int link = (slot - 2) / 2;
                    if (link >= Math.min(element.inputCount(), PanelElement.MAX_EXTRA_LINKS))
                        return;
                    FrequencyPair was = element.inputFrequency(link);
                    element.setInputFrequency(link, slot % 2 == 0
                            ? FrequencyPair.of(stack, was.second()) : FrequencyPair.of(was.first(), stack));
                    return;
                }
                // an actor switch's third slot is its filter: one of the kinds Create's own controls can name
                if (op.getInt("Slot") == dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement.FILTER_SLOT) {
                    // and a placard's only slot: the item it shows
                    if (element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement placard)
                        placard.setItem(stack);
                    if (element instanceof dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement actors
                            && dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement.acceptsFilter(stack))
                        actors.setFilter(stack);
                    return;
                }
                FrequencyPair current = element.frequency();
                element.setFrequency(op.getInt("Slot") == 0
                        ? FrequencyPair.of(stack, current.second())
                        : FrequencyPair.of(current.first(), stack));
            });
            case OP_SET_OPTION -> setOption(layout, op, registries);
            case OP_PAINT -> paint(layout, op);
            case OP_CLEAR_PAINT -> layout.hasSide(op.getInt(KEY_SIDE)) && layout.paint(op.getInt(KEY_SIDE)).clear();
            default -> false;
        };
    }

    private static boolean paint(PanelLayout layout, CompoundTag op) {
        int colorId = op.getInt("Color");
        int side = op.getInt(KEY_SIDE);
        if (colorId < -1 || colorId > 15 || !layout.hasSide(side))
            return false;
        DyeColor color = colorId < 0 ? null : DyeColor.byId(colorId);
        int[] cells = op.getIntArray("Cells");
        boolean changed = false;
        for (int i = 0; i < Math.min(cells.length, FacePaint.CELLS * FacePaint.CELLS); i++) {
            int x = Math.floorMod(cells[i], FacePaint.CELLS), y = Math.floorDiv(cells[i], FacePaint.CELLS);
            // a half panel's paint stays on its face (and a half corner's on its side's)
            if (FacePaint.paintable(x, y, layout.faceDepth(side)))
                changed |= layout.paint(side).set(x, y, color);
        }
        return changed;
    }

    private static boolean add(PanelLayout layout, CompoundTag op, CostPayer payer) {
        PanelElementType<?> type = PanelElementType.byId(op.getString("Type"));
        if (type == null || layout.elementCount() >= PanelLayout.maxElements())
            return false;
        int side = op.getInt(KEY_SIDE);
        if (!layout.hasSide(side))
            return false;
        PanelElement element = type.create();
        element.setSide(side);
        boolean isLabel = element instanceof LabelElement;
        float[] spot = findFreeSpot(layout, element, op.getFloat("X"), op.getFloat("Y"), isLabel);
        if (spot == null)
            return false; // no room for this footprint anywhere
        List<ItemStack> paid = payer.tryPay(ComponentCosts.costOf(type));
        if (paid == null)
            return false;
        element.setPaid(paid);
        element.setPos(spot[0], spot[1]);
        if (element instanceof ReadoutElement readout)
            readout.takeFreeLines(layout.readoutLines());
        if (!layout.addElement(element)) {
            payer.refund(paid);
            return false;
        }
        return true;
    }

    private static boolean move(PanelLayout layout, CompoundTag op) {
        PanelElement element = elementFor(layout, op);
        if (element == null)
            return false;
        // a part stays on its own side
        float x = element.clampX(op.getFloat("X"));
        float y = layout.clampY(element.side(), element, op.getFloat("Y"));
        if (!layout.isAreaFree(element.side(), x, y, element.width(), element.depth(), element.reach(), element.id(),
                element instanceof LabelElement))
            return false;
        element.setPos(x, y);
        return true;
    }

    /**
     * On a corner, an option that changes a part's footprint or height (a bar
     * meter's length, a label's width or lines, an add-on part's size) is
     * refused when the part would no longer fit its side: it would cross the
     * crease. The part is put back as it was.
     */
    private static boolean setOption(PanelLayout layout, CompoundTag op, HolderLookup.Provider registries) {
        PanelElement element = elementFor(layout, op);
        if (element == null || layout.cornerGeometry() == null)
            return setOptionOn(layout, element, op);
        CompoundTag before = element.save(registries);
        if (!setOptionOn(layout, element, op))
            return false;
        if (layout.fits(element.side(), element.x(), element.y(), element.width(), element.depth(), element.reach()))
            return true;
        element.load(before, registries);
        return false;
    }

    private static boolean setOptionOn(PanelLayout layout, PanelElement element, CompoundTag op) {
        String key = op.getString("Key");
        if (element instanceof BarMeterElement bar && key.equals("length"))
            return resizeBar(layout, bar, op.getFloat("Value"));
        // a limit that would pass the other one is refused: nothing changes
        if (element instanceof AnalogElement analog && key.equals("min"))
            return analog.setMin(op.getInt("Value"));
        if (element instanceof AnalogElement analog && key.equals("max"))
            return analog.setMax(op.getInt("Value"));
        if (element instanceof ReadoutElement readout && key.equals("size"))
            return resizeReadout(layout, readout, op.getInt("Value"));
        // a text, picture or sound option the part lists, with only what that option accepts
        dev.mccastle91.createcontrolling.api.PartOption textOption = element == null
                || !op.contains("Value", net.minecraft.nbt.Tag.TAG_STRING) ? null
                : element.options().stream().filter(o -> o.key().equals(key) && o.takesText()).findFirst().orElse(null);
        if (textOption != null) {
            String value = textOption.accept(op.getString("Value"));
            return value != null && element.setTextOption(key, value);
        }
        // a choice only takes one of its own
        if (element != null && element.options().stream().anyMatch(o -> o.key().equals(key)
                && o.kind() == dev.mccastle91.createcontrolling.api.PartOption.Kind.CHOICE
                && (!op.contains("Value", net.minecraft.nbt.Tag.TAG_INT)
                || op.getInt("Value") < o.min() || op.getInt("Value") > o.max())))
            return false;
        if (element != null && op.contains("Value", net.minecraft.nbt.Tag.TAG_INT)) {
            dev.mccastle91.createcontrolling.api.PartSize size = element.footprintFor(key, op.getInt("Value"));
            if (size != null)
                return resizeFor(layout, element, size, key, op.getInt("Value"));
        }
        return withElement(layout, op, target -> {
            applyOption(target, op);
            // an option that makes a part deeper (a label's lines) keeps it on a half panel's face
            if (layout.isHalf() || layout.corner() != null)
                target.setPos(target.x(), layout.clampY(target.side(), target, target.y()));
        });
    }

    private static boolean resizeFor(PanelLayout layout, PanelElement element,
                                     dev.mccastle91.createcontrolling.api.PartSize size, String key, int value) {
        float w = size.width(), d = size.depth();
        float room = PanelElement.AREA_MAX - PanelElement.AREA_MIN;
        float maxY = layout.areaMaxY(element.side());
        if (w <= 0 || d <= 0 || w > room || d > maxY - PanelElement.AREA_MIN)
            return false;
        float x = Math.min(element.x(), PanelElement.AREA_MAX - w);
        float y = Math.min(element.y(), maxY - d);
        if ((w != element.width() || d != element.depth())
                && !layout.isAreaFree(element.side(), x, y, w, d, element.reach(), element.id(), element instanceof LabelElement))
            return false;
        if (!element.setOption(key, value))
            return false;
        element.setPos(x, y);
        return true;
    }

    /**
     * Lengthens or shortens a bar meter, keeping its top-left corner and
     * sliding it back onto the face if it would run off; refused if it would
     * overlap a neighbour.
     */
    private static boolean resizeBar(PanelLayout layout, BarMeterElement bar, float requested) {
        float length = BarMeterElement.clampLength(requested);
        if (length == bar.length())
            return false;
        float width = bar.isVertical() ? bar.thickness() : length;
        float depth = bar.isVertical() ? length : bar.thickness();
        float x = Math.min(bar.x(), PanelElement.AREA_MAX - width);
        float y = Math.max(PanelElement.AREA_MIN, Math.min(bar.y(), layout.areaMaxY(bar.side()) - depth));
        if (!layout.isAreaFree(bar.side(), x, y, width, depth, bar.reach(), bar.id(), false))
            return false;
        bar.setLength(length);
        bar.setPos(x, y);
        return true;
    }

    /** Resizes a readout about its centre, keeping it on the face; refused if it would overlap a neighbour. */
    private static boolean resizeReadout(PanelLayout layout, ReadoutElement readout, int requested) {
        int size = readout.clampSize(requested);
        if (size == readout.size())
            return false;
        float width = readout.widthFor(size);
        float x = Mth.clamp(PanelElement.snap(readout.x() - (width - readout.width()) / 2),
                PanelElement.AREA_MIN, PanelElement.AREA_MAX - width);
        if (!layout.isAreaFree(readout.side(), x, readout.y(), width, readout.depth(), readout.reach(), readout.id(), false))
            return false;
        readout.setSize(size);
        readout.setPos(x, readout.y());
        return true;
    }

    /** The requested spot if free, else the first free spot scanning rows; null if none. */
    private static float[] findFreeSpot(PanelLayout layout, PanelElement element, float preferX, float preferY, boolean isLabel) {
        int side = element.side();
        float x = element.clampX(preferX);
        float y = layout.clampY(side, element, preferY);
        if (layout.isAreaFree(side, x, y, element.width(), element.depth(), element.reach(), null, isLabel))
            return new float[] { x, y };
        float maxX = PanelElement.AREA_MAX - element.width();
        float maxY = layout.areaMaxY(side) - element.depth();
        for (float sy = PanelElement.AREA_MIN; sy <= maxY + 1e-3f; sy += PanelElement.SNAP)
            for (float sx = PanelElement.AREA_MIN; sx <= maxX + 1e-3f; sx += PanelElement.SNAP)
                if (layout.isAreaFree(side, sx, sy, element.width(), element.depth(), element.reach(), null, isLabel))
                    return new float[] { sx, sy };
        return null;
    }

    private static PanelElement elementFor(PanelLayout layout, CompoundTag op) {
        if (!op.hasUUID("Id"))
            return null;
        return layout.elementById(op.getUUID("Id")).orElse(null);
    }

    private static boolean withElement(PanelLayout layout, CompoundTag op, Consumer<PanelElement> action) {
        PanelElement element = elementFor(layout, op);
        if (element == null)
            return false;
        action.accept(element);
        return true;
    }

    private static void applyOption(PanelElement element, CompoundTag op) {
        String key = op.getString("Key");
        // a part's own options first (add-on parts; the mod's own claim none)
        if (element.setOption(key, op.getInt("Value")))
            return;
        if (element instanceof ColorableElement colorable && key.equals("color"))
            colorable.setColor(DyeColor.byName(op.getString("Value"), colorable.color()));
        else if (element instanceof ButtonElement button && key.equals("pulse_ticks"))
            button.setPulseTicks(op.getInt("Value"));
        else if (element instanceof BarMeterElement bar && key.equals(BarMeterElement.OPTION_REVERSED))
            bar.setFillsReversed(op.getBoolean("Value"));
        else if (element instanceof CoveredSwitchElement guarded && key.equals("keeps_state"))
            guarded.setKeepsState(op.getBoolean("Value"));
        else if (key.equals("name"))
            element.setName(op.getString("Value")); // cleaned there; ignored by a part that has none
        else if (key.equals("inverted"))
            element.setInverted(op.getBoolean("Value")); // ignored by a part that can't be
        else if (element instanceof LampElement lamp && key.equals("lamp_mode"))
            lamp.setMode(LampElement.Mode.byId(op.getString("Value")));
        else if (element instanceof LampElement lamp && key.equals("lamp_cycle"))
            lamp.setCycle(op.getInt("Value"));
        else if (element instanceof ReadoutElement readout && key.equals("line"))
            readout.setLine(op.getInt("Row"), op.getInt("Value"));
        else if (element instanceof LabelElement label) {
            switch (key) {
                case "text" -> label.setText(op.getString("Value"));
                case "text_color" -> label.setColor(op.getInt("Value"));
                case "scale" -> label.setScale(op.getInt("Value"));
                case "alignment" -> label.setAlignment(LabelElement.Alignment.byName(op.getString("Value")));
                case "width" -> label.setLabelWidth(op.getFloat("Value"));
                case "wrap" -> label.setWrap(op.getBoolean("Value"));
                // a number; true from an older designer reads as 1, the text alone
                case "glow" -> label.setGlow(LabelElement.Glow.byId(op.getInt("Value")));
                case "backplate" -> label.setBackplate(op.getBoolean("Value"));
                case "plate_color" -> label.setPlateColor(DyeColor.byName(op.getString("Value"), label.plateColor()));
                default -> {
                }
            }
            // the designer measured the text as it will be after this change
            if (op.contains("Lines"))
                label.setLines(op.getInt("Lines"));
        }
    }
}
