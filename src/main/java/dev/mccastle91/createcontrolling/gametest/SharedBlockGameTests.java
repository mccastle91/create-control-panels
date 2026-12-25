package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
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

    private static void checkOld(Block block, BlockState state, String from) {
        check(state.is(block) && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.EAST
                && state.getValue(PanelBlock.HALF) == Half.BOTTOM && state.getValue(PanelBlock.CONNECT_W),
                "A half console from a " + from + " came back as " + state);
    }
}
