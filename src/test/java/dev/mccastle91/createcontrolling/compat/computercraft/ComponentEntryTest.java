package dev.mccastle91.createcontrolling.compat.computercraft;

import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** A component's table in {@code getComponents()}: a corner's parts say which side they are on. */
class ComponentEntryTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
    }

    private static PanelElement button(int side) {
        PanelElement button = PanelElements.BUTTON.create();
        button.setSide(side);
        button.setPos(3, 4);
        return button;
    }

    @Test
    void aCornersPartsSayTheirSideCountingFromOne() {
        assertEquals(1, ConsoleGroup.componentEntry(button(0), 0, true).get("side"));
        assertEquals(2, ConsoleGroup.componentEntry(button(1), 1, true).get("side"));
    }

    @Test
    void otherConsolesPartsHaveNoSide() {
        Map<String, Object> entry = ConsoleGroup.componentEntry(button(0), 4, false);
        assertFalse(entry.containsKey("side"));
        assertEquals(5, entry.get("index"));
        assertEquals("button", entry.get("type"));
        assertEquals(3f, entry.get("x"));
        assertEquals(4f, entry.get("y"));
    }
}
