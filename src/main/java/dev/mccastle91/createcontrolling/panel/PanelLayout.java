package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.config.CCConfig;
import dev.mccastle91.createcontrolling.panel.element.LabelElement;
import dev.mccastle91.createcontrolling.panel.element.BarMeterElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.ReadoutElement;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The components on one console face, positioned in pixels of the design
 * area: 16 px wide, and {@link #faceDepth()} px down (16 on a console, 8 on a
 * half panel). Serializes to a versioned NBT root; components of unknown type
 * are skipped on load, so older versions of the mod tolerate newer saves.
 *
 * A console sets the depth from its shape; a blueprint saves the one it was
 * drawn or copied for. Parts keep 1 px clear of the face's edge either way.
 *
 * <b>Corners.</b> A corner console's layout has two sides (see
 * {@link CornerGeometry}), each its own design area {@link #faceDepth(int)} px
 * down, with its own paint. Every part is on one side ({@link PanelElement#side()})
 * and parts only collide with parts on their own side; a part fits only where
 * it stays clear of the crease, standing up to its {@link PanelElement#reach()}.
 * The corner's kind, size and floor or ceiling are saved ({@link CornerKey}); its geometry, which
 * follows the console's shape, is set by the console (see {@link #setCorner}).
 */
public class PanelLayout {

    /** v2: pixel coordinates, fixed component sizes. */
    public static final int FORMAT_VERSION = 2;
    public static final String TAG_VERSION = "Version";
    public static final String TAG_ELEMENTS = "Elements";
    public static final String TAG_FACE_DEPTH = "FaceDepth";
    public static final String TAG_CORNER = "Corner";
    public static final String TAG_PAINT_SIDE_1 = "Paint1";

    private final List<PanelElement> elements = new ArrayList<>();
    /** How far down the design the face runs, px: 16, or 8 on a half panel. */
    private float faceDepth = ConsoleShape.BLOCK_PX;
    /** The drawing under the parts (see {@link FacePaint}). */
    private final FacePaint paint = new FacePaint();
    /** A corner's second side's drawing. */
    private final FacePaint paintSide1 = new FacePaint();
    /** The corner this layout is for, or null for any other console. */
    @org.jetbrains.annotations.Nullable
    private CornerKey corner;
    /** The corner's faces at the console's present shape; null when not known (a blueprint) or not a corner. */
    @org.jetbrains.annotations.Nullable
    private CornerGeometry cornerGeometry;

    /** The drawing on the face (a corner's side 0). */
    public FacePaint paint() {
        return paint;
    }

    /** The drawing on that side of a corner; side 0 is {@link #paint()}. */
    public FacePaint paint(int side) {
        return side == 1 ? paintSide1 : paint;
    }

    /** The corner this layout was drawn for, or null if it is not a corner's. */
    @org.jetbrains.annotations.Nullable
    public CornerKey corner() {
        return corner;
    }

    /** The corner's geometry at the console's shape, if known. */
    @org.jetbrains.annotations.Nullable
    public CornerGeometry cornerGeometry() {
        return cornerGeometry;
    }

    /**
     * Makes this a corner's layout (or, with null, an ordinary one). The
     * geometry is the corner's at the console's present shape, used to keep
     * parts off the crease (a blueprint's is {@link CornerGeometry#drawn}).
     * With no corner there is no second side, so its parts and paint go:
     * nothing is kept that no one could see or reach. Nothing is refunded for
     * them; that is safe because only layouts that never had a second side
     * reach this with null (a console that isn't a corner, on every load and
     * sync): a corner's layout always gets its key back.
     */
    public void setCorner(@org.jetbrains.annotations.Nullable CornerKey key, @org.jetbrains.annotations.Nullable CornerGeometry geometry) {
        corner = key;
        cornerGeometry = key == null ? null : geometry;
        if (key == null) {
            elements.removeIf(element -> element.side() != 0);
            paintSide1.clear();
        }
    }

    /** How many sides parts can go on: 2 on a corner, else 1. */
    public int sides() {
        return corner == null ? 1 : CornerGeometry.SIDES;
    }

    /** Whether {@code side} is one this layout has. */
    public boolean hasSide(int side) {
        return side >= 0 && side < sides();
    }

    /** How far down that side's design runs, px: a corner's side has its own (8 on a half corner). */
    public float faceDepth(int side) {
        if (corner == null)
            return faceDepth;
        if (cornerGeometry != null)
            return cornerGeometry.sideShape(side).depth();
        return corner.size() == CornerSize.FULL ? ConsoleShape.BLOCK_PX : ConsoleShape.HALF_DEPTH;
    }

    /** The lowest a part's near edge may lie on that side, design px. */
    public float areaMaxY(int side) {
        return faceDepth(side) - PanelElement.AREA_MIN;
    }

    /** As {@link #clampY(PanelElement, float)}, on that side. */
    public float clampY(int side, PanelElement element, float y) {
        return Mth.clamp(element.clampY(y), PanelElement.AREA_MIN,
                Math.max(PanelElement.AREA_MIN, areaMaxY(side) - element.depth()));
    }

    public float faceDepth() {
        return faceDepth;
    }

    public void setFaceDepth(float depth) {
        faceDepth = Mth.clamp(depth, 3f, ConsoleShape.BLOCK_PX);
    }

    /** Whether this is the design area of a half panel (or a blueprint for one). */
    public boolean isHalf() {
        return faceDepth < ConsoleShape.BLOCK_PX - 0.01f;
    }

    /** The lowest a part's near edge may lie, design px: 1 px inside the face. */
    public float areaMaxY() {
        return faceDepth - PanelElement.AREA_MIN;
    }

    /** Where a part asking for far edge {@code y} lands: on the grid and inside this face. */
    public float clampY(PanelElement element, float y) {
        return Mth.clamp(element.clampY(y), PanelElement.AREA_MIN, Math.max(PanelElement.AREA_MIN, areaMaxY() - element.depth()));
    }

    /** Whether a footprint lies inside this face's design area (the x bounds are the same on every face); side 0, flat. */
    public boolean fits(float x, float y, float width, float depth) {
        return fits(0, x, y, width, depth, 0f);
    }

    /**
     * Whether a part of that footprint, standing {@code height} px off the
     * face, may sit on that side: inside the side's design area and, on a
     * corner, clear of the crease (see {@link CornerGeometry#boxClear}).
     */
    public boolean fits(int side, float x, float y, float width, float depth, float height) {
        if (!hasSide(side) || !inBounds(x, y, width, depth, areaMaxY(side)))
            return false;
        return cornerGeometry == null || cornerGeometry.boxClear(side, x, y, width, depth, height);
    }

    private static boolean inBounds(float x, float y, float width, float depth, float maxY) {
        return x >= PanelElement.AREA_MIN - 1e-3f && x + width <= PanelElement.AREA_MAX + 1e-3f
                && y >= PanelElement.AREA_MIN - 1e-3f && y + depth <= maxY + 1e-3f;
    }

    /**
     * Whether every part would still fit with the corner's faces as
     * {@code geometry} has them: a slope change that would cut a part into
     * the crease, or stand it into the other side, is refused with this.
     */
    public boolean fitsShape(CornerGeometry geometry) {
        for (PanelElement element : elements) {
            int side = element.side();
            if (side < 0 || side >= CornerGeometry.SIDES)
                return false;
            float maxY = geometry.sideShape(side).depth() - PanelElement.AREA_MIN;
            if (!inBounds(element.x(), element.y(), element.width(), element.depth(), maxY)
                    || !geometry.boxClear(side, element.x(), element.y(), element.width(), element.depth(), element.reach()))
                return false;
        }
        return true;
    }

    /** The steps the shape sliders' limits are searched in: half a degree, half a pixel. */
    public static final float ANGLE_STEP = 0.5f, FRONT_STEP = 0.5f;

    /**
     * The angle nearest {@code wanted} that a corner's slope can be turned to
     * from {@code from} without cutting a part into the crease: walking from
     * {@code from.angle()} towards {@code wanted} in steps of
     * {@link #ANGLE_STEP}, the last angle at which {@link #fitsShape} still
     * holds (or {@code wanted} itself, if it is reached). {@code turned} is the
     * corner's plan turn ({@link CornerGeometry#of}: true on a ceiling), which
     * also raises the other edge, as a ceiling console does. Used by the
     * designer's angle slider, which stops there instead of sending a shape
     * the console would refuse.
     */
    public static float limitAngle(PanelLayout layout, CornerKind kind, CornerSize size, boolean turned, ConsoleShape from,
                                   float wanted) {
        float target = Mth.clamp(wanted, 0f, ConsoleShape.MAX_ANGLE);
        return limit(from.angle(), target, ANGLE_STEP,
                angle -> layout.fitsShape(CornerGeometry.of(kind, size, ConsoleShape.of(angle, from.frontHeight(), turned,
                        from.depth(), from.offset()), turned)));
    }

    /** As {@link #limitAngle}, for the front edge's height at {@code from}'s angle, in steps of {@link #FRONT_STEP}. */
    public static float limitFront(PanelLayout layout, CornerKind kind, CornerSize size, boolean turned, ConsoleShape from,
                                   float wantedFront) {
        float target = Mth.clamp(wantedFront, ConsoleShape.minFront(from.angle()), ConsoleShape.maxFront(from.angle(), from.depth()));
        return limit(from.frontHeight(), target, FRONT_STEP,
                front -> layout.fitsShape(CornerGeometry.of(kind, size, ConsoleShape.of(from.angle(), front, turned,
                        from.depth(), from.offset()), turned)));
    }

    /** Walks from {@code start} to {@code target} in {@code step}s; the last value {@code fits} holds at. */
    private static float limit(float start, float target, float step, FloatTest fits) {
        float direction = Math.signum(target - start);
        float last = start;
        for (int i = 1; direction != 0; i++) {
            float next = start + direction * step * i;
            boolean done = direction > 0 ? next >= target : next <= target;
            if (done)
                next = target;
            if (!fits.test(next))
                return last;
            last = next;
            if (done)
                break;
        }
        return last;
    }

    private interface FloatTest {
        boolean test(float value);
    }

    /** Whether every part on this layout fits a face {@code depth} px down: a blueprint on a half panel, say. */
    public boolean fitsDepth(float depth) {
        float maxY = depth - PanelElement.AREA_MIN;
        for (PanelElement element : elements)
            if (element.y() + element.depth() > maxY + 1e-3f)
                return false;
        return true;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_VERSION, FORMAT_VERSION);
        ListTag list = new ListTag();
        for (PanelElement element : elements)
            list.add(element.save(registries));
        tag.put(TAG_ELEMENTS, list);
        if (isHalf())
            tag.putFloat(TAG_FACE_DEPTH, faceDepth);
        paint.save(tag);
        if (corner != null) {
            CompoundTag cornerTag = new CompoundTag();
            cornerTag.putString("Kind", corner.kind().name());
            cornerTag.putString("Size", corner.size().name());
            if (corner.ceiling())
                cornerTag.putBoolean("Ceiling", true);
            tag.put(TAG_CORNER, cornerTag);
            paintSide1.save(tag, TAG_PAINT_SIDE_1);
        }
        return tag;
    }

    public static PanelLayout load(CompoundTag tag, HolderLookup.Provider registries) {
        PanelLayout layout = new PanelLayout();
        // v1 layouts used a cell grid that doesn't map onto the pixel face;
        // they are dropped rather than misplaced
        if (tag.getInt(TAG_VERSION) < FORMAT_VERSION)
            return layout;
        if (tag.contains(TAG_FACE_DEPTH))
            layout.setFaceDepth(tag.getFloat(TAG_FACE_DEPTH));
        layout.paint.load(tag);
        layout.corner = loadCorner(tag);
        if (layout.corner != null)
            layout.paintSide1.load(tag, TAG_PAINT_SIDE_1);
        ListTag list = tag.getList(TAG_ELEMENTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag elementTag = list.getCompound(i);
            String typeId = elementTag.getString(PanelElement.TAG_TYPE);
            // 0.2.5 had one bar meter that could be turned upright; that is now the vertical part
            if (typeId.equals(PanelElements.BAR_METER.id()) && elementTag.getBoolean(BarMeterElement.TAG_LEGACY_VERTICAL))
                typeId = PanelElements.BAR_METER_V.id();
            PanelElementType<?> type = PanelElementType.byId(typeId);
            if (type == null) {
                CreateControlling.LOGGER.warn("Skipping panel component of unknown type '{}'", typeId);
                continue;
            }
            PanelElement element = type.create();
            element.load(elementTag, registries);
            layout.elements.add(element);
        }
        return layout;
    }

    @org.jetbrains.annotations.Nullable
    static CornerKey loadCorner(CompoundTag tag) {
        if (!tag.contains(TAG_CORNER, Tag.TAG_COMPOUND))
            return null;
        CompoundTag cornerTag = tag.getCompound(TAG_CORNER);
        try {
            return new CornerKey(CornerKind.valueOf(cornerTag.getString("Kind")), CornerSize.valueOf(cornerTag.getString("Size")),
                    cornerTag.getBoolean("Ceiling"));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    public static int maxElements() {
        return CCConfig.maxElementsPerPanel;
    }

    public boolean addElement(PanelElement element) {
        if (elements.size() >= maxElements())
            return false;
        elements.add(element);
        return true;
    }

    public Optional<PanelElement> removeElement(UUID id) {
        for (int i = 0; i < elements.size(); i++)
            if (elements.get(i).id().equals(id))
                return Optional.of(elements.remove(i));
        return Optional.empty();
    }

    public Optional<PanelElement> elementById(UUID id) {
        return elements.stream().filter(element -> element.id().equals(id)).findFirst();
    }

    /** Topmost component covering the point (labels included) — for selecting in the designer. */
    public Optional<PanelElement> elementAt(float px, float py) {
        for (int i = elements.size() - 1; i >= 0; i--)
            if (elements.get(i).contains(px, py))
                return Optional.of(elements.get(i));
        return Optional.empty();
    }

    /** Topmost clickable component at the point; clicks pass through labels to what's beneath. */
    public Optional<PanelElement> interactiveElementAt(float px, float py) {
        for (int i = elements.size() - 1; i >= 0; i--) {
            PanelElement element = elements.get(i);
            if (element.takesClicks() && element.contains(px, py))
                return Optional.of(element);
        }
        return Optional.empty();
    }

    /**
     * True if a component of the given footprint may sit there. Controls may
     * not overlap each other; labels are captions, so a label collides with
     * nothing and controls ignore labels.
     */
    public boolean isAreaFree(float x, float y, float width, float depth, UUID ignoreId, boolean movingIsLabel) {
        return isAreaFree(0, x, y, width, depth, 0f, ignoreId, movingIsLabel);
    }

    /**
     * As above, for a part {@code height} px tall on that side: it must
     * {@link #fits fit} there, and it collides only with parts on the same side.
     */
    public boolean isAreaFree(int side, float x, float y, float width, float depth, float height,
                              @org.jetbrains.annotations.Nullable UUID ignoreId, boolean movingIsLabel) {
        // nothing goes past the face's frame (a half panel's is closer), nor over a corner's crease
        if (!fits(side, x, y, width, depth, height))
            return false;
        if (movingIsLabel)
            return true;
        for (PanelElement element : elements) {
            if (element.id().equals(ignoreId) || element instanceof LabelElement || element.side() != side)
                continue;
            if (element.overlaps(x, y, width, depth))
                return false;
        }
        return true;
    }

    /** Every line number some readout shows. */
    public Set<Integer> readoutLines() {
        Set<Integer> lines = new TreeSet<>();
        for (PanelElement element : elements)
            if (element instanceof ReadoutElement readout)
                for (int row = 0; row < readout.rows(); row++)
                    if (readout.line(row) != ReadoutElement.NO_LINE)
                        lines.add(readout.line(row));
        return lines;
    }

    /** How many lines the console offers a Display Link: up to the highest one shown. */
    public int lineCount() {
        return readoutLines().stream().max(Integer::compare).orElse(0);
    }

    public List<PanelElement> elements() {
        return Collections.unmodifiableList(elements);
    }

    public int elementCount() {
        return elements.size();
    }

    /** No parts (there may still be paint: see {@link #isBlank()}). */
    public boolean isEmpty() {
        return elements.isEmpty();
    }

    /** Nothing on the face at all: no parts and no paint. */
    public boolean isBlank() {
        return elements.isEmpty() && paint.isEmpty() && paintSide1.isEmpty();
    }
}
