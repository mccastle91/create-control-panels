package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import dev.mccastle91.createcontrolling.panel.element.BeaconElement;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.EmergencyStopElement;
import dev.mccastle91.createcontrolling.panel.element.KnobElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.StartStopElement;
import dev.mccastle91.createcontrolling.panel.element.SwitchElement;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The controls added in 2026-12: selectors, the start-stop pair, the emergency stop, the beacon and the rest. */
class MoreControlsTest {

    private static HolderLookup.Provider registries;

    private static final List<PanelElementType<?>> ADDED = List.of(PanelElements.SELECTOR_SWITCH,
            PanelElements.ROCKER_SWITCH, PanelElements.KNIFE_SWITCH, PanelElements.PULL_HANDLE,
            PanelElements.EMERGENCY_STOP, PanelElements.START_STOP, PanelElements.MOMENTARY_TOGGLE,
            PanelElements.ROTARY_SELECTOR, PanelElements.HANDWHEEL, PanelElements.THUMBWHEEL,
            PanelElements.T_LEVER, PanelElements.BAR_LEVER, PanelElements.T_SLIDER, PanelElements.BAR_SLIDER,
            PanelElements.BEACON, PanelElements.T_SWITCH, PanelElements.BAR_SWITCH, PanelElements.PISTOL_GRIP);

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

    @Test
    void everyNewPartFitsTheFaceHasACostAndComesBackAsItself() {
        for (PanelElementType<?> type : ADDED) {
            assertTrue(type.width() <= 14 && type.depth() <= 14, type.id() + " fits inside the frame");
            assertTrue(type.height() <= CabinetKind.CLEARANCE, type.id() + " fits behind a cabinet's doors");
            assertFalse(ComponentCosts.costOf(type).isEmpty(), type.id() + " costs something");
            PanelElement element = type.create();
            assertEquals(type, reloaded(element).type(), type.id());
            assertEquals(element.inverted(), reloaded(element).inverted(), type.id() + " keeps its invert setting");
        }
    }

    @Test
    void theSwitchBodiesSwitchAndKeepTheirOwnDefaultColour() {
        for (PanelElementType<? extends SwitchElement> type : List.of(PanelElements.SELECTOR_SWITCH,
                PanelElements.ROCKER_SWITCH, PanelElements.KNIFE_SWITCH, PanelElements.PULL_HANDLE, PanelElements.T_SWITCH,
                PanelElements.BAR_SWITCH, PanelElements.PISTOL_GRIP)) {
            SwitchElement part = type.create();
            assertEquals(0, part.outputStrength(), type.id());
            assertTrue(part.click(1, 1, false), type.id());
            assertEquals(15, part.outputStrength(), type.id());
            assertTrue(reloaded(part).transmittedStrength() == 15, type.id() + " stays on over a save");
        }
        SwitchElement selector = PanelElements.SELECTOR_SWITCH.create();
        assertEquals(DyeColor.BLACK, selector.color());
        selector.setColor(DyeColor.BLUE);
        assertEquals(DyeColor.BLUE, ((SwitchElement) reloaded(selector)).color());
        selector.setColor(null);
        assertEquals(DyeColor.BLACK, selector.color(), "no colour falls back to the part's own");
        assertEquals(DyeColor.BLACK, PanelElements.PISTOL_GRIP.create().color());
        assertEquals(DyeColor.RED, PanelElements.TOGGLE_SWITCH.create().color(), "the toggle switch keeps its red");
    }

    @Test
    void aKnifeSwitchCanBeMountedEitherWayUp() {
        var knife = PanelElements.KNIFE_SWITCH.create();
        assertFalse(knife.handleDown(), "it starts with its handle at the top");
        assertEquals(1, knife.options().size());
        assertTrue(knife.setOption(knife.options().get(0).key(), knife.options().get(0).next(true)));
        assertTrue(knife.handleDown());
        assertEquals(1, knife.options().get(0).value());
        assertTrue(knife.click(1, 1, false));
        var copy = (dev.mccastle91.createcontrolling.panel.element.KnifeSwitchElement) reloaded(knife);
        assertTrue(copy.handleDown() && copy.isOn(), "which way up and whether it is on are both kept");
        assertFalse(knife.setOption("something_else", 1));
    }

