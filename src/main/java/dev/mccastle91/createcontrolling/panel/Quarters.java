package dev.mccastle91.createcontrolling.panel;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

/**
 * The four 8 px quarters of a block's supporting surface, and which of them a
 * console stands on. Every half console and half corner covers whole
 * quarters, so consoles fit one block together exactly when no two cover the
 * same one.
 *
 * <p>A quarter is one bit, in world directions. On a floor or ceiling: 1 is
 * (x low, z low), 2 (x high, z low), 4 (x low, z high), 8 (x high, z high).
 * On a wall the horizontal axis along it stands for x, and y for z.
 */
public final class Quarters {

    public static final int ALL = 0b1111;

    private Quarters() {
    }

    /** The quarters a console of {@code state} covers; all of them for one that fills its block. */
    public static int of(BlockState state) {
        if (!(state.getBlock() instanceof PanelBlock block)
                || !block.halfPanel() && PanelBlock.cornerSize(state) == CornerSize.FULL)
            return ALL;
        ConsoleOrientation orientation = ConsoleOrientation.of(state);
        ConsoleShape shape = PanelBlock.fitShape(state, ConsoleShape.FLAT);
        CornerGeometry corner = PanelBlock.corner(state, shape);
        int covered = 0;
        for (int bit = 1; bit <= ALL; bit <<= 1) {
            Vec3 model = orientation.unapply(centre(state, bit));
            boolean inside;
            if (corner == null) {
                inside = model.z > shape.zStart() && model.z < shape.zEnd();
            } else {
                inside = false;
                for (int side = 0; side < CornerGeometry.SIDES; side++)
                    inside |= PanelBlock.insidePolygon(corner.planPolygon(side),
                            model.x * ConsoleShape.BLOCK_PX, model.z * ConsoleShape.BLOCK_PX);
            }
            if (inside)
                covered |= bit;
        }
        return covered;
    }

    /** The quarter a point within the block (0-1) is over, seen from the surface consoles of {@code state} stand on. */
    public static int at(BlockState state, Vec3 local) {
        return 1 << (across(state, local) >= 0.5 ? 1 : 0) + (up(state, local) >= 0.5 ? 2 : 0);
    }

    /** The middle of a quarter, half-way out from the surface. */
    public static Vec3 centre(BlockState state, int bit) {
        double a = (bit & 0b1010) != 0 ? 0.75 : 0.25, b = (bit & 0b1100) != 0 ? 0.75 : 0.25;
        if (!onWall(state))
            return new Vec3(a, 0.5, b);
        return alongX(state) ? new Vec3(a, b, 0.5) : new Vec3(0.5, b, a);
    }

    /** How far a point within the block is from the nearest quarter the console covers, in blocks along the surface. */
    public static double distance(BlockState state, Vec3 local) {
        int covered = of(state);
        double across = across(state, local), up = up(state, local), nearest = Double.POSITIVE_INFINITY;
        for (int bit = 1; bit <= ALL; bit <<= 1)
            if ((covered & bit) != 0)
                nearest = Math.min(nearest, Math.hypot(outside(across, (bit & 0b1010) != 0), outside(up, (bit & 0b1100) != 0)));
        return nearest;
    }

    /** How far {@code at} is outside the low or high half of 0-1. */
    private static double outside(double at, boolean high) {
        double from = high ? 0.5 : 0;
        return Math.max(0, Math.max(from - at, at - from - 0.5));
    }

    private static double across(BlockState state, Vec3 local) {
        return !onWall(state) || alongX(state) ? local.x : local.z;
    }

    private static double up(BlockState state, Vec3 local) {
        return onWall(state) ? local.y : local.z;
    }

    private static boolean onWall(BlockState state) {
        return state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == AttachFace.WALL;
    }

    /** Whether the wall a console hangs on runs along x. */
    private static boolean alongX(BlockState state) {
        return state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING).getAxis() == Direction.Axis.Z;
    }
}
