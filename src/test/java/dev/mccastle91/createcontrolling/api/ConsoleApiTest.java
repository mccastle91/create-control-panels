package dev.mccastle91.createcontrolling.api;

import dev.mccastle91.createcontrolling.config.CCConfig;
import dev.mccastle91.createcontrolling.panel.ComponentCosts;
import dev.mccastle91.createcontrolling.panel.CostPayer;
import dev.mccastle91.createcontrolling.panel.FrequencyPair;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.PartSound;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.util.Mth;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A component from "another mod", taken through everything the add-on API promises on the server side. */
class ConsoleApiTest {

    /** A stand-in add-on part: a transmitter with a level it steps and a mode it toggles. */
    static class Dimmer extends PanelElement {
        static final List<Component> CURVES = List.of(Component.literal("Straight"), Component.literal("Soft"),
                Component.literal("Steep"));
        int level = 2;
        boolean fast;
        int curve;

        Dimmer(PanelElementType<Dimmer> type) {
            super(type);
        }

        @Override
        public boolean isTransmitter() {
            return true;
        }

        @Override
        public boolean isReceiver() {
            return false;
        }

        @Override
        public int transmittedStrength() {
            return level * 5;
        }

        @Override
        public List<PartOption> options() {
            return List.of(PartOption.stepper("level", Component.literal("Level: " + level), level, 0, 3, 1),
                    PartOption.toggle("fast", Component.literal("Fast"), fast),
                    PartOption.choice("curve", Component.literal("Curve"), CURVES, curve));
        }

        @Override
        public boolean setOption(String key, int value) {
            if (key.equals("level"))
                level = Mth.clamp(value, 0, 3);
            else if (key.equals("fast"))
                fast = value != 0;
            else if (key.equals("curve"))
                curve = value;
            else
                return false;
            return true;
        }

        @Override
        public void describe(Map<String, Object> out) {
            out.put("level", level);
        }

        @Override
        protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putInt("Level", level);
            tag.putBoolean("Fast", fast);
        }

