package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;

/**
 * Two seven-segment digits showing its frequency's strength, 0-15: what the
 * nixie tubes show, flat behind a window and in a colour of the player's choosing.
 */
public class SegmentDisplayElement extends ReceiverElement implements ColorableElement {

    public static final String TAG_COLOR = "Color";
    public static final DyeColor DEFAULT_COLOR = DyeColor.RED;
    public static final int DIGITS = 2;

    private DyeColor color = DEFAULT_COLOR;

    public SegmentDisplayElement(PanelElementType<? extends SegmentDisplayElement> type) {
        super(type);
    }

    /** The segments each digit lights (see {@link SevenSegment}); a leading zero is dark. */
    public int[] cells() {
        return SevenSegment.cells(Integer.toString(receivedStrength()), DIGITS);
    }

    @Override
    public DyeColor color() {
        return color;
    }

    @Override
    public void setColor(DyeColor color) {
        this.color = color == null ? DEFAULT_COLOR : color;
    }

    @Override
    protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString(TAG_COLOR, color.getName());
    }

    @Override
    protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
        setColor(DyeColor.byName(tag.getString(TAG_COLOR), DEFAULT_COLOR));
    }
}
