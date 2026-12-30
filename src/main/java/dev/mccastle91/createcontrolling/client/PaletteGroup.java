package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.element.PanelElementType;

import java.util.List;
import java.util.Locale;

import static dev.mccastle91.createcontrolling.panel.element.PanelElements.*;

/**
 * The groups of the designer's part list, in the order they are shown, each
 * with its parts in theirs. A new part of the mod is added here as well.
 */
enum PaletteGroup {

    BUTTONS(BUTTON, LARGE_BUTTON, LATCHING_BUTTON, LARGE_LATCHING_BUTTON, START_STOP, EMERGENCY_STOP),
    SWITCHES(TOGGLE_SWITCH, MOMENTARY_TOGGLE, ROCKER_SWITCH, SELECTOR_SWITCH, PISTOL_GRIP, COVERED_SWITCH, KEY_SWITCH,
            KNIFE_SWITCH, PULL_HANDLE, T_SWITCH, BAR_SWITCH),
    DIALS(KNOB, ROTARY_SELECTOR, HANDWHEEL, THUMBWHEEL),
    LEVERS(ANALOG_LEVER, T_LEVER, BAR_LEVER, SLIDER_H, SLIDER_V, T_SLIDER, BAR_SLIDER),
    LAMPS(LAMP, LARGE_LAMP, BEACON),
    METERS(NEEDLE_METER, BAR_METER, BAR_METER_V, NIXIE, SEGMENT_DISPLAY),
    TEXT(NIXIE_STRIP, SEGMENT_READOUT, DISPLAY_BOARD),
    LABELS(LABEL, PLACARD),
    CONTRAPTIONS(FLOOR_BUTTON, FLOOR_READOUT, FLOOR_GAUGE, ACTOR_SWITCH),
    /** Parts of other mods, and any that no group above names. */
    ADD_ONS;

    private final List<PanelElementType<?>> parts;

    PaletteGroup(PanelElementType<?>... parts) {
        this.parts = List.of(parts);
    }

    /** Its parts in order; none for {@link #ADD_ONS}, which takes what is left. */
    List<PanelElementType<?>> parts() {
        return parts;
    }

    static PaletteGroup of(PanelElementType<?> type) {
        for (PaletteGroup group : values())
            if (group.parts.contains(type))
                return group;
        return ADD_ONS;
    }

    String titleKey() {
        return "gui.create_controlling.group." + name().toLowerCase(Locale.ROOT);
    }
}
