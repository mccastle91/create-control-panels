package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Face paint: half-pixel cells inside the frame, painted and rubbed out by designer ops, saved with the layout. */
class FacePaintTest {

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        registries = VanillaRegistries.createLookup();
    }

    private static CompoundTag paint(int color, int... cells) {
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_PAINT);
        op.putInt("Color", color);
        op.putIntArray("Cells", cells);
        return op;
    }

    private static int at(int x, int y) {
        return y * FacePaint.CELLS + x;
    }

    @Test
    void paintGoesOnlyInsideTheFrame() {
        PanelLayout layout = new PanelLayout();
        assertTrue(PanelEditOps.applyToLayout(layout,
                paint(DyeColor.RED.getId(), at(2, 2), at(29, 29), at(0, 5), at(30, 5)), registries, CostPayer.FREE));
        assertEquals(DyeColor.RED, layout.paint().get(2, 2));
        assertEquals(DyeColor.RED, layout.paint().get(29, 29));
        assertNull(layout.paint().get(0, 5), "the frame takes no paint");
        assertNull(layout.paint().get(30, 5));
        assertFalse(layout.isEmpty() && layout.isBlank(), "paint alone makes the face not blank");
        assertTrue(layout.isEmpty(), "but it has no parts");
    }

    @Test
    void aHalfPanelIsPaintedOnlyOnItsFace() {
        PanelLayout layout = new PanelLayout();
        layout.setFaceDepth(8);
        PanelEditOps.applyToLayout(layout, paint(DyeColor.BLUE.getId(), at(4, 13), at(4, 14)), registries, CostPayer.FREE);
        assertEquals(DyeColor.BLUE, layout.paint().get(4, 13), "7 px down is still on the face");
        assertNull(layout.paint().get(4, 14), "the frame of a half face starts at 7 px");
    }

    @Test
    void theEraserAndClearRubItOut() {
        PanelLayout layout = new PanelLayout();
        PanelEditOps.applyToLayout(layout, paint(DyeColor.LIME.getId(), at(5, 5), at(6, 5)), registries, CostPayer.FREE);
        assertTrue(PanelEditOps.applyToLayout(layout, paint(-1, at(5, 5)), registries, CostPayer.FREE));
        assertNull(layout.paint().get(5, 5));
        assertEquals(DyeColor.LIME, layout.paint().get(6, 5));
        assertFalse(PanelEditOps.applyToLayout(layout, paint(-1, at(5, 5)), registries, CostPayer.FREE), "nothing left to rub out");
        CompoundTag clear = new CompoundTag();
        clear.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_CLEAR_PAINT);
        assertTrue(PanelEditOps.applyToLayout(layout, clear, registries, CostPayer.FREE));
        assertTrue(layout.isBlank());
        assertFalse(PanelEditOps.applyToLayout(layout, paint(16, at(5, 5)), registries, CostPayer.FREE), "no 17th colour");
    }

    @Test
    void itIsSavedWithTheLayoutAndOnlyWhenThere() {
        PanelLayout layout = new PanelLayout();
        assertFalse(layout.save(registries).contains(FacePaint.TAG), "a bare face saves no paint");
        PanelEditOps.applyToLayout(layout, paint(DyeColor.WHITE.getId(), at(2, 3), at(15, 20)), registries, CostPayer.FREE);
        PanelLayout loaded = PanelLayout.load(layout.save(registries), registries);
        assertEquals(DyeColor.WHITE, loaded.paint().get(2, 3));
        assertEquals(DyeColor.WHITE, loaded.paint().get(15, 20));
        assertNull(loaded.paint().get(3, 3));
    }
}