    @Test
    void startLatchesOnAndStopReleases() {
        StartStopElement pair = PanelElements.START_STOP.create();
        assertEquals(2, pair.pickBoxes().length);
        assertFalse(pair.click(StartStopElement.ZONE_STOP, 1, 4, false), "stop with nothing running does nothing");
        assertTrue(pair.click(StartStopElement.ZONE_START, 1, 1, false));
        assertEquals(15, pair.outputStrength());
        assertFalse(pair.click(StartStopElement.ZONE_START, 1, 1, false), "start again changes nothing");
        assertEquals(15, pair.outputStrength());
        assertTrue(pair.click(StartStopElement.ZONE_STOP, 1, 4, false));
        assertEquals(0, pair.outputStrength());
        // with no zone the click goes by where it landed
        assertTrue(pair.click(1, 1, false));
        assertTrue(pair.isOn());
        assertTrue(pair.click(1, 4, false));
        assertFalse(pair.isOn());
    }

    @Test
    void anEmergencyStopSendsUntilItIsHit() {
        EmergencyStopElement stop = PanelElements.EMERGENCY_STOP.create();
        assertTrue(stop.inverted(), "it starts out inverted");
        assertEquals(15, stop.outputStrength(), "up, it sends");
        assertTrue(stop.click(1, 1, false));
        assertEquals(0, stop.outputStrength(), "hit, it drops");
        assertEquals(0, reloaded(stop).outputStrength(), "and stays down over a save");
        stop.setInverted(false);
        assertFalse(reloaded(stop).inverted(), "turned round in the designer, it stays turned round");
        assertEquals(15, stop.outputStrength());
    }

    @Test
    void aMomentaryToggleIsAButton() {
        ButtonElement spring = PanelElements.MOMENTARY_TOGGLE.create();
        spring.setPulseTicks(2);
        assertTrue(spring.click(1, 1, false));
        assertEquals(15, spring.outputStrength());
        spring.tick();
        spring.tick();
        assertEquals(0, spring.outputStrength(), "it springs back");
    }

    @Test
    void theRotarySwitchIsAKnob() {
        KnobElement rotary = PanelElements.ROTARY_SELECTOR.create();
        assertEquals(KnobElement.angleFor(4), rotary.angle(4), 1e-4);
        assertEquals(3, rotary.ticks().length);
        assertTrue(rotary.setMax(9));
        assertEquals(1, rotary.stops().length, "limited, it marks where it stops like any knob");
    }

    @Test
    void theOtherAnalogControlsRunTheWholeScale() {
        for (PanelElementType<? extends AnalogElement> type : List.of(PanelElements.HANDWHEEL, PanelElements.THUMBWHEEL,
                PanelElements.ROTARY_SELECTOR, PanelElements.T_LEVER, PanelElements.BAR_LEVER, PanelElements.T_SLIDER,
                PanelElements.BAR_SLIDER)) {
            AnalogElement part = type.create();
            assertEquals(0, part.min(), type.id());
            assertEquals(15, part.max(), type.id());
            assertTrue(part.turnTo(9), type.id());
            assertEquals(9, ((AnalogElement) reloaded(part)).value(), type.id());
        }
        assertTrue(PanelElements.T_SLIDER.create().isVertical());
        assertTrue(PanelElements.BAR_SLIDER.create().dragsVertically());
        assertTrue(PanelElements.THUMBWHEEL.create().dragsVertically());
    }

    @Test
    void aBeaconTurnsOnceACycleAndNeverBlinks() {
        BeaconElement beacon = PanelElements.BEACON.create();
        assertEquals(DyeColor.ORANGE, beacon.color());
        assertFalse(beacon.hasModes());
        assertTrue(beacon.usesCycle());
        assertTrue(PanelElements.LAMP.create().hasModes());
        assertFalse(PanelElements.LAMP.create().usesCycle(), "a solid lamp has no use for a cycle");
        beacon.setCycle(40);
        assertEquals(0f, beacon.sweep(0), 1e-4);
        assertEquals(90f, beacon.sweep(10), 1e-4);
        assertEquals(90f, beacon.sweep(50), 1e-4);
        beacon.receiveStrength(15);
        assertEquals(15f, beacon.glow(3), 1e-4, "lit, it glows steadily at any time");
        assertEquals(15f, beacon.glow(23), 1e-4);
        BeaconElement copy = (BeaconElement) reloaded(beacon);
        assertEquals(40, copy.cycle());
        assertEquals(DyeColor.ORANGE, copy.color());
    }
}
