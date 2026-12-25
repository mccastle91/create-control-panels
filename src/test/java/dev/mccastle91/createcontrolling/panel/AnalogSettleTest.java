package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.KnobElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A control worked by hand sends as Create's Analog Lever does: once, 15
 * ticks after it was last moved.
 */
class AnalogSettleTest {

    /** Create's own delay (AnalogLeverBlockEntity.changeState). */
    private static final int DELAY = 15;

    private static void rest(KnobElement knob, int ticks) {
        for (int i = 0; i < ticks; i++)
            assertFalse(knob.tick(), "nothing to send yet, tick " + i);
    }

    @Test
    void sendsOnceTheHandRests() {
        KnobElement knob = PanelElements.KNOB.create();
        assertTrue(knob.turnTo(9));
        assertEquals(9, knob.value(), "the handle moves at once");
        assertEquals(0, knob.outputStrength());
        rest(knob, DELAY - 1);
        assertEquals(0, knob.outputStrength());
        assertTrue(knob.tick());
        assertEquals(9, knob.outputStrength());
        rest(knob, 2 * DELAY);
    }

    @Test
    void everyMoveStartsTheWaitAgain() {
        KnobElement knob = PanelElements.KNOB.create();
        for (int value = 1; value <= 15; value++) {
            assertTrue(knob.turnTo(value));
            rest(knob, DELAY - 1);
            assertEquals(0, knob.outputStrength());
        }
        assertTrue(knob.tick());
        assertEquals(15, knob.outputStrength());
    }

    @Test
    void movedBackBeforeItSentItSendsNothing() {
        KnobElement knob = PanelElements.KNOB.create();
        knob.turnTo(3);
        knob.turnTo(0);
        rest(knob, 2 * DELAY);
        assertEquals(0, knob.outputStrength());
    }

    @Test
    void anInvertedControlWaitsToo() {
        KnobElement knob = PanelElements.KNOB.create();
        knob.setInverted(true);
        knob.turnTo(4);
        assertEquals(15, knob.outputStrength());
        rest(knob, DELAY - 1);
        assertTrue(knob.tick());
        assertEquals(11, knob.outputStrength());
    }

    @Test
    void aLimitThatCarriesTheHandleWaitsToo() {
        KnobElement knob = PanelElements.KNOB.create();
        knob.setValue(12);
        assertTrue(knob.setMax(8));
        assertEquals(8, knob.value());
        assertEquals(12, knob.outputStrength());
        rest(knob, DELAY - 1);
        assertTrue(knob.tick());
        assertEquals(8, knob.outputStrength());
    }

    @Test
    void aComputerIsNotHeldUp() {
        KnobElement knob = PanelElements.KNOB.create();
        assertTrue(knob.operate(6));
        assertEquals(6, knob.outputStrength());

        knob.turnTo(10);
        assertTrue(knob.operate(10), "already there by hand, but not sent yet");
        assertEquals(10, knob.outputStrength());
        rest(knob, 2 * DELAY);
    }
}
