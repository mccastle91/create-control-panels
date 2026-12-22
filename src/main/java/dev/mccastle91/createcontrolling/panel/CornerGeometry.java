package dev.mccastle91.createcontrolling.panel;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A corner console in corner model space (a floor corner facing north as
 * {@link ConsoleOrientation} defines it; px 0-16 for x, z and height): two
 * <em>sides</em>, each an ordinary console face (a {@link ConsoleShape} frame,
 * turned a quarter for side 1) cut to a plan polygon by the crease where the
 * two planes cross. Side 0's plane runs along x (it continues a run beside the
 * block's west or east edge), side 1's along z (a run beside its north or south
 * edge). An outer corner's surface is the lower of the two planes (a hip), an
 * inner corner's the higher (a valley); the crease is the plan line where the
 * two planes meet: x = z when both sides' strips start alike (a whole, long
 * or short corner), moved by the difference when they don't (an offset half
 * corner, {@link CornerSize#OFFSET}: z - x = side 0's start - side 1's).
 *
 * <b>Ceilings.</b> A ceiling's shape is reversed in model space (it rises
 * towards z = 1), so side 0's plane is f + z·s and side 1's f + x·s. Keeping
 * "outer = lower plane" then forces every region onto the other side of the
 * crease, so for a reversed corner the whole plan is turned 180° about the
 * block centre: the regions, strip offsets (offset' = 16 - offset - depth) and
 * joined edges (n/s, w/e swapped) are mirrored, and the front point is (0, 0)
 * instead of (16, 16), which is again the point nearest the player (who stands
 * at model z = 0 under a ceiling). Each side still equals its run's face along
 * the joined edge. A flat shape is never reversed (see {@link ConsoleShape}),
 * so the turn cannot be read from the shape: a flat
 * ceiling corner would land on the floor plan. {@link #of} therefore takes the
 * turn from the caller, who fixes it by the block face so a corner does not jump when its
 * angle goes through 0.
 */
public final class CornerGeometry {

    public static final int SIDES = 2;

    private static final float B = ConsoleShape.BLOCK_PX;
    private static final double EPS = 1e-3;
    /** Plan-membership tolerance, px. */
    private static final double PLAN_EPS = 1e-4;
    /** Model edge indices, in {@code PanelBlock}'s EDGES order. */
    private static final int N = 0, S = 1, W = 2, E = 3;

    private final CornerKind kind;
    private final CornerSize size;
    private final boolean turned;
    private final ConsoleShape[] sideShapes = new ConsoleShape[SIDES];
    private final PanelFaceGeometry[] faces = new PanelFaceGeometry[SIDES];
    /** Strip start along the side's own z (px) and its depth. */
    private final float[] stripStart = new float[SIDES];
    private final float stripDepth;
    private final int[] edges = new int[SIDES];
    /** +1/-1: the side owns the points with sign * (z - x - shift) >= 0 (side 0) or the opposite (side 1). */
    private final int sign;
    /** Where the crease crosses: side 0's strip start less side 1's, px (0 unless an offset corner). */
    private final float shift;
    private final float[][][] polygons = new float[SIDES][][];
    private final float[][] creases = new float[SIDES][];

    private CornerGeometry(CornerKind kind, CornerSize size, ConsoleShape shape, boolean turned) {
        this.kind = kind;
        this.size = size;
        this.turned = turned;
        boolean outer = kind == CornerKind.OUTER;
        this.stripDepth = size == CornerSize.FULL ? B : ConsoleShape.HALF_DEPTH;
        // untouched plan: which half-block each side's strip takes (px from the side's own far edge)
        float longStart = outer ? ConsoleShape.HALF_DEPTH : 0f, shortStart = outer ? 0f : ConsoleShape.HALF_DEPTH;
        float[] starts;
        switch (size) {
            case FULL:
                starts = new float[] { 0f, 0f };
                break;
            case LONG:
                starts = new float[] { longStart, longStart };
                break;
            case SHORT:
                starts = new float[] { shortStart, shortStart };
                break;
            case OFFSET:
                starts = new float[] { longStart, shortStart };
                break;
            default:
                starts = new float[] { shortStart, longStart };
                break;
        }
        if (turned)
            for (int side = 0; side < SIDES; side++)
                starts[side] = B - starts[side] - stripDepth;
        // each side's plane rises from its own strip's near edge, so they meet where z - start0 = x - start1
        this.shift = starts[0] - starts[1];
        int k = outer ? 1 : -1;
        this.sign = turned ? -k : k;
        int first = outer ? W : E;
        int second = outer ? N : S;
        edges[0] = turned ? first ^ 1 : first;
        edges[1] = turned ? second ^ 1 : second;
        for (int side = 0; side < SIDES; side++) {
            stripStart[side] = starts[side];
            sideShapes[side] = shape.withSpan(stripDepth, starts[side]);
            PanelFaceGeometry local = PanelFaceGeometry.model(sideShapes[side]);
            faces[side] = new PanelFaceGeometry(sideToModel(side, local.origin()), sideDirToModel(side, local.u()),
                    sideDirToModel(side, local.v()), sideDirToModel(side, local.normal()));
        }
        for (int side = 0; side < SIDES; side++) {
            polygons[side] = buildPolygon(side);
            creases[side] = buildCrease(side);
        }
    }

    /**
     * The corner for {@code shape}, with the 180° plan turn
     * given by the caller: true on a ceiling, also when the shape is flat (and so
     * never reversed). A reversed shape must be turned and an unreversed one not,
     * or the sides stop being their run's faces.
     */
    public static CornerGeometry of(CornerKind kind, CornerSize size, ConsoleShape shape, boolean turned) {
        return new CornerGeometry(kind, size, shape, turned);
    }

    /**
     * A corner with no console under it, as a blueprint's design is drawn and
     * kept: a corner of that kind and size, on a floor or ceiling as the key
     * says, at that face's default slope ({@link ConsoleShape#defaultFor}).
     * Pasted, the design must also fit the console's own slope.
     */
    public static CornerGeometry drawn(CornerKey key) {
        net.minecraft.world.level.block.state.properties.AttachFace face = key.ceiling()
                ? net.minecraft.world.level.block.state.properties.AttachFace.CEILING
                : net.minecraft.world.level.block.state.properties.AttachFace.FLOOR;
        return of(key.kind(), key.size(), ConsoleShape.defaultFor(face), key.ceiling());
    }

    /** The plan's front point {x, z} in px: the corner nearest the player, (16, 16) on a floor and (0, 0) on a ceiling. */
    public float[] frontPoint() {
        return turned ? new float[] { 0f, 0f } : new float[] { B, B };
    }

    /**
     * The side on the left of a player standing at the front point and facing
     * the block (under a ceiling, looking up at it), with the corner placed as
     * {@code orientation} says. Which side that is depends on the kind and the
     * turn (a floor outer corner's side 0, an inner corner's side 1, and the
     * other way round on a ceiling), so it is worked out, never assumed.
     */
    public int leftSide(ConsoleOrientation orientation) {
        float[] f = frontPoint();
        Vec3 front = orientation.apply(new Vec3(f[0] / B, 0, f[1] / B));
        Vec3 centre = orientation.apply(new Vec3(0.5, 0, 0.5));
        double forwardX = centre.x - front.x, forwardZ = centre.z - front.z;
        // side 0's run comes in along its joined edge: the middle of that edge is on side 0's hand
        // (a polygon's middle would not do: an offset corner's side 0 may be a sliver on the other hand)
        double sx = 0, sz = 0;
        int n = 0;
        for (float[] p : polygons[0])
            if (onEdge(edges[0], p[0], p[1])) {
                sx += p[0];
                sz += p[1];
                n++;
            }
        Vec3 middle = orientation.apply(new Vec3(sx / n / B, 0, sz / n / B));
        // the player's left, seen from above (x east, z south): up × forward = (forwardZ, 0, -forwardX)
        double left = (middle.x - front.x) * forwardZ - (middle.z - front.z) * forwardX;
        return left > 0 ? 0 : 1;
    }

    /** Whether the plan is turned 180° (a ceiling corner). */
    public boolean turned() {
        return turned;
    }

    public CornerKind kind() {
        return kind;
    }

    public CornerSize size() {
        return size;
    }

    /** The shape of that side's strip, in that side's own frame. */
    public ConsoleShape sideShape(int side) {
        return sideShapes[side];
    }

    /** A point of side {@code side}'s own model space (blocks) in corner model space. Side 1 is turned a quarter: north becomes west. */
    public Vec3 sideToModel(int side, Vec3 p) {
        return side == 0 ? p : new Vec3(p.z, p.y, 1 - p.x);
    }

    public Vec3 sideDirToModel(int side, Vec3 d) {
        return side == 0 ? d : new Vec3(d.z, d.y, -d.x);
    }

    /** That side's face frame in corner model space. */
    public PanelFaceGeometry modelFace(int side) {
        return faces[side];
    }

    /** The side's plan region, px {x, z}, counter-clockwise seen from above (north up, east right). */
    public float[][] planPolygon(int side) {
        float[][] copy = new float[polygons[side].length][];
        for (int i = 0; i < copy.length; i++)
            copy[i] = polygons[side][i].clone();
        return copy;
    }

    /** {a, b, c} with {@code a·x + b·y + c >= 0} for design points (design px) on this side. */
    public float[] creaseLine(int side) {
        return creases[side].clone();
    }

    /** The model edge (0 n, 1 s, 2 w, 3 e) this side shares with the run it continues. */
    public int joinedEdge(int side) {
        return edges[side];
    }

    /** The side that owns this model edge as a joined edge, or -1. */
    public int sideTouching(int edge) {
        for (int side = 0; side < SIDES; side++)
            if (edges[side] == edge)
                return side;
        return -1;
    }

    /** Height of the face at a plan point (px), NaN outside the body. */
    public float surfaceHeight(float x, float z) {
        for (int side = 0; side < SIDES; side++)
            if (inRegion(side, x, z))
                return (float) planeHeight(side, x, z);
        return Float.NaN;
    }

    /** Height (px) of side {@code side}'s face plane over a plan point (px), inside its region or not. */
    public float sideHeight(int side, float x, float z) {
        return (float) planeHeight(side, x, z);
    }

    /** Whether a plan point (px) lies on the crease. */
    public boolean onCrease(float x, float z) {
        return Math.abs(creaseValue(0, x, z)) < EPS;
    }

    /** Whether the footprint (design px) stays on this side of the crease, touching allowed. */
    public boolean footprintClear(int side, float x, float y, float w, float d) {
        float[] c = creases[side];
        float[] xs = { x, x + w }, ys = { y, y + d };
        for (float px : xs)
            for (float py : ys)
                if (c[0] * px + c[1] * py + c[2] < -EPS)
                    return false;
        return true;
    }

    /**
     * Footprint clear, and no corner of the box (the footprint up to {@code height}
     * px off the face) that stands over the body is below the surface there.
     */
    public boolean boxClear(int side, float x, float y, float w, float d, float height) {
        if (!footprintClear(side, x, y, w, d))
            return false;
        PanelFaceGeometry face = faces[side];
        float[] xs = { x, x + w }, ys = { y, y + d }, ls = { 0f, height };
        for (float px : xs)
            for (float py : ys)
                for (float lift : ls) {
                    Vec3 p = face.point(px, py, lift);
                    double mx = p.x * B, mz = p.z * B, my = p.y * B;
                    float surface = surfaceHeight((float) mx, (float) mz);
                    if (!Float.isNaN(surface) && my < surface - EPS)
                        return false;
                }
        return true;
    }

    private double planeHeight(int side, double x, double z) {
        PanelFaceGeometry f = faces[side];
        Vec3 o = f.origin(), n = f.normal();
        return (o.y - (n.x * (x / B - o.x) + n.z * (z / B - o.z)) / n.y) * B;
    }

    /** The signed distance-like value that is >= 0 on this side of the crease. */
    private double creaseValue(int side, double x, double z) {
        return side == 0 ? sign * (z - x - shift) : sign * (x - z + shift);
    }

    private static boolean onEdge(int edge, double x, double z) {
        switch (edge) {
            case N:
                return Math.abs(z) < PLAN_EPS;
            case S:
                return Math.abs(z - B) < PLAN_EPS;
            case W:
                return Math.abs(x) < PLAN_EPS;
            default:
                return Math.abs(x - B) < PLAN_EPS;
        }
    }

    private boolean inRegion(int side, double x, double z) {
        if (creaseValue(side, x, z) < -PLAN_EPS)
            return false;
        double t = side == 0 ? z : x;
        double across = side == 0 ? x : z;
        return t >= stripStart[side] - PLAN_EPS && t <= stripStart[side] + stripDepth + PLAN_EPS
                && across >= -PLAN_EPS && across <= B + PLAN_EPS;
    }

    private float[][] buildPolygon(int side) {
        float s0 = stripStart[side], s1 = s0 + stripDepth;
        double[][] rect = side == 0
                ? new double[][] { { 0, s0 }, { B, s0 }, { B, s1 }, { 0, s1 } }
                : new double[][] { { s0, 0 }, { s1, 0 }, { s1, B }, { s0, B } };
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < rect.length; i++) {
            double[] a = rect[i], b = rect[(i + 1) % rect.length];
            double va = creaseValue(side, a[0], a[1]), vb = creaseValue(side, b[0], b[1]);
            if (va >= 0)
                out.add(a);
            if ((va > 0 && vb < 0) || (va < 0 && vb > 0)) {
                double t = va / (va - vb);
                out.add(new double[] { a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t });
            }
        }
        // drop repeated vertices
        List<double[]> clean = new ArrayList<>();
        for (double[] p : out)
            if (clean.isEmpty() || !same(clean.get(clean.size() - 1), p))
                clean.add(p);
        while (clean.size() > 1 && same(clean.get(0), clean.get(clean.size() - 1)))
            clean.remove(clean.size() - 1);
        double area = 0;
        for (int i = 0; i < clean.size(); i++) {
            double[] a = clean.get(i), b = clean.get((i + 1) % clean.size());
            area += a[0] * b[1] - b[0] * a[1];
        }
        // seen from above with north (-z) up, counter-clockwise is a negative sum in (x, z)
        if (area > 0)
            java.util.Collections.reverse(clean);
        float[][] result = new float[clean.size()][];
        for (int i = 0; i < result.length; i++)
            result[i] = new float[] { (float) clean.get(i)[0], (float) clean.get(i)[1] };
        return result;
    }

    private static boolean same(double[] a, double[] b) {
        return Math.abs(a[0] - b[0]) < PLAN_EPS && Math.abs(a[1] - b[1]) < PLAN_EPS;
    }

    private float[] buildCrease(int side) {
        PanelFaceGeometry f = faces[side];
        Vec3 p0 = f.point(0, 0, 0), px = f.point(1, 0, 0), py = f.point(0, 1, 0);
        double ux = (px.x - p0.x) * B, uz = (px.z - p0.z) * B;
        double vx = (py.x - p0.x) * B, vz = (py.z - p0.z) * B;
        double ox = p0.x * B, oz = p0.z * B;
        // creaseValue as ax*x + az*z + a0
        double ax = side == 0 ? -sign : sign, az = side == 0 ? sign : -sign, a0 = side == 0 ? -sign * shift : sign * shift;
        return new float[] { (float) (ax * ux + az * uz), (float) (ax * vx + az * vz), (float) (ax * ox + az * oz + a0) };
    }
}
