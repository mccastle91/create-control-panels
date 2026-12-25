package dev.mccastle91.createcontrolling.panel;

import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a cabinet's rim and doors are, in the face's own coordinates (design
 * x and y in px, and px above the plate, see {@link PanelFaceGeometry}). The
 * body mesh, the voxel shapes and the click that closes the doors all read
 * them here, so they agree.
 *
 * An edge joined to another cabinet has no rim, and the opening (and so the
 * doors) runs to the edge of the block there.
 */
public final class CabinetGeometry {

    private static final float FACE = 16f;
    /** A door's handle: how far it stands off the door, its width, its length, and its distance from the free edge. */
    public static final float HANDLE_HEIGHT = 0.5f;
    public static final float HANDLE_WIDTH = 1f;
    public static final float HANDLE_LENGTH = 3f;
    public static final float HANDLE_MARGIN = 1.5f;
    /** A lock's plate on the door: under the handle, as wide as it, and nearly flat. */
    public static final float LOCK_HEIGHT = 0.25f;
    public static final float LOCK_LENGTH = 1.5f;
    public static final float LOCK_GAP = 0.5f;
    /** A glazed door: the width of the frame around its glass, and how thick the glass is, px. */
    public static final float WINDOW_FRAME = 1f;
    public static final float GLASS_THICKNESS = 0.25f;

    private CabinetGeometry() {
    }

    /** Which of a cabinet's edges and corners meet another cabinet, in model space (n is design y = 0, w is x = 0). */
    public record Joins(boolean n, boolean s, boolean w, boolean e, boolean ne, boolean nw, boolean se, boolean sw) {

        public static final Joins NONE = new Joins(false, false, false, false, false, false, false, false);

        public static Joins of(BlockState state) {
            if (!(state.getBlock() instanceof PanelBlock))
                return NONE;
            return new Joins(PanelBlock.connected(state, PanelBlock.CONNECT_N), PanelBlock.connected(state, PanelBlock.CONNECT_S),
                    PanelBlock.connected(state, PanelBlock.CONNECT_W), PanelBlock.connected(state, PanelBlock.CONNECT_E),
                    PanelBlock.connected(state, PanelBlock.DIAG_NE), PanelBlock.connected(state, PanelBlock.DIAG_NW),
                    PanelBlock.connected(state, PanelBlock.DIAG_SE), PanelBlock.connected(state, PanelBlock.DIAG_SW));
        }

        /** The opening's four sides, design px: where the rim ends, or the block's edge where there is none. */
        public float left() {
            return w ? 0f : CabinetKind.RIM;
        }

        public float right() {
            return e ? FACE : FACE - CabinetKind.RIM;
        }

        public float top() {
            return n ? 0f : CabinetKind.RIM;
        }

        public float bottom() {
            return s ? FACE : FACE - CabinetKind.RIM;
        }

        /**
         * The 1 px corners that keep a post of rim although both their edges
         * are joined: the inner corner of an L. Each is {x, y} of its low corner.
         */
        public List<float[]> posts() {
            List<float[]> posts = new ArrayList<>(4);
            if (n && w && !nw)
                posts.add(new float[] { 0, 0 });
            if (n && e && !ne)
                posts.add(new float[] { FACE - CabinetKind.RIM, 0 });
            if (s && w && !sw)
                posts.add(new float[] { 0, FACE - CabinetKind.RIM });
            if (s && e && !se)
                posts.add(new float[] { FACE - CabinetKind.RIM, FACE - CabinetKind.RIM });
            return posts;
        }
    }

