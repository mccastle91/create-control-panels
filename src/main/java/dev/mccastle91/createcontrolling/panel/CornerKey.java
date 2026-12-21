package dev.mccastle91.createcontrolling.panel;

/**
 * Which corner a layout was drawn for: its kind and size. Saved with the
 * layout of a corner console (and a blueprint of one), so the design knows
 * the faces its two sides were placed on.
 */
public record CornerKey(CornerKind kind, CornerSize size) {
}
