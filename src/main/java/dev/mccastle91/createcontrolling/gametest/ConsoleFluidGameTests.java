package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluids;
//? if neoforge {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

/** Consoles and fluids: every console block holds its place, as a solid block does (GitHub issue #26). */
@GameTestHolder(CreateControlling.MOD_ID)
@PrefixGameTestTemplate(false)
public class ConsoleFluidGameTests {

    private static final BlockPos SOURCE = new BlockPos(2, 1, 2);
    /** Water spreads a block every 5 ticks. */
    private static final int FLOW_TICKS = 12;

    /** Every console block there is, on a floor, a wall and a ceiling. */
    private static List<BlockState> consoles() {
        List<BlockState> consoles = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK)
            if (block instanceof PanelBlock)
                for (AttachFace face : AttachFace.values())
                    consoles.add(block.defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, face));
        return consoles;
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void flowingWaterStopsAtAConsole(GameTestHelper helper) {
        surroundSource(helper, consoles(), new ArrayList<>());
    }

    /** Four consoles at a time around a water source, walled in so that it can only flow to them. */
    private static void surroundSource(GameTestHelper helper, List<BlockState> left, List<BlockState> washedAway) {
        if (left.isEmpty()) {
            if (!washedAway.isEmpty())
                throw new GameTestAssertException(washedAway.size() + " consoles were washed away: " + washedAway);
            helper.succeed();
            return;
        }
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        List<BlockState> round = left.subList(0, Math.min(4, left.size()));
        for (int i = 0; i < round.size(); i++)
            helper.setBlock(SOURCE.relative(Direction.from2DDataValue(i)), round.get(i));
        helper.setBlock(SOURCE, Blocks.WATER);
        helper.runAfterDelay(FLOW_TICKS, () -> {
            for (int i = 0; i < round.size(); i++)
                if (!helper.getBlockState(SOURCE.relative(Direction.from2DDataValue(i))).is(round.get(i).getBlock()))
                    washedAway.add(round.get(i));
            surroundSource(helper, left.subList(round.size(), left.size()), washedAway);
        });
    }

    /** What a bucket asks before it empties into a block; lava would leave no item behind. */
    @GameTest(template = "empty")
    public static void aBucketDoesNotReplaceAConsole(GameTestHelper helper) {
        List<BlockState> replaced = consoles().stream()
                .filter(state -> state.canBeReplaced(Fluids.WATER) || state.canBeReplaced(Fluids.LAVA)).toList();
        if (!replaced.isEmpty())
            throw new GameTestAssertException(replaced.size() + " consoles give way to a bucket: " + replaced);
        helper.succeed();
    }
}
