package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

import java.util.Locale;

/**
 * Indicator lamp (small or large): glows brighter the stronger its frequency.
 * Inverted, it is the other way round: fully lit with no signal, dimmer as
 * the signal rises, dark at full strength. The signal it receives and
 * reports is the same either way; only what it shows is turned over.
 *
 * A lit lamp glows steadily, blinks (on for half of each cycle, off for the
 * other) or pulses (fades up and down once a cycle). That is drawn by each
 * client from the world's clock, so lamps with the same cycle keep time with
 * each other; nothing about it is sent or ticked.
 */
public class LampElement extends ReceiverElement implements ColorableElement {

    /** How a lit lamp glows. */
    public enum Mode {
        SOLID, PULSE, BLINK;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public static Mode byId(String id) {
            for (Mode mode : values())
                if (mode.id().equals(id))
                    return mode;
            return SOLID;
        }
    }

    public static final String TAG_COLOR = "Color";
    public static final String TAG_MODE = "Mode";
    public static final String TAG_CYCLE = "Cycle";
    public static final DyeColor DEFAULT_COLOR = DyeColor.LIME;
    /** One blink or pulse, in ticks: from five a second to one every four seconds, in tenths of a second. */
    public static final int MIN_CYCLE = 4;
    public static final int MAX_CYCLE = 80;
    public static final int CYCLE_STEP = 2;
    public static final int DEFAULT_CYCLE = 20;

    private final DyeColor defaultColor;
    private DyeColor color;
    private Mode mode = Mode.SOLID;
    private int cycle = DEFAULT_CYCLE;

    public LampElement(PanelElementType<? extends LampElement> type) {
        this(type, DEFAULT_COLOR);
    }

    protected LampElement(PanelElementType<? extends LampElement> type, DyeColor defaultColor) {
        super(type);
        this.defaultColor = defaultColor;
        this.color = defaultColor;
    }

    /** Whether the designer offers solid, pulse and blink for this lamp. */
    public boolean hasModes() {
        return true;
    }

    /** Whether the cycle time means anything as the lamp is set now. */
    public boolean usesCycle() {
        return mode != Mode.SOLID;
    }

    @Override
    public boolean invertible() {
        return true;
    }

    @Override
    public DyeColor color() {
        return color;
    }

    @Override
    public void setColor(DyeColor color) {
        this.color = color == null ? defaultColor : color;
    }

    public Mode mode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode == null ? Mode.SOLID : mode;
    }

    /** The length of one blink or pulse, in ticks. */
    public int cycle() {
        return cycle;
    }

    /** Clamped to {@link #MIN_CYCLE}..{@link #MAX_CYCLE} and rounded to a tenth of a second. */
    public void setCycle(int ticks) {
        this.cycle = Mth.clamp(Math.round(ticks / (float) CYCLE_STEP) * CYCLE_STEP, MIN_CYCLE, MAX_CYCLE);
    }

    /** How brightly the lamp glows when it isn't blinking or pulsing, 0-15: its signal's strength, or 15 less it when inverted. */
    public int brightness() {
        return shownStrength();
    }

    /**
     * How brightly the lamp glows at {@code time} (the world's clock in
     * ticks, with the part of a tick), 0-15: {@link #brightness()} steadily,
     * or switched on and off, or faded up and down, once a cycle. A cycle
     * starts dark, so a blinking lamp is off for its first half.
     */
    public float glow(double time) {
        int full = brightness();
        if (full <= 0 || mode == Mode.SOLID)
            return full;
        double phase = (time % cycle) / cycle;
        if (mode == Mode.BLINK)
            return phase < 0.5 ? 0 : full;
        return (float) (full * (0.5 - 0.5 * Math.cos(2 * Math.PI * phase)));
    }

    @Override
    protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString(TAG_COLOR, color.getName());
        if (mode != Mode.SOLID)
            tag.putString(TAG_MODE, mode.id());
        if (cycle != DEFAULT_CYCLE)
            tag.putInt(TAG_CYCLE, cycle);
    }

    @Override
    protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
        setColor(DyeColor.byName(tag.getString(TAG_COLOR), defaultColor));
        mode = Mode.byId(tag.getString(TAG_MODE));
        setCycle(tag.contains(TAG_CYCLE) ? tag.getInt(TAG_CYCLE) : DEFAULT_CYCLE);
    }
}
