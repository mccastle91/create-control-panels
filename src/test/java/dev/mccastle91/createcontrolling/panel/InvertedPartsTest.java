package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.BarMeterElement;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.KnobElement;
import dev.mccastle91.createcontrolling.panel.element.LampElement;
import dev.mccastle91.createcontrolling.panel.element.LatchingButtonElement;
import dev.mccastle91.createcontrolling.panel.element.NeedleMeterElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.SwitchElement;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The invert option on controls and meters, the large latching button, and
 * a lamp's blink and pulse.
 */
class InvertedPartsTest {

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        registries = VanillaRegistries.createLookup();
    }

    @Test
    void onlyControlsLampsAndMetersCanBeInverted() {
        Set<PanelElementType<?>> not = Set.of(PanelElements.NIXIE, PanelElements.NIXIE_STRIP, PanelElements.DISPLAY_BOARD,
                PanelElements.LABEL, PanelElements.ACTOR_SWITCH, PanelElements.FLOOR_BUTTON, PanelElements.FLOOR_READOUT,
                PanelElements.SEGMENT_DISPLAY, PanelElements.SEGMENT_READOUT, PanelElements.PLACARD, PanelElements.FLOOR_GAUGE);
        for (PanelElementType<?> type : PanelElementType.all()) {
            if (type.id().indexOf(':') >= 0)
                continue; // another test's add-on part
            PanelElement element = type.create();
            assertEquals(!not.contains(type), element.invertible(), type.id());
            element.setInverted(true);
            assertEquals(element.invertible(), element.inverted(), type.id() + ": the option sticks only where it applies");
        }
    }

    @Test
    void anInvertedControlSendsTheOpposite() {
        SwitchElement toggle = PanelElements.TOGGLE_SWITCH.create();
        toggle.setInverted(true);
        assertEquals(15, toggle.outputStrength(), "off sends full strength");
        toggle.click(0, 0, false);
        assertTrue(toggle.isOn(), "the lever itself works as ever");
        assertEquals(15, toggle.transmittedStrength());
        assertEquals(0, toggle.outputStrength(), "on sends nothing");

        ButtonElement button = PanelElements.BUTTON.create();
        button.setInverted(true);
        assertEquals(15, button.outputStrength(), "at rest");
        button.click(0, 0, false);
        assertEquals(0, button.outputStrength(), "while pressed");

        KnobElement knob = PanelElements.KNOB.create();
        knob.setInverted(true);
        knob.setValue(4);
        assertEquals(11, knob.outputStrength());
        knob.setInverted(false);
        assertEquals(4, knob.outputStrength());
    }

    @Test
    void anInvertedMeterShowsTheOpposite() {
        NeedleMeterElement needle = PanelElements.NEEDLE_METER.create();
        BarMeterElement bar = PanelElements.BAR_METER.create();
        needle.setInverted(true);
        bar.setInverted(true);
        assertEquals(15, needle.shownStrength());
        needle.receiveStrength(5);
        bar.receiveStrength(15);
        assertEquals(10, needle.shownStrength());
        assertEquals(5, needle.displayStrength(), "the signal it reports is unchanged");
        assertEquals(0, bar.shownStrength());
    }

    @Test
    void theOptionIsSetByTheDesignerAndSaved() {
        PanelLayout layout = new PanelLayout();
        SwitchElement toggle = PanelElements.TOGGLE_SWITCH.create();
        layout.addElement(toggle);
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_OPTION);
        op.putUUID("Id", toggle.id());
        op.putString("Key", "inverted");
        op.putBoolean("Value", true);
        assertTrue(PanelEditOps.applyToLayout(layout, op, registries, CostPayer.FREE));
        assertTrue(toggle.inverted());
        PanelLayout loaded = PanelLayout.load(layout.save(registries), registries);
        assertTrue(loaded.elements().get(0).inverted());
    }

    @Test
    void theLargeLatchingButtonLatches() {
        LatchingButtonElement latch = PanelElements.LARGE_LATCHING_BUTTON.create();
        assertEquals(5f, latch.width());
        assertEquals(5f, latch.depth());
        latch.click(0, 0, false);
        assertEquals(15, latch.outputStrength());
        assertEquals(0, latch.tick() ? 1 : 0, "it stays down");
        latch.click(0, 0, false);
        assertEquals(0, latch.outputStrength());
        assertFalse(ComponentCosts.costOf(PanelElements.LARGE_LATCHING_BUTTON).isEmpty());
    }

    @Test
    void aLampBlinksAndPulsesOnceACycle() {
        LampElement lamp = PanelElements.LAMP.create();
        lamp.receiveStrength(15);
        assertEquals(15f, lamp.glow(3.5), "solid by default");

        lamp.setMode(LampElement.Mode.BLINK);
        lamp.setCycle(20);
        assertEquals(0f, lamp.glow(0));
        assertEquals(0f, lamp.glow(9.9));
        assertEquals(15f, lamp.glow(10));
        assertEquals(15f, lamp.glow(19.9));
        assertEquals(0f, lamp.glow(20), "and round again");

        lamp.setMode(LampElement.Mode.PULSE);
        assertEquals(0f, lamp.glow(0), 1e-4);
        assertEquals(7.5f, lamp.glow(5), 1e-4);
        assertEquals(15f, lamp.glow(10), 1e-4);
        assertEquals(7.5f, lamp.glow(15), 1e-4);

        lamp.receiveStrength(0);
        assertEquals(0f, lamp.glow(10), "an unlit lamp does neither");
        lamp.setInverted(true);
        assertEquals(15f, lamp.glow(10), 1e-4, "an inverted one pulses while it has no signal");

        lamp.setCycle(1);
        assertEquals(LampElement.MIN_CYCLE, lamp.cycle());
        lamp.setCycle(1000);
        assertEquals(LampElement.MAX_CYCLE, lamp.cycle());
        lamp.setCycle(31);
        assertEquals(32, lamp.cycle(), "tenths of a second");
    }

    @Test
    void aLampsModeIsSetByTheDesignerAndSaved() {
        PanelLayout layout = new PanelLayout();
        LampElement lamp = PanelElements.LARGE_LAMP.create();
        layout.addElement(lamp);
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_OPTION);
        op.putUUID("Id", lamp.id());
        op.putString("Key", "lamp_mode");
        op.putString("Value", "blink");
        assertTrue(PanelEditOps.applyToLayout(layout, op, registries, CostPayer.FREE));
        op.putString("Key", "lamp_cycle");
        op.putInt("Value", 8);
        assertTrue(PanelEditOps.applyToLayout(layout, op, registries, CostPayer.FREE));
        LampElement loaded = (LampElement) PanelLayout.load(layout.save(registries), registries).elements().get(0);
        assertEquals(LampElement.Mode.BLINK, loaded.mode());
        assertEquals(8, loaded.cycle());
    }

    @Test
    void aComponentsNameIsTidiedSavedAndOnlyForLinkableParts() {
        PanelLayout layout = new PanelLayout();
        SwitchElement toggle = PanelElements.TOGGLE_SWITCH.create();
        layout.addElement(toggle);
        assertEquals("", toggle.name());
        assertTrue(toggle.setName("  Main " + (char) 0xA7 + "cPump" + (char) 10 + " "));
        assertEquals("Main Pump", toggle.name());
        assertFalse(toggle.setName("Main Pump"), "the same name again changes nothing");
        toggle.setName("x".repeat(100));
        assertEquals(PanelElement.MAX_NAME_LENGTH, toggle.name().length());
        toggle.setName("Pump");
        PanelLayout loaded = PanelLayout.load(layout.save(registries), registries);
        assertEquals("Pump", loaded.elements().get(0).name());

        PanelElement label = PanelElements.LABEL.create();
        assertFalse(label.nameable());
        assertFalse(label.setName("Sign"));
        assertEquals("", label.name());
    }
}
