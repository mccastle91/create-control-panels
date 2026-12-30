package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.world.item.DyeColor;

/**
 * The component set. Sizes are footprint width × depth on the 16×16 px face,
 * plus how far the part stands off it. Class-loading this registers all types;
 * the designer's part list takes its groups and order from {@code client.PaletteGroup}:
 * a new part goes there too.
 */
public final class PanelElements {

    // Outputs
    public static final PanelElementType<ButtonElement> BUTTON =
            PanelElementType.register("button", ButtonElement::new, 3, 3, 1.5f);
    public static final PanelElementType<LatchingButtonElement> LATCHING_BUTTON =
            PanelElementType.register("latching_button", LatchingButtonElement::new, 3, 3, 1.5f);
    public static final PanelElementType<ButtonElement> LARGE_BUTTON =
            PanelElementType.register("large_button", ButtonElement::new, 5, 5, 1.5f);
    public static final PanelElementType<SwitchElement> TOGGLE_SWITCH =
            PanelElementType.register("toggle_switch", SwitchElement::new, 2, 3, 2.25f);
    public static final PanelElementType<CoveredSwitchElement> COVERED_SWITCH =
            PanelElementType.register("covered_switch", CoveredSwitchElement::new, 2, 3, 2.4f);
    public static final PanelElementType<KnobElement> KNOB =
            PanelElementType.register("knob", KnobElement::new, 4, 4, 1.25f);
    public static final PanelElementType<SliderElement> SLIDER_H =
            PanelElementType.register("slider_h", type -> new SliderElement(type, false), 8, 1.5f, 1f);
    public static final PanelElementType<SliderElement> SLIDER_V =
            PanelElementType.register("slider_v", type -> new SliderElement(type, true), 1.5f, 8, 1f);
    public static final PanelElementType<AnalogLeverElement> ANALOG_LEVER =
            PanelElementType.register("analog_lever", AnalogLeverElement::new, 3, 4, 3.2f);

    // Inputs
    public static final PanelElementType<LampElement> LAMP =
            PanelElementType.register("lamp", LampElement::new, 2, 2, 0.5f);
    public static final PanelElementType<LampElement> LARGE_LAMP =
            PanelElementType.register("large_lamp", LampElement::new, 4, 4, 0.5f);
    public static final PanelElementType<NeedleMeterElement> NEEDLE_METER =
            PanelElementType.register("needle_meter", NeedleMeterElement::new, 6, 5, 0.5f);
    // default lengths; each bar meter sets its own (see BarMeterElement). The horizontal one keeps
    // the id the single bar meter had before it was split in two, so older consoles load as they were
    public static final PanelElementType<BarMeterElement> BAR_METER =
            PanelElementType.register("bar_meter", type -> new BarMeterElement(type, false), 6, 2, 0.5f);
    public static final PanelElementType<BarMeterElement> BAR_METER_V =
            PanelElementType.register("bar_meter_v", type -> new BarMeterElement(type, true), 2, 6, 0.5f);
    public static final PanelElementType<NixieElement> NIXIE =
            PanelElementType.register("nixie", NixieElement::new, NixieStripElement.rowWidth(2), 4, 3.5f);

    // Readouts show text from a Display Link; each sets its own width (see ReadoutElement)
    public static final PanelElementType<NixieStripElement> NIXIE_STRIP =
            PanelElementType.register("nixie_strip", NixieStripElement::new,
                    NixieStripElement.rowWidth(NixieStripElement.DEFAULT_TUBES), 4, 3.5f);
    public static final PanelElementType<DisplayBoardElement> DISPLAY_BOARD =
            PanelElementType.register("display_board", DisplayBoardElement::new, 12, 6, 1f);

    // Passive; width is per-label, depth follows its text scale
    public static final PanelElementType<LabelElement> LABEL =
            PanelElementType.register("label", LabelElement::new,
                    LabelElement.DEFAULT_WIDTH, LabelElement.DEPTH_PER_SCALE, 0f);

    // Parts that act on the contraption the console rides (see compat/create/contraption):
    // Create's Contraption Controls, taken apart into a switch for actors and an elevator's panel.
    // The actor switch is Create's top
    // plate cut down to 8 x 4 px at Create's own texel size: its 2 x 4 arrows either side of a
    // 4 x 4 button, which alone stands off the face.
    public static final PanelElementType<ActorSwitchElement> ACTOR_SWITCH =
            PanelElementType.register("actor_switch", ActorSwitchElement::new, 8, 4, 1f);
    public static final PanelElementType<FloorButtonElement> FLOOR_BUTTON =
            PanelElementType.register("floor_button", FloorButtonElement::new, 3, 3, 1.5f);
    public static final PanelElementType<FloorReadoutElement> FLOOR_READOUT =
            PanelElementType.register("floor_readout", FloorReadoutElement::new,
                    NixieStripElement.rowWidth(FloorReadoutElement.TUBES), 4, 3.5f);

