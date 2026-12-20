package dev.mccastle91.createcontrolling.panel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * The sloped body of a console, all in pixels of a 16 px block. The low edge
 * (the hinge) stands {@code frontHeight} px tall; the face rises at
 * {@code angle} degrees towards the opposite edge, which therefore stands
 * {@code frontHeight + 16·tan(angle)} px — at most a full block, so steeper
 * consoles need lower front edges (45° leaves a knife edge at the hinge).
 *
 * In model space (see {@link ConsoleOrientation}) the face rises towards the
 * far edge (z = 0, the top of the design area) unless {@code reversed}, when
 * it rises towards the near edge (z = 1) instead. Which way a console may
 * slope depends on where it hangs (see {@link #forFace}): floors rise away
 * from the player, ceilings hang their far edge down — reversed in model
 * space, because a ceiling's design area is turned to read from below — and
 * walls may raise either their top edge or their bottom edge. A flat shape is
 * never reversed, so equal-looking flat consoles compare equal.
 *
 * A half panel's body is only {@code depth} px deep (8 rather than the whole
 * 16), starting {@code offset} px from the model far edge (z = 0): its face is
 * 16 px wide and {@code depth} px down the design, and its slope rises over
 * that depth, so at 45° its back stands 8 px above its front and the front
 * may stand up to 8 px. Where it sits is the block's to say (see
 * {@code PanelBlock.fitShape}); it is saved with the rest of the shape.
 */
public record ConsoleShape(float angle, float frontHeight, boolean reversed, float depth, float offset) {

    /** A console that fills its block: the whole 16 px deep. */
    public ConsoleShape(float angle, float frontHeight, boolean reversed) {
        this(angle, frontHeight, reversed, BLOCK_PX, 0f);
    }

    public static final float MAX_ANGLE = 45f;
    /** One-click presets for the wrench and the designer's snap points. */
    public static final float[] PRESETS = { 0f, 15f, 30f, 45f };
    /** A flat face needs some thickness to exist at all. */
    public static final float MIN_FLAT_THICKNESS = 1f;
    public static final float BLOCK_PX = 16f;

    public static final ConsoleShape FLAT = new ConsoleShape(0f, 2f, false);
    public static final ConsoleShape DEFAULT = of(15f, 2f);

    private static final String TAG_ANGLE = "Angle";
    private static final String TAG_FRONT = "Front";
    private static final String TAG_REVERSED = "Reversed";
    private static final String TAG_DEPTH = "Depth";
    private static final String TAG_OFFSET = "Offset";
    /** A half panel's depth, px. */
    public static final float HALF_DEPTH = BLOCK_PX / 2f;

    /** Clamps into the valid range: the back edge never leaves the block. */
    public static ConsoleShape of(float angle, float frontHeight) {
        return of(angle, frontHeight, false);
    }

    /** As {@link #of(float, float)}, rising towards the near edge when {@code reversed}. */
    public static ConsoleShape of(float angle, float frontHeight, boolean reversed) {
        return of(angle, frontHeight, reversed, BLOCK_PX, 0f);
    }

    /** As {@link #of(float, float, boolean)}, for a body {@code depth} px deep starting {@code offset} px from the far edge. */
    public static ConsoleShape of(float angle, float frontHeight, boolean reversed, float depth, float offset) {
        float d = Mth.clamp(depth, 1f, BLOCK_PX);
        float o = Mth.clamp(offset, 0f, BLOCK_PX - d);
        float a = Mth.clamp(angle, 0f, MAX_ANGLE);
        boolean flat = a < 0.01f;
        return new ConsoleShape(a, Mth.clamp(frontHeight, minFront(a), maxFront(a, d)), reversed && !flat, d, o);
    }

    /** The same slope on a body {@code depth} px deep starting {@code offset} px from the far edge, the front lowered if it must be. */
    public ConsoleShape withSpan(float depth, float offset) {
        return of(angle, frontHeight, reversed, depth, offset);
    }

    /** Whether the body is shallower than its block (a half panel). */
    public boolean isPartial() {
        return depth < BLOCK_PX - 0.01f;
    }

    /** Where the body starts and ends along model z, in blocks (0 = the far edge). */
    public double zStart() {
        return offset / BLOCK_PX;
    }

    public double zEnd() {
        return (offset + depth) / BLOCK_PX;
    }

