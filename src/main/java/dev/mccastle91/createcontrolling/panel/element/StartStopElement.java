package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.world.item.DyeColor;

/**
 * Start and stop buttons in one frame, as on a motor starter: the start
 * button (the far half, in the part's colour) switches it on and it stays
 * on; the red stop button (the near half) switches it off. Pressing the one
 * that already had its way does nothing.
 */
public class StartStopElement extends SwitchElement {

    public static final DyeColor DEFAULT_COLOR = DyeColor.GREEN;
    public static final int ZONE_START = 0;
    public static final int ZONE_STOP = 1;

    public StartStopElement(PanelElementType<? extends StartStopElement> type) {
        super(type, DEFAULT_COLOR);
    }

    @Override
    protected PartSound switchSound(boolean on) {
        return PartSound.button(true, false);
    }

    @Override
    public float[][] pickBoxes() {
        float w = width(), d = depth(), h = height();
        return new float[][] { { 0, 0, 0, w, d / 2, h }, { 0, d / 2, 0, w, d, h } };
    }

    @Override
    public boolean click(int zone, float localX, float localY, boolean sneaking) {
        return operate(zone == ZONE_START ? 15 : 0);
    }

    /** A click with no zone lands on whichever button is under it. */
    @Override
    public boolean click(float localX, float localY, boolean sneaking) {
        return click(localY < depth() / 2 ? ZONE_START : ZONE_STOP, localX, localY, sneaking);
    }
}
