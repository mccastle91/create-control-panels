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
 */
public class PanelLayout {

    /** v2: pixel coordinates, fixed component sizes. */
    public static final int FORMAT_VERSION = 2;
    public static final String TAG_VERSION = "Version";
    public static final String TAG_ELEMENTS = "Elements";
    public static final String TAG_FACE_DEPTH = "FaceDepth";

    private final List<PanelElement> elements = new ArrayList<>();
    /** How far down the design the face runs, px: 16, or 8 on a half panel. */
    private float faceDepth = ConsoleShape.BLOCK_PX;
    /** The drawing under the parts (see {@link FacePaint}). */
    private final FacePaint paint = new FacePaint();

    public FacePaint paint() {
        return paint;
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

    /** Whether a footprint lies inside this face's design area (the x bounds are the same on every face). */
    public boolean fits(float x, float y, float width, float depth) {
        return x >= PanelElement.AREA_MIN - 1e-3f && x + width <= PanelElement.AREA_MAX + 1e-3f
                && y >= PanelElement.AREA_MIN - 1e-3f && y + depth <= areaMaxY() + 1e-3f;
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
        // nothing goes past the face's frame (a half panel's is closer)
        if (!fits(x, y, width, depth))
            return false;
        if (movingIsLabel)
            return true;
        for (PanelElement element : elements) {
            if (element.id().equals(ignoreId) || element instanceof LabelElement)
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
        return elements.isEmpty() && paint.isEmpty();
    }
}
