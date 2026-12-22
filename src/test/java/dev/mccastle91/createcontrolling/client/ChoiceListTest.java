package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.api.PartOption;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChoiceListTest {

    private static PartOption option(int count, int current) {
        List<Component> choices = new ArrayList<>();
        for (int i = 0; i < count; i++)
            choices.add(Component.literal("Choice " + i));
        return PartOption.choice("c", Component.literal("Choice"), choices, current);
    }

    @Test
    void opensBelowOrAboveItsButton() {
        assertEquals(114, ChoiceList.topFor(100, 114, 50, 200));
        assertEquals(50, ChoiceList.topFor(100, 114, 50, 150));
        assertEquals(20, ChoiceList.topFor(40, 54, 100, 120), "no room either way: as low as the screen lets it");
    }

    @Test
    void longListsOpenAtTheirCurrentChoiceAndScroll() {
        ChoiceList list = new ChoiceList();
        list.open(option(32, 20), 0, 0, 14, 100, 400);
        assertEquals(16, list.choiceAt(10, 14 + 3));
        assertEquals(20, list.choiceAt(10, 14 + 3 + 4 * ChoiceList.ROW));
        for (int i = 0; i < 40; i++)
            list.scroll(-1);
        assertEquals(31, list.choiceAt(10, 14 + 3 + 7 * ChoiceList.ROW));
        assertEquals(-1, list.choiceAt(10, 14 + 3 + 8 * ChoiceList.ROW));
        assertEquals(-1, list.choiceAt(95, 14 + 3), "the scrollbar is no choice");
    }

    @Test
    void closesWhenItsOptionIsGone() {
        ChoiceList list = new ChoiceList();
        list.open(option(3, 0), 0, 0, 14, 100, 400);
        list.sync(List.of(option(3, 1)));
        assertTrue(list.isOpen());
        list.sync(List.of());
        assertFalse(list.isOpen());
    }
}