    // 0.3.0: a toggle switch that turns only for whoever holds its key
    public static final PanelElementType<KeySwitchElement> KEY_SWITCH =
            PanelElementType.register("key_switch", KeySwitchElement::new, 2, 2, 2.25f);

    // A latching button on the large button's footprint
    public static final PanelElementType<LatchingButtonElement> LARGE_LATCHING_BUTTON =
            PanelElementType.register("large_latching_button", LatchingButtonElement::new, 5, 5, 1.5f);

    // More controls, for variety (2026-12).
    // The first four are the toggle switch in another body; the renderer tells them apart by type.
    public static final PanelElementType<SwitchElement> SELECTOR_SWITCH =
            PanelElementType.register("selector_switch", type -> new SwitchElement(type, DyeColor.BLACK), 3, 3, 2f);
    public static final PanelElementType<SwitchElement> ROCKER_SWITCH =
            PanelElementType.register("rocker_switch", SwitchElement::new, 2, 3, 1f);
    public static final PanelElementType<KnifeSwitchElement> KNIFE_SWITCH =
            PanelElementType.register("knife_switch", KnifeSwitchElement::new, 3, 6, 3.5f);
    public static final PanelElementType<SwitchElement> PULL_HANDLE =
            PanelElementType.register("pull_handle", SwitchElement::new, 3, 3, 3.2f);
    public static final PanelElementType<EmergencyStopElement> EMERGENCY_STOP =
            PanelElementType.register("emergency_stop", EmergencyStopElement::new, 4, 4, 2.5f);
    public static final PanelElementType<StartStopElement> START_STOP =
            PanelElementType.register("start_stop", StartStopElement::new, 3, 5, 1.5f);
    // a toggle that springs back: a button's pulse, a toggle switch's look
    public static final PanelElementType<ButtonElement> MOMENTARY_TOGGLE =
            PanelElementType.register("momentary_toggle", ButtonElement::new, 2, 3, 2.25f);
    // knobs in another body: a selector's pointer handle, a valve wheel
    public static final PanelElementType<KnobElement> ROTARY_SELECTOR =
            PanelElementType.register("rotary_selector", KnobElement::new, 4, 4, 2f);
    public static final PanelElementType<KnobElement> HANDWHEEL =
            PanelElementType.register("handwheel", KnobElement::new, 5, 5, 1.75f);
    public static final PanelElementType<ThumbwheelElement> THUMBWHEEL =
            PanelElementType.register("thumbwheel", ThumbwheelElement::new, 2, 3, 1f);
    // analog levers and vertical sliders with other handles
    public static final PanelElementType<AnalogLeverElement> T_LEVER =
            PanelElementType.register("t_lever", AnalogLeverElement::new, 4, 4, 3.5f);
    public static final PanelElementType<AnalogLeverElement> BAR_LEVER =
            PanelElementType.register("bar_lever", AnalogLeverElement::new, 4, 4, 3.5f);
    public static final PanelElementType<SliderElement> T_SLIDER =
            PanelElementType.register("t_slider", type -> new SliderElement(type, true), 4, 8, 2.5f);
    public static final PanelElementType<SliderElement> BAR_SLIDER =
            PanelElementType.register("bar_slider", type -> new SliderElement(type, true), 4, 8, 2.5f);
    // the same two handles as an on/off lever: thrown forward is on
    public static final PanelElementType<SwitchElement> T_SWITCH =
            PanelElementType.register("t_switch", SwitchElement::new, 4, 4, 3.5f);
    public static final PanelElementType<SwitchElement> BAR_SWITCH =
            PanelElementType.register("bar_switch", SwitchElement::new, 4, 4, 3.5f);
    public static final PanelElementType<BeaconElement> BEACON =
            PanelElementType.register("beacon", BeaconElement::new, 3, 3, 3.5f);
    // displays and plates
    public static final PanelElementType<SegmentDisplayElement> SEGMENT_DISPLAY =
            PanelElementType.register("segment_display", SegmentDisplayElement::new,
                    SevenSegment.rowWidth(SegmentDisplayElement.DIGITS), 4, 0.75f);
    public static final PanelElementType<SegmentReadoutElement> SEGMENT_READOUT =
            PanelElementType.register("segment_readout", SegmentReadoutElement::new,
                    SevenSegment.rowWidth(SegmentReadoutElement.DEFAULT_DIGITS), 4, 0.75f);
    public static final PanelElementType<FloorGaugeElement> FLOOR_GAUGE =
            PanelElementType.register("floor_gauge", FloorGaugeElement::new, 8, 5, 0.5f);
    public static final PanelElementType<PlacardElement> PLACARD =
            PanelElementType.register("placard", PlacardElement::new, 3, 3, 0.75f);
    // a control room's turning handle: a toggle switch in one more body
    public static final PanelElementType<SwitchElement> PISTOL_GRIP =
            PanelElementType.register("pistol_grip", type -> new SwitchElement(type, DyeColor.BLACK), 4, 4, 2.5f);

    private PanelElements() {
    }

    public static void init() {
        // constants above register on class load
    }
}
