package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * Voxel shapes for a console. Collision is the sloped body as a few stacked
 * boxes; the selection shape adds each component's bounds, so the outline
 * hugs raised parts and rays reach them even where they stand off the body.
 *
 * A cabinet (see {@link CabinetKind}) is a plain box while its doors are
 * shut. Open, it is the plate with the rim standing around it; the selection
 * shape adds the parts and as much of the open door leaves as is inside the
 * block, so they can be clicked to shut it. The leaves never stop anyone.
 */
public final class ConsoleShapes {

    /** Slices along the slope: enough for a natural feel without many boxes. */
    private static final int SLICES = 4;
    private static final double PX = 1 / 16.0;

    private ConsoleShapes() {
    }

    public static VoxelShape collision(BlockState state, ConsoleShape shape) {
        ConsoleOrientation orientation = ConsoleOrientation.of(state);
        CornerGeometry corner = PanelBlock.corner(state, shape);
        if (corner != null)
            return cornerCollision(state, corner);
        CabinetKind cabinet = PanelBlock.cabinetOf(state);
        VoxelShape result = Shapes.empty();
        for (AABB box : cabinet != null ? cabinetBoxes(state, cabinet) : bodyBoxes(shape))
            result = Shapes.or(result, Shapes.create(orientation.apply(box)));
        return result.optimize();
    }

    /**
     * A corner's body: columns on a {@link #CORNER_CELL} px plan grid, each as
     * tall as the highest point of the surface in it, run together along each
     * row where they are as tall; nothing where the body isn't.
     */
    public static VoxelShape cornerCollision(BlockState state, CornerGeometry g) {
        ConsoleOrientation orientation = ConsoleOrientation.of(state);
        VoxelShape result = Shapes.empty();
        for (AABB box : cornerBoxes(g))
            result = Shapes.or(result, Shapes.create(orientation.apply(box)));
        return result.optimize();
    }

    /** Plan grid of a corner's collision, px. */
    private static final int CORNER_CELL = 4;

    /** {@link #cornerCollision} in model space. */
    static List<AABB> cornerBoxes(CornerGeometry g) {
        int cells = (int) ConsoleShape.BLOCK_PX / CORNER_CELL;
        // a hair inside the cell, so a corner on the body's edge counts as in it
        float in = 1e-3f;
        List<AABB> boxes = new ArrayList<>();
        for (int j = 0; j < cells; j++) {
            float z0 = j * CORNER_CELL, z1 = z0 + CORNER_CELL;
            int runStart = -1;
            float runTop = 0;
            for (int i = 0; i <= cells; i++) {
                float top = Float.NaN;
                if (i < cells) {
                    float x0 = i * CORNER_CELL, x1 = x0 + CORNER_CELL;
                    if (!Float.isNaN(g.surfaceHeight((x0 + x1) / 2, (z0 + z1) / 2))) {
                        // the surface is flat or folds along the crease, which runs corner to corner
                        // through the cells it crosses: its highest point in a cell is one of these
                        float[][] samples = { { x0 + in, z0 + in }, { x1 - in, z0 + in }, { x0 + in, z1 - in },
                                { x1 - in, z1 - in }, { (x0 + x1) / 2, (z0 + z1) / 2 } };
                        top = 0;
                        for (float[] s : samples) {
                            float h = g.surfaceHeight(s[0], s[1]);
                            if (!Float.isNaN(h))
                                top = Math.max(top, h);
                        }
                        top = Math.max(1f, top);
                    }
                }
                boolean sameRun = runStart >= 0 && !Float.isNaN(top) && Math.abs(top - runTop) < 1e-4f;
                if (runStart >= 0 && !sameRun) {
                    boxes.add(new AABB(runStart * CORNER_CELL * PX, 0, z0 * PX, i * CORNER_CELL * PX, runTop * PX, z1 * PX));
                    runStart = -1;
                }
                if (runStart < 0 && !Float.isNaN(top)) {
                    runStart = i;
                    runTop = top;
                }
            }
        }
        return boxes;
    }

    public static VoxelShape selection(BlockState state, ConsoleShape shape, PanelLayout layout) {
        return selection(state, shape, layout, DoorStyle.DEFAULT);
    }

