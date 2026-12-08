package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.world.item.DyeColor;

/**
 * Emergency stop: a mushroom button that stays down when hit and comes back
 * up when clicked again. It starts out inverted, so it sends 15 while it is
 * up and drops to 0 when hit, which is what stops a machine that runs while
 * it has a signal; the designer's Invert switch turns that round.
 */
public class EmergencyStopElement extends SwitchElement {

    public static final DyeColor DEFAULT_COLOR = DyeColor.RED;

    public EmergencyStopElement(PanelElementType<? extends EmergencyStopElement> type) {
        super(type, DEFAULT_COLOR);
        setInverted(true);
    }

    @Override
    protected PartSound switchSound(boolean on) {
        return PartSound.button(on, true);
    }
}
