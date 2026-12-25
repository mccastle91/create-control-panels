package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A corner's collision: columns on a 4 px plan grid, as tall as the surface in them, none where the body isn't. */
class CornerShapesTest {

    private static final float CELL = 4f;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        VanillaRegistries.createLookup();
    }

    /** A floor state facing north: model space is block space. */
    private static BlockState floor() {
        return Blocks.LEVER.defaultBlockState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH);
    }

    /** The top (px) of the box standing over plan point (x, z) px, or null if none does. */
    private static Float topAt(List<AABB> boxes, double x, double z) {
        Float top = null;
        for (AABB box : boxes)
            if (box.minX * 16 <= x && x <= box.maxX * 16 && box.minZ * 16 <= z && z <= box.maxZ * 16)
                top = top == null ? (float) (box.maxY * 16) : Math.max(top, (float) (box.maxY * 16));
        return top;
    }

    @Test
    void collisionFollowsTheSurface() {
        BlockState state = floor();
        for (CornerKind kind : CornerKind.values())
            for (CornerSize size : CornerSize.values())
                for (float angle : new float[] { 0f, 45f }) {
                    CornerGeometry g = CornerGeometry.of(kind, size, ConsoleShape.of(angle, 2f), false);
                    List<AABB> boxes = ConsoleShapes.cornerCollision(state, g).toAabbs();
                    assertFalse(boxes.isEmpty(), kind + " " + size + " " + angle);
                    double slack = CELL * Math.tan(Math.toRadians(angle)) * Math.sqrt(2) + 1e-3;
                    for (int i = 0; i < 4; i++)
                        for (int j = 0; j < 4; j++) {
                            float cx = i * CELL + CELL / 2, cz = j * CELL + CELL / 2;
                            String label = kind + " " + size + " " + angle + " cell (" + cx + ", " + cz + ")";
                            float surface = g.surfaceHeight(cx, cz);
                            Float top = topAt(boxes, cx, cz);
                            if (Float.isNaN(surface)) {
                                assertNull(top, label + ": outside the body, no box");
                                continue;
                            }
                            assertTrue(top != null && top >= surface - 1e-3, label + ": top " + top + " under surface " + surface);
                            assertTrue(top <= surface + slack, label + ": top " + top + " far above surface " + surface);
                        }
                }
    }

    @Test
    void aCeilingCornerHangsItsColumnsFromTheCeiling() {
        BlockState ceiling = floor().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.CEILING);
        for (CornerKind kind : CornerKind.values())
            for (CornerSize size : CornerSize.values()) {
                CornerGeometry g = CornerGeometry.of(kind, size, ConsoleShape.of(30f, 2f, true), true);
                AABB bounds = ConsoleShapes.cornerCollision(ceiling, g).bounds();
                assertTrue(Math.abs(bounds.maxY - 1) < 1e-6, kind + " " + size + ": against the ceiling");
            }
    }
}
