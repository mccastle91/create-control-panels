package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.world.item.DyeColor;

/**
 * Rotating beacon: a lamp under a dome whose light sweeps round while it has
 * a signal. It is a lamp in everything but its look: it has no blink or
 * pulse, and its cycle is the time of one turn. Like a lamp's blinking, the
 * sweep is drawn by each client from the world's clock, so beacons set to
 * the same time turn together.
 */
public class BeaconElement extends LampElement {

    public static final DyeColor DEFAULT_COLOR = DyeColor.ORANGE;

    public BeaconElement(PanelElementType<? extends BeaconElement> type) {
        super(type, DEFAULT_COLOR);
    }

    @Override
    public boolean hasModes() {
        return false;
    }

    @Override
    public boolean usesCycle() {
        return true;
    }

    /** Lit, it glows steadily; the turning is in {@link #sweep}. */
    @Override
    public float glow(double time) {
        return brightness();
    }

    /** Where the light points at {@code time}, degrees clockwise from the far edge. */
    public float sweep(double time) {
        return (float) (360.0 * (time % cycle()) / cycle());
    }
}
