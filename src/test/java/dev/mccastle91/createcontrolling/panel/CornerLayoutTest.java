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
    void droppingTheCornerKeyDropsTheSecondSide() {
        PanelLayout layout = corner(CornerKind.OUTER, CornerSize.FULL, 15f);
        assertTrue(apply(layout, add("button", 0, 2, 12)));
        assertTrue(apply(layout, add("button", 1, 6, 11)));
        layout.paint(1).set(3, 3, DyeColor.RED);
        layout.setCorner(null, null);
        assertEquals(1, layout.elementCount(), "a side-1 part was kept on a layout with no second side");
        assertEquals(0, layout.elements().get(0).side());
        assertTrue(layout.paint(1) == layout.paint() || layout.paint(1).isEmpty(), "side 1's paint was kept");
        // a corner key given again later brings no old second side back
        layout.setCorner(new CornerKey(CornerKind.OUTER, CornerSize.FULL), geometry(CornerKind.OUTER, CornerSize.FULL, 15f));
        assertTrue(layout.paint(1).isEmpty(), "side 1's paint came back");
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

    private static boolean fitsAt(PanelLayout layout, CornerKind kind, CornerSize size, boolean ceiling, float angle) {
        return layout.fitsShape(CornerGeometry.of(kind, size, ConsoleShape.of(angle, 2f, ceiling), ceiling));
    }

    @Test
    void theSliderStopsWhereAPartWouldCutIn() {
        for (boolean ceiling : new boolean[] { false, true }) {
            String what = ceiling ? "ceiling" : "floor";
            ConsoleShape from = ConsoleShape.of(15f, 2f, ceiling);
            PanelLayout layout = new PanelLayout();
            layout.setCorner(new CornerKey(CornerKind.INNER, CornerSize.FULL),
                    CornerGeometry.of(CornerKind.INNER, CornerSize.FULL, from, ceiling));
            // a tall part near the crease (on a floor where aSlopeChangeThatWouldCutAPartInIsRefused has it;
            // a ceiling's crease lies elsewhere in the design, so there the first spot that fits at 15 and not at 45)
            PanelElement latch = PanelElements.LARGE_LATCHING_BUTTON.create();
            latch.setPos(6.5f, 1f);
            assertTrue(layout.addElement(latch));
            for (float y = 1f; ceiling && y < 11f; y += 0.5f)
                for (float x = 1f; x < 11f; x += 0.5f) {
                    latch.setPos(x, y);
                    if (fitsAt(layout, CornerKind.INNER, CornerSize.FULL, ceiling, 15f)
                            && !fitsAt(layout, CornerKind.INNER, CornerSize.FULL, ceiling, 45f)) {
                        y = 11f;
                        break;
                    }
                }
            assertTrue(fitsAt(layout, CornerKind.INNER, CornerSize.FULL, ceiling, 15f), what);

            // the real limit, found in fine steps without limitAngle
            float edge = 15f;
            while (edge + 0.01f <= ConsoleShape.MAX_ANGLE && fitsAt(layout, CornerKind.INNER, CornerSize.FULL, ceiling, edge + 0.01f))
                edge += 0.01f;
            assertTrue(edge < ConsoleShape.MAX_ANGLE - 1f, what + ": the part cuts in before 45");

            float limit = PanelLayout.limitAngle(layout, CornerKind.INNER, CornerSize.FULL, ceiling, from, 45f);
            assertTrue(limit <= edge + 1e-3f && limit >= edge - 0.5f - 1e-3f, what + ": stopped at " + limit + ", limit " + edge);
            assertTrue(fitsAt(layout, CornerKind.INNER, CornerSize.FULL, ceiling, limit), what);
            assertFalse(fitsAt(layout, CornerKind.INNER, CornerSize.FULL, ceiling, limit + 1f), what);
            // with nothing in the way the wanted angle itself, and never past the range
            assertEquals(3.3f, PanelLayout.limitAngle(layout, CornerKind.INNER, CornerSize.FULL, ceiling, from, 3.3f), 1e-6f, what);
            assertEquals(0f, PanelLayout.limitAngle(layout, CornerKind.INNER, CornerSize.FULL, ceiling, from, -5f), 1e-6f, what);
            // the front moves both halves together, so nothing stops it inside its own range
            assertEquals(6f, PanelLayout.limitFront(layout, CornerKind.INNER, CornerSize.FULL, ceiling, from, 6f), 1e-6f, what);
            assertEquals(ConsoleShape.maxFront(15f), PanelLayout.limitFront(layout, CornerKind.INNER, CornerSize.FULL, ceiling, from, 16f),
                    1e-4f, what);
        }
    }

    @Test
    void aLayoutThatDoesNotFitStaysWhereItIs() {
        ConsoleShape from = ConsoleShape.of(15f, 2f);
        PanelLayout layout = corner(CornerKind.OUTER, CornerSize.FULL, 15f);
        // put straight across the crease (no edit op would)
        PanelElement button = PanelElements.BUTTON.create();
        button.setPos(7f, 7f);
        assertTrue(layout.addElement(button));
        assertFalse(layout.fitsShape(geometry(CornerKind.OUTER, CornerSize.FULL, 15f)));
        assertEquals(15f, PanelLayout.limitAngle(layout, CornerKind.OUTER, CornerSize.FULL, false, from, 30f), 1e-6f);
        assertEquals(2f, PanelLayout.limitFront(layout, CornerKind.OUTER, CornerSize.FULL, false, from, 6f), 1e-6f);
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

    /** Area of a polygon, px squared (shoelace). */
    private static double area(float[][] poly) {
        double a = 0;
        for (int i = 0; i < poly.length; i++) {
            float[] p = poly[i], q = poly[(i + 1) % poly.length];
            a += p[0] * q[1] - q[0] * p[1];
        }
        return Math.abs(a) / 2;
    }

    /** The share of a rectangle on the crease's side, by sampling a fine grid: independent of the clipping code. */
    private static double sampledArea(float[] c, float x0, float y0, float x1, float y1) {
        int n = 128;
        double on = 0;
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                double px = x0 + (i + 0.5) * (x1 - x0) / n, py = y0 + (j + 0.5) * (y1 - y0) / n;
                double value = c[0] * px + c[1] * py + c[2];
                // a sample on the crease (a crease through the cells' corners) is half on each side
                on += Math.abs(value) < 1e-6 ? 0.5 : value > 0 ? 1 : 0;
            }
        return on / (n * n) * (x1 - x0) * (y1 - y0);
    }

    @Test
    void paintIsClippedAtTheCrease() {
        float cell = FacePaint.CELL_PX;
        for (CornerKind kind : CornerKind.values())
            for (CornerSize size : new CornerSize[] { CornerSize.FULL, CornerSize.LONG })
                for (float angle : new float[] { 0f, 15f, 45f }) {
                    CornerGeometry g = geometry(kind, size, angle);
                    for (int side = 0; side < CornerGeometry.SIDES; side++) {
                        String what = kind + " " + size + " " + angle + " side " + side;
                        float[] c = g.creaseLine(side);
                        int cut = 0, out = 0;
                        double drawn = 0, wanted = 0;
                        for (int y = 0; y < FacePaint.CELLS; y++)
                            for (int x = 0; x < FacePaint.CELLS; x++) {
                                float x0 = x * cell, y0 = y * cell;
                                double expected = sampledArea(c, x0, y0, x0 + cell, y0 + cell);
                                wanted += expected;
                                FacePaint.Cut state = FacePaint.cut(c, x, y);
                                if (state == FacePaint.Cut.OUT) {
                                    out++;
                                    assertEquals(0, expected, cell * cell / 32, what + ": out cell " + x + "," + y + " has area on the side");
                                    continue;
                                }
                                if (state == FacePaint.Cut.CUT)
                                    cut++;
                                float[][] piece = FacePaint.clip(c, x0, y0, x0 + cell, y0 + cell);
                                for (float[] p : piece) {
                                    assertTrue(c[0] * p[0] + c[1] * p[1] + c[2] >= -1e-3f, what + ": a piece goes past the crease");
                                    assertTrue(p[0] >= x0 - 1e-4f && p[0] <= x0 + cell + 1e-4f && p[1] >= y0 - 1e-4f && p[1] <= y0 + cell + 1e-4f,
                                            what + ": a piece leaves its cell");
                                }
                                double a = area(piece);
                                drawn += a;
                                assertEquals(expected, a, cell * cell / 32, what + ": cell " + x + "," + y + " drawn area");
                                if (state == FacePaint.Cut.IN)
                                    assertEquals(cell * cell, a, 1e-5, what + ": a whole cell drawn short");
                            }
                        assertTrue(cut > 0 && out > 0, what + ": the crease cuts the face");
                        assertEquals(wanted, drawn, 0.1, what + ": the pieces cover the side's half of the face");
                        // a run of cells clipped at once is the same as its cells clipped one by one
                        for (int y = 0; y < FacePaint.CELLS; y++) {
                            double cells = 0;
                            for (int x = 0; x < FacePaint.CELLS; x++)
                                if (FacePaint.cut(c, x, y) != FacePaint.Cut.OUT)
                                    cells += area(FacePaint.clip(c, x * cell, y * cell, (x + 1) * cell, (y + 1) * cell));
                            float[][] run = FacePaint.clip(c, 0, y * cell, 16, (y + 1) * cell);
                            assertEquals(cells, run.length == 0 ? 0 : area(run), 1e-4, what + ": row " + y + " as one run");
                        }
                    }
                }
        // no crease: every cell is whole
        assertEquals(FacePaint.Cut.IN, FacePaint.cut(null, 0, 0));
        assertEquals(4, FacePaint.clip(null, 0, 0, 1, 1).length);
    }
}
