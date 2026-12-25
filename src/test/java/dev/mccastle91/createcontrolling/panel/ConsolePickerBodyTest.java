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

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where a ray enters a console's body: what a console in front hides of the others in its block. */
class ConsolePickerBodyTest {

    private static BlockState at(Block block, AttachFace face, Direction facing) {
        return block.defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, face)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing);
    }

    /** The rule for half consoles alone, as it was before corners could share a block. */
    private static double oldEntersBody(BlockState state, ConsoleShape shape, Vec3 eye, Vec3 direction) {
        ConsoleOrientation orientation = ConsoleOrientation.of(state);
        Vec3 o = orientation.unapply(eye);
        Vec3 d = orientation.unrotate(direction);
        double enter = ConsolePicker.intersect(o, d, 0, 0, shape.zStart(), 1, 1, shape.zEnd());
        if (enter < 0)
            return Double.POSITIVE_INFINITY;
        PanelFaceGeometry face = PanelFaceGeometry.model(shape);
        double height = o.subtract(face.origin()).dot(face.normal());
        double climb = d.dot(face.normal());
        if (height + climb * enter <= 0)
            return enter;
        if (climb >= 0)
            return Double.POSITIVE_INFINITY;
        double through = -height / climb;
        Vec3 at = o.add(d.scale(through));
        double slack = 1e-9;
        return at.x >= -slack && at.x <= 1 + slack && at.y >= -slack && at.z >= shape.zStart() - slack
                && at.z <= shape.zEnd() + slack ? through : Double.POSITIVE_INFINITY;
    }

    @Test
    void aHalfConsolesBodyIsHitAsBefore() {
        Random random = new Random(20261224);
        int hits = 0, misses = 0;
        for (AttachFace face : AttachFace.values())
            for (Half half : Half.values())
                for (float angle : new float[] { 0, 15, 45 }) {
                    BlockState state = at(CCContent.HALF_CONTROL_PANEL.get(), face, Direction.EAST).setValue(PanelBlock.HALF, half);
                    ConsoleShape shape = PanelBlock.fitShape(state, ConsoleShape.of(angle, 3));
                    for (int i = 0; i < 2000; i++) {
                        Vec3 away = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                        Vec3 eye = new Vec3(0.5, 0.5, 0.5).add(away.scale(1 + 2 * random.nextDouble()));
                        Vec3 direction = new Vec3(random.nextDouble(), random.nextDouble(), random.nextDouble()).subtract(eye);
                        double expected = oldEntersBody(state, shape, eye, direction);
                        assertEquals(expected, ConsolePicker.entersBody(state, shape, eye, direction), 1e-6,
                                state + " at " + angle + ", from " + eye + " towards " + direction);
                        if (Double.isInfinite(expected))
                            misses++;
                        else
                            hits++;
                    }
                }
        assertTrue(hits > 5000 && misses > 5000, "Rays that say something: " + hits + " hits, " + misses + " misses");
    }

    @Test
    void aCornersBodyIsHitWhereItsSurfaceIs() {
        for (Block block : new Block[] { CCContent.HALF_OUTER_CORNER_PANEL.get(), CCContent.HALF_INNER_CORNER_PANEL.get() })
            for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
                for (Direction facing : Direction.Plane.HORIZONTAL)
                    for (CornerSize size : PanelBlock.SIZE.getPossibleValues()) {
                        BlockState state = at(block, face, facing).setValue(PanelBlock.SIZE, size);
                        ConsoleShape shape = PanelBlock.fitShape(state, ConsoleShape.of(30, 2));
                        CornerGeometry corner = PanelBlock.corner(state, shape);
                        ConsoleOrientation orientation = ConsoleOrientation.of(state);
                        for (int x = 0; x < 16; x++)
                            for (int z = 0; z < 16; z++) {
                                float surface = corner.surfaceHeight(x + 0.5f, z + 0.5f);
                                double enters = ConsolePicker.entersBody(state, shape,
                                        orientation.apply(new Vec3((x + 0.5) / 16, 2, (z + 0.5) / 16)), orientation.rotate(new Vec3(0, -1, 0)));
                                String where = state + ", " + x + "/" + z;
                                if (Float.isNaN(surface))
                                    assertTrue(Double.isInfinite(enters), where + ": hit beside the body");
                                else
                                    assertEquals(surface, (2 - enters) * 16, 1e-3, where);
                            }
                    }
    }
}
