package dev.mccastle91.createcontrolling.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaletteGroupTest {

    private static PanelElementType<ButtonElement> stray;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        stray = PanelElementType.register("grouptest:part", ButtonElement::new, 3, 3, 1);
    }

    @Test
    void everyPartOfTheModHasOneGroup() {
        for (PanelElementType<?> type : PanelElementType.all()) {
            if (type.id().contains(":"))
                continue; // an add-on's
            long groups = Arrays.stream(PaletteGroup.values()).filter(group -> group.parts().contains(type)).count();
            assertEquals(1, groups, type.id() + " belongs in one group of PaletteGroup");
        }
    }

    @Test
    void aPartWithoutAGroupIsStillShown() {
        assertEquals(PaletteGroup.ADD_ONS, PaletteGroup.of(stray));
        assertEquals(PaletteGroup.BUTTONS, PaletteGroup.of(PanelElements.EMERGENCY_STOP));
        assertEquals(PaletteGroup.SWITCHES, PaletteGroup.of(PanelElements.MOMENTARY_TOGGLE));
        assertEquals(PaletteGroup.DIALS, PaletteGroup.of(PanelElements.ROTARY_SELECTOR));
    }

    @Test
    void everyTitleIsTranslated() throws IOException {
        for (String language : new String[] { "en_us", "fr_fr" })
            try (Reader file = new InputStreamReader(PaletteGroup.class.getResourceAsStream(
                    "/assets/create_controlling/lang/" + language + ".json"), StandardCharsets.UTF_8)) {
                JsonObject words = JsonParser.parseReader(file).getAsJsonObject();
                for (PaletteGroup group : PaletteGroup.values())
                    assertTrue(words.has(group.titleKey()), language + " has no " + group.titleKey());
            }
    }
}
