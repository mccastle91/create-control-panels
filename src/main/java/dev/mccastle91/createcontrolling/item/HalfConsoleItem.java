package dev.mccastle91.createcontrolling.item;

import dev.mccastle91.createcontrolling.panel.PanelBlock;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A half console's item: it also goes into the free half of a block that
 * holds one already (see {@link PanelBlock#addTwin}). Done here, where any
 * block is placed, so the block clicked on has the click first and the
 * loader asks other mods (land claims) whether the change is allowed.
 */
public class HalfConsoleItem extends BlockItem {

    public HalfConsoleItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(),
                context.getClickedPos(), context.isInside());
        if (context.getPlayer() != null && PanelBlock.addTwin(context.getLevel(), context.getPlayer(), context.getHand(), hit))
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        return super.useOn(context);
    }
}
