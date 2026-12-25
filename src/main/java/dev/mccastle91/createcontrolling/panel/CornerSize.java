package dev.mccastle91.createcontrolling.panel;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How much of its block a corner covers: the whole block, or a half corner's
 * footprint. A half corner's two sides are each half a block deep; which half
 * of its run each one takes gives the size: both the front half (LONG, an L
 * over three quarters of the block, for an outer corner), both the back half
 * (SHORT, a quarter), or one of each (OFFSET, half the block: side 0 takes
 * the half a long corner's side 0 takes and side 1 the half a short one's
 * takes; OFFSET_MIRRORED the other way round). See {@link CornerGeometry}.
 */
public enum CornerSize implements StringRepresentable {
    FULL,
    LONG,
    SHORT,
    OFFSET,
    OFFSET_MIRRORED;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The size a mirror image of a corner of this size has: a mirror trades the two sides. */
    public CornerSize mirrored() {
        return this == OFFSET ? OFFSET_MIRRORED : this == OFFSET_MIRRORED ? OFFSET : this;
    }
}
