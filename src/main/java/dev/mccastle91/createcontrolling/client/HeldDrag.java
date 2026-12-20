package dev.mccastle91.createcontrolling.client;

//? if neoforge {
import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
//?}

/**
 * A hold-and-drag with no screen open (NeoForge only): the camera is held
 * still by turning the mouse's sensitivity down to nothing for as long as the
 * use key is held, and the mouse is read directly. Blocks that let go of the
 * player whenever a screen opens, such as Simulated's Linked Typewriter
 * (Create Aeronautics), stay in use while a knob or slider is dragged.
 *
 * Forge 1.20.1 has no event to hold the camera still, so there every drag
 * still goes through {@link AnalogDragScreen}, as does the dial window.
 */
public final class HeldDrag {

    private HeldDrag() {
    }

    //? if neoforge {
    // mouse sensitivity at which vanilla's turn factor, (s * 0.6F + 0.2F) cubed, comes to nothing
    private static final double NO_TURN = -(double) 0.2F / (double) 0.6F;

    private static AnalogDragger drag;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, HeldDrag::onUseKey);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, HeldDrag::onScroll);
        NeoForge.EVENT_BUS.addListener(HeldDrag::onTurn);
        NeoForge.EVENT_BUS.addListener(HeldDrag::onFrame);
        NeoForge.EVENT_BUS.addListener(HeldDrag::onTick);
        NeoForge.EVENT_BUS.addListener(HeldDrag::onGui);
    }

    public static boolean active() {
        return drag != null;
    }

    public static void start(AnalogDragScreen.Target target, AnalogElement element) {
        drag = new AnalogDragger(target, element);
    }

    // the use key repeats while held: none of it reaches the world, or another drag, while this one runs
    private static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (drag == null || !event.isUseItem())
            return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    // the wheel steps the part instead of the hotbar
    private static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (drag == null)
            return;
        drag.scroll(event.getScrollDeltaY());
        event.setCanceled(true);
    }

    private static void onTurn(CalculatePlayerTurnEvent event) {
        if (drag == null)
            return;
        event.setMouseSensitivity(NO_TURN);
        event.setCinematicCameraEnabled(false);
    }

    private static void onFrame(RenderFrameEvent.Pre event) {
        if (drag == null)
            return;
        Minecraft mc = Minecraft.getInstance();
        drag.trackMouse(mc.mouseHandler.xpos(), mc.mouseHandler.ypos());
    }

    private static void onTick(ClientTickEvent.Post event) {
        if (drag == null)
            return;
        Minecraft mc = Minecraft.getInstance();
        // a screen opened on top (inventory, chat, pause) ends the drag where it stands
        if (mc.player == null || mc.level == null || mc.screen != null) {
            drag = null;
            return;
        }
        if (drag.tick(mc.options.keyUse.isDown()))
            drag = null;
    }

    // the value under the crosshair once it has moved, as the screen drew it
    private static void onGui(RenderGuiEvent.Post event) {
        if (drag == null || !drag.changed())
            return;
        Minecraft mc = Minecraft.getInstance();
        var graphics = event.getGuiGraphics();
        graphics.drawCenteredString(mc.font, Integer.toString(drag.value()),
                graphics.guiWidth() / 2, graphics.guiHeight() / 2 + 10, StyleColor.TEXT.argb());
    }
    //?}
}
