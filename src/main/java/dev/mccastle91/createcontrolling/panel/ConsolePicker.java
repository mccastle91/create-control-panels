package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Finds which component a player is pointing at: the eye ray, moved into
 * face space, against each clickable component's 3D boxes (for most, one:
 * footprint × its height off the face). The nearest hit wins, so you press
 * the raised cap you see rather than a cell of the face behind it. On a
 * corner each part is tested in the face of its own side, and a side the eye
 * is behind is skipped: an outer corner is convex, so a shallow ray coming in
 * over one side could otherwise pass the ridge and reach a part on the other
 * side that the player cannot see (its face is turned away from them).
 */
public final class ConsolePicker {

    /** Thin parts still need something to hit. */
    public static final double MIN_HEIGHT = 0.25;

    /**
     * @param zone which of the component's {@link PanelElement#pickBoxes} was hit
     * @param box  that box, in face px: {x0, y0, z0, x1, y1, z1}
     */
    public record Pick(PanelElement element, float localX, float localY, int zone, float[] box) {
    }

    public record Aimed(PanelBlockEntity console, Pick pick) {
    }

    private record Hit(Pick pick, double t) {
    }

    private ConsolePicker() {
    }

    /**
     * @param eye       ray start, block-local (relative to the console's position)
     * @param direction ray direction (any length), block-local
     */
    public static Optional<Pick> pick(BlockState state, ConsoleShape shape, PanelLayout layout, Vec3 eye, Vec3 direction) {
        return pick(state, shape, layout, eye, direction, PanelElement::takesClicks);
    }

    /** As above, among the components {@code pickable} accepts (lamps and meters don't take clicks). */
    public static Optional<Pick> pick(BlockState state, ConsoleShape shape, PanelLayout layout, Vec3 eye, Vec3 direction,
                                      Predicate<PanelElement> pickable) {
        Hit hit = nearest(state, shape, layout, eye, direction, pickable);
        return hit == null ? Optional.empty() : Optional.of(hit.pick());
    }

    public static Optional<Aimed> pick(PanelBlockEntity console, Vec3 eye, Vec3 direction, Predicate<PanelElement> pickable) {
        Aimed best = null;
        double bestT = Double.MAX_VALUE;
        for (PanelBlockEntity candidate : console.consoles()) {
            Hit hit = nearest(candidate.getBlockState(), candidate.shape(), candidate.getLayout(), eye, direction, pickable);
            if (hit != null && hit.t() < bestT && !hidden(console, candidate, eye, direction, hit.t())) {
                bestT = hit.t();
                best = new Aimed(candidate, hit.pick());
            }
        }
        return Optional.ofNullable(best);
    }

    /** Whether the ray meets the body of another console of the block before it gets to a part of this one. */
    private static boolean hidden(PanelBlockEntity block, PanelBlockEntity console, Vec3 eye, Vec3 direction, double t) {
        for (PanelBlockEntity other : block.consoles())
            if (other != console && entersBody(other.getBlockState(), other.shape(), eye, direction) < t - 1e-6)
                return true;
        return false;
    }

    /**
     * Ray parameter where the ray enters a console's sloped body; infinity if
     * it misses it or starts inside. The body is one prism for each side: its
     * plan, from the supporting surface up to its face.
     */
    static double entersBody(BlockState state, ConsoleShape shape, Vec3 eye, Vec3 direction) {
        ConsoleOrientation orientation = ConsoleOrientation.of(state);
        Vec3 o = orientation.unapply(eye);
        Vec3 d = orientation.unrotate(direction);
        CornerGeometry corner = PanelBlock.corner(state, shape);
        if (corner == null) {
            float back = (float) (shape.zStart() * ConsoleShape.BLOCK_PX), front = (float) (shape.zEnd() * ConsoleShape.BLOCK_PX);
            float side = ConsoleShape.BLOCK_PX;
            return entersPrism(new float[][] { { 0, back }, { 0, front }, { side, front }, { side, back } },
                    PanelFaceGeometry.model(shape), o, d);
        }
        double nearest = Double.POSITIVE_INFINITY;
        for (int side = 0; side < CornerGeometry.SIDES; side++)
            nearest = Math.min(nearest, entersPrism(corner.planPolygon(side), corner.modelFace(side), o, d));
        return nearest;
    }

