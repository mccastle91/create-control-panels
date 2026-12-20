package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.item.PanelBlueprintItem;
import dev.mccastle91.createcontrolling.panel.CostPayer;
import dev.mccastle91.createcontrolling.panel.FacePaint;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
//? if neoforge {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

/**
 * Face paint on a console in a running server: it lies under the parts and
 * takes no clicks, and a blueprint copies and pastes it with the parts.
 */
@GameTestHolder(CreateControlling.MOD_ID)
@PrefixGameTestTemplate(false)
public class FacePaintGameTests {

    private static final String EMPTY = "empty";

    private static void check(boolean condition, String message) {
        if (!condition)
            throw new GameTestAssertException(message);
    }

    private static PanelBlockEntity console(GameTestHelper helper, BlockPos pos) {
        if (!(helper.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            throw new GameTestAssertException("Console block entity missing at " + pos);
        return panel;
    }

    private static BlockState onFloor(BlockState state) {
        return state.setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH);
    }

    private static CompoundTag paint(DyeColor color, int... cells) {
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_PAINT);
        op.putInt("Color", color.getId());
        op.putIntArray("Cells", cells);
        return op;
    }

    @GameTest(template = EMPTY)
    public void paintOnTheFrameShowsWhereConsolesJoin(GameTestHelper helper) {
        for (int x = 0; x < 4; x++)
            for (int z = 0; z < 4; z++)
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE.defaultBlockState());
        BlockPos west = new BlockPos(1, 1, 1), east = new BlockPos(2, 1, 1);
        helper.setBlock(west, onFloor(CCContent.CONTROL_PANEL.getDefaultState()));
        helper.setBlock(east, onFloor(CCContent.CONTROL_PANEL.getDefaultState()));
        PanelBlockEntity panel = console(helper, west);
        var registries = helper.getLevel().registryAccess();
        // a line along the west console's east frame, kept whether or not it shows
        check(PanelEditOps.apply(panel, paint(DyeColor.WHITE, 10 * FacePaint.CELLS + 30, 10 * FacePaint.CELLS + 31),
                registries, CostPayer.FREE), "Paint on the frame refused");
        check(panel.getLayout().paint().get(31, 10) == DyeColor.WHITE, "Paint on the frame not kept");
        for (BlockPos pos : new BlockPos[] { west, east })
            console(helper, pos).markLayoutChanged();
        helper.runAfterDelay(2, () -> {
            FacePaint.Edges edges = FacePaint.Edges.of(helper.getBlockState(west));
            check(edges.right() && !edges.left() && !edges.top() && !edges.bottom(), "Wrong joined edges: " + edges);
            check(edges.shows(31, 10, 16), "Paint on the joined edge is hidden");
            check(!edges.shows(0, 10, 16), "Paint on the lone edge shows");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public void paintLiesUnderThePartsAndABlueprintCarriesIt(GameTestHelper helper) {
        for (int x = 0; x < 4; x++)
            for (int z = 0; z < 4; z++)
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE.defaultBlockState());
        BlockPos from = new BlockPos(1, 1, 1), to = new BlockPos(2, 1, 2);
        helper.setBlock(from, onFloor(CCContent.CONTROL_PANEL.getDefaultState()));
        helper.setBlock(to, onFloor(CCContent.CONTROL_PANEL.getDefaultState()));
        PanelBlockEntity panel = console(helper, from);
        var registries = helper.getLevel().registryAccess();

        // a painted face with nothing on it can be copied; paint under a button doesn't hide it from clicks
        int under = 5 * FacePaint.CELLS + 5;
        check(PanelEditOps.apply(panel, paint(DyeColor.RED, under, under + 1), registries, CostPayer.FREE),
                "Painting the face changed nothing");
        PanelElement button = PanelElements.BUTTON.create();
        button.setPos(2, 2);
        panel.getLayout().addElement(button);
        panel.markLayoutChanged();
        check(panel.getLayout().interactiveElementAt(2.6f, 2.6f).map(PanelElement::id).orElse(null) == button.id(),
                "Paint under a button took its click");

        //? if >=1.21 {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        //?} else {
        /*var player = helper.makeMockPlayer();
        *///?}
        player.getAbilities().instabuild = true;
        player.setShiftKeyDown(true);
        ItemStack blueprint = new ItemStack(CCContent.PANEL_BLUEPRINT.get());
        PanelBlueprintItem.useOnPanel(blueprint, helper.getLevel(), helper.absolutePos(from), player);
        check(PanelBlueprintItem.design(blueprint, registries).paint().get(5, 5) == DyeColor.RED,
                "The blueprint did not copy the paint");
        PanelBlueprintItem.useOnPanel(blueprint, helper.getLevel(), helper.absolutePos(to), player);
        PanelBlockEntity copy = console(helper, to);
        check(copy.getLayout().paint().get(6, 5) == DyeColor.RED, "The paint was not pasted");
        check(copy.getLayout().elementCount() == 1, "The button was not pasted with the paint");
        helper.succeed();
    }
}
