package dev.mccastle91.createcontrolling.client.model;

import dev.mccastle91.createcontrolling.panel.ConsoleOrientation;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CornerKind;
import dev.mccastle91.createcontrolling.panel.CornerSize;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.Quarters;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Consoles sharing a block whose walls stand in one line: the casing runs
 * through where they meet, as on a whole block's side. Found in the dev
 * client (2026-12-24): each wall had its own border, a double frame in the
 * middle of the block.
 */
class SharedWallsTest {

    private static final TextureAtlasSprite CASING = CornerMeshTest.sprite("casing"), PLATE = CornerMeshTest.sprite("plate");
    private static final Direction[] SIDES = { Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST };

    private static List<BlockState> pieces(AttachFace face, boolean joinedToo) {
        List<BlockState> all = new ArrayList<>();
        for (var block : List.of(CCContent.HALF_CONTROL_PANEL.get(), CCContent.HALF_OUTER_CORNER_PANEL.get(), CCContent.HALF_INNER_CORNER_PANEL.get()))
            for (BlockState state : block.getStateDefinition().getPossibleStates())
                if (state.getValue(PanelBlock.FACE) == face && !state.getValue(PanelBlock.MIRRORED)
                        && (joinedToo || ConsoleMesh.Connections.of(state).equals(ConsoleMesh.Connections.NONE)))
                    all.add(state);
        return all;
    }

    private static ConsoleMesh.Body body(BlockState state, float angle, Object casing) {
        return new ConsoleMesh.Body(ConsoleOrientation.of(state), PanelBlock.fitShape(state, ConsoleShape.of(angle, 2f)),
                ConsoleMesh.Connections.of(state), CornerMesh.Corner.of(state), casing);
    }

    private static ConsoleMesh.Mesh mesh(ConsoleMesh.Body body, Set<ConsoleMesh.Seam> seams) {
        return ConsoleMesh.build(body.orientation(), body.shape(), body.connections(), CASING, null, PLATE,
                null, true, false, null, body.corner(), seams);
    }

    /**
     * How a console's wall on that side of the block meets the middle of the
     * side: {height there, casing column there}, or null if none ends there
     * (there is no wall, or one that runs past the middle).
     */
    private static double[] endInTheMiddle(ConsoleMesh.Mesh mesh, Vec3 up, Direction side) {
        Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
        double height = -1, column = -1;
        boolean before = false, after = false;
        for (BakedQuad quad : mesh.quads()) {
            Vec3 area = CornerMeshTest.areaVector(quad);
            if (quad.getSprite() != CASING || area.length() < 1e-9 || area.dot(out) / area.length() < 0.99)
                continue;
            boolean onSide = true;
            for (int i = 0; i < 4; i++)
                onSide &= Math.abs(CornerMeshTest.vertex(quad, i).subtract(0.5, 0.5, 0.5).dot(out) - 0.5) < 1e-4;
            if (!onSide)
                continue;
            for (int i = 0; i < 4; i++) {
                Vec3 at = CornerMeshTest.vertex(quad, i).subtract(0.5, 0.5, 0.5);
                double along = side.getAxis() == Direction.Axis.X ? at.z : at.x;
                before |= along < -1e-4;
                after |= along > 1e-4;
                if (Math.abs(along) < 1e-4) {
                    height = Math.max(height, at.dot(up) + 0.5);
                    column = CornerMeshTest.localU(quad, i);
                }
            }
        }
        return height < 1e-4 || before && after ? null : new double[] { height, column };
    }

    @Test
    void theCasingRunsThroughWhereTwoWallsMeetAtOneHeight() {
        int through = 0, kept = 0, asInTheScreenshot = 0;
        for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING }) {
            List<BlockState> pieces = pieces(face, false);
            assertEquals(40, pieces.size());
            // one of the two joined to neighbours or not: in the screenshot the corner goes on from a console beside the block
            for (BlockState a : pieces(face, true))
                for (BlockState b : pieces) {
                    if ((Quarters.of(a) & Quarters.of(b)) != 0)
                        continue;
                    ConsoleMesh.Body one = body(a, 15, "wood"), other = body(b, 15, "wood");
                    List<Set<ConsoleMesh.Seam>> seams = ConsoleMesh.seams(List.of(one, other));
                    ConsoleMesh.Mesh first = mesh(one, seams.get(0)), second = mesh(other, seams.get(1));
                    for (Direction side : SIDES) {
                        double[] left = endInTheMiddle(first, one.orientation().normal(), side);
                        double[] right = endInTheMiddle(second, one.orientation().normal(), side);
                        String label = a + " and " + b + ", " + side;
                        if (left != null && right != null && Math.abs(left[0] - right[0]) < 1e-3) {
                            assertEquals(8, left[1], 1e-3, label + ": the first wall runs on");
                            assertEquals(8, right[1], 1e-3, label + ": the second wall runs on");
                            through++;
                            if (isInnerOffset(a) && !ConsoleMesh.Connections.of(a).equals(ConsoleMesh.Connections.NONE)
                                    && b.is(CCContent.HALF_CONTROL_PANEL.get()))
                                asInTheScreenshot++;
                            continue;
                        }
                        for (double[] end : new double[][] { left, right })
                            if (end != null) {
                                assertTrue(end[1] < 1e-3 || end[1] > 16 - 1e-3, label + ": a wall that ends there keeps its border, has column " + end[1]);
                                kept++;
                            }
                    }
                }
        }
        assertTrue(through > 100 && kept > 100 && asInTheScreenshot > 0, through + " through, " + kept + " kept, "
                + asInTheScreenshot + " as in the screenshot");
    }

    private static boolean isInnerOffset(BlockState state) {
        CornerSize size = PanelBlock.cornerSize(state);
        return ((PanelBlock) state.getBlock()).cornerKind() == CornerKind.INNER && (size == CornerSize.OFFSET || size == CornerSize.OFFSET_MIRRORED);
    }

    /** Another casing, a copied block or another slope: nothing runs through. */
    @Test
    void unlikeConsolesKeepTheirBorders() {
        BlockState back = CCContent.HALF_CONTROL_PANEL.getDefaultState().setValue(PanelBlock.FACE, AttachFace.FLOOR)
                .setValue(PanelBlock.FACING, Direction.NORTH)
                // the front half: the high backs meet in the middle of the block, whose height goes by the slope
                .setValue(PanelBlock.HALF, net.minecraft.world.level.block.state.properties.Half.BOTTOM);
        BlockState behind = back.setValue(PanelBlock.FACING, Direction.SOUTH);
        assertEquals(0, Quarters.of(back) & Quarters.of(behind));
        assertEquals(2, ConsoleMesh.seams(List.of(body(back, 15, "wood"), body(behind, 15, "wood"))).get(0).size(), "back to back, alike");
        for (ConsoleMesh.Body other : List.of(body(behind, 15, "brass"), body(behind, 30, "wood")))
            for (Set<ConsoleMesh.Seam> none : ConsoleMesh.seams(List.of(body(back, 15, "wood"), other)))
                assertTrue(none.isEmpty(), other.toString());
        for (Set<ConsoleMesh.Seam> none : ConsoleMesh.seams(List.of(body(back, 15, null), body(behind, 15, null))))
            assertTrue(none.isEmpty(), "two copied blocks");
    }
}
