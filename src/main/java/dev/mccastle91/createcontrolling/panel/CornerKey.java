package dev.mccastle91.createcontrolling.panel;

/**
 * Which corner a layout was drawn for: its kind, its size, and whether it is
 * on a ceiling. Saved with the layout of a corner console (and a blueprint of
 * one), so the design knows the faces its two sides were placed on. A
 * ceiling corner's plan is the floor's turned 180 degrees (see
 * {@link CornerGeometry}), so each side's region lies elsewhere in design
 * coordinates: a floor design does not fit a ceiling corner, nor the reverse.
 */
public record CornerKey(CornerKind kind, CornerSize size, boolean ceiling) {

    /** A floor corner's key. */
    public CornerKey(CornerKind kind, CornerSize size) {
        this(kind, size, false);
    }
}
