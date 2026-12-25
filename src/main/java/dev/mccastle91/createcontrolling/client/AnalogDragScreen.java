package dev.mccastle91.createcontrolling.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.mccastle91.createcontrolling.network.CCNetwork;
import dev.mccastle91.createcontrolling.panel.ConsoleCasing;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

/**
 * Open only while the use key is held on a knob or slider, when the drag runs
 * through a screen (see {@link AnalogDrag#begin}); the drag itself is
 * {@link AnalogDragger}. Letting go closes it.
 *
 * It draws nothing but the value under the crosshair, so the world stays in
 * view and the part on the console is what you watch move — unless the dial
 * window is switched on in the client config, in which case a copy of the
 * part (see {@link AnalogDial}) is shown to drag instead.
 *
 * On Forge 1.20.1 every drag is a screen, because a screen is the one thing
 * that stops the camera turning with the mouse there. On NeoForge only the
 * dial window is; a plain drag is {@link HeldDrag}, with no screen.
 */
public class AnalogDragScreen extends Screen {

    /** The dial window waits this long, so a tap doesn't flash it. */
    private static final int POPUP_DELAY_TICKS = 3;

    /** Screen pixels per face pixel in the dial window. */
    private static final float DIAL_SCALE = 14f;
    private static final int PAD = 8;

    /** The console the part is on, and the way a new value reaches the server: a block of the world, or one on a contraption. */
    public interface Target {
        /** The console as the client has it now; null once it is gone, which ends the drag. */
        @org.jetbrains.annotations.Nullable
        PanelBlockEntity console();

        void send(UUID elementId, int value);
    }

    /** The console block at {@code pos} in the client's world. */
    public static Target blockTarget(BlockPos pos) {
        return blockTarget(pos, null);
    }

    public static Target blockTarget(BlockPos pos, @org.jetbrains.annotations.Nullable UUID elementId) {
        return new Target() {
            @Override
            public PanelBlockEntity console() {
                net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
                if (level == null || !(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
                    return null;
                return elementId == null ? panel : panel.holding(elementId);
            }

            @Override
            public void send(UUID elementId, int value) {
                CompoundTag op = new CompoundTag();
                op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_VALUE);
                op.putUUID("Id", elementId);
                op.putInt("Value", value);
                CCNetwork.sendEditToServer(pos, op);
            }
        };
    }

    private final AnalogDragger drag;
    private final boolean popup;

    public AnalogDragScreen(BlockPos pos, AnalogElement element, boolean popup) {
        this(blockTarget(pos, element.id()), element, popup);
    }

    public AnalogDragScreen(Target target, AnalogElement element, boolean popup) {
        super(Component.empty());
        this.drag = new AnalogDragger(target, element);
        this.popup = popup;
    }

    @Override
    protected void init() {
        // hidden and unbounded: the drag isn't stopped by the window's edge
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
    }

    /** Whether the use key (a mouse button unless rebound) is still down; key mappings don't track it under a screen. */
    private boolean useHeld() {
        InputConstants.Key key = minecraft.options.keyUse.getKey();
        long window = minecraft.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE)
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        if (key.getType() == InputConstants.Type.KEYSYM)
            return InputConstants.isKeyDown(window, key.getValue());
        return false;
    }

    @Override
    public void tick() {
        if (drag.tick(useHeld()))
            minecraft.setScreen(null);
    }

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        drag.scroll(scrollY);
        return true;
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        drag.scroll(delta);
        return true;
    }
    *///?}

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // no super: nothing dims or blurs the world behind
        AnalogElement element = drag.element();
        if (element == null)
            return;
        drag.trackMouse(minecraft.mouseHandler.xpos(), minecraft.mouseHandler.ypos());
        if (popup && (drag.changed() || drag.ticks() >= POPUP_DELAY_TICKS))
            renderDial(graphics, element);
        else if (drag.changed())
            graphics.drawCenteredString(font, Integer.toString(drag.value()), width / 2, height / 2 + 10, StyleColor.TEXT.argb());
    }

    /** The dial window: the part itself, drawn large, with its value beneath. */
    private void renderDial(GuiGraphics graphics, AnalogElement element) {
        int dialWidth = Math.round(element.width() * DIAL_SCALE), dialHeight = Math.round(element.depth() * DIAL_SCALE);
        int boxWidth = dialWidth + 2 * PAD, boxHeight = dialHeight + 2 * PAD + 12;
        int x0 = width / 2 - boxWidth / 2;
        // just under the crosshair, or centred if the window is too short for that
        int y0 = Math.min(height / 2 + 14, height - boxHeight - 4);
        PanelBlockEntity panel = drag.target().console();
        ConsoleCasing casing = panel != null ? panel.casing() : ConsoleCasing.DEFAULT;
        CasingTheme theme = CasingTheme.of(casing);
        ConsoleGui.plaque(graphics, theme, x0, y0, boxWidth, boxHeight);
        AnalogDial.draw(graphics, element, casing, drag.value(), x0 + PAD, y0 + PAD, DIAL_SCALE);
        graphics.drawCenteredString(font, Integer.toString(drag.value()), width / 2, y0 + PAD + dialHeight + 5, theme.accent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