        @Override
        protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
            level = tag.getInt("Level");
            fast = tag.getBoolean("Fast");
        }
    }

    static class Sign extends PanelElement {
        String caption = "";
        String picture = "";
        int size = 2;
        int heard;

        Sign(PanelElementType<Sign> type) {
            super(type);
        }

        @Override
        public float width() {
            return size;
        }

        @Override
        public boolean isTransmitter() {
            return false;
        }

        @Override
        public boolean isReceiver() {
            return true;
        }

        @Override
        public List<PartOption> options() {
            return List.of(PartOption.text("caption", Component.literal("Caption"), caption, 12),
                    PartOption.picture("picture", Component.literal("Picture"), picture, "monitor", true),
                    PartOption.stepper("size", Component.literal("Size: " + size), size, 2, 6, 1));
        }

        @Override
        public boolean setOption(String key, int value) {
            if (!key.equals("size"))
                return false;
            size = Mth.clamp(value, 2, 6);
            return true;
        }

        @Override
        public boolean setTextOption(String key, String value) {
            if (key.equals("caption") && value.length() <= 12)
                caption = value;
            else if (key.equals("picture"))
                picture = value.isEmpty() ? "" : PackMedia.clean(value, picture);
            else
                return false;
            return true;
        }

        @Override
        public PartSize footprintFor(String key, int value) {
            return key.equals("size") ? new PartSize(Mth.clamp(value, 2, 6), depth()) : null;
        }

        final FrequencyPair[] links = {FrequencyPair.EMPTY, FrequencyPair.EMPTY};

        @Override
        public int inputCount() {
            return 2;
        }

        @Override
        public FrequencyPair inputFrequency(int index) {
            return links[index];
        }

        @Override
        public void setInputFrequency(int index, FrequencyPair frequency) {
            links[index] = frequency;
        }

        @Override
        public void receiveInput(int index, int strength) {
            heard = strength;
        }

        @Override
        public boolean extraLinkSends(int index) {
            return index == 1;
        }

        @Override
        protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putString("Caption", caption);
            tag.putInt("Size", size);
        }

        @Override
        protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
            caption = tag.getString("Caption");
            size = tag.getInt("Size");
        }
    }

    private static HolderLookup.Provider registries;
    private static PanelElementType<Dimmer> dimmer;
    private static PanelElementType<Sign> sign;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        registries = VanillaRegistries.createLookup();
        dimmer = ConsoleApi.registerComponent("apitest:dimmer", Dimmer::new, 3, 2, 1);
        ConsoleApi.setCost(dimmer, "minecraft:lever", 2);
        sign = ConsoleApi.registerComponent("apitest:sign", Sign::new, 2, 2, 1);
    }

    private static Sign addSign(PanelLayout layout, float x, float y) {
        CompoundTag add = op(PanelEditOps.OP_ADD);
        add.putString("Type", sign.id());
        add.putFloat("X", x);
        add.putFloat("Y", y);
        assertTrue(PanelEditOps.applyToLayout(layout, add, registries, CostPayer.FREE));
        return (Sign) layout.elements().get(layout.elements().size() - 1);
    }

    private static CompoundTag op(String kind) {
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, kind);
        return tag;
    }

    @Test
    void idsNeedANamespaceAndStayUnique() {
        assertThrows(IllegalArgumentException.class, () -> ConsoleApi.registerComponent("dimmer", Dimmer::new, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> ConsoleApi.registerComponent(":dimmer", Dimmer::new, 1, 1, 1));
        assertThrows(IllegalStateException.class, () -> ConsoleApi.registerComponent("apitest:dimmer", Dimmer::new, 1, 1, 1));
        assertEquals("apitest.dimmer", dimmer.langId(), "translation keys take a dot for the colon");
        assertEquals("knob", PanelElements.KNOB.langId());
        assertTrue(PanelElementType.all().contains(dimmer), "it joins the palette");
    }

    @Test
    void costIsChargedLikeAnyOtherPart() {
        List<ComponentCosts.Cost> cost = ComponentCosts.costOf(dimmer);
        assertEquals(1, cost.size());
        assertEquals("minecraft:lever", cost.get(0).key());
        assertEquals(2, cost.get(0).count());

        CCConfig.componentsCostMaterials = false;
        try {
            assertTrue(ComponentCosts.costOf(dimmer).isEmpty(), "costs switched off in the config: free");
            assertTrue(ComponentCosts.costOf(PanelElements.KNOB).isEmpty());
        } finally {
            CCConfig.componentsCostMaterials = true;
        }
    }

    @Test
    void designerEditsReachThePartAndSurviveSaving() {
        PanelLayout layout = new PanelLayout();
        CompoundTag add = op(PanelEditOps.OP_ADD);
        add.putString("Type", dimmer.id());
        add.putFloat("X", 4);
        add.putFloat("Y", 4);
        assertTrue(PanelEditOps.applyToLayout(layout, add, registries, CostPayer.FREE));
        Dimmer part = (Dimmer) layout.elements().get(0);
        assertEquals(10, ConsoleApi.signal(part));

        // the designer steps the first option up, then flips the second
        PartOption level = part.options().get(0);
        assertEquals(3, level.next(true));
        assertEquals(1, level.next(false));
        CompoundTag set = op(PanelEditOps.OP_SET_OPTION);
        set.putUUID("Id", part.id());
        set.putString("Key", level.key());
        set.putInt("Value", level.next(true));
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals(3, part.level);
        assertEquals(3, part.options().get(0).next(true), "a stepper stops at its end");

        PartOption fast = part.options().get(1);
        set.putString("Key", fast.key());
        set.putInt("Value", fast.next(true));
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertTrue(part.fast);

        // a value from the wire is clamped by the part, not trusted
        set.putString("Key", "level");
        set.putInt("Value", 99);
        PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE);
        assertEquals(3, part.level);

        PanelLayout loaded = PanelLayout.load(layout.save(registries), registries);
        Dimmer again = (Dimmer) loaded.elements().get(0);
        assertEquals(3, again.level);
        assertTrue(again.fast);
        assertEquals(part.id(), again.id());

        Map<String, Object> described = new HashMap<>();
        again.describe(described);
        assertEquals(3, described.get("level"));
    }

    @Test
    void ownPartsClaimNoGenericOptions() {
        // the mod's own parts keep their built-in designer controls and edit ops
        PanelElement lamp = PanelElements.LAMP.create();
        assertTrue(lamp.options().isEmpty());
        assertFalse(lamp.setOption("inverted", 1));
    }

    @Test
    void optionKindsOfVersionThree() {
        PartOption text = PartOption.text("caption", Component.literal("Caption"), null, 12);
        assertEquals("", text.text());
        assertEquals(12, text.max(), "a text's longest length");
        assertEquals(2, text.rows(), "box and Apply button");
        assertTrue(text.takesText());
        PartOption picture = PartOption.picture("picture", Component.literal("Picture"), "a:monitor/x", "monitor", true);
        assertEquals("monitor", picture.source());
        assertTrue(picture.allowsNone());
        assertEquals(1, picture.rows());
        assertTrue(PartOption.sound("s", Component.literal("S"), "", "block.bell", false).takesText());
        assertFalse(PartOption.stepper("n", Component.literal("N"), 1, 0, 3, 1).takesText());
        PartOption old = new PartOption("k", PartOption.Kind.TOGGLE, Component.literal("K"), 1, 0, 1, 1);
        assertEquals("", old.text(), "API 1's constructor still works");

        assertEquals("minecraft:monitor/x", PackMedia.clean("monitor/x", "fallback"));
        assertEquals("fallback", PackMedia.clean("Not An Id!", "fallback"));
        assertEquals("b", PackMedia.step(List.of("a", "b", "c"), "a", true));
        assertEquals("c", PackMedia.step(List.of("a", "b", "c"), "a", false), "wraps round");
        assertEquals("Test pattern", PackMedia.displayName("x:monitor/test_pattern").getString());
    }

    @Test
    void textOptionsArriveAsText() {
        PanelLayout layout = new PanelLayout();
        Sign part = addSign(layout, 2, 2);
        CompoundTag set = op(PanelEditOps.OP_SET_OPTION);
        set.putUUID("Id", part.id());
        set.putString("Key", "caption");
        set.putString("Value", "Bridge");
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals("Bridge", part.caption);
        set.putString("Value", "far too long a caption");
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals("far too long", part.caption, "the server cuts a text to the option's length");
        set.putString("Value", "\u00a7cRed\nline");
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals("cRedline", part.caption, "no formatting codes or control characters");

        set.putString("Key", "size");
        set.putString("Value", "5");
        PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE);
        assertEquals(2, part.width(), "text only reaches an option the part lists as text");

        set.putString("Key", "picture");
        set.putString("Value", "monitor/radar");
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals("minecraft:monitor/radar", part.picture);
        set.putString("Value", "Not An Id!");
        assertFalse(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE), "a picture must be an id");
        assertEquals("minecraft:monitor/radar", part.picture);
        set.putString("Value", "");
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE), "this one may show none");
        assertEquals("", part.picture);
        assertEquals(null, PartOption.sound("s", Component.literal("S"), "", "block.bell", false).accept(""),
                "a sound that may not be none");
    }

    @Test
    void aChoiceTakesOnlyItsOwn() {
        PanelLayout layout = new PanelLayout();
        CompoundTag add = op(PanelEditOps.OP_ADD);
        add.putString("Type", dimmer.id());
        add.putFloat("X", 4);
        add.putFloat("Y", 4);
        assertTrue(PanelEditOps.applyToLayout(layout, add, registries, CostPayer.FREE));
        Dimmer part = (Dimmer) layout.elements().get(0);
        CompoundTag set = op(PanelEditOps.OP_SET_OPTION);
        set.putUUID("Id", part.id());
        set.putString("Key", "curve");
        set.putInt("Value", 2);
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals(2, part.curve);
        for (int outside : new int[]{-1, 3}) {
            set.putInt("Value", outside);
            assertFalse(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        }
        set.putString("Value", "1");
        assertFalse(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals(2, part.curve);
    }

    @Test
    void onlyKnobsAndSlidersStepBackOnALeftClick() {
        assertTrue(PanelElements.KNOB.create().stepsBackOnLeftClick());
        assertFalse(PanelElements.TOGGLE_SWITCH.create().stepsBackOnLeftClick(), "its sneaking click means nothing else");
        assertFalse(dimmer.create().stepsBackOnLeftClick(), "an add-on part asks for it");
    }

    @Test
    void worldTicksAreForTypesThatAskForThem() {
        assertFalse(dimmer.ticksInWorld());
        ConsoleApi.setTicksInWorld(sign);
        assertTrue(sign.ticksInWorld());
        assertFalse(PanelElements.KNOB.ticksInWorld(), "the mod's own parts never look at the world");
    }

    @Test
    void aResizingOptionNeedsRoom() {
        PanelLayout layout = new PanelLayout();
        Sign part = addSign(layout, 2, 2);
        Sign neighbour = addSign(layout, 6, 2);
        CompoundTag set = op(PanelEditOps.OP_SET_OPTION);
        set.putUUID("Id", part.id());
        set.putString("Key", "size");
        set.putInt("Value", 4);
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals(4, part.width());
        set.putInt("Value", 5);
        assertFalse(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE), "the neighbour is in the way");
        assertEquals(4, part.width());

        CompoundTag move = op(PanelEditOps.OP_MOVE);
        move.putUUID("Id", neighbour.id());
        move.putFloat("X", PanelElement.AREA_MAX - 2);
        move.putFloat("Y", 10);
        assertTrue(PanelEditOps.applyToLayout(layout, move, registries, CostPayer.FREE));
        set.putUUID("Id", neighbour.id());
        set.putInt("Value", 6);
        assertTrue(PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE));
        assertEquals(PanelElement.AREA_MAX - 6, neighbour.x(), 1e-4);
    }

    @Test
    void extraLinksTakeTheSlotsAfterTheOwnPair() {
        PanelLayout layout = new PanelLayout();
        Sign part = addSign(layout, 2, 2);
        CompoundTag set = op(PanelEditOps.OP_SET_FREQUENCY);
        set.putUUID("Id", part.id());
        set.putInt("Slot", 3);
        set.put("Item", McCompat.saveStack(new ItemStack(Items.FEATHER), registries));
        PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE);
        set.putInt("Slot", 4);
        set.put("Item", McCompat.saveStack(new ItemStack(Items.INK_SAC), registries));
        PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE);
        set.putInt("Slot", 0);
        set.put("Item", McCompat.saveStack(new ItemStack(Items.STICK), registries));
        PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE);
        set.putInt("Slot", 6);
        PanelEditOps.applyToLayout(layout, set, registries, CostPayer.FREE);

        assertTrue(part.links[0].first().isEmpty());
        assertTrue(part.links[0].second().is(Items.FEATHER), "slot 3: second item of extra link 0");
        assertTrue(part.links[1].first().is(Items.INK_SAC), "slot 4: first item of extra link 1");
        assertTrue(part.frequency().first().is(Items.STICK), "slots 0 and 1 stay the part's own");
        assertEquals("gui.create_controlling.link.own", part.linkName(0));
        assertEquals("gui.create_controlling.link.extra", part.linkName(1));
    }

    @Test
    void anAddOnPartCanPlayAnySound() {
        PartSound bell = PartSound.of(SoundEvents.BELL_BLOCK, 0.5f, 1.2f);
        assertEquals(SoundEvents.BELL_BLOCK, bell.event());
        assertEquals(0.5f, bell.volume());
        assertEquals(PartSound.Kind.LEVER.event(), PartSound.lever(true).event(), "the mod's own kinds are unchanged");
    }
}
