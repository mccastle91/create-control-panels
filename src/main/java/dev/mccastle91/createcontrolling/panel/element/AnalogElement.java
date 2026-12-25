package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

/**
 * An analog output (knob or slider): a 0-15 value sent continuously on its
 * frequency. Sneak + scroll nudges it by one. The value persists.
 *
 * Each control can be limited to part of that range: a lowest and a highest
 * value it stops at, however it is worked (hand, drag or computer). The
 * handle keeps its place on the full 0-15 scale, so a limited control simply
 * stops short of the ends. The limits can meet but never cross.
 *
 * Worked by hand it sends as Create's Analog Lever does: the handle moves at
 * once, the signal follows in one change when it has not been moved for
 * {@link #SETTLE_TICKS}. Sending every step of a drag breaks kinetic blocks,
 * which Create destroys when their speed changes too often in a short time.
 */
public abstract class AnalogElement extends PanelElement implements ColorableElement {

    public static final String TAG_VALUE = "Value";
    public static final String TAG_COLOR = "Color";
    public static final String TAG_MIN = "Min";
    public static final String TAG_MAX = "Max";
    public static final int MAX_VALUE = 15;
    /** How long a hand has to leave the control alone before it sends, ticks: the delay of Create's Analog Lever. */
    public static final int SETTLE_TICKS = 15;

    /** Where the handle stands. */
    private int value;
    /** What the control sends; behind {@link #value} while a hand is moving it. Never saved: a loaded control sends its value. */
    private int sent;
    /** Ticks until the value is sent; 0 when nothing is waiting. */
    private int settling;
    private int min = 0;
    private int max = MAX_VALUE;
    private DyeColor color;

    protected AnalogElement(PanelElementType<?> type, DyeColor defaultColor) {
        super(type);
        this.color = defaultColor;
    }

    protected abstract DyeColor defaultColor();

    @Override
    public boolean isTransmitter() {
        return true;
    }

    @Override
    public boolean isReceiver() {
        return false;
    }

    @Override
    public boolean invertible() {
        return true;
    }

    @Override
    public boolean stepsBackOnLeftClick() {
        return true;
    }

    @Override
    public boolean scroll(int delta) {
        return turnTo(value + delta);
    }

    /** A computer's setting is sent at once: a program that ramps a control would otherwise send nothing until it was done. */
    @Override
    public boolean operate(int strength) {
        int before = sent;
        boolean moved = turnTo(strength);
        sendNow();
        return moved || sent != before;
    }

    /**
     * Moves the control as a hand would: heard if it moved, and sent once it
     * is left alone (see {@link #SETTLE_TICKS}). Returns true if it moved.
     */
    public boolean turnTo(int requested) {
        int clamped = Mth.clamp(requested, min, max);
        if (clamped == value)
            return false;
        value = clamped;
        settling = SETTLE_TICKS;
        sound(PartSound.detent(value));
        return true;
    }

    @Override
    public boolean tick() {
        if (settling == 0 || --settling > 0)
            return false;
        int before = sent;
        sendNow();
        return sent != before;
    }

    private void sendNow() {
        sent = value;
        settling = 0;
    }

    @Override
    public boolean hasPersistentState() {
        return true;
    }

    @Override
    public int transmittedStrength() {
        return sent;
    }

    /** Where the handle stands, which is what it sends once it is left alone. */
    public int value() {
        return value;
    }

    /** Sets the value outright, sent at once. Returns true if the value changed. */
    public boolean setValue(int value) {
        int clamped = Mth.clamp(value, min, max);
        boolean changed = clamped != this.value;
        this.value = clamped;
        sendNow();
        return changed;
    }

    /** Whether a held drag raises this control by moving the mouse up rather than right. */
    public boolean dragsVertically() {
        return false;
    }

    /** The lowest value this control goes to. */
    public int min() {
        return min;
    }

    /** The highest value this control goes to. */
    public int max() {
        return max;
    }

    /** The limits worth marking on the part: the lowest and highest value, where they aren't the scale's own ends. */
    public int[] stops() {
        boolean low = min > 0, high = max < MAX_VALUE;
        if (low && high)
            return new int[] { min, max };
        return low ? new int[] { min } : high ? new int[] { max } : new int[0];
    }

    /** Whether the control stops short of either end of the 0-15 scale. */
    public boolean isLimited() {
        return min > 0 || max < MAX_VALUE;
    }

    /**
     * Sets the lowest value, anywhere from 0 up to the highest. A request
     * outside that is refused outright, not clamped: nothing changes. The
     * current value moves up to the new limit if it was below it. Returns
     * true if the limit changed.
     */
    public boolean setMin(int requested) {
        if (requested < 0 || requested > max || requested == min)
            return false;
        min = requested;
        turnToLimit();
        return true;
    }

    /** As {@link #setMin}, for the highest value: anywhere from the lowest up to 15. */
    public boolean setMax(int requested) {
        if (requested > MAX_VALUE || requested < min || requested == max)
            return false;
        max = requested;
        turnToLimit();
        return true;
    }

    /** A limit dragged in the designer can carry the handle along, step by step: that waits as a hand's own drag does. */
    private void turnToLimit() {
        int limited = Mth.clamp(value, min, max);
        if (limited == value)
            return;
        value = limited;
        settling = SETTLE_TICKS;
    }

    /** Click steps one forward; sneak-click steps one back. */
    @Override
    public boolean click(float localX, float localY, boolean sneaking) {
        return turnTo(value + (sneaking ? -1 : 1));
    }

    /** Sneak-clicking an analog control steps it back rather than opening the designer. */
    @Override
    public boolean takesSneakClicks() {
        return true;
    }

    @Override
    public DyeColor color() {
        return color;
    }

    @Override
    public void setColor(DyeColor color) {
        this.color = color == null ? defaultColor() : color;
    }

    @Override
    protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(TAG_VALUE, value);
        tag.putString(TAG_COLOR, color.getName());
        if (isLimited()) {
            tag.putInt(TAG_MIN, min);
            tag.putInt(TAG_MAX, max);
        }
    }

    @Override
    protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
        // limits first (value is clamped into them); bad data falls back to the full range
        int loadedMin = tag.contains(TAG_MIN) ? tag.getInt(TAG_MIN) : 0;
        int loadedMax = tag.contains(TAG_MAX) ? tag.getInt(TAG_MAX) : MAX_VALUE;
        boolean valid = loadedMin >= 0 && loadedMax <= MAX_VALUE && loadedMin <= loadedMax;
        min = valid ? loadedMin : 0;
        max = valid ? loadedMax : MAX_VALUE;
        setValue(tag.getInt(TAG_VALUE));
        setColor(DyeColor.byName(tag.getString(TAG_COLOR), defaultColor()));
    }
}
