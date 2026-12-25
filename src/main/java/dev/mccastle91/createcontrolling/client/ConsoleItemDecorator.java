package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.ConsoleItemContents;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
//? if neoforge {
import net.neoforged.neoforge.client.IItemDecorator;
//?} else {
/*import net.minecraftforge.client.IItemDecorator;
*///?}

/**
 * A small mark in the top-right corner of a console item's icon when the item
 * is not blank (see {@link ConsoleItemContents#blank}), so it can be spotted
 * in a crafting grid or JEI without hovering. Registered for every console,
 * half and corner item by {@link CreateControllingClient}.
 */
public final class ConsoleItemDecorator implements IItemDecorator {

    public static final ConsoleItemDecorator INSTANCE = new ConsoleItemDecorator();

    private static final ResourceLocation MARK = McCompat.id(CreateControlling.MOD_ID, "textures/gui/item_mark.png");
    private static final int SIZE = 3;

    private ConsoleItemDecorator() {
    }

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        if (ConsoleItemContents.of(stack, null).blank())
            return false;
        graphics.pose().pushPose();
        // above the item, as the stack count is drawn
        graphics.pose().translate(0, 0, 200);
        graphics.blit(MARK, x + 16 - SIZE, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
        graphics.pose().popPose();
        return true;
    }
}
