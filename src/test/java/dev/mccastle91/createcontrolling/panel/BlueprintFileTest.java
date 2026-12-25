package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.config.CCConfig;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.KeySwitchElement;
import dev.mccastle91.createcontrolling.panel.element.LabelElement;
import dev.mccastle91.createcontrolling.panel.element.LampElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Blueprint files: what a design keeps on its way through one, and what a bad or foreign file can't do. */
class BlueprintFileTest {

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        registries = VanillaRegistries.createLookup();
    }

    // --- Building files by hand ---------------------------------------------------

    private static byte[] gzip(CompoundTag root) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            NbtIo.write(root, out);
        }
        return bytes.toByteArray();
    }

    private static CompoundTag part(String type, float x, float y) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type);
        tag.putFloat("X", x);
        tag.putFloat("Y", y);
        return tag;
    }

    private static CompoundTag root(CompoundTag... parts) {
        ListTag elements = new ListTag();
        elements.addAll(Arrays.asList(parts));
        CompoundTag layout = new CompoundTag();
        layout.putInt("Version", PanelLayout.FORMAT_VERSION);
        layout.put("Elements", elements);
        CompoundTag root = new CompoundTag();
        root.putInt("Format", 1);
        root.put("Layout", layout);
        return root;
    }

    private static CompoundTag stack(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putByte("Count", (byte) 1);
        tag.putInt("count", 1);
        return tag;
    }

    private static BlueprintFile.Reason refusal(byte[] file) {
        return assertThrows(BlueprintFile.BadFile.class, () -> BlueprintFile.decode(file, registries)).reason();
    }

    // --- Tests --------------------------------------------------------------------

    @Test
    void aDesignComesBackAsItWasDrawn() throws Exception {
        PanelLayout layout = new PanelLayout();
        layout.setFaceDepth(8);
        layout.paint().set(5, 6, DyeColor.LIME);
        ButtonElement button = PanelElements.BUTTON.create();
        button.setPos(1, 1);
        button.setColor(DyeColor.CYAN);
        button.setName("Horn");
        layout.addElement(button);
        LabelElement label = PanelElements.LABEL.create();
        label.setText("Brakes");
        label.setPos(5, 4.5f);
        layout.addElement(label);
        LampElement lamp = PanelElements.LAMP.create();
        lamp.setPos(11, 2);
        layout.addElement(lamp);

        byte[] file = BlueprintFile.encode(layout, registries);
        BlueprintFile.Loaded loaded = BlueprintFile.decode(file, registries);

        assertEquals(3, BlueprintFile.partCount(file));
        assertEquals(0, loaded.partsLeftOut());
        assertEquals(0, loaded.itemsLeftOut());
        PanelLayout back = loaded.layout();
        assertTrue(back.isHalf());
        assertEquals(DyeColor.LIME, back.paint().get(5, 6));
        assertEquals(3, back.elementCount());
        for (int i = 0; i < 3; i++) {
            PanelElement was = layout.elements().get(i), is = back.elements().get(i);
            assertEquals(was.type(), is.type());
            assertEquals(was.x(), is.x());
            assertEquals(was.y(), is.y());
        }
        ButtonElement backButton = assertInstanceOf(ButtonElement.class, back.elements().get(0));
        assertEquals(DyeColor.CYAN, backButton.color());
        assertEquals("Horn", backButton.name());
        assertEquals("Brakes", assertInstanceOf(LabelElement.class, back.elements().get(1)).text());
    }

    @Test
    void aFileOwnsNoItemsAndNoIds() throws Exception {
        PanelLayout layout = new PanelLayout();
        ButtonElement button = PanelElements.BUTTON.create();
        button.setPaid(List.of(new ItemStack(Items.STONE_BUTTON)));
        layout.addElement(button);

        PanelElement back = BlueprintFile.decode(BlueprintFile.encode(layout, registries), registries).layout().elements().get(0);
        assertTrue(back.paid().isEmpty());
        assertNotEquals(button.id(), back.id());

        // nor does one written by hand
        CompoundTag forged = part("button", 1, 1);
        ListTag paid = new ListTag();
        paid.add(stack("minecraft:diamond_block"));
        forged.put("Paid", paid);
        forged.putUUID("Id", button.id());
        back = BlueprintFile.decode(gzip(root(forged)), registries).layout().elements().get(0);
        assertTrue(back.paid().isEmpty());
        assertNotEquals(button.id(), back.id());
    }

    @Test
    void stacksAreReadableByBothVersions() {
        ItemStack gold = new ItemStack(Items.GOLD_INGOT);
        gold.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Channel 5"));
        CompoundTag root = new CompoundTag();
        root.put("Frequency", FrequencyPair.of(gold, ItemStack.EMPTY).save(registries));

        assertEquals(0, PortableStacks.normalize(root));

        CompoundTag first = root.getCompound("Frequency").getCompound("First");
        assertEquals(stack("minecraft:gold_ingot"), first);
        assertInstanceOf(ByteTag.class, first.get("Count"));
        assertInstanceOf(IntTag.class, first.get("count"));
        assertTrue(McCompat.loadStack(first, registries).is(Items.GOLD_INGOT));
    }

    @Test
    void missingItemsAreLeftOutAndCounted() throws Exception {
        CompoundTag lamp = part("lamp", 1, 1);
        CompoundTag frequency = new CompoundTag();
        frequency.put("First", stack("nomod:thing"));
        frequency.put("Second", stack("minecraft:redstone"));
        lamp.put("Frequency", frequency);

        BlueprintFile.Loaded loaded = BlueprintFile.decode(gzip(root(lamp)), registries);
        assertEquals(1, loaded.itemsLeftOut());
        assertEquals(0, loaded.partsLeftOut());
        FrequencyPair pair = loaded.layout().elements().get(0).frequency();
        assertTrue(pair.first().isEmpty());
        assertTrue(pair.second().is(Items.REDSTONE));
    }

    /** 1.21 reads a stack with no count, or a senseless one, as one item: such a stack must not keep its data either. */
    @Test
    void aStackWithoutAProperCountKeepsNoDataEither() throws Exception {
        CompoundTag data = new CompoundTag();
        data.putString("smuggled", "x".repeat(1000));
        CompoundTag components = new CompoundTag();
        components.put("minecraft:custom_data", data);
        for (boolean textCount : new boolean[] { false, true }) {
            CompoundTag stack = new CompoundTag();
            stack.putString("id", "minecraft:stone");
            stack.put("components", components.copy());
            if (textCount)
                stack.putString("count", "x");
            CompoundTag placard = part("placard", 1, 1);
            placard.put("Item", stack);
            PanelElement back = BlueprintFile.decode(gzip(root(placard)), registries).layout().elements().get(0);
            assertEquals(stack("minecraft:stone").getString("id"), back.save(registries).getCompound("Item").getString("id"));
            assertTrue(!back.save(registries).toString().contains("smuggled"), "text count: " + textCount);
        }
    }

    /** Air is a registered item, but no stack can be made of it. */
    @Test
    void airIsLeftOutAndCounted() throws Exception {
        CompoundTag placard = part("placard", 1, 1);
        placard.put("Item", stack("minecraft:air"));
        BlueprintFile.Loaded loaded = BlueprintFile.decode(gzip(root(placard)), registries);
        assertEquals(1, loaded.itemsLeftOut());
        assertEquals(1, loaded.layout().elementCount());
    }

    /** However many parts a file lists, only so many are tried: the rest are counted unread. */
    @Test
    void aFileListingThousandsOfPartsIsNotWorkedThrough() throws Exception {
        CompoundTag[] parts = new CompoundTag[3000];
        for (int i = 0; i < parts.length; i++)
            parts[i] = part("lamp", 1, 1);
        parts[parts.length - 1] = part("lamp", 8, 8); // would fit, if it were reached
        BlueprintFile.Loaded loaded = BlueprintFile.decode(gzip(root(parts)), registries);
        assertEquals(1, loaded.layout().elementCount());
        assertEquals(2999, loaded.partsLeftOut());
    }

    @Test
    void unknownPartsAreLeftOutAndCounted() throws Exception {
        BlueprintFile.Loaded loaded = BlueprintFile.decode(gzip(root(part("nomod:dial", 1, 1), part("lamp", 8, 8))), registries);
        assertEquals(1, loaded.partsLeftOut());
        assertEquals(1, loaded.layout().elementCount());
        assertInstanceOf(LampElement.class, loaded.layout().elements().get(0));
    }

    @Test
    void partsThatDoNotFitAreLeftOut() throws Exception {
        BlueprintFile.Loaded overlapping = BlueprintFile.decode(gzip(root(part("button", 1, 1), part("button", 1, 1))), registries);
        assertEquals(1, overlapping.layout().elementCount());
        assertEquals(1, overlapping.partsLeftOut());

        CompoundTag half = root(part("lamp", 1, 12));
        half.getCompound("Layout").putFloat("FaceDepth", 8);
        BlueprintFile.Loaded tooLow = BlueprintFile.decode(gzip(half), registries);
        assertEquals(0, tooLow.layout().elementCount());
        assertEquals(1, tooLow.partsLeftOut());

        for (float x : new float[] { Float.NaN, Float.POSITIVE_INFINITY, -500 })
            for (PanelElement element : BlueprintFile.decode(gzip(root(part("lamp", x, 3))), registries).layout().elements())
                assertTrue(element.x() >= PanelElement.AREA_MIN && element.x() + element.width() <= PanelElement.AREA_MAX,
                        "x " + x + " landed at " + element.x());
    }

    @Test
    void partsOverTheLimitAreLeftOut() throws Exception {
        int was = CCConfig.maxElementsPerPanel;
        CCConfig.maxElementsPerPanel = 1;
        try {
            BlueprintFile.Loaded loaded = BlueprintFile.decode(gzip(root(part("lamp", 1, 1), part("lamp", 8, 8))), registries);
            assertEquals(1, loaded.layout().elementCount());
            assertEquals(1, loaded.partsLeftOut());
        } finally {
            CCConfig.maxElementsPerPanel = was;
        }
    }

    @Test
    void aKeySwitchGetsANewCut() throws Exception {
        PanelLayout layout = new PanelLayout();
        KeySwitchElement keyed = PanelElements.KEY_SWITCH.create();
        keyed.setCut(UUID.randomUUID());
        layout.addElement(keyed);
        CompoundTag saved = keyed.save(registries);
        saved.putBoolean(KeySwitchElement.TAG_KEY_IN, false);
        keyed.load(saved, registries);
        assertTrue(!keyed.keyIn(), "the test's switch should be without its key");

        KeySwitchElement back = assertInstanceOf(KeySwitchElement.class,
                BlueprintFile.decode(BlueprintFile.encode(layout, registries), registries).layout().elements().get(0));
        assertNull(back.cut());
        assertTrue(back.keyIn());
    }

    @Test
    void badFilesAreRefused() throws Exception {
        assertEquals(BlueprintFile.Reason.UNREADABLE, refusal(new byte[0]));
        byte[] junk = new byte[500];
        new Random(4).nextBytes(junk);
        assertEquals(BlueprintFile.Reason.UNREADABLE, refusal(junk));
        byte[] whole = gzip(root(part("lamp", 1, 1)));
        assertEquals(BlueprintFile.Reason.UNREADABLE, refusal(Arrays.copyOf(whole, whole.length / 2)));

        CompoundTag newer = root();
        newer.putInt("Format", 2);
        assertEquals(BlueprintFile.Reason.NEWER, refusal(gzip(newer)));
        CompoundTag noFormat = root();
        noFormat.remove("Format");
        assertEquals(BlueprintFile.Reason.UNREADABLE, refusal(gzip(noFormat)));
        CompoundTag noLayout = root();
        noLayout.remove("Layout");
        assertEquals(BlueprintFile.Reason.UNREADABLE, refusal(gzip(noLayout)));

        assertEquals(BlueprintFile.Reason.TOO_LARGE, refusal(new byte[BlueprintFile.MAX_FILE_BYTES + 1]));
    }

    @Test
    void aFileThatUnpacksHugeIsRefused() throws Exception {
        CompoundTag huge = root(part("lamp", 1, 1));
        huge.putByteArray("Padding", new byte[8 * 1024 * 1024]);
        byte[] file = gzip(huge);
        assertTrue(file.length < BlueprintFile.MAX_FILE_BYTES, "the test's file should be small on disk");
        assertThrows(BlueprintFile.BadFile.class, () -> BlueprintFile.decode(file, registries));
    }

    @Test
    void aCornersDesignKeepsBothSides() throws Exception {
        for (CornerKind kind : CornerKind.values())
            for (boolean ceiling : new boolean[] { false, true }) {
                CornerKey key = new CornerKey(kind, CornerSize.FULL, ceiling);
                PanelLayout layout = new PanelLayout();
                layout.setCorner(key, CornerGeometry.drawn(key));
                for (int side = 0; side < CornerGeometry.SIDES; side++) {
                    CompoundTag add = new CompoundTag();
                    add.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_ADD);
                    add.putString("Type", "button");
                    add.putInt(PanelEditOps.KEY_SIDE, side);
                    assertTrue(PanelEditOps.applyToLayout(layout, add, registries, CostPayer.FREE), key + " side " + side);
                    layout.paint(side).set(5 + side, 6, DyeColor.LIME);
                }
                BlueprintFile.Loaded loaded = BlueprintFile.decode(BlueprintFile.encode(layout, registries), registries);
                PanelLayout back = loaded.layout();
                assertEquals(0, loaded.partsLeftOut(), key.toString());
                assertEquals(key, back.corner());
                assertEquals(2, back.elementCount());
                for (int side = 0; side < CornerGeometry.SIDES; side++) {
                    assertEquals(side, back.elements().get(side).side());
                    assertEquals(layout.elements().get(side).x(), back.elements().get(side).x());
                    assertEquals(layout.elements().get(side).y(), back.elements().get(side).y());
                    assertEquals(DyeColor.LIME, back.paint(side).get(5 + side, 6));
                }
            }
    }

    @Test
    void partsOverACornersCreaseOrOnASideThatIsNotThereAreLeftOut() throws Exception {
        CornerKey key = new CornerKey(CornerKind.OUTER, CornerSize.FULL);
        PanelLayout empty = new PanelLayout();
        empty.setCorner(key, CornerGeometry.drawn(key));
        // a button in the middle of the face stands across the crease, whichever side it says it is on
        PanelElement across = PanelElements.BUTTON.create();
        across.setPos(6.5f, 6.5f);
        empty.addElement(across);
        PanelElement acrossToo = PanelElements.BUTTON.create();
        acrossToo.setSide(1);
        acrossToo.setPos(6.5f, 6.5f);
        empty.addElement(acrossToo);
        BlueprintFile.Loaded loaded = BlueprintFile.decode(BlueprintFile.encode(empty, registries), registries);
        assertEquals(2, loaded.partsLeftOut());
        assertEquals(key, loaded.layout().corner());

        // an ordinary console's file that puts a part on a second side
        PanelLayout plain = new PanelLayout();
        PanelElement lost = PanelElements.BUTTON.create();
        lost.setSide(1);
        lost.setPos(2, 2);
        plain.addElement(lost);
        assertEquals(1, BlueprintFile.decode(BlueprintFile.encode(plain, registries), registries).partsLeftOut());
    }
}