    /** As above for one prism over a convex plan (model px {x, z}), {@code face} its lid. */
    private static double entersPrism(float[][] plan, PanelFaceGeometry face, Vec3 o, Vec3 d) {
        double midX = 0, midZ = 0;
        for (float[] point : plan) {
            midX += point[0] / plan.length;
            midZ += point[1] / plan.length;
        }
        // the stretch of the ray inside every plane so far
        double[] span = { Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY };
        cut(span, -o.y, -d.y);
        cut(span, o.subtract(face.origin()).dot(face.normal()), d.dot(face.normal()));
        for (int i = 0; i < plan.length; i++) {
            float[] from = plan[i], to = plan[(i + 1) % plan.length];
            // across the edge, pointing out of the plan
            double nx = to[1] - from[1], nz = from[0] - to[0];
            if (nx * (midX - from[0]) + nz * (midZ - from[1]) > 0) {
                nx = -nx;
                nz = -nz;
            }
            cut(span, nx * (o.x * ConsoleShape.BLOCK_PX - from[0]) + nz * (o.z * ConsoleShape.BLOCK_PX - from[1]),
                    (nx * d.x + nz * d.z) * ConsoleShape.BLOCK_PX);
        }
        return span[0] >= 0 && span[0] <= span[1] + 1e-9 ? span[0] : Double.POSITIVE_INFINITY;
    }

    /** Leaves of the stretch {from, to} of a ray what is behind a plane it starts {@code off} in front of and moves away from by {@code rate}. */
    private static void cut(double[] span, double off, double rate) {
        if (Math.abs(rate) < 1e-12) {
            if (off > 1e-9)
                span[0] = Double.POSITIVE_INFINITY;
        } else if (rate < 0) {
            span[0] = Math.max(span[0], -off / rate);
        } else {
            span[1] = Math.min(span[1], -off / rate);
        }
    }

    private static Hit nearest(BlockState state, ConsoleShape shape, PanelLayout layout, Vec3 eye, Vec3 direction,
                               Predicate<PanelElement> pickable) {
        // behind a cabinet's shut doors there is nothing to aim at
        if (PanelBlock.doorsClosed(state))
            return null;
        // a corner's two sides are two faces: each part is tested in its own side's,
        // and the ray parameter is the same in both (it scales the block-local ray)
        int sides = PanelBlock.corner(state, shape) != null ? CornerGeometry.SIDES : 1;
        Vec3[] origins = new Vec3[sides], directions = new Vec3[sides];
        for (int side = 0; side < sides; side++) {
            PanelFaceGeometry face = PanelFaceGeometry.of(state, shape, side);
            origins[side] = face.toFace(eye);
            directions[side] = face.toFaceDirection(direction);
        }

        PanelElement best = null;
        float[] bestBox = null;
        int bestZone = 0;
        double bestT = Double.MAX_VALUE;
        for (PanelElement element : layout.elements()) {
            if (!pickable.test(element) || element.side() >= sides)
                continue;
            Vec3 o = origins[element.side()], d = directions[element.side()];
            // the side's face points away from the eye: nothing on it can be seen (face z is the lift off the face)
            if (sides > 1 && o.z < 0)
                continue;
            float[][] boxes = element.pickBoxes();
            for (int zone = 0; zone < boxes.length; zone++) {
                float[] local = boxes[zone];
                float[] box = {
                        element.x() + local[0], element.y() + local[1], local[2],
                        element.x() + local[3], element.y() + local[4],
                        (float) Math.max(local[2] + MIN_HEIGHT, local[5]) };
                double t = intersect(o, d, box[0], box[1], box[2], box[3], box[4], box[5]);
                if (t >= 0 && t < bestT) {
                    bestT = t;
                    best = element;
                    bestBox = box;
                    bestZone = zone;
                }
            }
        }
        if (best == null)
            return null;
        Vec3 hit = origins[best.side()].add(directions[best.side()].scale(bestT));
        float localX = (float) Math.max(0, Math.min(best.width(), hit.x - best.x()));
        float localY = (float) Math.max(0, Math.min(best.depth(), hit.y - best.y()));
        return new Hit(new Pick(best, localX, localY, bestZone, bestBox), bestT);
    }

    /** Slab test: ray parameter of the first hit on the box, or -1. */
    static double intersect(Vec3 o, Vec3 d, double minX, double minY, double minZ,
                            double maxX, double maxY, double maxZ) {
        double tMin = 0;
        double tMax = Double.MAX_VALUE;
        double[] origin = { o.x, o.y, o.z };
        double[] dir = { d.x, d.y, d.z };
        double[] lo = { minX, minY, minZ };
        double[] hi = { maxX, maxY, maxZ };
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(dir[axis]) < 1e-9) {
                if (origin[axis] < lo[axis] || origin[axis] > hi[axis])
                    return -1;
                continue;
            }
            double t1 = (lo[axis] - origin[axis]) / dir[axis];
            double t2 = (hi[axis] - origin[axis]) / dir[axis];
            tMin = Math.max(tMin, Math.min(t1, t2));
            tMax = Math.min(tMax, Math.max(t1, t2));
            if (tMin > tMax)
                return -1;
        }
        return tMin;
    }
}
