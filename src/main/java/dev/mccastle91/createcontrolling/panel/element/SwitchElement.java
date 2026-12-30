package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;

/**
 * Toggle switch: a lever rod that flips between 0 and 15. The state persists.
 * The selector, pistol grip, rocker, knife switch and pull handle are this part in another
 * body (see {@link PanelElements}): the renderer tells them apart by type.
 */
public class SwitchElement extends PanelElement implements ColorableElement {

    public static final String TAG_ON = "On";
    public static final String TAG_COLOR = "Color";
    public static final DyeColor DEFAULT_COLOR = DyeColor.RED;

    private boolean on;
    private final DyeColor defaultColor;
    private DyeColor color;

    public SwitchElement(PanelElementType<? extends SwitchElement> type) {
        this(type, DEFAULT_COLOR);
    }

    /** A switch whose handle starts out in another colour. */
    public SwitchElement(PanelElementType<? extends SwitchElement> type, DyeColor defaultColor) {
        super(type);
        this.defaultColor = defaultColor;
        this.color = defaultColor;
    }

    /** The sound of being switched: a lever's click, unless the part is something else. */
    protected PartSound switchSound(boolean on) {
        return PartSound.lever(on);
    }

    @Override
    public boolean isTransmitter() {
        return true;
    }

    @Override
    public boolean isReceiver() {
        return false;
    }

    @Override
    public boolean invertible() {
        return true;
    }

    @Override
    public boolean click(float localX, float localY, boolean sneaking) {
        on = !on;
        sound(switchSound(on));
        return true;
    }

    @Override
    public boolean operate(int strength) {
        boolean changed = on != strength > 0;
        on = strength > 0;
        if (changed)
            sound(switchSound(on));
        return changed;
    }

    @Override
    public boolean hasPersistentState() {
        return true;
    }

    @Override
    public int transmittedStrength() {
        return on ? 15 : 0;
    }

    public boolean isOn() {
        return on;
    }

    public void setOn(boolean on) {
        this.on = on;
    }

    @Override
    public DyeColor color() {
        return color;
    }

    @Override
    public void setColor(DyeColor color) {
        this.color = color == null ? defaultColor : color;
    }

    @Override
    protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(TAG_ON, on);
        tag.putString(TAG_COLOR, color.getName());
    }

    @Override
    protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
        on = tag.getBoolean(TAG_ON);
        setColor(DyeColor.byName(tag.getString(TAG_COLOR), defaultColor));
    }
}
