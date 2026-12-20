package dev.mccastle91.createcontrolling.compat.ponder;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class CCPonderPlugin implements PonderPlugin {

    @Override
    public String getModId() {
        return CreateControlling.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(CCContent.CONTROL_PANEL.getId(), CCContent.COPYCAT_CONTROL_PANEL.getId(),
                        CCContent.HALF_CONTROL_PANEL.getId(), CCContent.COPYCAT_HALF_CONTROL_PANEL.getId())
                .addStoryBoard("control_panel", CCPonderScenes::building)
                .addStoryBoard("control_panel_linking", CCPonderScenes::linking)
                .addStoryBoard("control_panel_display", CCPonderScenes::display);
        helper.forComponents(CCContent.SURFACE_CABINET.getId(), CCContent.EMBEDDED_CABINET.getId(),
                        CCContent.COPYCAT_SURFACE_CABINET.getId(), CCContent.COPYCAT_EMBEDDED_CABINET.getId(),
                        CCContent.KEY.getId(), CCContent.KEY_RING.getId())
                .addStoryBoard("cabinet", CCPonderScenes::cabinet);
    }
}
