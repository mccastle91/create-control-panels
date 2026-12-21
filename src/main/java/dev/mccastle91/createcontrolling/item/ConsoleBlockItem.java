package dev.mccastle91.createcontrolling.item;

import dev.mccastle91.createcontrolling.panel.ConsoleItemContents;
import dev.mccastle91.createcontrolling.panel.CornerSize;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The item of every console, half console and corner console (copycats
 * included; cabinets keep a plain block item). Its tooltip says whether it is
 * blank, which is what the half and corner recipes take, and if not, what it
 * carries (see {@link ConsoleItemContents}); a half corner with parts or paint
 * also says the size it keeps.
 */
public class ConsoleBlockItem extends BlockItem {

    public ConsoleBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    //? if >=1.21 {
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ConsoleItemContents contents = ConsoleItemContents.of(stack, context.registries());
    //?} else {
    /*public void appendHoverText(ItemStack stack, @Nullable net.minecraft.world.level.Level context, List<Component> tooltip, TooltipFlag flag) {
        ConsoleItemContents contents = ConsoleItemContents.of(stack, context == null ? null : context.registryAccess());
    *///?}
        tooltip.addAll(lines(contents));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    /** The tooltip lines for what an item carries. */
    public static List<Component> lines(ConsoleItemContents contents) {
        List<Component> lines = new ArrayList<>();
        if (contents.blank()) {
            lines.add(Component.translatable("tooltip.create_controlling.blank").withStyle(ChatFormatting.GRAY));
            return lines;
        }
        List<Component> pieces = new ArrayList<>();
        if (contents.parts() > 0)
            pieces.add(contents.parts() == 1 ? Component.translatable("tooltip.create_controlling.part")
                    : Component.translatable("tooltip.create_controlling.parts", contents.parts()));
        if (contents.painted())
            pieces.add(Component.translatable("tooltip.create_controlling.painted"));
        if (!contents.standardCasing())
            pieces.add(Component.translatable("tooltip.create_controlling.casing",
                    Component.translatable("tooltip.create_controlling.casing." + contents.casing().id())));
        if (contents.plate() != null)
            pieces.add(Component.translatable("tooltip.create_controlling.plate",
                    Component.translatable("color.minecraft." + contents.plate().getName())));
        if (contents.copiedBlock())
            pieces.add(Component.translatable("tooltip.create_controlling.copied"));
        MutableComponent list = Component.empty();
        for (int i = 0; i < pieces.size(); i++) {
            if (i > 0)
                list.append(", ");
            list.append(pieces.get(i));
        }
        lines.add(Component.translatable("tooltip.create_controlling.carries", list).withStyle(ChatFormatting.YELLOW));
        lines.add(Component.translatable("tooltip.create_controlling.blank_only").withStyle(ChatFormatting.GRAY));
        CornerSize size = contents.rememberedSize();
        if (size != null)
            lines.add(Component.translatable(size == CornerSize.SHORT
                    ? "tooltip.create_controlling.size.short" : "tooltip.create_controlling.size.long")
                    .withStyle(ChatFormatting.GRAY));
        // a designed corner goes back only on the face it was designed on (see PanelBlock.cornerPlacement)
        Boolean ceiling = contents.rememberedCeiling();
        if (ceiling != null)
            lines.add(Component.translatable(ceiling ? "tooltip.create_controlling.for_ceiling" : "tooltip.create_controlling.for_floor")
                    .withStyle(ChatFormatting.GRAY));
        return lines;
    }
}