    /**
     * One door leaf. A point of it is given by {@code a}, its distance from
     * the hinge across the leaf, and {@code t}, its depth below the leaf's
     * outer face (0 to the thickness; a handle stands at negative depth).
     *
     * Shut, the leaf lies across the opening. Open, it has swung out a
     * quarter turn and stands on the rim of its own side of the cabinet,
     * outer face outwards. (A door's own side always has a rim: see
     * {@link DoorStyle#joins}.)
     *
     * @param hingeLeft whether the hinge is on the face's left (design x low)
     * @param hinge     design x of the opening's side the leaf hangs on
     * @param width     the leaf across, px
     * @param top       design y of the leaf's two ends
     * @param doorLift  the shut leaf's outer face above the plate, px
     * @param standLift where the open leaf starts above the plate, px
     */
    public record Leaf(boolean hingeLeft, float hinge, float width, float top, float bottom, float doorLift,
                       float standLift) {

        public float x(float a, float t, boolean open) {
            if (open)
                return hingeLeft ? t : FACE - t;
            return hingeLeft ? hinge + a : hinge - a;
        }

        public float lift(float a, float t, boolean open) {
            return open ? standLift + a : doorLift - t;
        }

        /**
         * Where a point of the open leaf (design x, px above the plate) is
         * when the leaf is shut: {x, lift}. A copied block's texture is laid
         * by position, and a door keeps the texture it has when shut.
         */
        public float[] shut(float x, float lift) {
            float t = hingeLeft ? x : FACE - x, a = lift - standLift;
            return new float[] { hingeLeft ? hinge + a : hinge - a, doorLift - t };
        }

        /** The part of the leaf between two distances and two depths, as a box in face px: {x0, y0, lift0, x1, y1, lift1}. */
        public float[] box(float a0, float a1, float t0, float t1, float y0, float y1, boolean open) {
            float xa = x(a0, t0, open), xb = x(a1, t1, open);
            float la = lift(a0, t0, open), lb = lift(a1, t1, open);
            return new float[] { Math.min(xa, xb), y0, Math.min(la, lb), Math.max(xa, xb), y1, Math.max(la, lb) };
        }

        /** The whole leaf. */
        public float[] box(boolean open) {
            return box(0, width, 0, CabinetKind.DOOR_THICKNESS, top, bottom, open);
        }

        /** Its handle: a short bar by the free edge, half way along. */
        public float[] handleBox(boolean open) {
            return handleBox(open, HANDLE_MARGIN);
        }

        /** The plate of a lock, under the handle (see {@link #handleBox(boolean, float)} for {@code margin}). */
        public float[] lockBox(boolean open, float margin) {
            float a1 = width - margin, y0 = (top + bottom) / 2f + HANDLE_LENGTH / 2f + LOCK_GAP;
            return box(a1 - HANDLE_WIDTH, a1, -LOCK_HEIGHT, 0, y0, y0 + LOCK_LENGTH, open);
        }

        /** The handle {@code margin} px in from the free edge: on a glazed leaf it sits on the frame, at the edge itself. */
        public float[] handleBox(boolean open, float margin) {
            float a1 = width - margin, mid = (top + bottom) / 2f;
            return box(a1 - HANDLE_WIDTH, a1, -HANDLE_HEIGHT, 0, mid - HANDLE_LENGTH / 2f, mid + HANDLE_LENGTH / 2f, open);
        }
    }

    public static List<Leaf> leaves(CabinetKind kind, DoorStyle style, Joins joins) {
        float left = joins.left(), right = joins.right(), top = joins.top(), bottom = joins.bottom();
        float door = kind.doorLift();
        float standLeft = kind.rimLift(), standRight = kind.rimLift();
        float width = right - left;
        List<Leaf> leaves = new ArrayList<>(2);
        if (style == DoorStyle.DOUBLE) {
            leaves.add(new Leaf(true, left, width / 2f, top, bottom, door, standLeft));
            leaves.add(new Leaf(false, right, width / 2f, top, bottom, door, standRight));
        } else if (style == DoorStyle.SINGLE_LEFT) {
            leaves.add(new Leaf(true, left, width, top, bottom, door, standLeft));
        } else {
            leaves.add(new Leaf(false, right, width, top, bottom, door, standRight));
        }
        return leaves;
    }

    /**
     * Whether a point of an open cabinet (face px) is on its rim or on a door
     * leaf rather than in the recess: what a click has to hit to shut the doors.
     */
    public static boolean onFrame(CabinetKind kind, DoorStyle style, Joins joins, double x, double y, double lift) {
        double eps = 0.02;
        if (lift <= eps)
            return false;
        for (Leaf leaf : leaves(kind, style, joins)) {
            float[] box = leaf.box(true);
            if (x >= box[0] - eps && x <= box[3] + eps && y >= box[1] - eps && y <= box[4] + eps
                    && lift >= box[2] - eps && lift <= box[5] + eps)
                return true;
        }
        if (!joins.w() && x <= CabinetKind.RIM + eps || !joins.e() && x >= FACE - CabinetKind.RIM - eps
                || !joins.n() && y <= CabinetKind.RIM + eps || !joins.s() && y >= FACE - CabinetKind.RIM - eps)
            return true;
        for (float[] post : joins.posts())
            if (x >= post[0] - eps && x <= post[0] + CabinetKind.RIM + eps
                    && y >= post[1] - eps && y <= post[1] + CabinetKind.RIM + eps)
                return true;
        return false;
    }
}
