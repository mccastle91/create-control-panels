package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How a console turns or shrinks to go into what is left of a block. */
class PiecePlacementTest {

    private static final AttachFace[] FLAT = { AttachFace.FLOOR, AttachFace.CEILING };
    private static final Vec3 NORTHWARDS = Vec3.directionFromRotation(0, 180);

    private static BlockState at(Block block, AttachFace face, Direction facing) {
        return block.defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, face)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing);
    }

    private static List<BlockState> corners() {
        List<BlockState> states = new ArrayList<>();
        for (AttachFace face : FLAT)
            for (Block block : new Block[] { CCContent.HALF_OUTER_CORNER_PANEL.get(), CCContent.HALF_INNER_CORNER_PANEL.get() })
                for (Direction facing : Direction.Plane.HORIZONTAL)
                    for (CornerSize size : PanelBlock.SIZE.getPossibleValues())
                        states.add(at(block, face, facing).setValue(PanelBlock.SIZE, size));
        return states;
    }

    private static List<BlockState> halves() {
        List<BlockState> states = new ArrayList<>();
        for (AttachFace face : AttachFace.values())
            for (Direction facing : Direction.Plane.HORIZONTAL)
                for (Half half : Half.values())
                    states.add(at(CCContent.HALF_CONTROL_PANEL.get(), face, facing).setValue(PanelBlock.HALF, half));
        return states;
    }

    private static Direction facing(BlockState state) {
        return state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING);
    }

    @Test
    void aFreeBlockGivesTheFreshState() {
        for (BlockState fresh : corners())
            for (int quarter = 1; quarter < 16; quarter <<= 1)
                if ((Quarters.of(fresh) & quarter) != 0)
                    assertEquals(fresh, PiecePlacement.find(fresh, 0, quarter, false, NORTHWARDS));
    }

    @Test
    void aHalfConsoleFillsTheOtherHalf() {
        for (AttachFace face : FLAT) {
            BlockState there = at(CCContent.HALF_CONTROL_PANEL.get(), face, Direction.NORTH).setValue(PanelBlock.HALF, Half.TOP);
            BlockState fresh = at(CCContent.HALF_CONTROL_PANEL.get(), face, Direction.EAST);
            int taken = Quarters.of(there), free = Quarters.ALL & ~taken;
            for (int quarter = 1; quarter < 16; quarter <<= 1) {
                if ((free & quarter) == 0)
                    continue;
                for (int off : new int[] { -30, 30 }) {
                    BlockState south = PiecePlacement.find(fresh, taken, quarter, false, Vec3.directionFromRotation(0, off));
                    BlockState north = PiecePlacement.find(fresh, taken, quarter, false, Vec3.directionFromRotation(0, 180 + off));
                    assertEquals(Direction.SOUTH, facing(south));
                    assertEquals(Direction.NORTH, facing(north));
                    assertEquals(free, Quarters.of(south));
                    assertEquals(free, Quarters.of(north));
                }
                BlockState across = PiecePlacement.find(fresh, taken, quarter, false, Vec3.directionFromRotation(0, -90));
                assertNotNull(across, "looking along the line between the halves");
                assertEquals(free, Quarters.of(across));
            }
        }
    }

    @Test
    void aCornerShrinksBeforeItTurns() {
        for (BlockState fresh : corners()) {
            if (fresh.getValue(PanelBlock.SIZE) != CornerSize.LONG)
                continue;
            int offsets = Quarters.of(fresh.setValue(PanelBlock.SIZE, CornerSize.OFFSET))
                    | Quarters.of(fresh.setValue(PanelBlock.SIZE, CornerSize.OFFSET_MIRRORED));
            int covered = Quarters.of(fresh), tried = 0;
            for (int quarter = 1; quarter < 16; quarter <<= 1)
                for (int taken = 1; taken < 16; taken <<= 1) {
                    if (quarter == taken || (covered & offsets & quarter) == 0 || (covered & taken) == 0)
                        continue;
                    BlockState found = PiecePlacement.find(fresh, taken, quarter, false, NORTHWARDS);
                    assertEquals(facing(fresh), facing(found), fresh.toString());
                    assertTrue(found.getValue(PanelBlock.SIZE) == CornerSize.OFFSET
                            || found.getValue(PanelBlock.SIZE) == CornerSize.OFFSET_MIRRORED, found.toString());
                    tried++;
                }
            assertEquals(4, tried);
        }
    }

    @Test
    void aCornerTurnsWhenNoSizeFits() {
        for (BlockState fresh : corners())
            for (int quarter = 1; quarter < 16; quarter <<= 1) {
                BlockState found = PiecePlacement.find(fresh, Quarters.ALL & ~quarter, quarter, false, NORTHWARDS);
                assertEquals(CornerSize.SHORT, found.getValue(PanelBlock.SIZE));
                assertEquals(quarter, Quarters.of(found));
            }
    }

    @Test
    void aDesignedCornerKeepsItsSize() {
        for (BlockState fresh : corners()) {
            if (fresh.getValue(PanelBlock.SIZE) != CornerSize.LONG)
                continue;
            for (int taken = 1; taken < 16; taken++)
                for (int quarter = 1; quarter < 16; quarter <<= 1) {
                    if ((taken & quarter) != 0)
                        continue;
                    BlockState found = PiecePlacement.find(fresh, taken, quarter, true, NORTHWARDS);
                    if (Integer.bitCount(taken) > 1) {
                        assertNull(found, "it was given another size: " + found);
                    } else {
                        assertEquals(CornerSize.LONG, found.getValue(PanelBlock.SIZE));
                        assertEquals(Quarters.ALL & ~taken, Quarters.of(found), "turned round the taken quarter");
                    }
                }
        }
    }

    @Test
    void whateverIsFoundFits() {
        List<BlockState> all = corners();
        all.addAll(halves());
        for (BlockState fresh : all)
            for (int taken = 0; taken < Quarters.ALL; taken++)
                for (int quarter = 1; quarter < 16; quarter <<= 1)
                    for (boolean keepsSize : new boolean[] { false, true }) {
                        if ((taken & quarter) != 0)
                            continue;
                        BlockState found = PiecePlacement.find(fresh, taken, quarter, keepsSize, NORTHWARDS);
                        if (found == null)
                            continue;
                        assertTrue((Quarters.of(found) & quarter) != 0, found + " is not where the click was");
                        assertEquals(0, Quarters.of(found) & taken, found + " stands in another console");
                        assertEquals(fresh.getValue(FaceAttachedHorizontalDirectionalBlock.FACE),
                                found.getValue(FaceAttachedHorizontalDirectionalBlock.FACE));
                    }
    }
}
