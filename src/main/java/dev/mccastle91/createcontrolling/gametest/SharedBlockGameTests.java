package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.registry.CCContent;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
//? if neoforge {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

/** Half consoles and half corners standing together in one block, and the block states they are kept in. */
@GameTestHolder(CreateControlling.MOD_ID)
@PrefixGameTestTemplate(false)
public class SharedBlockGameTests {

    private static final String EMPTY = "empty";

    private static PanelBlockEntity console(GameTestHelper helper, BlockPos pos) {
        if (!(helper.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            throw new GameTestAssertException("Console block entity missing at " + pos);
        return panel;
    }

    private static BlockState half(Direction facing, Half half) {
        return CCContent.HALF_CONTROL_PANEL.getDefaultState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing)
                .setValue(PanelBlock.HALF, half);
    }

    /** An empty console of {@code like}'s block, as the game makes one before it reads its data. */
    private static PanelBlockEntity fresh(PanelBlockEntity like) {
        return (PanelBlockEntity) ((PanelBlock) like.getBlockState().getBlock()).newBlockEntity(like.getBlockPos(), like.getBlockState());
    }

    private static void check(boolean condition, String message) {
        if (!condition)
            throw new GameTestAssertException(message);
    }

    /** Half consoles were released (0.3.1) with join properties they never used, which are gone since. */
    @GameTest(template = EMPTY)
    public void consolesFromOlderWorldsLoad(GameTestHelper helper) {
        for (Block block : new Block[] { CCContent.HALF_CONTROL_PANEL.get(), CCContent.COPYCAT_HALF_CONTROL_PANEL.get() }) {
            CompoundTag properties = new CompoundTag();
            properties.putString("face", "floor");
            properties.putString("facing", "east");
            properties.putString("half", "bottom");
            properties.putString("connect_w", "true");
            for (String unjoined : new String[] { "connect_n", "connect_s", "connect_e", "diag_ne", "diag_nw", "diag_se", "diag_sw" })
                properties.putString(unjoined, "false");
            CompoundTag saved = new CompoundTag();
            saved.putString("Name", BuiltInRegistries.BLOCK.getKey(block).toString());
            saved.put("Properties", properties);

            var parsed = BlockState.CODEC.parse(NbtOps.INSTANCE, saved);
            check(parsed.error().isEmpty(), "A saved half console does not read cleanly: " + parsed.error());
            checkOld(block, parsed.result().orElseThrow(), "chunk");
            checkOld(block, NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), saved), "structure");
        }
        helper.succeed();
    }

    /** What the server no longer has must go on the client too, and what stays must stay the same object. */
    @GameTest(template = EMPTY)
    public void aTagWithFewerPiecesDropsThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, half(Direction.NORTH, Half.TOP));
        PanelBlockEntity first = console(helper, pos);
        first.addPiece(half(Direction.SOUTH, Half.TOP));
        first.addPiece(half(Direction.EAST, Half.TOP));
        var registries = helper.getLevel().registryAccess();
        CompoundTag three = first.saveConsole(registries);
        first.removePiece(first.piece(2));
        CompoundTag two = first.saveConsole(registries);

        PanelBlockEntity seen = fresh(first);
        seen.loadDesign(three, registries);
        check(seen.consoles().size() == 3, "Not every console was loaded: " + seen.consoles().size());
        PanelBlockEntity third = seen.piece(3);
        seen.loadDesign(two, registries);
        check(seen.consoles().size() == 2 && seen.piece(2) == null, "The console taken out is still there");
        check(seen.piece(3) == third, "The console that stayed was made anew");
        check(third.getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.EAST, "It turned: " + third.getBlockState());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void slotsAreKeptAndReused(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, half(Direction.NORTH, Half.TOP));
        PanelBlockEntity first = console(helper, pos);
        for (int slot = 2; slot <= 4; slot++) {
            PanelBlockEntity added = first.addPiece(half(Direction.SOUTH, Half.TOP));
            check(added != null && added.slot() == slot && first.piece(slot) == added && added.isExtra(), "Slot " + slot + " not given");
        }
        check(first.addPiece(half(Direction.SOUTH, Half.TOP)) == null, "A fifth console went in");
        PanelBlockEntity fourth = first.piece(4);
        first.removePiece(first.piece(3));
        check(first.piece(3) == null && first.piece(4) == fourth && fourth.slot() == 4, "A slot moved up");
        check(first.addPiece(half(Direction.SOUTH, Half.TOP)).slot() == 3, "The free slot was not used");
        check(first.consoles().size() == 4 && first.consoles().get(0) == first && first.consoles().get(2).slot() == 3,
                "The consoles are not in the order of their slots");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aLoneConsoleSavesAsBefore(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, half(Direction.NORTH, Half.TOP));
        CompoundTag saved = console(helper, pos).saveConsole(helper.getLevel().registryAccess());
        check(!saved.contains(PanelBlockEntity.TAG_PIECES) && !saved.contains(PanelBlockEntity.TAG_SLOT), "More is saved than before: " + saved);
        helper.succeed();
    }

    /** Creative's copy with all data (1.20.1) puts the whole block entity on the item; it is still one console. */
    @GameTest(template = EMPTY)
    public void anItemPlacesOneConsole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1), there = new BlockPos(3, 1, 3);
        helper.setBlock(pos, half(Direction.NORTH, Half.TOP));
        helper.setBlock(there.below(), Blocks.STONE.defaultBlockState());
        PanelBlockEntity first = console(helper, pos);
        first.addPiece(half(Direction.SOUTH, Half.TOP));
        ItemStack item = new ItemStack(CCContent.HALF_CONTROL_PANEL.get());
        first.writeToItem(item);
        CompoundTag clean = McCompat.blockEntityData(item);
        check(clean != null && !clean.contains(PanelBlockEntity.TAG_PIECES), "An item carries the whole block");
        CompoundTag full = first.saveConsole(helper.getLevel().registryAccess());
        helper.setBlock(there, half(Direction.NORTH, Half.TOP));
        PanelBlockEntity placed = console(helper, there);
        placed.loadDesign(full, helper.getLevel().registryAccess());
        BlockState state = helper.getBlockState(there);
        state.getBlock().setPlacedBy(helper.getLevel(), helper.absolutePos(there), state, helper.makeMockPlayer(
                //? if >=1.21
                net.minecraft.world.level.GameType.SURVIVAL
                ), item);
        check(placed.consoles().size() == 1, "An item placed " + placed.consoles().size() + " consoles");
        helper.succeed();
    }

    private static void checkOld(Block block, BlockState state, String from) {
        check(state.is(block) && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.EAST
                && state.getValue(PanelBlock.HALF) == Half.BOTTOM && state.getValue(PanelBlock.CONNECT_W),
                "A half console from a " + from + " came back as " + state);
    }
}
