package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.item.PanelBlueprintItem;
import dev.mccastle91.createcontrolling.panel.BlueprintFile;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Locale;

/**
 * A small window over the blueprint designer, for the folder of saved
 * blueprints. Closing it goes back to the designer; if the blueprint leaves
 * the player's hand it closes to the game, as the designer does.
 */
abstract class BlueprintFileScreen extends Screen {

    protected static final int PAD = 6;

    protected final PanelDesignerScreen parent;
    private final InteractionHand hand;
    private final int windowWidth, windowHeight;
    protected int windowX, windowY;
    /** What went wrong with the last thing asked for, shown above the footer. */
    @Nullable
    protected Component problem;

    protected BlueprintFileScreen(PanelDesignerScreen parent, InteractionHand hand, String title, int bodyHeight, int width) {
        super(Component.translatable("gui.create_controlling." + title));
        this.parent = parent;
        this.hand = hand;
        this.windowWidth = width;
        this.windowHeight = ConsoleGui.TITLE_HEIGHT + bodyHeight + ConsoleGui.FOOTER_HEIGHT;
    }

    protected static BlueprintLibrary library() {
        return new BlueprintLibrary(Minecraft.getInstance().gameDirectory.toPath().resolve(BlueprintLibrary.FOLDER));
    }

    protected static Component text(String key, Object... args) {
        return Component.translatable("gui.create_controlling.blueprint_file." + key, args);
    }

    protected static Component describe(BlueprintFile.Reason reason) {
        return text(reason.name().toLowerCase(Locale.ROOT));
    }

    protected void failed(IOException e) {
        CreateControlling.LOGGER.error("Could not use the folder of saved console blueprints", e);
        problem = text("io_error");
    }

    @Override
    protected void init() {
        windowX = (width - windowWidth) / 2;
        windowY = (height - windowHeight) / 2;
    }

    /** A button in the footer, {@code x} from the window's left edge. */
    protected ThemedButton footerButton(Component label, Button.OnPress press, int x, int buttonWidth) {
        return addRenderableWidget(new ThemedButton(windowX + x,
                windowY + windowHeight - ConsoleGui.FOOTER_HEIGHT + (ConsoleGui.FOOTER_HEIGHT - 14) / 2, buttonWidth, 14,
                label, press).themed(() -> CasingTheme.BLUEPRINT));
    }

    protected HolderLookup.Provider registries() {
        return minecraft.level.registryAccess();
    }

    /** The design on the held blueprint, or null if that hand holds none any more. */
    @Nullable
    protected PanelLayout heldDesign() {
        if (minecraft == null || minecraft.player == null)
            return null;
        ItemStack stack = minecraft.player.getItemInHand(hand);
        return stack.getItem() instanceof PanelBlueprintItem ? PanelBlueprintItem.design(stack, registries()) : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft != null && (minecraft.player == null
                || !(minecraft.player.getItemInHand(hand).getItem() instanceof PanelBlueprintItem)))
            minecraft.setScreen(null);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // not super.render: the window goes between the dimmed world and the widgets
        //? if >=1.21 {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        //?} else {
        /*renderBackground(graphics);
        *///?}
        ConsoleGui.window(graphics, font, CasingTheme.BLUEPRINT, title, windowX, windowY, windowWidth, windowHeight);
        renderBody(graphics, mouseX, mouseY);
        if (problem != null)
            ConsoleGui.centeredFitted(graphics, font, problem, windowX + windowWidth / 2,
                    windowY + windowHeight - ConsoleGui.FOOTER_HEIGHT - 11, windowWidth - 2 * PAD, StyleColor.TEXT.argb());
        for (Renderable widget : renderables)
            widget.render(graphics, mouseX, mouseY, partialTick);
    }

    protected abstract void renderBody(GuiGraphics graphics, int mouseX, int mouseY);
}
