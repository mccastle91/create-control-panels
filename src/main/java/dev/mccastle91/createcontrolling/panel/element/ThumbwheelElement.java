package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.world.item.DyeColor;

/**
 * Thumbwheel: a ridged wheel on edge in a small housing, with the value it
 * is set to showing in a window above it. Worked like a knob: a click steps
 * it up, a sneak-click down, holding and dragging up or down rolls it.
 */
public class ThumbwheelElement extends AnalogElement {

    public static final DyeColor DEFAULT_COLOR = DyeColor.BLACK;

    public ThumbwheelElement(PanelElementType<? extends ThumbwheelElement> type) {
        super(type, DEFAULT_COLOR);
    }

    @Override
    protected DyeColor defaultColor() {
        return DEFAULT_COLOR;
    }

    @Override
    public boolean dragsVertically() {
        return true;
    }
}
