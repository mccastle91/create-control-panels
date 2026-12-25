package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

//? if neoforge {
import net.neoforged.neoforge.client.event.InputEvent;
//?} else {
/*import net.minecraftforge.client.event.InputEvent;
*///?}

/**
 * Creative's copy with all data (Ctrl and pick-block) on a block that several
 * consoles share. The game would write the data of the block, which is its
 * first console's, over the item of the one aimed at. That item has its
 * console's whole design as it is, so it is handed out unchanged.
 */
final class PiecePick {

    private PiecePick() {
    }

    static void onPickKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isPickBlock() || mc.player == null || mc.level == null || mc.gameMode == null
                || !mc.player.getAbilities().instabuild || !Screen.hasControlDown()
                || !(mc.hitResult instanceof BlockHitResult hit)
                || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof PanelBlockEntity panel) || panel.consoles().size() < 2)
            return;
        BlockState state = mc.level.getBlockState(hit.getBlockPos());
        if (!(state.getBlock() instanceof PanelBlock))
            return;
        ItemStack picked = state.getCloneItemStack(hit, mc.level, hit.getBlockPos(), mc.player);
        if (picked.isEmpty())
            return;
        event.setCanceled(true);
        event.setSwingHand(false);
        // as the game goes on from here
        Inventory inventory = mc.player.getInventory();
        inventory.setPickedItem(picked);
        mc.gameMode.handleCreativeModeItemAdd(mc.player.getItemInHand(InteractionHand.MAIN_HAND), 36 + inventory.selected);
    }
}
