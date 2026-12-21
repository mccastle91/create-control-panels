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
        // behind a cabinet's shut doors there is nothing to aim at
        if (PanelBlock.doorsClosed(state))
            return Optional.empty();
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
            return Optional.empty();
        Vec3 hit = origins[best.side()].add(directions[best.side()].scale(bestT));
        float localX = (float) Math.max(0, Math.min(best.width(), hit.x - best.x()));
        float localY = (float) Math.max(0, Math.min(best.depth(), hit.y - best.y()));
        return Optional.of(new Pick(best, localX, localY, bestZone, bestBox));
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
