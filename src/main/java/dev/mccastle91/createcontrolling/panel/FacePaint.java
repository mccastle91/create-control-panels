package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;

import java.util.Arrays;

/**
 * A drawing on a console's face, under its parts: a grid of half-pixel cells
 * ({@link #CELLS} a side over the 16 px design area), each empty or one of
 * the 16 dye colours. Every cell of the face can be painted, the 1 px frame
 * included (on a half panel, those in its top half), but paint on the frame
 * shows only where the console is joined to another across that edge, as
 * the plate does there (see {@link Edges}): so joined consoles can carry one
 * drawing across their seams, and a lone console keeps its frame.
 *
 * Paint is a picture and nothing else: it takes no clicks, costs nothing,
 * and never stops a part being placed over it.
 */
public final class FacePaint {

    /** Cells per design px. */
    public static final int PER_PX = 2;
    /** Cells along each side of the design area. */
    public static final int CELLS = 16 * PER_PX;
    /** The first and the end (exclusive) cell inside the frame; the cells before and after are the frame's. */
    public static final int MIN = (int) (PanelElement.AREA_MIN * PER_PX);
    public static final int MAX = CELLS - MIN;
    public static final float CELL_PX = 1f / PER_PX;
    public static final String TAG = "Paint";

    /** 0 empty, else a dye's id plus one. */
    private final byte[] cells = new byte[CELLS * CELLS];

    /** The colour at a cell, or null where it is bare or off the grid. */
    public DyeColor get(int x, int y) {
        if (x < 0 || y < 0 || x >= CELLS || y >= CELLS)
            return null;
        int value = cells[y * CELLS + x];
        return value == 0 ? null : DyeColor.byId(value - 1);
    }

    /** Whether a cell lies on a face {@code faceDepth} px down, its frame included. */
    public static boolean paintable(int x, int y, float faceDepth) {
        return x >= 0 && x < CELLS && y >= 0 && y < rows(faceDepth);
    }

    /** How a corner side's crease meets a cell: wholly on the side, cut by it, or wholly beyond it. */
    public enum Cut { IN, CUT, OUT }

    private static final float CREASE_EPS = 1e-3f;

    /**
     * Where cell ({@code x}, {@code y}) lies against a corner side's crease,
     * {@code crease} being {@link CornerGeometry#creaseLine} (a·x + b·y + c >= 0
     * on the side, design px). With no crease (not a corner) every cell is IN.
     * A cell that only touches the crease is OUT.
     */
    public static Cut cut(@org.jetbrains.annotations.Nullable float[] crease, int x, int y) {
        if (crease == null)
            return Cut.IN;
        boolean allOn = true, anyOn = false;
        for (int corner = 0; corner < 4; corner++) {
            float px = (x + (corner & 1)) * CELL_PX, py = (y + (corner >> 1)) * CELL_PX;
            float value = crease[0] * px + crease[1] * py + crease[2];
            allOn &= value >= -CREASE_EPS;
            anyOn |= value > CREASE_EPS;
        }
        return allOn ? Cut.IN : anyOn ? Cut.CUT : Cut.OUT;
    }

