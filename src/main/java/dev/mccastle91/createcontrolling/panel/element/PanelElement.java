package dev.mccastle91.createcontrolling.panel.element;

import dev.mccastle91.createcontrolling.panel.FrequencyPair;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One component on a console face. Positions are in pixels of the 16×16 px
 * design area, snapped to a 0.5 px grid; sizes are fixed by the
 * {@link PanelElementType}. Subclasses add their options and state through
 * {@link #saveOptions}/{@link #loadOptions} and react to clicks, scrolls and
 * ticks by overriding the hooks below.
 */
public abstract class PanelElement {

    public static final String TAG_TYPE = "Type";
    public static final String TAG_ID = "Id";
    public static final String TAG_X = "X";
    public static final String TAG_Y = "Y";
    public static final String TAG_FREQUENCY = "Frequency";
    public static final String TAG_PAID = "Paid";
    public static final String TAG_INVERTED = "Inverted";
    public static final String TAG_NAME = "PartName";
    /** Which side of a corner console the part is on; saved only when it is side 1. */
    public static final String TAG_SIDE = "Side";
    public static final int MAX_NAME_LENGTH = 32;

    /** Side length of the design area, px. */
    public static final float FACE_SIZE = 16f;
    /** The outer 1 px ring is the casing frame; components stay inside it. */
    public static final float AREA_MIN = 1f;
    public static final float AREA_MAX = FACE_SIZE - 1f;
    public static final float SNAP = 0.5f;

    private final PanelElementType<?> type;
    private UUID id = UUID.randomUUID();
    private float x = AREA_MIN;
    private float y = AREA_MIN;
    private FrequencyPair frequency = FrequencyPair.EMPTY;
    /** The exact items paid to mount this part, given back when it's removed. */
    private List<ItemStack> paid = List.of();
    /** Turned over: a control sends 15 less what it is set to, a lamp or meter shows 15 less its signal. */
    private boolean inverted;
    /** What computers can find this part by, set in the designer; empty for none. */
    private String name = "";
    /** The side of a corner console the part is on (see {@code CornerGeometry}); 0 on any other console. */
    private int side;
    /** The sound of the last change, until the console plays it. Never saved or synced. */
    private PartSound pendingSound;

    protected PanelElement(PanelElementType<?> type) {
        this.type = type;
    }

    public final PanelElementType<?> type() {
        return type;
    }

    /** Whether this element sends on its frequency. */
    public abstract boolean isTransmitter();

    /** Whether this element reads its frequency's current strength. */
    public abstract boolean isReceiver();

    protected abstract void saveOptions(CompoundTag tag, HolderLookup.Provider registries);

    protected abstract void loadOptions(CompoundTag tag, HolderLookup.Provider registries);

    public final CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_TYPE, type.id());
        tag.putUUID(TAG_ID, id);
        tag.putFloat(TAG_X, x);
        tag.putFloat(TAG_Y, y);
        if (!frequency.isEmpty())
            tag.put(TAG_FREQUENCY, frequency.save(registries));
        if (!paid.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack stack : paid)
                list.add(McCompat.saveStack(stack, registries));
            tag.put(TAG_PAID, list);
        }
        if (inverted)
            tag.putBoolean(TAG_INVERTED, true);
        if (!name.isEmpty())
            tag.putString(TAG_NAME, name);
        if (side != 0)
            tag.putInt(TAG_SIDE, side);
        saveOptions(tag, registries);
        return tag;
    }

    public final void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.hasUUID(TAG_ID))
            id = tag.getUUID(TAG_ID);
        frequency = tag.contains(TAG_FREQUENCY)
                ? FrequencyPair.load(tag.getCompound(TAG_FREQUENCY), registries)
                : FrequencyPair.EMPTY;
        List<ItemStack> loaded = new ArrayList<>();
        for (Tag entry : tag.getList(TAG_PAID, Tag.TAG_COMPOUND)) {
            ItemStack stack = McCompat.loadStack((CompoundTag) entry, registries);
            if (!stack.isEmpty())
                loaded.add(stack);
        }
        paid = List.copyOf(loaded);
        inverted = invertible() && tag.getBoolean(TAG_INVERTED);
        name = cleanName(tag.getString(TAG_NAME));
        side = tag.getInt(TAG_SIDE) == 1 ? 1 : 0;
        loadOptions(tag, registries);
        // after options: a label's width depends on them
        setPos(tag.getFloat(TAG_X), tag.getFloat(TAG_Y));
        pendingSound = null; // loading is silent
    }

    // --- Placement --------------------------------------------------------

    public UUID id() {
        return id;
    }

    /** The side of a corner console the part is on: 0 or 1; always 0 on any other console. */
    public int side() {
        return side;
    }

    /** Puts the part on a side of a corner console (0 or 1). A part never moves between sides once placed. */
    public void setSide(int side) {
        this.side = side == 1 ? 1 : 0;
    }

    /** Gives this part an id of its own: two consoles in one block can come from the same design. */
    public void renewId() {
        id = UUID.randomUUID();
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public float width() {
        return type.width();
    }

    public float depth() {
        return type.depth();
    }

    /** How far the part stands off the face, px. */
    public float height() {
        return type.height();
    }

    /**
     * The highest the part ever stands off the face, px, whatever state it is
     * in: how far over it the console can be aimed at (a guard that lifts).
     */
    public float reach() {
        return height();
    }

    /**
     * What the click ray is tested against: boxes {x0, y0, z0, x1, y1, z1} in
     * px from the part's corner, z off the face. Most parts are one box; a
     * part with more reports which was hit as the click's zone (the index).
     */
    public float[][] pickBoxes() {
        return new float[][] { { 0, 0, 0, width(), depth(), height() } };
    }

    public static float snap(float value) {
        return Math.round(value / SNAP) * SNAP;
    }

    /** Where {@link #setPos} would put the left edge for a requested x. */
    public float clampX(float x) {
        return Mth.clamp(snap(x), AREA_MIN, Math.max(AREA_MIN, AREA_MAX - width()));
    }

    /** Where {@link #setPos} would put the far edge for a requested y. */
    public float clampY(float y) {
        return Mth.clamp(snap(y), AREA_MIN, Math.max(AREA_MIN, AREA_MAX - depth()));
    }

    /** Snapped to the 0.5 px grid and clamped inside the frame. */
    public void setPos(float x, float y) {
        this.x = clampX(x);
        this.y = clampY(y);
    }

    /** Re-clamps after a size-affecting option change. */
    protected void reclamp() {
        setPos(x, y);
    }

    public boolean contains(float px, float py) {
        return px >= x && px < x + width() && py >= y && py < y + depth();
    }

    public boolean overlaps(float ox, float oy, float ow, float od) {
        return ox < x + width() && ox + ow > x && oy < y + depth() && oy + od > y;
    }

    /**
     * The part's own name, by which a computer can find it whatever its
     * index has become; empty if it has none. Any part with a Redstone Link
     * role can have one (see {@link #nameable}).
     */
    public final String name() {
        return name;
    }

    /** Whether the designer offers this part a name: the parts a computer can work. */
    public boolean nameable() {
        return isTransmitter() || isReceiver();
    }

    /** Sets the name (cleaned, see {@link #cleanName}); true if it changed. */
    public final boolean setName(String requested) {
        String clean = nameable() ? cleanName(requested) : "";
        if (clean.equals(name))
            return false;
        name = clean;
        return true;
    }

    /** Printable characters only, no formatting codes, trimmed, at most {@link #MAX_NAME_LENGTH}. */
    public static String cleanName(String requested) {
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < requested.length(); i++) {
            char c = requested.charAt(i);
            if (c == '\u00A7')
                i++; // a formatting code: the mark and the letter after it
            else if (c >= ' ' && c != 0x7F)
                clean.append(c);
        }
        String trimmed = clean.toString().trim();
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH).trim() : trimmed;
    }

    public FrequencyPair frequency() {
        return frequency;
    }

    public void setFrequency(FrequencyPair frequency) {
        this.frequency = frequency;
    }

    public List<ItemStack> paid() {
        return paid;
    }

    public void setPaid(List<ItemStack> paid) {
        List<ItemStack> copy = new ArrayList<>();
        paid.forEach(stack -> copy.add(stack.copy()));
        this.paid = List.copyOf(copy);
    }

    // --- Behaviour hooks (server side) -------------------------------------

    /** Notes the sound of a change just made; the console plays it once (see {@link #takeSound}). */
    protected void sound(PartSound sound) {
        pendingSound = sound;
    }

    /** The sound of this part's last change, if it hasn't been played yet; asking clears it. */
    public PartSound takeSound() {
        PartSound sound = pendingSound;
        pendingSound = null;
        return sound;
    }

    /** Labels and other passive parts let clicks fall through to what's beneath. */
    public boolean takesClicks() {
        return isTransmitter();
    }

    /** Whether sneak-clicking acts on this element instead of opening the designer. */
    public boolean takesSneakClicks() {
        return false;
    }

    /**
     * A click at ({@code localX}, {@code localY}) px inside this element's
     * footprint. Returns true if the element's state changed.
     */
    public boolean click(float localX, float localY, boolean sneaking) {
        return false;
    }

    /** As above, for parts with more than one click zone (see {@link #pickBoxes}). */
    public boolean click(int zone, float localX, float localY, boolean sneaking) {
        return click(localX, localY, sneaking);
    }

    /**
     * As above, with whoever clicked, for parts that care who it is (a key
     * switch asks for its key); null when no player did.
     */
    public boolean click(int zone, float localX, float localY, boolean sneaking,
                         @org.jetbrains.annotations.Nullable net.minecraft.world.entity.player.Player actor) {
        return click(zone, localX, localY, sneaking);
    }

    /**
     * Whether a left click (the client's Operate Part key or left-click option)
     * works this part as a sneaking click does, to step it back: a knob or
     * slider goes down. On other parts a sneaking click means something else
     * (a guard, a key), so a left click is a plain click there. (API 3)
     */
    public boolean stepsBackOnLeftClick() {
        return false;
    }

    /** Scroll adjustment (sneak + mouse wheel). Returns true if state changed. */
    public boolean scroll(int delta) {
        return false;
    }

    /**
     * Sets a control the way a hand would so that it sends {@code strength}
     * (0-15); on/off controls treat anything above 0 as on. Used by
     * automation (computers). Returns true if the state changed.
     */
    public boolean operate(int strength) {
        return false;
    }

    /** Server tick; returns true if the transmitted strength changed (e.g. a pulse ended). */
    public boolean tick() {
        return false;
    }

    /**
     * Server tick for parts whose type was registered with
     * {@code ConsoleApi.setTicksInWorld}, after {@link #tick}: {@code world}
     * tells where the console is and how its face lies. Spread costly work over
     * ticks. Returns true if the part changed: its signal is sent again and
     * clients are told. (API 3)
     */
    public boolean tickInWorld(dev.mccastle91.createcontrolling.api.PartWorld world) {
        return false;
    }

    /**
     * Whether a tick changed state that {@link #saveOptions} writes; asking
     * clears it. The console then marks itself changed so the state survives a
     * restart. (API 3)
     */
    public boolean takeUnsavedTick() {
        return false;
    }

    /** Whether a state change should be written to disk (latching parts) or is transient. */
    public boolean hasPersistentState() {
        return false;
    }

    /**
     * How many frequencies the part has besides its own, at most
     * {@link #MAX_EXTRA_LINKS}. Each gets a link and a pair of slots in the
     * designer; the part saves them itself in {@link #saveOptions}. (API 3)
     */
    public int inputCount() {
        return 0;
    }

    /** The most extra links a part can have. */
    public static final int MAX_EXTRA_LINKS = 2;

    /** Extra link {@code index}'s frequency, or {@link FrequencyPair#EMPTY}. */
    public FrequencyPair inputFrequency(int index) {
        return FrequencyPair.EMPTY;
    }

    /** Sets extra link {@code index}'s frequency, from the designer. */
    public void setInputFrequency(int index, FrequencyPair frequency) {
    }

    /**
     * A listening extra link's signal changed. Note it and act on it in
     * {@link #tick}, which runs on the server every tick.
     */
    public void receiveInput(int index, int strength) {
    }

    /** Whether extra link {@code index} sends rather than listens. */
    public boolean extraLinkSends(int index) {
        return false;
    }

    /** What a sending extra link sends, 0-15. */
    public int extraLinkStrength(int index) {
        return 0;
    }

    /** Lang key of the caption over a pair of frequency slots: 0 is the part's own, 1 and up its extra links. */
    public String linkName(int pair) {
        return pair == 0 ? "gui.create_controlling.link.own" : "gui.create_controlling.link.extra";
    }

    /** Lang key of the tooltip on a pair of frequency slots, numbered as for {@link #linkName}. */
    public String linkHint(int pair) {
        return "gui.create_controlling.frequency_slot_hint";
    }

    // --- Signal --------------------------------------------------------------

    /**
     * Strength (0-15) this control is set to: what it sends unless it is
     * inverted (see {@link #outputStrength}). The part is drawn from this, so
     * an inverted switch still looks on when it is thrown.
     */
    public int transmittedStrength() {
        return 0;
    }

    /**
     * Whether this kind of part can be inverted. Controls and plain 0-15
     * indicators can; parts that show text or a number, or that stand in for
     * a Create block with a meaning of its own, can't.
     */
    public boolean invertible() {
        return false;
    }

    public final boolean inverted() {
        return inverted;
    }

    /** Ignored by a part that can't be inverted. */
    public final void setInverted(boolean inverted) {
        this.inverted = inverted && invertible();
    }

    /** Strength (0-15) on the other side of an inverted part: 15 becomes 0, 4 becomes 11. */
    public static int flip(int strength) {
        return 15 - Mth.clamp(strength, 0, 15);
    }

    /**
     * What a control puts on its frequency (and on a cable, and tells a
     * computer): what it is set to, or 15 less that when inverted, so an
     * inverted button sends 15 until it is pressed.
     */
    public final int outputStrength() {
        return inverted ? flip(transmittedStrength()) : transmittedStrength();
    }

    /** Pushes the network's strength into a receiver; true if its stored value changed. */
    public boolean receiveStrength(int strength) {
        return false;
    }

    /**
     * Pushes the signal of a cable wired to a receiver (another mod's wiring);
     * it shows whichever is stronger, that or its frequency's. True if what it shows changed.
     */
    public boolean receiveWired(int strength) {
        return false;
    }

    /** Transient visual state synced to clients (pulse glow, received strength). */
    public int displayStrength() {
        return transmittedStrength();
    }

    /** Client-side application of a synced {@link #displayStrength()}. */
    public void applyDisplayStrength(int strength) {
    }

    /** Transient text synced to clients beside {@link #displayStrength()} (a floor's name); never saved. */
    public String displayText() {
        return "";
    }

    /** Client-side application of a synced {@link #displayText()}. */
    public void applyDisplayText(String text) {
    }

    // --- Hooks for parts the designer and integrations don't know (add-ons) ----

    /**
     * Settings the designer shows for this part when it is selected, built
     * from its current state (it is asked every frame). The mod's own parts
     * have their controls built into the designer and return none.
     */
    public List<dev.mccastle91.createcontrolling.api.PartOption> options() {
        return List.of();
    }

    /**
     * Server side: sets one of the {@link #options()} (or any other key an
     * add-on sends). Clamp the value here; never trust it. Returns true if
     * the key is this part's, whether or not anything changed. What it
     * changes must be written by {@link #saveOptions}.
     */
    public boolean setOption(String key, int value) {
        return false;
    }

    /**
     * The new value of a text, picture or sound option, on the server. The
     * server has already checked it against the option (see
     * {@code PartOption.accept}). Returns true if the part changed. (API 3)
     */
    public boolean setTextOption(String key, String value) {
        return false;
    }

    /**
     * The footprint the part would have with option {@code key} at
     * {@code value}, or null if that option doesn't resize it. The console
     * checks for room first, calls {@link #setOption} only if there is some,
     * and moves the part back inside the face if it grew past an edge. (API 3)
     */
    @org.jetbrains.annotations.Nullable
    public dev.mccastle91.createcontrolling.api.PartSize footprintFor(String key, int value) {
        return null;
    }

    /**
     * Adds this part's own fields to what integrations list about it (a
     * computer's {@code getComponents()}): plain strings, numbers and booleans.
     */
    public void describe(java.util.Map<String, Object> out) {
    }
}
