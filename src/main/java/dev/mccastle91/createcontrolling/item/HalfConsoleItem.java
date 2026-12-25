package dev.mccastle91.createcontrolling.item;

import dev.mccastle91.createcontrolling.panel.PanelBlock;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A half console's or half corner's item: it also goes into what is free of
 * a block that holds some already (see {@link PanelBlock#addPiece}). Done here, where any
 * block is placed, so the block clicked on has the click first.
 */
public class HalfConsoleItem extends ConsoleBlockItem {

    public HalfConsoleItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(),
                context.getClickedPos(), context.isInside());
        if (context.getPlayer() != null && PanelBlock.addPiece(context.getLevel(), context.getPlayer(), context.getHand(), hit))
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        return super.useOn(context);
    }
}
