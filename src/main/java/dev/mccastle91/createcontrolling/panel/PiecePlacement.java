package dev.mccastle91.createcontrolling.panel;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** How a half console or half corner goes into a block that holds others already (see {@link Quarters}). */
final class PiecePlacement {

    private static final CornerSize[] SIZES = { CornerSize.LONG, CornerSize.OFFSET, CornerSize.OFFSET_MIRRORED, CornerSize.SHORT };

    private PiecePlacement() {
    }

    /**
     * The state that covers {@code quarter} without touching {@code taken},
     * or null. A half console faces the way the player looks as nearly as the
     * free quarters allow; a half corner stays as it would be in an empty
     * block if it can, else takes another size, else turns.
     *
     * @param fresh     what the item would become in an empty block
     * @param keepsSize whether a corner's parts or paint hold it to its size
     * @param look      the way the player looks, within the block's own space
     */
    static @Nullable BlockState find(BlockState fresh, int taken, int quarter, boolean keepsSize, Vec3 look) {
        for (BlockState candidate : fresh.hasProperty(PanelBlock.HALF) ? halfConsoles(fresh, look) : corners(fresh, keepsSize)) {
            int covered = Quarters.of(candidate);
            if ((covered & quarter) != 0 && (covered & taken) == 0)
                return candidate;
        }
        return null;
    }

    private static List<BlockState> halfConsoles(BlockState fresh, Vec3 look) {
        List<Direction> facings = new ArrayList<>();
        if (fresh.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == AttachFace.WALL) {
            facings.add(facing(fresh));
        } else {
            for (Direction facing : Direction.Plane.HORIZONTAL)
                facings.add(facing);
            facings.sort(Comparator.comparingDouble(facing -> -(look.x * facing.getStepX() + look.z * facing.getStepZ())));
        }
        List<BlockState> candidates = new ArrayList<>();
        for (Direction facing : facings)
            for (Half half : Half.values())
                candidates.add(fresh.setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing).setValue(PanelBlock.HALF, half));
        return candidates;
    }

    private static List<BlockState> corners(BlockState fresh, boolean keepsSize) {
        List<BlockState> candidates = new ArrayList<>();
        candidates.add(fresh);
        Direction facing = facing(fresh);
        for (Direction turned : new Direction[] { facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite() })
            for (CornerSize size : keepsSize ? new CornerSize[] { fresh.getValue(PanelBlock.SIZE) } : SIZES)
                candidates.add(fresh.setValue(FaceAttachedHorizontalDirectionalBlock.FACING, turned).setValue(PanelBlock.SIZE, size));
        return candidates;
    }

    private static Direction facing(BlockState state) {
        return state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING);
    }
}