    /** The lowest front edge a console at {@code angle} may have, px: a flat one needs some thickness. */
    public static float minFront(float angle) {
        return angle < 0.01f ? MIN_FLAT_THICKNESS : 0f;
    }

    /** The highest front edge a console at {@code angle} may have, px: the back edge stays inside the block. */
    public static float maxFront(float angle) {
        return maxFront(angle, BLOCK_PX);
    }

    /** As {@link #maxFront(float)} for a body {@code depth} px deep: its slope rises over that depth only. */
    public static float maxFront(float angle, float depth) {
        return Math.max(minFront(angle), BLOCK_PX - rise(Mth.clamp(angle, 0f, MAX_ANGLE), depth));
    }

    /** The shape a fresh console starts with on {@code face}: walls start flat. */
    public static ConsoleShape defaultFor(AttachFace face) {
        return face == AttachFace.WALL ? FLAT : DEFAULT.forFace(face);
    }

    /**
     * This shape as a console on {@code face} may hold it: floors always rise
     * away from the player, ceilings always the same way seen from below (in
     * model space that's reversed), walls keep whichever edge is raised.
     */
    public ConsoleShape forFace(AttachFace face) {
        if (face == AttachFace.WALL)
            return this;
        return of(angle, frontHeight, face == AttachFace.CEILING, depth, offset);
    }

    /** Same slope with the other edge raised. */
    public ConsoleShape withReversed(boolean reversed) {
        return of(angle, frontHeight, reversed, depth, offset);
    }

    private static float rise(float angle, float depth) {
        return (float) (depth * Math.tan(Math.toRadians(angle)));
    }

    public float backHeight() {
        return frontHeight + rise(angle, depth);
    }

    /** Height of the model-space far edge (z = 0), px. */
    public float farHeight() {
        return reversed ? frontHeight : backHeight();
    }

    /** Height of the model-space near edge (z = 1), px. */
    public float nearHeight() {
        return reversed ? backHeight() : frontHeight;
    }

    /** Length of the sloped face from near to far edge, px (at least the depth). */
    public float slopeLength() {
        return (float) (depth / Math.cos(Math.toRadians(angle)));
    }

    /**
     * Slope beyond the design area ({@link #depth} px down the design) at each
     * end, px: the design area sits centred on the face, with this much bare
     * plate above and below it.
     */
    public float designMargin() {
        return (slopeLength() - depth) / 2f;
    }

    public boolean isFlat() {
        return angle < 0.01f;
    }

    /** Next angle preset after this one (wrapping), keeping the front height where it still fits. */
    public ConsoleShape nextPreset() {
        return nextPreset(false);
    }

    /**
     * Next angle preset; with {@code bothWays} (wall consoles) the cycle runs
     * up the presets with the top edge raised, then again with the bottom edge
     * raised, then back to flat.
     */
    public ConsoleShape nextPreset(boolean bothWays) {
        for (float preset : PRESETS)
            if (preset > angle + 0.01f)
                return of(preset, frontHeight, reversed, depth, offset);
        if (bothWays && !reversed)
            return of(PRESETS[1], frontHeight, true, depth, offset);
        return of(PRESETS[0], Math.max(frontHeight, FLAT.frontHeight), false, depth, offset);
    }

    /** Snaps to a preset angle when within {@code tolerance} degrees of one. */
    public static float snapAngle(float angle, float tolerance) {
        for (float preset : PRESETS)
            if (Math.abs(angle - preset) <= tolerance)
                return preset;
        return angle;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat(TAG_ANGLE, angle);
        tag.putFloat(TAG_FRONT, frontHeight);
        if (reversed)
            tag.putBoolean(TAG_REVERSED, true);
        if (isPartial()) {
            tag.putFloat(TAG_DEPTH, depth);
            tag.putFloat(TAG_OFFSET, offset);
        }
        return tag;
    }

    public static ConsoleShape load(CompoundTag tag) {
        if (!tag.contains(TAG_ANGLE))
            return DEFAULT;
        return of(tag.getFloat(TAG_ANGLE), tag.getFloat(TAG_FRONT), tag.getBoolean(TAG_REVERSED),
                tag.contains(TAG_DEPTH) ? tag.getFloat(TAG_DEPTH) : BLOCK_PX, tag.getFloat(TAG_OFFSET));
    }
}
