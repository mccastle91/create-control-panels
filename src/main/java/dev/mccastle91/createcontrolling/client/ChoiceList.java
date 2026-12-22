package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.api.PartOption;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The open list of a choice option in the designer. */
final class ChoiceList {

    static final int ROW = 12;
    static final int MAX_ROWS = 8;
    private static final int PAD = 3;
    private static final int BAR_WIDTH = 6;

    private final PanelDesignerScreen.ScrollBar bar = new PanelDesignerScreen.ScrollBar();
    @Nullable
    private String key;
    private List<Component> choices = List.of();
    private int current;
    private int x, y, width, rows;

    void open(PartOption option, int x, int top, int bottom, int width, int screenHeight) {
        key = option.key();
        choices = option.choices();
        current = option.value();
        this.x = x;
        this.width = width;
        rows = Math.min(MAX_ROWS, choices.size());
        y = topFor(top, bottom, height(), screenHeight);
        bar.offset = 0;
        bar.dragging = false;
        bar.place(x + width - PAD - BAR_WIDTH, y + PAD, BAR_WIDTH, rows * ROW);
        bar.steps(choices.size() - rows, rows, choices.size());
        bar.scrollTo(current - rows / 2);
    }

    static int topFor(int top, int bottom, int height, int screenHeight) {
        if (bottom + height <= screenHeight)
            return bottom;
        return top - height >= 0 ? top - height : Math.max(0, screenHeight - height);
    }

    boolean isOpen() {
        return key != null;
    }

    @Nullable
    String key() {
        return key;
    }

    void close() {
        key = null;
        bar.release();
    }

    void sync(List<PartOption> options) {
        if (key == null)
            return;
        for (PartOption option : options)
            if (option.key().equals(key) && option.kind() == PartOption.Kind.CHOICE
                    && option.choices().size() == choices.size()) {
                choices = option.choices();
                current = option.value();
                return;
            }
        close();
    }

    boolean pressBar(double mouseX, double mouseY) {
        return bar.press(mouseX, mouseY);
    }

    void drag(double mouseY) {
        bar.drag(mouseY);
    }

    void release() {
        bar.release();
    }

    void scroll(double amount) {
        bar.scrollTo(bar.offset - (amount > 0 ? 1 : -1));
    }

    int choiceAt(double mouseX, double mouseY) {
        double row = Math.floor((mouseY - y - PAD) / ROW);
        if (mouseX < x + PAD || mouseX >= x + PAD + rowWidth() || row < 0 || row >= rows)
            return -1;
        return (int) row + Math.round(bar.offset);
    }

    private int height() {
        return rows * ROW + 2 * PAD;
    }

    private int rowWidth() {
        return width - 2 * PAD - (bar.max > 0 ? BAR_WIDTH + 1 : 0);
    }

    void draw(GuiGraphics graphics, Font font, @Nullable CasingTheme theme, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        ConsoleGui.panel(graphics, theme, x, y, width, height());
        int hovered = bar.dragging ? -1 : choiceAt(mouseX, mouseY);
        int first = Math.round(bar.offset);
        for (int row = 0; row < rows; row++) {
            int choice = Mth.clamp(first + row, 0, choices.size() - 1), top = y + PAD + row * ROW;
            ConsoleGui.button(graphics, theme, x + PAD, top, rowWidth(), ROW, choice == hovered, choice == current, true);
            ConsoleGui.centeredFitted(graphics, font, choices.get(choice), x + PAD + rowWidth() / 2, top + 2,
                    rowWidth() - ThemedButton.TEXT_MARGIN, StyleColor.BUTTON_TEXT.argb());
        }
        bar.draw(graphics, theme, mouseX, mouseY);
        graphics.pose().popPose();
    }
}
