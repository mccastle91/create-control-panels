package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.BarMeterElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Parts and paint on the two sides of a corner console: each stays on its half. */
class CornerLayoutTest {

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        registries = VanillaRegistries.createLookup();
    }

    private static CornerGeometry geometry(CornerKind kind, CornerSize size, float angle) {
        return CornerGeometry.of(kind, size, ConsoleShape.of(angle, 2f), false);
    }

    private static PanelLayout corner(CornerKind kind, CornerSize size, float angle) {
        PanelLayout layout = new PanelLayout();
        layout.setCorner(new CornerKey(kind, size), geometry(kind, size, angle));
        return layout;
    }

    private static CompoundTag add(String type, int side, float x, float y) {
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_ADD);
        tag.putString("Type", type);
        tag.putInt(PanelEditOps.KEY_SIDE, side);
        tag.putFloat("X", x);
        tag.putFloat("Y", y);
        return tag;
    }

    private static boolean apply(PanelLayout layout, CompoundTag op) {
        return PanelEditOps.applyToLayout(layout, op, registries, CostPayer.FREE);
    }

    private static PanelElement last(PanelLayout layout) {
        List<PanelElement> elements = layout.elements();
        return elements.get(elements.size() - 1);
    }

    @Test
    void aPartGoesOnEitherSideButNotAcross() {
        PanelLayout layout = corner(CornerKind.OUTER, CornerSize.FULL, 15f);
        float reach = PanelElements.BUTTON.create().reach();

        assertTrue(apply(layout, add("button", 0, 2, 12)));
        PanelElement first = last(layout);
        assertEquals(0, first.side());
        assertEquals(2f, first.x());
        assertEquals(12f, first.y());

        // straddling the crease on side 0
        assertFalse(layout.fits(0, 7, 7, 3, 3, reach));
        assertFalse(layout.isAreaFree(0, 7, 7, 3, 3, reach, null, false));
        // asked for there, the part lands somewhere that is clear, never across
        if (apply(layout, add("button", 0, 7, 7))) {
            PanelElement moved = last(layout);
            assertFalse(moved.x() == 7f && moved.y() == 7f);
            assertTrue(layout.fits(0, moved.x(), moved.y(), 3, 3, reach));
            layout.removeElement(moved.id());
        }

        // the same design spot on side 1 is its own room: no collision with side 0's button
        assertTrue(layout.isAreaFree(1, 6, 11, 3, 3, reach, null, false));
        assertTrue(layout.fits(0, 6, 11, 3, 3, reach));
        assertTrue(apply(layout, add("button", 1, 6, 11)));
        PanelElement second = last(layout);
        assertEquals(1, second.side());
        assertEquals(6f, second.x());
        assertEquals(11f, second.y());
        // and on side 0 that spot is now taken only if a side-0 part is there
        assertTrue(layout.isAreaFree(0, 6, 11, 3, 3, reach, null, false));
        assertFalse(layout.isAreaFree(1, 6, 11, 3, 3, reach, null, false));
    }

    @Test
    void aSlopeChangeThatWouldCutAPartInIsRefused() {
        PanelLayout layout = corner(CornerKind.INNER, CornerSize.FULL, 15f);
        PanelElement latch = PanelElements.LARGE_LATCHING_BUTTON.create();
        latch.setPos(6.5f, 1f);
        // the crease runs just past its corner nearest it at 15 degrees, and cuts it at 45
        assertTrue(layout.fits(0, latch.x(), latch.y(), latch.width(), latch.depth(), latch.reach()));
        assertTrue(layout.addElement(latch));
        assertFalse(layout.fitsShape(geometry(CornerKind.INNER, CornerSize.FULL, 45f)));
        assertTrue(layout.fitsShape(geometry(CornerKind.INNER, CornerSize.FULL, 15f)));
    }

    @Test
    void aResizeAcrossTheCreaseIsRefused() {
        PanelLayout layout = corner(CornerKind.OUTER, CornerSize.FULL, 15f);
        // a horizontal bar meter 6 px long from x = 1 at y = 8: the crease is at x = 8 there
        assertTrue(apply(layout, add("bar_meter", 0, 1, 8)));
        BarMeterElement bar = (BarMeterElement) last(layout);
        assertEquals(1f, bar.x());
        assertEquals(8f, bar.y());
        assertEquals(6f, bar.length());

        CompoundTag lengthen = new CompoundTag();
        lengthen.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_OPTION);
        lengthen.putUUID("Id", bar.id());
        lengthen.putString("Key", "length");
        lengthen.putFloat("Value", 8f);
        assertFalse(apply(layout, lengthen));
        assertEquals(6f, bar.length());
        assertEquals(1f, bar.x());

        // shortening is fine
        lengthen.putFloat("Value", 5f);
        assertTrue(apply(layout, lengthen));
        assertEquals(5f, bar.length());
    }

    @Test
    void aLabelWidenedAcrossTheCreaseIsRefused() {
        PanelLayout layout = corner(CornerKind.OUTER, CornerSize.FULL, 15f);
        assertTrue(apply(layout, add("label", 0, 1, 8)));
        PanelElement label = last(layout);
        float width = label.width();
        assertTrue(layout.fits(0, label.x(), label.y(), width, label.depth(), label.reach()));

        CompoundTag widen = new CompoundTag();
        widen.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_OPTION);
        widen.putUUID("Id", label.id());
        widen.putString("Key", "width");
        widen.putFloat("Value", 14f);
        assertFalse(apply(layout, widen));
        assertEquals(width, label.width());
    }

    @Test
    void sidesAndPaintSurviveASave() {
        PanelLayout layout = corner(CornerKind.INNER, CornerSize.LONG, 15f);
        PanelElement button = PanelElements.BUTTON.create();
        button.setSide(1);
        button.setPos(2f, 2f);
        assertTrue(layout.addElement(button));
        layout.paint(1).set(5, 5, DyeColor.RED);

        CompoundTag saved = layout.save(registries);
        PanelLayout loaded = PanelLayout.load(saved, registries);
        assertEquals(new CornerKey(CornerKind.INNER, CornerSize.LONG), loaded.corner());
        PanelElement back = loaded.elementById(button.id()).orElseThrow();
        assertEquals(1, back.side());
        assertEquals(DyeColor.RED, loaded.paint(1).get(5, 5));
        assertNull(loaded.paint(0).get(5, 5));
        assertTrue(loaded.paint().isEmpty());
    }

    @Test
    void oldLayoutsLoadUnchanged() {
        // a layout saved before corners: parts, a bar meter's own length, paint
        PanelLayout old = new PanelLayout();
        PanelElement button = PanelElements.BUTTON.create();
        button.setPos(2f, 3f);
        old.addElement(button);
        BarMeterElement bar = (BarMeterElement) PanelElements.BAR_METER.create();
        bar.setPos(1f, 9f);
        old.addElement(bar);
        old.paint().set(4, 4, DyeColor.BLUE);
        CompoundTag tag = old.save(registries);
        assertFalse(tag.contains("Corner"));
        assertFalse(tag.contains("Paint1"));
        ListTag list = tag.getList(PanelLayout.TAG_ELEMENTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++)
            assertFalse(list.getCompound(i).contains("Side"));

        PanelLayout loaded = PanelLayout.load(tag.copy(), registries);
        assertNull(loaded.corner());
        assertEquals(2, loaded.elementCount());
        for (PanelElement element : loaded.elements())
            assertEquals(0, element.side());
        assertNotNull(loaded.paint(0).get(4, 4));
        assertEquals(tag, loaded.save(registries));
    }

    @Test
    void paintStopsAtTheCrease() {
        for (CornerKind kind : CornerKind.values())
            for (float angle : new float[] { 0f, 15f, 45f }) {
                CornerGeometry g = geometry(kind, CornerSize.FULL, angle);
                for (int side = 0; side < CornerGeometry.SIDES; side++) {
                    float[] c = g.creaseLine(side);
                    int shown = 0, hidden = 0;
                    for (int y = 0; y < FacePaint.CELLS; y++)
                        for (int x = 0; x < FacePaint.CELLS; x++) {
                            float x0 = x * FacePaint.CELL_PX, y0 = y * FacePaint.CELL_PX, x1 = x0 + FacePaint.CELL_PX, y1 = y0 + FacePaint.CELL_PX;
                            boolean allOn = true;
                            for (float[] p : new float[][] { { x0, y0 }, { x1, y0 }, { x0, y1 }, { x1, y1 } })
                                allOn &= c[0] * p[0] + c[1] * p[1] + c[2] >= -1e-3f;
                            assertEquals(allOn, FacePaint.onSide(c, x, y),
                                    kind + " " + angle + " side " + side + " cell " + x + "," + y);
                            if (allOn)
                                shown++;
                            else
                                hidden++;
                        }
                    assertTrue(shown > 0 && hidden > 0, kind + " " + angle + " side " + side + ": the crease cuts the face");
                }
            }
        // no crease: every cell is on the face
        assertTrue(FacePaint.onSide(null, 0, 0));
        assertTrue(FacePaint.onSide(null, FacePaint.CELLS - 1, FacePaint.CELLS - 1));
    }
}