    /** @param doors how a cabinet is shut; an ordinary console has no use for it */
    public static VoxelShape selection(BlockState state, ConsoleShape shape, PanelLayout layout, DoorStyle doors) {
        ConsoleOrientation orientation = ConsoleOrientation.of(state);
        CabinetKind cabinet = PanelBlock.cabinetOf(state);
        VoxelShape result = Shapes.empty();
        if (cabinet != null) {
            for (AABB box : cabinetBoxes(state, cabinet))
                result = Shapes.or(result, Shapes.create(orientation.apply(box)));
            if (PanelBlock.doorsClosed(state))
                return result.optimize();
            shape = cabinet.shape();
            for (CabinetGeometry.Leaf leaf : CabinetGeometry.leaves(cabinet, doors, CabinetGeometry.Joins.of(state))) {
                AABB box = clip(faceBox(cabinet, leaf.box(true)));
                if (box != null)
                    result = Shapes.or(result, Shapes.create(orientation.apply(box)));
            }
        } else {
            CornerGeometry corner = PanelBlock.corner(state, shape);
            for (AABB box : corner != null ? cornerBoxes(corner) : List.of(bodyBoxes(shape)))
                result = Shapes.or(result, Shapes.create(orientation.apply(box)));
        }
        // a corner's parts stand on the face of their own side
        CornerGeometry corner = cabinet == null ? PanelBlock.corner(state, shape) : null;
        PanelFaceGeometry face = PanelFaceGeometry.model(shape);
        for (PanelElement element : layout.elements()) {
            if (element.reach() <= 0)
                continue;
            PanelFaceGeometry on = corner != null ? corner.modelFace(element.side()) : face;
            result = Shapes.or(result, Shapes.create(orientation.apply(elementBox(on, element))));
        }
        return result.optimize();
    }

    /** Model-space body: slices from the far edge to the near edge. */
    private static AABB[] bodyBoxes(ConsoleShape shape) {
        double far = shape.farHeight() * PX;
        double near = shape.nearHeight() * PX;
        // a half panel's body covers only part of the block along z
        double start = shape.zStart(), end = shape.zEnd();
        if (shape.isFlat())
            return new AABB[] { new AABB(0, 0, start, 1, near, end) };
        AABB[] boxes = new AABB[SLICES];
        for (int i = 0; i < SLICES; i++) {
            double t0 = i / (double) SLICES;
            double t1 = (i + 1) / (double) SLICES;
            // height runs linearly from the far edge to the near edge; a slice's top is its high end
            double top = Math.max(far + (near - far) * t0, far + (near - far) * t1);
            boxes[i] = new AABB(0, 0, start + (end - start) * t0, 1, Math.max(PX, top), start + (end - start) * t1);
        }
        return boxes;
    }

    /** Model-space cabinet: a box when shut; open, the body up to the plate and the rim around the recess. */
    private static AABB[] cabinetBoxes(BlockState state, CabinetKind cabinet) {
        double front = cabinet.frontHeight() * PX;
        if (PanelBlock.doorsClosed(state))
            return new AABB[] { new AABB(0, 0, 0, 1, front, 1) };
        double plate = cabinet.plateHeight() * PX;
        double rim = CabinetKind.RIM * PX;
        CabinetGeometry.Joins joins = CabinetGeometry.Joins.of(state);
        List<AABB> boxes = new ArrayList<>();
        boxes.add(new AABB(0, 0, 0, 1, plate, 1));
        if (!joins.n())
            boxes.add(new AABB(0, plate, 0, 1, front, rim));
        if (!joins.s())
            boxes.add(new AABB(0, plate, 1 - rim, 1, front, 1));
        if (!joins.w())
            boxes.add(new AABB(0, plate, 0, rim, front, 1));
        if (!joins.e())
            boxes.add(new AABB(1 - rim, plate, 0, 1, front, 1));
        for (float[] post : joins.posts())
            boxes.add(new AABB(post[0] * PX, plate, post[1] * PX, post[0] * PX + rim, front, post[1] * PX + rim));
        return boxes.toArray(new AABB[0]);
    }

    /** A box in a cabinet's face px ({x0, y0, lift0, x1, y1, lift1}) as a model-space box. */
    public static AABB faceBox(CabinetKind cabinet, float[] box) {
        double plate = cabinet.plateHeight();
        return new AABB(box[0] * PX, (plate + box[2]) * PX, box[1] * PX, box[3] * PX, (plate + box[5]) * PX, box[4] * PX);
    }

    /** What of a box is inside the block, or null if nothing is: rays only look for a block's shape in its own space. */
    private static AABB clip(AABB box) {
        AABB clipped = new AABB(Math.max(0, box.minX), Math.max(0, box.minY), Math.max(0, box.minZ),
                Math.min(1, box.maxX), Math.min(1, box.maxY), Math.min(1, box.maxZ));
        return clipped.getXsize() > 1e-6 && clipped.getYsize() > 1e-6 && clipped.getZsize() > 1e-6 ? clipped : null;
    }

    /** Model-space bounds of a component: its footprint corners, at the face and lifted as high as it ever reaches. */
    private static AABB elementBox(PanelFaceGeometry face, PanelElement element) {
        double x0 = element.x();
        double y0 = element.y();
        double x1 = x0 + element.width();
        double y1 = y0 + element.depth();
        double h = element.reach();
        Vec3 min = null;
        Vec3 max = null;
        for (double px : new double[] { x0, x1 })
            for (double py : new double[] { y0, y1 })
                for (double lift : new double[] { 0, h }) {
                    Vec3 p = face.point(px, py, lift);
                    min = min == null ? p : new Vec3(Math.min(min.x, p.x), Math.min(min.y, p.y), Math.min(min.z, p.z));
                    max = max == null ? p : new Vec3(Math.max(max.x, p.x), Math.max(max.y, p.y), Math.max(max.z, p.z));
                }
        return new AABB(min, max);
    }
}
