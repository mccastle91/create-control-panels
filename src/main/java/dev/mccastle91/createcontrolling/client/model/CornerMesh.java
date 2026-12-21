package dev.mccastle91.createcontrolling.client.model;

import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CornerGeometry;
import dev.mccastle91.createcontrolling.panel.CornerKind;
import dev.mccastle91.createcontrolling.panel.CornerSize;
import dev.mccastle91.createcontrolling.panel.FacePaint;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The body of a corner console (see {@link CornerGeometry}), drawn with
 * {@link ConsoleMesh}'s own pieces so it looks like the consoles beside it.
 *
 * Each side is an ordinary console face, the plate tiled and framed as
 * {@code ConsoleMesh.face} does, with every quad cut at the crease: the plate
 * folds over the crease with no frame line along it. A side's own edge that
 * the crease leaves nothing of has no frame either, so the plate runs to the
 * cut there. Its joined edge, where it is joined, is plate over the frame
 * (by {@link FacePaint.Edges#forSide}, as its paint is), and its other edges
 * are framed.
 *
 * Under every edge of the plan that is not the crease and not joined to a
 * neighbour stands a wall from the floor up to the face, in the casing as a
 * console's walls are, and a bottom covers the plan.
 */
public final class CornerMesh {

    /** Plan tolerance, px. */
    private static final float EPS = 1e-3f;
    private static final float B = ConsoleShape.BLOCK_PX;
    /** Model edges in {@code PanelBlock}'s order. */
    private static final int N = 0, S = 1, W = 2, E = 3;

    private CornerMesh() {
    }

    /**
     * What the mesh needs to know of a corner besides its shape: which corner
     * it is, whether its plan is turned (on a ceiling), and each side's joined
     * edges in that side's design terms. Compared by value: it is part of the
     * baked model's cache key.
     */
    public record Corner(CornerKind kind, CornerSize size, boolean turned, FacePaint.Edges side0, FacePaint.Edges side1) {

        public CornerGeometry geometry(ConsoleShape shape) {
            return CornerGeometry.of(kind, size, shape, turned);
        }

        FacePaint.Edges edges(int side) {
            return side == 0 ? side0 : side1;
        }

        /** The corner {@code state} is, or null if it is not a corner. */
        @Nullable
        public static Corner of(BlockState state) {
            if (!(state.getBlock() instanceof PanelBlock block) || block.cornerKind() == null)
                return null;
            return new Corner(block.cornerKind(), PanelBlock.cornerSize(state),
                    state.getValue(PanelBlock.FACE) == AttachFace.CEILING,
                    FacePaint.Edges.forSide(state, 0), FacePaint.Edges.forSide(state, 1));
        }

        /** The corner an item of {@code block} shows: on a floor, joined to nothing. */
        @Nullable
        public static Corner item(PanelBlock block) {
            if (block.cornerKind() == null)
                return null;
            return new Corner(block.cornerKind(), PanelBlock.cornerSize(block.defaultBlockState()), false,
                    FacePaint.Edges.NONE, FacePaint.Edges.NONE);
        }
    }

    static void build(ConsoleMesh mesh, CornerGeometry g, Corner corner, ConsoleMesh.Connections c,
                      TextureAtlasSprite casing, TextureAtlasSprite plate) {
        walls(mesh, g, c, casing);
        bottom(mesh, g, casing);
        // the faces are the block's top, however steep
        mesh.skinFrom(Direction.UP);
        for (int side = 0; side < CornerGeometry.SIDES; side++) {
            ConsoleShape shape = g.sideShape(side);
            mesh.drawOn(g.modelFace(side), g.creaseLine(side));
            mesh.face(shape, sideEdges(g, side, shape, corner.edges(side)), casing, plate);
        }
        mesh.drawOn(g.modelFace(0), null);
        mesh.skinFrom(null);
    }

    /**
     * A side's four own edges as {@code ConsoleMesh.face} takes them: an edge
     * reads as joined (plate, no frame) where the side is joined to its run,
     * or where the crease leaves nothing of it; the corners between two such
     * edges are plate (a corner has no diagonal neighbours, and one of the
     * two is always gone).
     */
    static ConsoleMesh.Connections sideEdges(CornerGeometry g, int side, ConsoleShape shape, FacePaint.Edges joined) {
        float[] crease = g.creaseLine(side);
        float top = -shape.designMargin(), bottom = shape.depth() + shape.designMargin();
        boolean n = joined.top() || !present(crease, 0, top, B, top);
        boolean s = joined.bottom() || !present(crease, 0, bottom, B, bottom);
        boolean w = joined.left() || !present(crease, 0, top, 0, bottom);
        boolean e = joined.right() || !present(crease, B, top, B, bottom);
        return new ConsoleMesh.Connections(n, s, w, e, true, true, true, true);
    }

    /** Whether any length of the edge from (x0, y0) to (x1, y1) (design px) is on the side's half of the crease. */
    static boolean present(float[] crease, float x0, float y0, float x1, float y1) {
        float v0 = crease[0] * x0 + crease[1] * y0 + crease[2];
        float v1 = crease[0] * x1 + crease[1] * y1 + crease[2];
        if (v0 >= -EPS && v1 >= -EPS)
            return Math.hypot(x1 - x0, y1 - y0) > EPS;
        if (v0 < -EPS && v1 < -EPS)
            return false;
        // the part of the edge before the cut, from its end with the higher value
        float t = Math.max(0f, Math.min(1f, v0 / (v0 - v1)));
        float kept = v0 > v1 ? t : 1 - t;
        return kept * Math.hypot(x1 - x0, y1 - y0) > EPS;
    }

    // --- Walls and bottom ----------------------------------------------------

    /** The walls under every edge of each side's plan but the crease and the joined edges that are joined. */
    private static void walls(ConsoleMesh mesh, CornerGeometry g, ConsoleMesh.Connections c, TextureAtlasSprite casing) {
        boolean[] joined = { c.n(), c.s(), c.w(), c.e() };
        for (int side = 0; side < CornerGeometry.SIDES; side++) {
            float[][] plan = g.planPolygon(side);
            for (int i = 0; i < plan.length; i++) {
                float[] a = plan[i], b = plan[(i + 1) % plan.length];
                if (g.onCrease(a[0], a[1]) && g.onCrease(b[0], b[1]))
                    continue;
                int edge = blockEdge(a, b);
                if (edge >= 0 && edge == g.joinedEdge(side) && joined[edge])
                    continue;
                wall(mesh, g, side, a, b, plan, joined, casing);
            }
        }
        mesh.unconnected();
    }

    /** The model edge (n, s, w, e) both points lie on, or -1. */
    private static int blockEdge(float[] a, float[] b) {
        if (Math.abs(a[1]) < EPS && Math.abs(b[1]) < EPS) return N;
        if (Math.abs(a[1] - B) < EPS && Math.abs(b[1] - B) < EPS) return S;
        if (Math.abs(a[0]) < EPS && Math.abs(b[0]) < EPS) return W;
        if (Math.abs(a[0] - B) < EPS && Math.abs(b[0] - B) < EPS) return E;
        return -1;
    }

    /** Whether a plan point lies on that model edge's line. */
    private static boolean onEdge(int edge, float[] p) {
        switch (edge) {
            case N: return Math.abs(p[1]) < EPS;
            case S: return Math.abs(p[1] - B) < EPS;
            case W: return Math.abs(p[0]) < EPS;
            default: return Math.abs(p[0] - B) < EPS;
        }
    }

    /**
     * One wall from plan point {@code a} to {@code b} (an edge along x or z),
     * facing away from the side's plan. Its texture is laid as on a whole
     * block's side, its bottom row at the floor, so the casing's border shows
     * where a console's does; it connects to a run's wall where an end meets
     * an edge that is joined.
     */
    private static void wall(ConsoleMesh mesh, CornerGeometry g, int side, float[] a, float[] b, float[][] plan,
                             boolean[] joined, TextureAtlasSprite casing) {
        float ha = g.sideHeight(side, a[0], a[1]) / B, hb = g.sideHeight(side, b[0], b[1]) / B;
        if (ha < 1e-4f && hb < 1e-4f)
            return;
        // outward: away from the middle of the side's plan
        float cx = 0, cz = 0;
        for (float[] p : plan) {
            cx += p[0];
            cz += p[1];
        }
        cx /= plan.length;
        cz /= plan.length;
        boolean alongX = Math.abs(a[1] - b[1]) < EPS;
        Vec3 normal;
        float ua, ub;
        if (alongX) {
            boolean south = a[1] > cz;
            normal = new Vec3(0, 0, south ? 1 : -1);
            ua = south ? a[0] : B - a[0];
            ub = south ? b[0] : B - b[0];
        } else {
            boolean east = a[0] > cx;
            normal = new Vec3(east ? 1 : -1, 0, 0);
            ua = east ? B - a[1] : a[1];
            ub = east ? B - b[1] : b[1];
        }
        // texture-left is the end with the lower u
        boolean aLeft = ua < ub;
        boolean aJoined = endJoined(g, a, b, joined), bJoined = endJoined(g, b, a, joined);
        mesh.connect(aLeft ? aJoined : bJoined, aLeft ? bJoined : aJoined);
        mesh.quad(casing, normal,
                ConsoleMesh.p(a[0] / B, 0, a[1] / B), ua, 16,
                ConsoleMesh.p(b[0] / B, 0, b[1] / B), ub, 16,
                ConsoleMesh.p(b[0] / B, hb, b[1] / B), ub, ConsoleMesh.side(hb),
                ConsoleMesh.p(a[0] / B, ha, a[1] / B), ua, ConsoleMesh.side(ha));
    }

    /** Whether the wall from {@code end} to {@code other} runs on, at {@code end}, into a joined neighbour's. */
    private static boolean endJoined(CornerGeometry g, float[] end, float[] other, boolean[] joined) {
        for (int side = 0; side < CornerGeometry.SIDES; side++) {
            int edge = g.joinedEdge(side);
            if (joined[edge] && onEdge(edge, end) && !onEdge(edge, other))
                return true;
        }
        return false;
    }

    /** The bottom: the whole block face on a full corner (culled against the block below), else each side's plan. */
    private static void bottom(ConsoleMesh mesh, CornerGeometry g, TextureAtlasSprite casing) {
        Vec3 down = new Vec3(0, -1, 0);
        if (g.size() == CornerSize.FULL) {
            mesh.toBottom(true);
            mesh.quad(casing, down,
                    ConsoleMesh.p(0, 0, 0), 0, 0, ConsoleMesh.p(1, 0, 0), 16, 0,
                    ConsoleMesh.p(1, 0, 1), 16, 16, ConsoleMesh.p(0, 0, 1), 0, 16);
            mesh.toBottom(false);
            return;
        }
        for (int side = 0; side < CornerGeometry.SIDES; side++) {
            float[][] plan = g.planPolygon(side);
            float[] a = plan[0];
            for (int k = 1; k + 1 < plan.length; k += 2) {
                float[] b = plan[k], c = plan[k + 1], d = plan[Math.min(k + 2, plan.length - 1)];
                mesh.quad(casing, down,
                        ConsoleMesh.p(a[0] / B, 0, a[1] / B), a[0], a[1],
                        ConsoleMesh.p(b[0] / B, 0, b[1] / B), b[0], b[1],
                        ConsoleMesh.p(c[0] / B, 0, c[1] / B), c[0], c[1],
                        ConsoleMesh.p(d[0] / B, 0, d[1] / B), d[0], d[1]);
            }
        }
    }
}
