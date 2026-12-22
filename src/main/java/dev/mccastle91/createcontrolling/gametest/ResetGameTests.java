package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.ConsoleCasing;
import dev.mccastle91.createcontrolling.panel.ConsoleReset;
import dev.mccastle91.createcontrolling.panel.CostPayer;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;

import java.util.ArrayList;
import java.util.List;

//? if neoforge {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

/**
 * The designer's Reset in a running server: a console goes back to blank and
 * gives back exactly what was paid; another casing goes back to andesite only
 * for an Andesite Casing from the player; parts mounted for free give nothing.
 */
@GameTestHolder(CreateControlling.MOD_ID)
@PrefixGameTestTemplate(false)
public class ResetGameTests {

    private static final String EMPTY = "empty";
    private static final BlockPos PANEL_POS = new BlockPos(1, 1, 1);

    @GameTest(template = EMPTY)
    public void resetGivesBackPartsAndCasing(GameTestHelper helper) {
        PanelBlockEntity panel = placeConsole(helper, CCContent.CONTROL_PANEL.get());
        Player player = payingPlayer(helper);
        Item brass = ConsoleCasing.BRASS.item().orElseThrow();
        Item andesite = ConsoleCasing.ANDESITE.item().orElseThrow();
        give(player, Items.LEVER, 1);
        add(helper, panel, PanelElements.TOGGLE_SWITCH, CostPayer.of(player), 4);
        panel.setCasing(ConsoleCasing.BRASS);
        panel.setPlateColor(DyeColor.RED);
        panel.getLayout().paint(0).set(10, 10, DyeColor.BLUE);
        panel.markLayoutChanged();

        // without an Andesite Casing to put back, nothing happens
        if (PanelEditOps.apply(panel, resetOp(), helper.getLevel().registryAccess(), CostPayer.of(player), player))
            throw new GameTestAssertException("A reset without an Andesite Casing should be refused");
        if (panel.casing() != ConsoleCasing.BRASS || panel.getLayout().elementCount() != 1 || count(player, Items.LEVER) != 0)
            throw new GameTestAssertException("A refused reset changed the console");

        give(player, andesite, 1);
        if (!PanelEditOps.apply(panel, resetOp(), helper.getLevel().registryAccess(), CostPayer.of(player), player))
            throw new GameTestAssertException("A reset with an Andesite Casing should go through");
        if (!ConsoleReset.blank(panel) || panel.casing() != ConsoleCasing.ANDESITE || panel.plateColor() != null
                || !panel.getLayout().isBlank())
            throw new GameTestAssertException("A reset console should be blank");
        if (count(player, Items.LEVER) != 1 || count(player, brass) != 1 || count(player, andesite) != 0)
            throw new GameTestAssertException("A reset should give back the lever and the brass casing and take the andesite one");
        // blank already: nothing to do
        if (PanelEditOps.apply(panel, resetOp(), helper.getLevel().registryAccess(), CostPayer.of(player), player))
            throw new GameTestAssertException("Resetting a blank console should do nothing");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void partsMountedForFreeGiveNothingBack(GameTestHelper helper) {
        PanelBlockEntity panel = placeConsole(helper, CCContent.CONTROL_PANEL.get());
        Player player = payingPlayer(helper);
        // as in creative, or with componentsCostMaterials off: nothing is paid, nothing comes back
        add(helper, panel, PanelElements.TOGGLE_SWITCH, CostPayer.FREE, 4);
        give(player, Items.LEVER, 1);
        add(helper, panel, PanelElements.TOGGLE_SWITCH, CostPayer.of(player), 10);
        if (!PanelEditOps.apply(panel, resetOp(), helper.getLevel().registryAccess(), CostPayer.of(player), player))
            throw new GameTestAssertException("The reset should go through");
        if (panel.getLayout().elementCount() != 0 || count(player, Items.LEVER) != 1)
            throw new GameTestAssertException("Only the paid-for switch should give its lever back, got "
                    + count(player, Items.LEVER));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void resetTakesACopycatsBlockOff(GameTestHelper helper) {
        PanelBlockEntity panel = placeConsole(helper, CCContent.COPYCAT_CONTROL_PANEL.get());
        Player player = payingPlayer(helper);
        panel.setMaterial(Blocks.OAK_PLANKS.defaultBlockState(), new ItemStack(Items.OAK_PLANKS));
        if (!PanelEditOps.apply(panel, resetOp(), helper.getLevel().registryAccess(), CostPayer.of(player), player))
            throw new GameTestAssertException("The reset should go through");
        if (panel.material() != null || panel.casing() != ConsoleCasing.COPYCAT || count(player, Items.OAK_PLANKS) != 1)
            throw new GameTestAssertException("A copycat's reset should give its block back and stay a copycat");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void theRoomCheckCountsStacksAndTheSpentCasing(GameTestHelper helper) {
        Item andesite = ConsoleCasing.ANDESITE.item().orElseThrow();
        List<ItemStack> full = new ArrayList<>();
        for (int i = 0; i < 36; i++)
            full.add(new ItemStack(Items.STONE, 64));
        if (ConsoleReset.fits(full, List.of(new ItemStack(Items.LEVER)), null))
            throw new GameTestAssertException("A full inventory has no room for a lever");
        full.set(5, new ItemStack(Items.LEVER, 63));
        if (!ConsoleReset.fits(full, List.of(new ItemStack(Items.LEVER)), null))
            throw new GameTestAssertException("A lever stacks onto 63 levers");
        if (ConsoleReset.fits(full, List.of(new ItemStack(Items.LEVER, 2)), null))
            throw new GameTestAssertException("Two levers don't fit on 63");
        full.set(7, new ItemStack(andesite, 1));
        if (!ConsoleReset.fits(full, List.of(new ItemStack(Items.LEVER, 2)), ConsoleReset.ANDESITE_CASING))
            throw new GameTestAssertException("The Andesite Casing taken frees its slot");
        helper.succeed();
    }

    private static CompoundTag resetOp() {
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_RESET);
        return op;
    }

    private static void add(GameTestHelper helper, PanelBlockEntity panel, PanelElementType<?> type, CostPayer payer, float x) {
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_ADD);
        op.putString("Type", type.id());
        op.putFloat("X", x);
        op.putFloat("Y", 6);
        if (!PanelEditOps.apply(panel, op, helper.getLevel().registryAccess(), payer))
            throw new GameTestAssertException("Could not mount a " + type.id());
    }

    private static PanelBlockEntity placeConsole(GameTestHelper helper, Block block) {
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 3; z++)
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE.defaultBlockState());
        helper.setBlock(PANEL_POS, block.defaultBlockState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR));
        if (!(helper.getBlockEntity(PANEL_POS) instanceof PanelBlockEntity panel))
            throw new GameTestAssertException("Panel block entity missing");
        return panel;
    }

    private static Player payingPlayer(GameTestHelper helper) {
        //? if >=1.21 {
        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        //?} else {
        /*Player player = helper.makeMockPlayer();
        *///?}
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        return player;
    }

    private static void give(Player player, Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }

    private static int count(Player player, Item item) {
        return player.getInventory().countItem(item);
    }
}
