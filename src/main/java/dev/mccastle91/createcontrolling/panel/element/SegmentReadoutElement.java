package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;

/**
 * A row of seven-segment digits showing one line a Display Link sends, in a
 * colour of the player's choosing. The size is the number of digits. Numbers
 * read best; letters show as well as seven segments allow.
 */
public class SegmentReadoutElement extends ReadoutElement implements ColorableElement {

    public static final String TAG_COLOR = "Color";
    public static final DyeColor DEFAULT_COLOR = DyeColor.RED;
    public static final int MIN_DIGITS = 2;
    public static final int MAX_DIGITS = 6;
    public static final int DEFAULT_DIGITS = 4;

    private DyeColor color = DEFAULT_COLOR;
    private String fittedText;
    private int[] fitted;

    public SegmentReadoutElement(PanelElementType<? extends SegmentReadoutElement> type) {
        super(type, 1, DEFAULT_DIGITS);
    }

    @Override
    public int minSize() {
        return MIN_DIGITS;
    }

    @Override
    public int maxSize() {
        return MAX_DIGITS;
    }

    @Override
    public float widthFor(int size) {
        return SevenSegment.rowWidth(size);
    }

    @Override
    public int columns() {
        return size();
    }

    /** The segments each digit lights for this text; drawn every frame, so the last answer is kept. */
    public int[] cells(String text) {
        if (!text.equals(fittedText) || fitted.length != size()) {
            fittedText = text;
            fitted = SevenSegment.cells(text, size());
        }
        return fitted;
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
        super.saveOptions(tag, registries);
        tag.putString(TAG_COLOR, color.getName());
    }

    @Override
    protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadOptions(tag, registries);
        setColor(DyeColor.byName(tag.getString(TAG_COLOR), DEFAULT_COLOR));
    }
}
