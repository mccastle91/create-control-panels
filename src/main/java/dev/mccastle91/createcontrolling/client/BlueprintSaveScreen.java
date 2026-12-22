package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.BlueprintFile;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.io.IOException;

/** Names the held blueprint's design and saves it as a file. A name already taken asks for a second click. */
class BlueprintSaveScreen extends BlueprintFileScreen {

    private static final int WIDTH = 180;
    private static final int BODY = PAD + 11 + 14 + PAD + 12;

    private String typed = "";
    private boolean replacing;
    /** Enter is still down from the last press: its repeats must not confirm "Replace?". */
    private boolean enterHeld;
    private ThemedButton saveButton;

    BlueprintSaveScreen(PanelDesignerScreen parent, InteractionHand hand) {
        super(parent, hand, "blueprint_save.title", BODY, WIDTH);
    }

    private int fieldY() {
        return windowY + ConsoleGui.TITLE_HEIGHT + PAD + 11;
    }

    @Override
    protected void init() {
        super.init();
        footerButton(text("cancel"), b -> onClose(), PAD, 60);
        saveButton = footerButton(Component.empty(), b -> save(), WIDTH - PAD - 60, 60);
        EditBox nameBox = new EditBox(font, windowX + PAD + 4, fieldY() + 3, WIDTH - 2 * PAD - 8, 10, text("name"));
        nameBox.setBordered(false);
        nameBox.setMaxLength(BlueprintLibrary.MAX_NAME_LENGTH);
        nameBox.setValue(typed);
        nameBox.setResponder(value -> {
            if (value.equals(typed))
                return;
            typed = value;
            replacing = false;
            problem = null;
            refresh();
        });
        addRenderableWidget(nameBox);
        setInitialFocus(nameBox);
        refresh();
    }

    private void refresh() {
        saveButton.active = !BlueprintLibrary.cleanName(typed).isEmpty();
        saveButton.setMessage(replacing ? text("replace") : Component.translatable("gui.create_controlling.blueprint_save"));
    }

    private void save() {
        String name = BlueprintLibrary.cleanName(typed);
        PanelLayout design = heldDesign();
        if (name.isEmpty() || design == null)
            return;
        try {
            if (!replacing && library().exists(name)) {
                replacing = true;
                refresh();
                return;
            }
            library().save(name, BlueprintFile.encode(design, registries()));
        } catch (BlueprintFile.BadFile e) {
            problem = describe(e.reason());
            return;
        } catch (IOException e) {
            failed(e);
            return;
        }
        parent.notice(text("saved", name));
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Enter does what the button does, unless another button has the focus
        if ((keyCode == 257 || keyCode == 335) && getFocused() instanceof EditBox) {
            if (!enterHeld)
                save();
            enterHeld = true;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335)
            enterHeld = false;
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBody(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, text("name"), windowX + PAD, fieldY() - 11, CasingTheme.BLUEPRINT.accent);
        ConsoleGui.field(graphics, CasingTheme.BLUEPRINT, windowX + PAD, fieldY(), WIDTH - 2 * PAD, 14);
    }
}
