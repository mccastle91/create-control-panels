package dev.mccastle91.createcontrolling.panel;

/** Which way a corner console turns: a hip (outer) or a valley (inner). */
public enum CornerKind {
    /** The face is the lower of its two planes: a roof's hip. */
    OUTER,
    /** The face is the higher of its two planes: a roof's valley. */
    INNER;

    public CornerKind other() {
        return this == OUTER ? INNER : OUTER;
    }
}
