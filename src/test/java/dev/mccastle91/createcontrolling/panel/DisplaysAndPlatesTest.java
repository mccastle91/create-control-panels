package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.LabelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.PlacardElement;
import dev.mccastle91.createcontrolling.panel.element.SegmentDisplayElement;
import dev.mccastle91.createcontrolling.panel.element.SegmentReadoutElement;
import dev.mccastle91.createcontrolling.panel.element.SevenSegment;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Segmented displays, a label's backplate and its three glows, and the placard. */
class DisplaysAndPlatesTest {

    private static final int ZERO = 63, ONE = 6, TWO = 91, FIVE = 109;

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        registries = VanillaRegistries.createLookup();
    }

    private static PanelElement reloaded(PanelElement element) {
        PanelElement copy = element.type().create();
        copy.load(element.save(registries), registries);
        return copy;
    }

    private static CompoundTag option(PanelElement element, String key) {
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_OPTION);
        op.putUUID("Id", element.id());
        op.putString("Key", key);
        return op;
    }

    @Test
    void theNewPartsFitTheFaceAndCostSomething() {
        for (PanelElementType<?> type : List.of(PanelElements.SEGMENT_DISPLAY, PanelElements.SEGMENT_READOUT,
                PanelElements.PLACARD)) {
            assertTrue(type.width() <= 14 && type.depth() <= 14, type.id());
            assertTrue(type.height() <= CabinetKind.CLEARANCE, type.id() + " fits behind a cabinet's doors");
            assertFalse(ComponentCosts.costOf(type).isEmpty(), type.id() + " costs something");
            assertEquals(type, reloaded(type.create()).type());
        }
    }

    @Test
    void sevenSegmentsShowNumbersRightAlignedWithThePointOnItsDigit() {
        assertArrayEquals(new int[] { 0, ZERO }, SevenSegment.cells("0", 2), "a leading zero stays dark");
        assertArrayEquals(new int[] { ONE, FIVE }, SevenSegment.cells("15", 2));
        assertArrayEquals(new int[] { ONE, TWO | SevenSegment.POINT, FIVE }, SevenSegment.cells("12.5", 3),
                "the point costs no digit");
        assertArrayEquals(new int[] { SevenSegment.G, SevenSegment.G }, SevenSegment.cells("12345", 2),
                "never a wrong number");
        assertArrayEquals(new int[] { 0, 0, ONE, TWO }, SevenSegment.cells("12", 4));
        assertEquals(0, SevenSegment.mask('#'), "what the segments can't draw is left dark");
        assertEquals(SevenSegment.mask('a'), SevenSegment.mask('A'));
    }

    @Test
    void aSegmentedDisplayShowsItsSignalAndKeepsItsColour() {
        SegmentDisplayElement display = PanelElements.SEGMENT_DISPLAY.create();
        assertTrue(display.isReceiver());
        assertFalse(display.invertible(), "it shows a number");
        display.receiveStrength(15);
        assertArrayEquals(new int[] { ONE, FIVE }, display.cells());
        display.setColor(DyeColor.LIME);
        assertEquals(DyeColor.LIME, ((SegmentDisplayElement) reloaded(display)).color());
    }

    @Test
    void aSegmentedReadoutIsResizedLikeAnyReadoutAndKeepsItsColour() {
        PanelLayout layout = new PanelLayout();
        SegmentReadoutElement readout = PanelElements.SEGMENT_READOUT.create();
        layout.addElement(readout);
        assertEquals(SevenSegment.rowWidth(SegmentReadoutElement.DEFAULT_DIGITS), readout.width());

        CompoundTag size = option(readout, "size");
        size.putInt("Value", SegmentReadoutElement.MAX_DIGITS + 3);
        assertTrue(PanelEditOps.applyToLayout(layout, size, registries, CostPayer.FREE));
        assertEquals(SegmentReadoutElement.MAX_DIGITS, readout.size());
        assertEquals(SegmentReadoutElement.MAX_DIGITS, readout.cells("7").length);

        CompoundTag color = option(readout, "color");
        color.putString("Value", DyeColor.CYAN.getName());
        assertTrue(PanelEditOps.applyToLayout(layout, color, registries, CostPayer.FREE));
        SegmentReadoutElement loaded = (SegmentReadoutElement) reloaded(readout);
        assertEquals(DyeColor.CYAN, loaded.color());
        assertEquals(SegmentReadoutElement.MAX_DIGITS, loaded.size());
    }

    @Test
    void aBackplateMakesALabelDeeperAndTakesAColour() {
        PanelLayout layout = new PanelLayout();
        LabelElement label = PanelElements.LABEL.create();
        layout.addElement(label);
        float bare = label.depth(), bareText = label.textWidth();

        CompoundTag plate = option(label, "backplate");
        plate.putBoolean("Value", true);
        assertTrue(PanelEditOps.applyToLayout(layout, plate, registries, CostPayer.FREE));
        assertTrue(label.hasBackplate());
        assertEquals(bare + 2 * LabelElement.PLATE_PAD, label.depth(), 1e-4f);
        assertTrue(label.textWidth() < bareText, "the border and rivets keep clear of the text");
        assertEquals(LabelElement.DEFAULT_PLATE_COLOR, label.plateColor());

        CompoundTag color = option(label, "plate_color");
        color.putString("Value", DyeColor.YELLOW.getName());
        assertTrue(PanelEditOps.applyToLayout(layout, color, registries, CostPayer.FREE));
        LabelElement loaded = (LabelElement) reloaded(label);
        assertTrue(loaded.hasBackplate());
        assertEquals(DyeColor.YELLOW, loaded.plateColor());
        assertEquals(label.depth(), loaded.depth(), 1e-4f);
    }

    @Test
    void aLabelGlowsNotAtAllAsTextOrWithItsPlate() {
        PanelLayout layout = new PanelLayout();
        LabelElement label = PanelElements.LABEL.create();
        layout.addElement(label);
        assertEquals(LabelElement.Glow.NONE, label.glow());
        assertEquals(LabelElement.Glow.TEXT, label.nextGlow());

        CompoundTag glow = option(label, "glow");
        glow.putInt("Value", LabelElement.Glow.PLATE.ordinal());
        assertTrue(PanelEditOps.applyToLayout(layout, glow, registries, CostPayer.FREE));
        assertEquals(LabelElement.Glow.TEXT, label.glow(), "no plate to glow: the text alone does");
        assertEquals(LabelElement.Glow.NONE, label.nextGlow(), "and the button skips the plate");

        label.setBackplate(true);
        assertEquals(LabelElement.Glow.PLATE, label.nextGlow());
        assertTrue(PanelEditOps.applyToLayout(layout, glow, registries, CostPayer.FREE));
        assertEquals(LabelElement.Glow.PLATE, label.glow());
        assertEquals(LabelElement.Glow.PLATE, ((LabelElement) reloaded(label)).glow());

        label.setBackplate(false);
        assertEquals(LabelElement.Glow.TEXT, label.glow(), "taking the plate away leaves the text glowing");
    }

    @Test
    void aLabelSavedBeforeTheGlowHadKindsStillGlows() {
        LabelElement label = PanelElements.LABEL.create();
        CompoundTag saved = label.save(registries);
        saved.putBoolean(LabelElement.TAG_GLOW, true);
        LabelElement loaded = PanelElements.LABEL.create();
        loaded.load(saved, registries);
        assertEquals(LabelElement.Glow.TEXT, loaded.glow());
    }

    @Test
    void aPlacardShowsTheItemSetInItsSlotAndNothingElse() {
        PanelLayout layout = new PanelLayout();
        PlacardElement placard = PanelElements.PLACARD.create();
        layout.addElement(placard);
        assertFalse(placard.isTransmitter() || placard.isReceiver());
        assertFalse(placard.takesClicks(), "clicks fall through it");

        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_FREQUENCY);
        op.putUUID("Id", placard.id());
        op.putInt("Slot", PlacardElement.ITEM_SLOT);
        op.put("Item", McCompat.saveStack(new ItemStack(Items.IRON_PICKAXE, 3), registries));
        assertTrue(PanelEditOps.applyToLayout(layout, op, registries, CostPayer.FREE));
        assertTrue(placard.item().is(Items.IRON_PICKAXE));
        assertEquals(1, placard.item().getCount(), "a copy of one");
        assertTrue(((PlacardElement) reloaded(placard)).item().is(Items.IRON_PICKAXE));

        op.remove("Item");
        assertTrue(PanelEditOps.applyToLayout(layout, op, registries, CostPayer.FREE));
        assertTrue(placard.item().isEmpty(), "an empty slot clears it");
    }

    @Test
    void aFloorGaugePointsByHeightAndMarksEveryFloor() {
        var gauge = PanelElements.FLOOR_GAUGE.create();
        int full = dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.POSITIONS;
        assertTrue(gauge.type().height() <= CabinetKind.CLEARANCE);
        assertFalse(ComponentCosts.costOf(gauge.type()).isEmpty());
        assertFalse(gauge.isReceiver() || gauge.invertible());
        assertEquals(0, dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.positionFor(64, 64, 80));
        assertEquals(full / 4, dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.positionFor(68, 64, 80));
        assertEquals(full, dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.positionFor(99, 64, 80), "never past the top");
        assertEquals(0, dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.positionFor(70, 64, 64), "one floor: no range");

        var floors = List.of(new dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark("G", 0),
                new dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark("1", full / 4),
                new dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark("2", full));
        assertTrue(gauge.show(full / 4, floors));
        assertFalse(gauge.show(full / 4, floors), "nothing new, nothing to sync");

        // a client learns of it through the runtime strength and text
        var client = PanelElements.FLOOR_GAUGE.create();
        client.applyDisplayStrength(gauge.displayStrength());
        client.applyDisplayText(gauge.displayText());
        assertEquals(full / 4, client.position());
        assertEquals(floors, client.marks());

        assertTrue(gauge.show(0, List.of()), "off the elevator the dial is bare");
        assertTrue(gauge.marks().isEmpty());
        assertEquals("", gauge.displayText());

        var tall = new java.util.ArrayList<dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark>();
        for (int i = 0; i <= 40; i++)
            tall.add(new dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark(Integer.toString(i), i * 4));
        gauge.show(0, tall);
        assertEquals(dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.MAX_MARKS, gauge.marks().size());
        assertEquals("0", gauge.marks().get(0).name());
        assertEquals("40", gauge.marks().get(gauge.marks().size() - 1).name(), "the top floor is always marked");
    }
}