    /**
     * The part of the rectangle ({@code x0}, {@code y0})-({@code x1}, {@code y1})
     * (design px) on the side's half of {@code crease}: a convex polygon of
     * 3 to 5 points {x, y}, in order round it, or none if nothing is left. With
     * no crease the rectangle itself. A side's pieces end exactly on the
     * crease, as the plate does, so paint meets the other side's there.
     */
    public static float[][] clip(@org.jetbrains.annotations.Nullable float[] crease, float x0, float y0, float x1, float y1) {
        float[][] rect = { { x0, y0 }, { x1, y0 }, { x1, y1 }, { x0, y1 } };
        if (crease == null)
            return rect;
        java.util.List<float[]> kept = new java.util.ArrayList<>(5);
        for (int i = 0; i < 4; i++) {
            float[] p = rect[i], q = rect[(i + 1) % 4];
            float vp = crease[0] * p[0] + crease[1] * p[1] + crease[2];
            float vq = crease[0] * q[0] + crease[1] * q[1] + crease[2];
            boolean pOn = vp >= -CREASE_EPS, qOn = vq >= -CREASE_EPS;
            if (pOn)
                add(kept, p);
            // the edge crosses the crease: keep the crossing point
            if (pOn != qOn && Math.abs(vp - vq) > 1e-9f) {
                float t = vp / (vp - vq);
                add(kept, new float[] { p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1]) });
            }
        }
        if (kept.size() > 1 && close(kept.get(0), kept.get(kept.size() - 1)))
            kept.remove(kept.size() - 1);
        return kept.size() < 3 ? new float[0][] : kept.toArray(new float[0][]);
    }

    private static void add(java.util.List<float[]> points, float[] p) {
        if (points.isEmpty() || !close(points.get(points.size() - 1), p))
            points.add(p);
    }

    private static boolean close(float[] a, float[] b) {
        return Math.abs(a[0] - b[0]) < 1e-5f && Math.abs(a[1] - b[1]) < 1e-5f;
    }

    /** The rows of cells a face {@code faceDepth} px down has. */
    public static int rows(float faceDepth) {
        return Math.min(CELLS, Math.round(faceDepth * PER_PX));
    }

    /**
     * Which edges of a console's face are joined to a neighbour, read from its
     * block state, in design terms: {@code top} is the far edge (model north),
     * {@code left} model west. Paint on the frame is drawn only on these, just
     * where {@code ConsoleMesh} lays plate over the frame: a corner cell needs
     * both its edges and the diagonal neighbour, as the inner corner of an L
     * keeps its frame pixel.
     */
    public record Edges(boolean top, boolean bottom, boolean left, boolean right,
                        boolean topRight, boolean topLeft, boolean bottomRight, boolean bottomLeft) {

        public static final Edges NONE = new Edges(false, false, false, false, false, false, false, false);

        public static Edges of(@org.jetbrains.annotations.Nullable net.minecraft.world.level.block.state.BlockState state) {
            if (state == null || !(state.getBlock() instanceof PanelBlock))
                return NONE;
            return new Edges(PanelBlock.connected(state, PanelBlock.CONNECT_N), PanelBlock.connected(state, PanelBlock.CONNECT_S),
                    PanelBlock.connected(state, PanelBlock.CONNECT_W), PanelBlock.connected(state, PanelBlock.CONNECT_E),
                    PanelBlock.connected(state, PanelBlock.DIAG_NE), PanelBlock.connected(state, PanelBlock.DIAG_NW),
                    PanelBlock.connected(state, PanelBlock.DIAG_SE), PanelBlock.connected(state, PanelBlock.DIAG_SW));
        }

        /**
         * The joined edges of one side of a console's face, in that side's own
         * design terms. A console that is not a corner has one side, and this
         * is {@link #of}. On a corner a side has only the edge it shares with
         * its run, which shows frame paint when that edge is joined; its free
         * edges and the crease show none (the crease clips the paint, it
         * shows no frame), and it has no diagonals.
         */
        public static Edges forSide(@org.jetbrains.annotations.Nullable net.minecraft.world.level.block.state.BlockState state, int side) {
            CornerGeometry corner = state == null ? null : PanelBlock.corner(state, ConsoleShape.FLAT);
            if (corner == null)
                return of(state);
            int joined = corner.joinedEdge(side);
            if (!PanelBlock.connected(state, EDGE_FLAGS[joined]))
                return NONE;
            // the side's own edge (n, s, w, e) that lands on the joined model edge
            boolean[] mine = new boolean[4];
            for (int edge = 0; edge < 4; edge++) {
                net.minecraft.world.phys.Vec3 d = corner.sideDirToModel(side, new net.minecraft.world.phys.Vec3(STEPS[edge][0], 0, STEPS[edge][1]));
                if (Math.round(d.x) == STEPS[joined][0] && Math.round(d.z) == STEPS[joined][1])
                    mine[edge] = true;
            }
            return new Edges(mine[0], mine[1], mine[2], mine[3], false, false, false, false);
        }

        /** Model edges in {@code PanelBlock}'s order (n, s, w, e) and their steps along model x, z. */
        private static final net.minecraft.world.level.block.state.properties.BooleanProperty[] EDGE_FLAGS = {
                PanelBlock.CONNECT_N, PanelBlock.CONNECT_S, PanelBlock.CONNECT_W, PanelBlock.CONNECT_E };
        private static final int[][] STEPS = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };

        /** Whether paint at cell ({@code x}, {@code y}) of a face {@code faceDepth} px down shows. */
        public boolean shows(int x, int y, float faceDepth) {
            boolean l = x < MIN, r = x >= MAX, t = y < MIN, b = y >= rows(faceDepth) - MIN;
            if ((l && !left) || (r && !right) || (t && !top) || (b && !bottom))
                return false;
            if (t && l)
                return topLeft;
            if (t && r)
                return topRight;
            if (b && l)
                return bottomLeft;
            if (b && r)
                return bottomRight;
            return true;
        }
    }

    /** Whether a cell lies on the face's 1 px frame, where paint shows only on joined edges (see {@link Edges}). */
    public static boolean onFrame(int x, int y, float faceDepth) {
        return paintable(x, y, faceDepth) && !Edges.NONE.shows(x, y, faceDepth);
    }

    /** Paints (or with {@code color} null, rubs out) one cell; returns whether it changed. */
    public boolean set(int x, int y, DyeColor color) {
        if (x < 0 || y < 0 || x >= CELLS || y >= CELLS)
            return false;
        byte value = (byte) (color == null ? 0 : color.getId() + 1);
        int at = y * CELLS + x;
        if (cells[at] == value)
            return false;
        cells[at] = value;
        return true;
    }

    /** Rubs out every cell; returns whether anything was painted. */
    public boolean clear() {
        boolean any = !isEmpty();
        Arrays.fill(cells, (byte) 0);
        return any;
    }

    public boolean isEmpty() {
        for (byte cell : cells)
            if (cell != 0)
                return false;
        return true;
    }

    public void copyFrom(FacePaint other) {
        System.arraycopy(other.cells, 0, cells, 0, cells.length);
    }

    /** Writes the grid into {@code tag}, only if anything is painted. */
    public void save(CompoundTag tag) {
        save(tag, TAG);
    }

    /** As {@link #save(CompoundTag)}, under {@code key} (a corner's second side is saved as its own grid). */
    public void save(CompoundTag tag, String key) {
        if (!isEmpty())
            tag.putByteArray(key, cells.clone());
    }

    public void load(CompoundTag tag) {
        load(tag, TAG);
    }

    public void load(CompoundTag tag, String key) {
        Arrays.fill(cells, (byte) 0);
        if (!tag.contains(key))
            return;
        byte[] saved = tag.getByteArray(key);
        for (int i = 0; i < Math.min(saved.length, cells.length); i++) {
            int value = saved[i];
            // anything past the 16 dyes is dropped rather than drawn wrong
            if (value >= 0 && value <= 16)
                cells[i] = (byte) value;
        }
    }
}
