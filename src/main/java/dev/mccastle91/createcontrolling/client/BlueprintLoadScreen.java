package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.BlueprintFile;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.List;

/**
 * The saved blueprints, one to be put on the held blueprint. Loading over a
 * drawing asks for a second click. A file that can't be used is listed greyed
 * out, and says why under the mouse.
 */
class BlueprintLoadScreen extends BlueprintFileScreen {

    private static final int WIDTH = 256;
    private static final int ROWS = 8;
    private static final int ROW = 12;
    private static final int BODY = PAD + ROWS * ROW + PAD + 12;
    private static final int SELECTED = 0x50FFFFFF, HOVERED = 0x20FFFFFF;
    private static final long DOUBLE_CLICK_MS = 250;

    private List<BlueprintLibrary.Entry> entries = List.of();
    private boolean listed;
    @Nullable
    private BlueprintLibrary.Entry selected;
    /** The first row shown. */
    private int top;
    private boolean replacing;
    private long lastClick;
    private ThemedButton loadButton;

    BlueprintLoadScreen(PanelDesignerScreen parent, InteractionHand hand) {
        super(parent, hand, "blueprint_load.title", BODY, WIDTH);
    }

    @Override
    protected void init() {
        super.init();
        footerButton(text("open_folder"), b -> openFolder(), PAD, 68);
        footerButton(text("refresh"), b -> list(), PAD + 70, 48);
        footerButton(text("cancel"), b -> onClose(), WIDTH - PAD - 76 - 2 - 46, 46);
        loadButton = footerButton(Component.empty(), b -> load(), WIDTH - PAD - 76, 76);
        // not again when the game window is resized
        if (!listed)
            list();
        refresh();
    }

    private void list() {
        listed = true;
        problem = null;
        entries = List.of();
        try {
            entries = library().list();
        } catch (IOException e) {
            failed(e);
        }
        select(null);
        scrollTo(top);
    }

    private void select(@Nullable BlueprintLibrary.Entry entry) {
        selected = entry;
        replacing = false;
        refresh();
    }

    private void refresh() {
        loadButton.active = selected != null;
        loadButton.setMessage(replacing ? text("replace_drawing") : Component.translatable("gui.create_controlling.blueprint_load"));
    }

    private void openFolder() {
        try {
            Util.getPlatform().openFile(library().folder().toFile());
        } catch (IOException e) {
            failed(e);
        }
    }

    private void load() {
        PanelLayout design = heldDesign();
        if (selected == null || design == null)
            return;
        if (!replacing && !design.isBlank()) {
            replacing = true;
            refresh();
            return;
        }
        try {
            byte[] file = library().read(selected);
            // read here only to tell the player what will be missing: the server reads the file for itself
            parent.loadFile(file, BlueprintFile.decode(file, registries()));
        } catch (BlueprintFile.BadFile e) {
            problem = describe(e.reason());
            return;
        } catch (IOException e) {
            failed(e);
            return;
        }
        onClose();
    }

    // --- The list ------------------------------------------------------------------

    private int listY() {
        return windowY + ConsoleGui.TITLE_HEIGHT + PAD;
    }

    @Nullable
    private BlueprintLibrary.Entry entryAt(double mouseX, double mouseY) {
        if (mouseX < windowX + PAD || mouseX >= windowX + WIDTH - PAD || mouseY < listY() || mouseY >= listY() + ROWS * ROW)
            return null;
        int index = top + (int) ((mouseY - listY()) / ROW);
        return index < entries.size() ? entries.get(index) : null;
    }

    private void scrollTo(int row) {
        top = Mth.clamp(row, 0, Math.max(0, entries.size() - ROWS));
    }

    private boolean scroll(double delta) {
        scrollTo(top - (int) Math.signum(delta));
        return true;
    }

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return scroll(scrollY);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return scroll(delta);
    }
    *///?}

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        BlueprintLibrary.Entry entry = button == 0 ? entryAt(mouseX, mouseY) : null;
        if (entry == null)
            return super.mouseClicked(mouseX, mouseY, button);
        if (entry.readable()) {
            long now = Util.getMillis();
            boolean twice = entry == selected && now - lastClick < DOUBLE_CLICK_MS;
            lastClick = now;
            if (twice)
                load();
            else
                select(entry);
        }
        return true;
    }

    @Override
    protected void renderBody(GuiGraphics graphics, int mouseX, int mouseY) {
        int left = windowX + PAD, right = windowX + WIDTH - PAD;
        if (entries.isEmpty() && problem == null)
            graphics.drawCenteredString(font, text("none"), windowX + WIDTH / 2, listY() + ROWS * ROW / 2 - 4, StyleColor.TEXT_DIM.argb());
        BlueprintLibrary.Entry under = entryAt(mouseX, mouseY);
        for (int row = 0; row < ROWS && top + row < entries.size(); row++) {
            BlueprintLibrary.Entry entry = entries.get(top + row);
            int y = listY() + row * ROW;
            if (entry == selected || (entry == under && entry.readable()))
                graphics.fill(left, y, right, y + ROW, entry == selected ? SELECTED : HOVERED);
            Component parts = entry.readable() ? text("parts", entry.parts()) : Component.literal("-");
            int partsX = right - 3 - font.width(parts);
            int room = partsX - 6 - (left + 3);
            String name = font.width(entry.name()) <= room ? entry.name() : ConsoleGui.cutToFit(font, entry.name(), room);
            int color = (entry.readable() ? StyleColor.TEXT : StyleColor.TEXT_DIM).argb();
            graphics.drawString(font, name, left + 3, y + 2, color);
            graphics.drawString(font, parts, partsX, y + 2, StyleColor.TEXT_DIM.argb());
        }
        // where the list is, when there is more of it than fits
        if (entries.size() > ROWS) {
            int track = ROWS * ROW, thumb = Math.max(8, track * ROWS / entries.size());
            int y = listY() + (track - thumb) * top / (entries.size() - ROWS);
            graphics.fill(right + 1, y, right + 3, y + thumb, StyleColor.TEXT_DIM.argb());
        }
        if (under != null && under.problem() != null)
            setTooltipForNextRenderPass(describe(under.problem()));
    }
}
