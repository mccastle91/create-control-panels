package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The half panel: a console body 8 px deep, so its slope rises over half the
 * distance (at 45° the back stands 8 px above the front, which may stand up
 * to 8 px), and a design area 16 px wide and 8 px down.
 */
class HalfPanelTest {

    private static final double EPS = 1e-4;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        VanillaRegistries.createLookup();
    }

    private static ConsoleShape half(float angle, float front) {
        return ConsoleShape.of(angle, front, false, ConsoleShape.HALF_DEPTH, 0f);
    }

    @Test
    void theFrontHasRoomForItsOwnDepth() {
        assertEquals(16f, half(0, 30).frontHeight(), EPS, "flat: up to the whole block");
        assertEquals(1f, half(0, 0).frontHeight(), EPS, "flat: at least a pixel");
        assertEquals(8f, half(45, 30).frontHeight(), EPS, "45 degrees: up to 8 px");
        assertEquals(16f, half(45, 8).backHeight(), EPS, "and the back is then the block's top");
        assertEquals(0f, ConsoleShape.of(45, 30).frontHeight(), EPS, "a whole console at 45 degrees has a knife edge");
        assertEquals(8f, ConsoleShape.maxFront(45, ConsoleShape.HALF_DEPTH), EPS);
    }

    @Test
    void itKeepsItsDepthThroughEveryChangeAndASave() {
        ConsoleShape shape = half(15, 2);
        assertTrue(shape.isPartial());
        assertEquals(ConsoleShape.HALF_DEPTH, shape.nextPreset().depth(), EPS, "the wrench's presets");
        assertEquals(ConsoleShape.HALF_DEPTH, shape.withReversed(true).depth(), EPS);
        assertEquals(ConsoleShape.HALF_DEPTH, shape.forFace(AttachFace.CEILING).depth(), EPS);
        CompoundTag tag = shape.save();
        assertEquals(shape, ConsoleShape.load(tag));
        // a whole console's save is as it was
        assertFalse(ConsoleShape.DEFAULT.save().contains("Depth"));
        assertEquals(ConsoleShape.DEFAULT, ConsoleShape.load(ConsoleShape.DEFAULT.save()));
    }

    @Test
    void theFaceRunsDownHalfTheBlock() {
        ConsoleShape back = half(0, 4);
        PanelFaceGeometry face = PanelFaceGeometry.model(back);
        assertEquals(0, face.point(0, 0, 0).z, EPS, "the design's top at the far edge");
        assertEquals(0.5, face.point(0, 8, 0).z, EPS, "its bottom at the block's middle");
        assertEquals(4 / 16.0, face.point(0, 8, 0).y, EPS);

        ConsoleShape front = ConsoleShape.of(0, 4, false, ConsoleShape.HALF_DEPTH, ConsoleShape.HALF_DEPTH);
        assertEquals(0.5, PanelFaceGeometry.model(front).point(0, 0, 0).z, EPS, "the other half starts at the middle");
        assertEquals(1, PanelFaceGeometry.model(front).point(0, 8, 0).z, EPS);

        // sloped at 45: 8 px of depth, 8 px of rise
        ConsoleShape steep = half(45, 8);
        PanelFaceGeometry slope = PanelFaceGeometry.model(steep);
        Vec3 top = slope.point(0, -steep.designMargin(), 0), bottom = slope.point(0, 8 + steep.designMargin(), 0);
        assertEquals(1, top.y, EPS);
        assertEquals(0.5, bottom.y, EPS);
        assertEquals(0.5, bottom.z - top.z, EPS);
    }

    @Test
    void theBodyFillsOnlyItsHalf() {
        BlockState floor = Blocks.LEVER.defaultBlockState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH);
        AABB bounds = ConsoleShapes.collision(floor, half(0, 6)).bounds();
        assertEquals(0, bounds.minZ, EPS);
        assertEquals(0.5, bounds.maxZ, EPS, "the half towards the player is empty");
        assertEquals(6 / 16.0, bounds.maxY, EPS);
        AABB sloped = ConsoleShapes.collision(floor, half(30, 2)).bounds();
        assertEquals(0.5, sloped.maxZ, EPS);
    }

    @Test
    void partsStayOnTheHalfFace() {
        PanelLayout layout = new PanelLayout();
        layout.setFaceDepth(ConsoleShape.HALF_DEPTH);
        assertTrue(layout.isHalf());
        assertEquals(7f, layout.areaMaxY(), EPS);
        ButtonElement button = PanelElements.BUTTON.create();
        assertEquals(7f - button.depth(), layout.clampY(button, 12f), EPS, "pulled up onto the face");
        assertTrue(layout.isAreaFree(1, 1, button.width(), button.depth(), null, false));
        assertFalse(layout.isAreaFree(1, 6, button.width(), button.depth(), null, false), "would run off the face");
        assertFalse(layout.isAreaFree(1, 6, 4, 4, null, true), "labels too");

        // a design drawn for a whole console fits a half panel only if every part is in its top half
        PanelLayout whole = new PanelLayout();
        PanelElement high = PanelElements.BUTTON.create();
        high.setPos(2, 2);
        whole.addElement(high);
        assertTrue(whole.fitsDepth(ConsoleShape.HALF_DEPTH));
        PanelElement low = PanelElements.BUTTON.create();
        low.setPos(2, 10);
        whole.addElement(low);
        assertFalse(whole.fitsDepth(ConsoleShape.HALF_DEPTH));
        assertTrue(whole.fitsDepth(ConsoleShape.BLOCK_PX));

        // a blueprint keeps the depth it was drawn for
        PanelLayout loaded = PanelLayout.load(layout.save(VanillaRegistries.createLookup()), VanillaRegistries.createLookup());
        assertTrue(loaded.isHalf());
        assertFalse(PanelLayout.load(whole.save(VanillaRegistries.createLookup()), VanillaRegistries.createLookup()).isHalf());
    }
}
