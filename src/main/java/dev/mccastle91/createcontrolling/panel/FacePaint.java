package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;

import java.util.Arrays;

/**
 * A drawing on a console's face, under its parts: a grid of half-pixel cells
 * ({@link #CELLS} a side over the 16 px design area), each empty or one of
 * the 16 dye colours. Only the cells inside the face's 1 px frame can be
 * painted; on a half panel only those in its top half are drawn.
 *
 * Paint is a picture and nothing else: it takes no clicks, costs nothing,
 * and never stops a part being placed over it.
 */
public final class FacePaint {

    /** Cells per design px. */
    public static final int PER_PX = 2;
    /** Cells along each side of the design area. */
    public static final int CELLS = 16 * PER_PX;
    /** The first and the end (exclusive) cell inside the frame. */
    public static final int MIN = (int) (PanelElement.AREA_MIN * PER_PX);
    public static final int MAX = CELLS - MIN;
    public static final float CELL_PX = 1f / PER_PX;
    public static final String TAG = "Paint";

    /** 0 empty, else a dye's id plus one. */
    private final byte[] cells = new byte[CELLS * CELLS];

    /** The colour at a cell, or null where it is bare or off the grid. */
    public DyeColor get(int x, int y) {
        if (x < 0 || y < 0 || x >= CELLS || y >= CELLS)
            return null;
        int value = cells[y * CELLS + x];
        return value == 0 ? null : DyeColor.byId(value - 1);
    }

    /** Whether a cell lies inside the frame of a face {@code faceDepth} px down. */
    public static boolean paintable(int x, int y, float faceDepth) {
        return x >= MIN && x < MAX && y >= MIN && y < Math.round((faceDepth - PanelElement.AREA_MIN) * PER_PX);
    }

    /** Paints (or with {@code color} null, rubs out) one cell; returns whether it changed. */
    public boolean set(int x, int y, DyeColor color) {
        if (x < MIN || y < MIN || x >= MAX || y >= MAX)
            return false;
        byte value = (byte) (color == null ? 0 : color.getId() + 1);
        int at = y * CELLS + x;
        if (cells[at] == value)
            return false;
        cells[at] = value;
        return true;
    }

    /** Rubs out every cell; returns whether anything was painted. */
    public boolean clear() {
        boolean any = !isEmpty();
        Arrays.fill(cells, (byte) 0);
        return any;
    }

    public boolean isEmpty() {
        for (byte cell : cells)
            if (cell != 0)
                return false;
        return true;
    }

    public void copyFrom(FacePaint other) {
        System.arraycopy(other.cells, 0, cells, 0, cells.length);
    }

    /** Writes the grid into {@code tag}, only if anything is painted. */
    public void save(CompoundTag tag) {
        if (!isEmpty())
            tag.putByteArray(TAG, cells.clone());
    }

    public void load(CompoundTag tag) {
        Arrays.fill(cells, (byte) 0);
        if (!tag.contains(TAG))
            return;
        byte[] saved = tag.getByteArray(TAG);
        for (int i = 0; i < Math.min(saved.length, cells.length); i++) {
            int x = i % CELLS, y = i / CELLS;
            int value = saved[i];
            // anything outside the frame or past the 16 dyes is dropped rather than drawn wrong
            if (x >= MIN && x < MAX && y >= MIN && y < MAX && value >= 0 && value <= 16)
                cells[i] = (byte) value;
        }
    }
}
