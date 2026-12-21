package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.ConsoleOrientation;
import dev.mccastle91.createcontrolling.panel.CornerKind;
import dev.mccastle91.createcontrolling.panel.CornerSize;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
//? if neoforge {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

/** Corner consoles in a running server: their placement, facing and size. */
@GameTestHolder(CreateControlling.MOD_ID)
@PrefixGameTestTemplate(false)
public class CornerGameTests {

    private static final String EMPTY = "empty";
    private static final double EPS = 1e-4;

    private static void check(boolean condition, String message) {
        if (!condition)
            throw new GameTestAssertException(message);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++)
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE.defaultBlockState());
    }

    private static net.minecraft.world.entity.player.Player player(GameTestHelper helper) {
        //? if >=1.21 {
        return helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        //?} else {
        /*return helper.makeMockPlayer();
        *///?}
    }

    private static BlockState place(GameTestHelper helper, net.minecraft.world.entity.player.Player player, PanelBlock block,
            BlockPos abs, Direction clicked, Vec3 at) {
        BlockPos against = abs.relative(clicked.getOpposite());
        BlockHitResult hit = new BlockHitResult(at, clicked, against, false);
        return block.getStateForPlacement(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, new ItemStack(block), hit));
    }

    @GameTest(template = EMPTY)
    public void aCornerFacesThePlayerByItsNearestCorner(GameTestHelper helper) {
        floor(helper);
        var player = player(helper);
        BlockPos abs = helper.absolutePos(new BlockPos(2, 1, 2));
        for (PanelBlock block : new PanelBlock[] { CCContent.OUTER_CORNER_PANEL.get(), CCContent.INNER_CORNER_PANEL.get() }) {
            for (boolean ceiling : new boolean[] { false, true }) {
                for (int sx : new int[] { -1, 1 })
                    for (int sz : new int[] { -1, 1 }) {
                        player.setPos(abs.getX() + 0.5 + 2.5 * sx, abs.getY(), abs.getZ() + 0.5 + 2.5 * sz);
                        Vec3 at = new Vec3(abs.getX() + 0.5, abs.getY() + (ceiling ? 1 : 0), abs.getZ() + 0.5);
                        BlockState state = place(helper, player, block, abs, ceiling ? Direction.DOWN : Direction.UP, at);
                        AttachFace face = ceiling ? AttachFace.CEILING : AttachFace.FLOOR;
                        check(state != null && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == face,
                                "Not placed on the " + face + ": " + state);
                        float[] front = dev.mccastle91.createcontrolling.panel.CornerGeometry
                                .of(block.cornerKind(), CornerSize.FULL, dev.mccastle91.createcontrolling.panel.ConsoleShape.defaultFor(face), ceiling)
                                .frontPoint();
                        Vec3 p = ConsoleOrientation.of(state).apply(new Vec3(front[0] / 16.0, 0.5, front[1] / 16.0));
                        check(Math.abs(p.x - (sx > 0 ? 1 : 0)) < EPS && Math.abs(p.z - (sz > 0 ? 1 : 0)) < EPS,
                                "Front point at " + p + " for a player at " + sx + "," + sz + " on the " + face);
                    }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aHalfCornerTakesTheSizeAimedAt(GameTestHelper helper) {
        floor(helper);
        var player = player(helper);
        BlockPos abs = helper.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(abs.getX() + 3.0, abs.getY(), abs.getZ() + 3.0);
        for (CornerKind kind : CornerKind.values()) {
            PanelBlock block = kind == CornerKind.OUTER ? CCContent.HALF_OUTER_CORNER_PANEL.get() : CCContent.HALF_INNER_CORNER_PANEL.get();
            check(PanelBlock.cornerSize(block.defaultBlockState()) == CornerSize.LONG, "Not long by default");
            // model points (px) of the short square's inside and outside, per kind
            double in = kind == CornerKind.OUTER ? 4 : 12;
            double out = kind == CornerKind.OUTER ? 12 : 4;
            for (boolean ceiling : new boolean[] { false, true }) {
                for (boolean wantShort : new boolean[] { true, false }) {
                    double m = wantShort ? in : out;
                    // the facing is the one the placement chooses, so read it from a first placement
                    Vec3 centre = new Vec3(abs.getX() + 0.5, abs.getY() + (ceiling ? 1 : 0), abs.getZ() + 0.5);
                    BlockState probe = place(helper, player, block, abs, ceiling ? Direction.DOWN : Direction.UP, centre);
                    check(probe != null, "No placement for " + kind);
                    // on a ceiling the short square is the floor's turned 180 degrees
                    double mx = ceiling ? 16 - m : m;
                    Vec3 local = ConsoleOrientation.of(probe).apply(new Vec3(mx / 16.0, 0, mx / 16.0));
                    Vec3 at = new Vec3(abs.getX() + local.x, abs.getY() + (ceiling ? 1 : 0), abs.getZ() + local.z);
                    BlockState state = place(helper, player, block, abs, ceiling ? Direction.DOWN : Direction.UP, at);
                    check(state != null && PanelBlock.cornerSize(state) == (wantShort ? CornerSize.SHORT : CornerSize.LONG),
                            kind + (ceiling ? " ceiling" : " floor") + " click at model " + m + ": " + state);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void cornersRefuseWalls(GameTestHelper helper) {
        floor(helper);
        var player = player(helper);
        BlockPos wall = new BlockPos(2, 1, 2);
        helper.setBlock(wall, Blocks.STONE.defaultBlockState());
        BlockPos abs = helper.absolutePos(wall);
        player.setYRot(0);
        for (PanelBlock block : CCContent.corners()) {
            BlockHitResult hit = new BlockHitResult(new Vec3(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ()), Direction.NORTH, abs, false);
            BlockState state = block.getStateForPlacement(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, new ItemStack(block), hit));
            check(state == null, "A corner was placed on a wall: " + state);
        }
        helper.succeed();
    }
}
