package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a console item carries, read from the block entity data it was given when it dropped. */
class ConsoleItemContentsTest {

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        registries = VanillaRegistries.createLookup();
    }

    /** The data a freshly placed console saves to its item: an empty layout, the default shape and casing. */
    private static CompoundTag fresh() {
        CompoundTag data = new CompoundTag();
        data.put(PanelBlockEntity.TAG_LAYOUT, new PanelLayout().save(registries));
        data.put(PanelBlockEntity.TAG_SHAPE, ConsoleShape.DEFAULT.save());
        data.putString(PanelBlockEntity.TAG_CASING, ConsoleCasing.DEFAULT.id());
        return data;
    }

    @Test
    void aFreshItemIsBlank() {
        ConsoleItemContents contents = ConsoleItemContents.of(new ItemStack(Items.STONE), registries);
        assertTrue(contents.blank());
        assertEquals(0, contents.parts());
        assertNull(contents.corner());
        assertTrue(ConsoleItemContents.of(fresh()).blank());
    }

    @Test
    void anItemWithAPartIsNotBlank() {
        PanelLayout layout = new PanelLayout();
        PanelElement button = PanelElements.BUTTON.create();
        button.setPos(4, 4);
        assertTrue(layout.addElement(button));
        CompoundTag data = fresh();
        data.put(PanelBlockEntity.TAG_LAYOUT, layout.save(registries));
        ConsoleItemContents contents = ConsoleItemContents.of(data);
        assertFalse(contents.blank());
        assertEquals(1, contents.parts());
    }

    @Test
    void paintIsNotBlank() {
        PanelLayout layout = new PanelLayout();
        layout.paint().set(3, 3, DyeColor.RED);
        CompoundTag data = fresh();
        data.put(PanelBlockEntity.TAG_LAYOUT, layout.save(registries));
        ConsoleItemContents contents = ConsoleItemContents.of(data);
        assertTrue(contents.painted());
        assertFalse(contents.blank());
    }

    @Test
    void aBrassCasingAloneIsNotBlank() {
        CompoundTag data = fresh();
        data.putString(PanelBlockEntity.TAG_CASING, ConsoleCasing.BRASS.id());
        ConsoleItemContents contents = ConsoleItemContents.of(data);
        assertEquals(ConsoleCasing.BRASS, contents.casing());
        assertFalse(contents.blank());
    }

    @Test
    void aCopycatsOwnCasingIsBlank() {
        CompoundTag data = fresh();
        data.putString(PanelBlockEntity.TAG_CASING, ConsoleCasing.COPYCAT.id());
        assertTrue(ConsoleItemContents.of(data).blank());
    }

    @Test
    void aGrayPlateIsTheStandardOne() {
        CompoundTag data = fresh();
        data.putString(PanelBlockEntity.TAG_PLATE, DyeColor.GRAY.getName());
        ConsoleItemContents gray = ConsoleItemContents.of(data);
        assertNull(gray.plate());
        assertTrue(gray.blank());
        data.putString(PanelBlockEntity.TAG_PLATE, DyeColor.RED.getName());
        ConsoleItemContents red = ConsoleItemContents.of(data);
        assertEquals(DyeColor.RED, red.plate());
        assertFalse(red.blank());
    }

    @Test
    void aCopiedBlockIsNotBlank() {
        CompoundTag data = fresh();
        data.putString(PanelBlockEntity.TAG_CASING, ConsoleCasing.COPYCAT.id());
        data.put(PanelBlockEntity.TAG_MATERIAL, NbtUtils.writeBlockState(Blocks.OAK_PLANKS.defaultBlockState()));
        ConsoleItemContents contents = ConsoleItemContents.of(data);
        assertTrue(contents.copiedBlock());
        assertFalse(contents.blank());
    }

    @Test
    void shapeAndNameDoNotCount() {
        CompoundTag data = fresh();
        data.put(PanelBlockEntity.TAG_SHAPE, ConsoleShape.of(30f, 4f).save());
        data.putString(PanelBlockEntity.TAG_NAME, "Pumps");
        assertTrue(ConsoleItemContents.of(data).blank());
    }

    @Test
    void aCornersKeyAndSecondSideAreRead() {
        PanelLayout layout = new PanelLayout();
        layout.setCorner(new CornerKey(CornerKind.OUTER, CornerSize.SHORT), null);
        layout.paint(1).set(2, 2, DyeColor.BLUE);
        CompoundTag data = fresh();
        data.put(PanelBlockEntity.TAG_LAYOUT, layout.save(registries));
        ConsoleItemContents contents = ConsoleItemContents.of(data);
        assertEquals(new CornerKey(CornerKind.OUTER, CornerSize.SHORT), contents.corner());
        assertTrue(contents.painted());
        assertFalse(contents.blank());
        assertEquals(CornerSize.SHORT, contents.rememberedSize());
    }

    @Test
    void onlyPartsOrPaintMakeAHalfCornerKeepItsSize() {
        PanelLayout layout = new PanelLayout();
        layout.setCorner(new CornerKey(CornerKind.INNER, CornerSize.SHORT), null);
        CompoundTag data = fresh();
        data.put(PanelBlockEntity.TAG_LAYOUT, layout.save(registries));
        data.putString(PanelBlockEntity.TAG_CASING, ConsoleCasing.BRASS.id());
        ConsoleItemContents dressed = ConsoleItemContents.of(data);
        // not blank, but nothing on its face depends on the size
        assertFalse(dressed.blank());
        assertNull(dressed.rememberedSize());

        PanelElement button = PanelElements.BUTTON.create();
        button.setPos(1, 1);
        assertTrue(layout.addElement(button));
        data.put(PanelBlockEntity.TAG_LAYOUT, layout.save(registries));
        assertEquals(CornerSize.SHORT, ConsoleItemContents.of(data).rememberedSize());

        // a full corner has no size to remember
        PanelLayout full = new PanelLayout();
        full.setCorner(new CornerKey(CornerKind.INNER, CornerSize.FULL), null);
        assertTrue(full.addElement(PanelElements.BUTTON.create()));
        data.put(PanelBlockEntity.TAG_LAYOUT, full.save(registries));
        assertNull(ConsoleItemContents.of(data).rememberedSize());
    }

    @Test
    void aCeilingCornersKeyIsSavedAndKeptToOnlyWithPartsOrPaint() {
        PanelLayout layout = new PanelLayout();
        layout.setCorner(new CornerKey(CornerKind.OUTER, CornerSize.FULL, true), null);
        CompoundTag data = fresh();
        data.put(PanelBlockEntity.TAG_LAYOUT, layout.save(registries));
        // blank, it goes on either face
        assertNull(ConsoleItemContents.of(data).rememberedCeiling());

        PanelElement button = PanelElements.BUTTON.create();
        button.setPos(1, 1);
        assertTrue(layout.addElement(button));
        data.put(PanelBlockEntity.TAG_LAYOUT, layout.save(registries));
        ConsoleItemContents contents = ConsoleItemContents.of(data);
        assertEquals(new CornerKey(CornerKind.OUTER, CornerSize.FULL, true), contents.corner());
        assertEquals(Boolean.TRUE, contents.rememberedCeiling());

        // a floor corner saves no flag at all, as before
        PanelLayout floor = new PanelLayout();
        floor.setCorner(new CornerKey(CornerKind.OUTER, CornerSize.FULL), null);
        assertTrue(floor.addElement(PanelElements.BUTTON.create()));
        CompoundTag saved = floor.save(registries);
        assertFalse(saved.getCompound(PanelLayout.TAG_CORNER).contains("Ceiling"));
        data.put(PanelBlockEntity.TAG_LAYOUT, saved);
        assertEquals(Boolean.FALSE, ConsoleItemContents.of(data).rememberedCeiling());
    }

    /** The translation key of the first thing the tooltip's "Carries" line lists. */
    private static String firstPiece(ConsoleItemContents contents) {
        var carries = (net.minecraft.network.chat.contents.TranslatableContents)
                dev.mccastle91.createcontrolling.item.ConsoleBlockItem.lines(contents).get(0).getContents();
        var list = (net.minecraft.network.chat.Component) carries.getArgs()[0];
        return ((net.minecraft.network.chat.contents.TranslatableContents) list.getSiblings().get(0).getContents()).getKey();
    }

    @Test
    void oneComponentIsNotCountedAsParts() {
        ConsoleItemContents one = new ConsoleItemContents(1, false, ConsoleCasing.DEFAULT, null, false, null);
        ConsoleItemContents two = new ConsoleItemContents(2, false, ConsoleCasing.DEFAULT, null, false, null);
        assertEquals("tooltip.create_controlling.part", firstPiece(one));
        assertEquals("tooltip.create_controlling.parts", firstPiece(two));
    }

    @Test
    void aDesignedCornerSaysWhichFaceItIsFor() {
        ConsoleItemContents ceiling = new ConsoleItemContents(1, false, ConsoleCasing.DEFAULT, null, false,
                new CornerKey(CornerKind.INNER, CornerSize.FULL, true));
        java.util.List<String> keys = new java.util.ArrayList<>();
        for (var line : dev.mccastle91.createcontrolling.item.ConsoleBlockItem.lines(ceiling))
            keys.add(((net.minecraft.network.chat.contents.TranslatableContents) line.getContents()).getKey());
        assertTrue(keys.contains("tooltip.create_controlling.for_ceiling"), keys.toString());
    }
}
