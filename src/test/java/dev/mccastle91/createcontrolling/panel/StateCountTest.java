package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The game keeps every state a block can have in memory, placed or not, so a
 * console block has only the properties that can ever differ on it.
 */
class StateCountTest {

    private static int states(Block block) {
        return block.getStateDefinition().getPossibleStates().size();
    }

    @Test
    void consolesKeepOnlyTheStatesTheyUse() {
        assertEquals(3072, states(CCContent.CONTROL_PANEL.get()));
        assertEquals(6144, states(CCContent.SURFACE_CABINET.get()));
        assertEquals(192, states(CCContent.OUTER_CORNER_PANEL.get()));
        assertEquals(192, states(CCContent.HALF_CONTROL_PANEL.get()));
        assertEquals(1536, states(CCContent.HALF_OUTER_CORNER_PANEL.get()));
    }
}
