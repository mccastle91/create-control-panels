package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which 8 px quarters of its block a console covers: consoles share a block when theirs don't meet. */
class QuartersTest {

    private static BlockState at(Block block, AttachFace face, Direction facing) {
        return block.defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, face)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing);
    }

    private static List<BlockState> halfConsoles(AttachFace face) {
        List<BlockState> states = new ArrayList<>();
        for (Direction facing : Direction.Plane.HORIZONTAL)
            for (Half half : Half.values())
                states.add(at(CCContent.HALF_CONTROL_PANEL.get(), face, facing).setValue(PanelBlock.HALF, half));
        return states;
    }

    private static List<BlockState> halfCorners(AttachFace face) {
        List<BlockState> states = new ArrayList<>();
        for (Block block : new Block[] { CCContent.HALF_OUTER_CORNER_PANEL.get(), CCContent.HALF_INNER_CORNER_PANEL.get() })
            for (Direction facing : Direction.Plane.HORIZONTAL)
                for (CornerSize size : PanelBlock.SIZE.getPossibleValues())
                    states.add(at(block, face, facing).setValue(PanelBlock.SIZE, size));
        return states;
    }

    /** The covered quarters are the ones whose centres the console's drawn body stands over. */
    private static void assertCoversItsBody(BlockState state) {
        List<AABB> body = ConsoleShapes.collision(state, PanelBlock.fitShape(state, ConsoleShape.FLAT)).toAabbs();
        boolean wall = state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == AttachFace.WALL;
        Direction facing = state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING);
        for (int i = 0; i < 4; i++) {
            Vec3 centre = Quarters.centre(state, 1 << i);
            boolean under = body.stream().anyMatch(box -> (!wall || facing.getAxis() == Direction.Axis.Z ? box.minX < centre.x && centre.x < box.maxX : true)
                    && (wall ? box.minY < centre.y && centre.y < box.maxY : true)
                    && (!wall || facing.getAxis() == Direction.Axis.X ? box.minZ < centre.z && centre.z < box.maxZ : true));
            assertEquals(under, (Quarters.of(state) & 1 << i) != 0, state + ", quarter " + centre);
            assertEquals(1 << i, Quarters.at(state, centre), "The quarter at its own centre");
        }
    }

    @Test
    void aHalfConsoleCoversTheHalfItStandsIn() {
        for (AttachFace face : AttachFace.values())
            for (BlockState state : halfConsoles(face)) {
                assertEquals(2, Integer.bitCount(Quarters.of(state)), state.toString());
                assertCoversItsBody(state);
            }
    }

    @Test
    void aHalfCornerCoversItsPlan() {
        for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
            for (BlockState state : halfCorners(face)) {
                CornerSize size = state.getValue(PanelBlock.SIZE);
                assertEquals(size == CornerSize.SHORT ? 1 : size == CornerSize.LONG ? 3 : 2,
                        Integer.bitCount(Quarters.of(state)), state.toString());
                assertCoversItsBody(state);
            }
    }

    @Test
    void wholeBlocksCoverEverything() {
        for (Block block : new Block[] { CCContent.CONTROL_PANEL.get(), CCContent.OUTER_CORNER_PANEL.get(),
                CCContent.INNER_CORNER_PANEL.get(), CCContent.SURFACE_CABINET.get(), CCContent.EMBEDDED_CABINET.get() })
            assertEquals(Quarters.ALL, Quarters.of(block.defaultBlockState()), block.toString());
    }

    @Test
    void everyMixOfTheDesignFits() {
        for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING }) {
            List<BlockState> all = new ArrayList<>(halfConsoles(face));
            all.addAll(halfCorners(face));
            int fit = 0, fill = 0;
            for (int i = 0; i < all.size(); i++)
                for (int j = i + 1; j < all.size(); j++) {
                    int a = Quarters.of(all.get(i)), b = Quarters.of(all.get(j));
                    if ((a & b) == 0)
                        fit++;
                    if ((a & b) == 0 && (a | b) == Quarters.ALL)
                        fill++;
                }
            assertEquals(208, fit, "pairs that fit on the " + face);
            assertEquals(88, fill, "pairs that fill the block on the " + face);
        }
    }

    @Test
    void theDistanceIsToTheNearestCoveredQuarter() {
        BlockState north = at(CCContent.HALF_CONTROL_PANEL.get(), AttachFace.FLOOR, Direction.NORTH).setValue(PanelBlock.HALF, Half.TOP);
        assertEquals(0, Quarters.distance(north, new Vec3(0.3, 0.9, 0.2)), 1e-9, "over it, however high");
        assertEquals(0.25, Quarters.distance(north, new Vec3(0.3, 0.1, 0.75)), 1e-9);
        BlockState wall = at(CCContent.HALF_CONTROL_PANEL.get(), AttachFace.WALL, Direction.EAST).setValue(PanelBlock.HALF, Half.TOP);
        assertEquals(0.25, Quarters.distance(wall, new Vec3(0.9, 0.25, 0.5)), 1e-9);
        assertTrue(Quarters.distance(wall, new Vec3(0.9, 0.75, 0.1)) < 1e-9);
    }
}
