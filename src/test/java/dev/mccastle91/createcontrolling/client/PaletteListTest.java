package dev.mccastle91.createcontrolling.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.mccastle91.createcontrolling.client.PaletteList.Tile;
import dev.mccastle91.createcontrolling.client.PaletteList.Title;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import static dev.mccastle91.createcontrolling.client.PaletteGroup.ADD_ONS;
import static dev.mccastle91.createcontrolling.client.PaletteGroup.BUTTONS;
import static dev.mccastle91.createcontrolling.client.PaletteGroup.DIALS;
import static dev.mccastle91.createcontrolling.client.PaletteGroup.LEVERS;
import static dev.mccastle91.createcontrolling.client.PaletteGroup.SWITCHES;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.ANALOG_LEVER;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.BUTTON;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.FLOOR_BUTTON;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.HANDWHEEL;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.KNIFE_SWITCH;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.KNOB;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.LARGE_BUTTON;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.LATCHING_BUTTON;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.NIXIE_STRIP;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.SLIDER_H;
import static dev.mccastle91.createcontrolling.panel.element.PanelElements.TOGGLE_SWITCH;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PaletteListTest {

    private static UnaryOperator<String> english;

    @BeforeAll
    static void bootstrap() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        PanelElementType.register("listtest:part", ButtonElement::new, 3, 3, 1);
        try (Reader file = new InputStreamReader(PaletteList.class.getResourceAsStream(
                "/assets/create_controlling/lang/en_us.json"), StandardCharsets.UTF_8)) {
            JsonObject words = JsonParser.parseReader(file).getAsJsonObject();
            english = key -> words.has(key) ? words.get(key).getAsString() : key;
        }
    }

    private static PaletteList fill(String query, PanelElementType<?>... types) {
        PaletteList list = new PaletteList();
        list.fill(List.of(types), query, english);
        return list;
    }

    private static List<PanelElementType<?>> shown(PaletteList list) {
        return list.tiles().stream().<PanelElementType<?>>map(Tile::type).toList();
    }

    @Test
    void groupsStandUnderTheirTitles() {
        PaletteList list = fill("", KNOB, BUTTON, TOGGLE_SWITCH, LARGE_BUTTON, LATCHING_BUTTON);
        assertEquals(List.of(new Title(BUTTONS, 0), new Title(SWITCHES, 92), new Title(DIALS, 146)), list.titles());
        assertEquals(List.of(new Tile(BUTTON, 0, 12), new Tile(LARGE_BUTTON, 56, 12), new Tile(LATCHING_BUTTON, 0, 50),
                new Tile(TOGGLE_SWITCH, 0, 104), new Tile(KNOB, 0, 158)), list.tiles());
        assertEquals(194, list.height());
        assertEquals(0, fill("no such part", KNOB).height());
    }

    @Test
    void aPointFindsTheTileUnderIt() {
        PaletteList list = fill("", BUTTON, LARGE_BUTTON, LATCHING_BUTTON, TOGGLE_SWITCH);
        assertEquals(BUTTON, list.typeAt(0, 12));
        assertEquals(LARGE_BUTTON, list.typeAt(109, 47));
        assertEquals(TOGGLE_SWITCH, list.typeAt(10, 104));
        assertNull(list.typeAt(10, 5), "a title");
        assertNull(list.typeAt(55, 20), "between the columns");
        assertNull(list.typeAt(60, 60), "the empty place after an odd one");
        assertNull(list.typeAt(10, 95), "the next title");
    }

    @Test
    void everyPartIsListedOnceAndAddOnsComeLast() {
        PaletteList list = new PaletteList();
        list.fill(PanelElementType.all(), "", english);
        assertEquals(PanelElementType.all().size(), list.tiles().size());
        assertEquals(new HashSet<>(PanelElementType.all()), list.tiles().stream().map(Tile::type).collect(Collectors.toSet()));
        assertEquals(ADD_ONS, list.titles().get(list.titles().size() - 1).group());
    }

    @Test
    void searchKeepsOnlyTitlesWithAPart() {
        PaletteList list = fill(" KNIFE ", KNOB, KNIFE_SWITCH, BUTTON);
        assertEquals(List.of(SWITCHES), list.titles().stream().map(Title::group).toList());
        assertEquals(List.of(KNIFE_SWITCH), shown(list));
    }

    @Test
    void aWordOfATitleBringsItsGroup() {
        assertEquals(List.of(KNOB, HANDWHEEL), shown(fill("dials", KNOB, HANDWHEEL, BUTTON)));
        assertEquals(List.of(ANALOG_LEVER), shown(fill("lever", ANALOG_LEVER, SLIDER_H)));
        assertEquals(List.of(ANALOG_LEVER, SLIDER_H), shown(fill("levers", ANALOG_LEVER, SLIDER_H)));
        // French: "et" is in the title, but too short to stand for it
        PaletteList french = new PaletteList();
        french.fill(List.of(ANALOG_LEVER, SLIDER_H), "et",
                key -> key.equals(LEVERS.titleKey()) ? "Leviers et curseurs" : "x");
        assertEquals(List.of(), shown(french));
    }

    @Test
    void aFullTitleBringsItsGroup() {
        assertEquals(List.of(ANALOG_LEVER, SLIDER_H), shown(fill("Levers & Sliders", ANALOG_LEVER, SLIDER_H, KNOB)));
        assertEquals(List.of(NIXIE_STRIP), shown(fill("text displays", NIXIE_STRIP, KNOB)));
    }

    @Test
    void aTitleHalfTypedBringsItsGroupWhenNoPartMatches() {
        assertEquals(List.of(FLOOR_BUTTON), shown(fill("contraption", FLOOR_BUTTON, KNOB)));
        assertEquals(List.of(NIXIE_STRIP), shown(fill("text d", NIXIE_STRIP, KNOB)));
        assertEquals(List.of(), shown(fill("zz", NIXIE_STRIP, KNOB)));
        assertEquals(List.of(), shown(fill("& s", ANALOG_LEVER, KNOB)), "not from the middle of a title");
    }

    @Test
    void aTitleOfTwoCharactersIsFound() {
        PaletteList chinese = new PaletteList();
        chinese.fill(List.of(BUTTON, KNOB), "\u6309\u94ae", key -> key.equals(BUTTONS.titleKey()) ? "\u6309\u94ae" : "x");
        assertEquals(List.of(BUTTON), shown(chinese));
    }
}
