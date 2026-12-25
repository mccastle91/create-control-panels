package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.item.PanelBlueprintItem;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CostPayer;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
//? if neoforge {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

/**
 * Half consoles in a running server: half a block deep, in the half of the
 * block aimed at (back or front on a floor or ceiling, top or bottom on a wall), with a face 8 px
 * down that parts and blueprints keep to, joining only other half consoles
 * side by side.
 */
@GameTestHolder(CreateControlling.MOD_ID)
@PrefixGameTestTemplate(false)
public class HalfPanelGameTests {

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

    private static PanelBlockEntity console(GameTestHelper helper, BlockPos pos) {
        if (!(helper.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            throw new GameTestAssertException("Console block entity missing at " + pos);
        return panel;
    }

    private static BlockState onFloor(BlockState state) {
        return state.setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH);
    }

    private static AABB bounds(GameTestHelper helper, BlockPos pos) {
        BlockPos abs = helper.absolutePos(pos);
        return helper.getLevel().getBlockState(abs).getCollisionShape(helper.getLevel(), abs).bounds();
    }

    @GameTest(template = EMPTY)
    public void aHalfConsoleFillsTheBackHalfOfItsBlock(GameTestHelper helper) {
        floor(helper);
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, onFloor(CCContent.HALF_CONTROL_PANEL.getDefaultState()));
        PanelBlockEntity half = console(helper, pos);
        check(Math.abs(half.shape().depth() - ConsoleShape.HALF_DEPTH) < EPS, "Not half deep: " + half.shape());
        check(half.getLayout().isHalf(), "Its design area is a whole console's");
        // facing north the player stands south: the body is the north half
        AABB box = bounds(helper, pos);
        check(box.minZ < EPS && Math.abs(box.maxZ - 0.5) < EPS, "Body not in the back half: " + box);

        // at 45 degrees its front may still stand 8 px, where a whole console's is a knife edge
        CompoundTag shape = new CompoundTag();
        shape.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_SHAPE);
        shape.putFloat("Angle", 45);
        shape.putFloat("Front", 12);
        check(PanelEditOps.apply(half, shape, helper.getLevel().registryAccess(), CostPayer.FREE), "Shape refused");
        check(Math.abs(half.shape().frontHeight() - 8) < EPS, "Front at 45 degrees: " + half.shape().frontHeight());
        check(Math.abs(half.collisionShape().bounds().maxY - 1) < 0.01, "Back does not reach the block's top: " + half.collisionShape().bounds());

        // a part asked for low on the face lands on the half that is there
        CompoundTag add = new CompoundTag();
        add.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_ADD);
        add.putString("Type", PanelElements.BUTTON.id());
        add.putFloat("X", 4);
        add.putFloat("Y", 12);
        check(PanelEditOps.apply(half, add, helper.getLevel().registryAccess(), CostPayer.FREE), "Button refused");
        PanelElement button = half.getLayout().elements().get(0);
        check(button.y() + button.depth() <= 7 + EPS, "Button off the face at y " + button.y());

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void onAWallItTakesTheHalfAimedAt(GameTestHelper helper) {
        floor(helper);
        BlockPos wall = new BlockPos(2, 1, 2);
        helper.setBlock(wall, Blocks.STONE.defaultBlockState());
        helper.setBlock(wall.above(), Blocks.STONE.defaultBlockState());
        BlockPos abs = helper.absolutePos(wall);
        PanelBlock block = CCContent.HALF_CONTROL_PANEL.get();
        //? if >=1.21 {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        //?} else {
        /*var player = helper.makeMockPlayer();
        *///?}
        player.setYRot(0); // looking south, at the wall's north face
        ItemStack stack = new ItemStack(block);
        for (boolean upper : new boolean[] { true, false }) {
            Vec3 at = new Vec3(abs.getX() + 0.5, abs.getY() + (upper ? 0.8 : 0.2), abs.getZ());
            BlockHitResult hit = new BlockHitResult(at, Direction.NORTH, abs, false);
            BlockState state = block.getStateForPlacement(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
            check(state != null && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == AttachFace.WALL,
                    "Not placed on the wall: " + state);
            check(state.getValue(PanelBlock.HALF) == (upper ? Half.TOP : Half.BOTTOM), "Wrong half for a click "
                    + (upper ? "high" : "low") + ": " + state.getValue(PanelBlock.HALF));
            BlockPos pos = new BlockPos(2, upper ? 2 : 1, 1);
            helper.setBlock(pos, state.setValue(PanelBlock.HALF, upper ? Half.TOP : Half.BOTTOM));
            AABB box = bounds(helper, pos);
            if (upper)
                check(Math.abs(box.minY - 0.5) < EPS && Math.abs(box.maxY - 1) < EPS, "Top half console not at the top: " + box);
            else
                check(box.minY < EPS && Math.abs(box.maxY - 0.5) < EPS, "Bottom half console not at the bottom: " + box);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void onAFloorOrCeilingItTakesTheHalfAimedAt(GameTestHelper helper) {
        floor(helper);
        PanelBlock block = CCContent.HALF_CONTROL_PANEL.get();
        //? if >=1.21 {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        //?} else {
        /*var player = helper.makeMockPlayer();
        *///?}
        player.setYRot(0); // facing south: the back of the block is its south half
        ItemStack stack = new ItemStack(block);
        int x = 0;
        for (boolean ceiling : new boolean[] { false, true }) {
            // looking straight down places on the floor, straight up on the ceiling
            player.setXRot(ceiling ? -90 : 90);
            for (boolean back : new boolean[] { true, false }) {
                BlockPos pos = new BlockPos(x++, ceiling ? 2 : 1, 2);
                if (ceiling)
                    helper.setBlock(pos.above(), Blocks.STONE.defaultBlockState());
                BlockPos abs = helper.absolutePos(pos);
                Vec3 at = new Vec3(abs.getX() + 0.5, abs.getY() + (ceiling ? 1 : 0), abs.getZ() + (back ? 0.8 : 0.2));
                BlockHitResult hit = new BlockHitResult(at, ceiling ? Direction.DOWN : Direction.UP,
                        ceiling ? abs.above() : abs.below(), false);
                BlockState state = block.getStateForPlacement(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
                AttachFace face = ceiling ? AttachFace.CEILING : AttachFace.FLOOR;
                check(state != null && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == face,
                        "Not placed on the " + face + ": " + state);
                check(state.getValue(PanelBlock.HALF) == (back ? Half.TOP : Half.BOTTOM), "Wrong half on the " + face
                        + " for a click at the " + (back ? "back" : "front") + ": " + state.getValue(PanelBlock.HALF));
                helper.setBlock(pos, state);
                AABB box = bounds(helper, pos);
                if (back)
                    check(Math.abs(box.minZ - 0.5) < EPS && Math.abs(box.maxZ - 1) < EPS, face + " back half console not at the back: " + box);
                else
                    check(box.minZ < EPS && Math.abs(box.maxZ - 0.5) < EPS, face + " front half console not at the front: " + box);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void halfConsolesJoinSideBySideOnly(GameTestHelper helper) {
        floor(helper);
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(2, 1, 1), behind = new BlockPos(1, 1, 2), whole = new BlockPos(0, 1, 1);
        helper.setBlock(a, onFloor(CCContent.HALF_CONTROL_PANEL.getDefaultState()));
        helper.setBlock(b, onFloor(CCContent.HALF_CONTROL_PANEL.getDefaultState()));
        helper.setBlock(behind, onFloor(CCContent.HALF_CONTROL_PANEL.getDefaultState()));
        helper.setBlock(whole, onFloor(CCContent.CONTROL_PANEL.getDefaultState()));
        // the same flat shape everywhere, so only the depth and the block tell them apart
        for (BlockPos pos : new BlockPos[] { a, b, behind, whole }) {
            console(helper, pos).setShape(ConsoleShape.FLAT);
            console(helper, pos).markLayoutChanged();
        }
        helper.runAfterDelay(2, () -> {
            BlockState state = helper.getBlockState(a);
            check(PanelBlock.connected(state, PanelBlock.CONNECT_E), "Two half consoles side by side did not join");
            check(!PanelBlock.connected(state, PanelBlock.CONNECT_S), "A half console joined the one behind it across the empty half");
            check(!PanelBlock.connected(state, PanelBlock.CONNECT_W), "A half console joined a whole one");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public void aBlueprintFitsAHalfConsoleOnlyIfItsPartsDo(GameTestHelper helper) {
        floor(helper);
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, onFloor(CCContent.HALF_CONTROL_PANEL.getDefaultState()));
        PanelBlockEntity half = console(helper, pos);
        var registries = helper.getLevel().registryAccess();
        //? if >=1.21 {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        //?} else {
        /*var player = helper.makeMockPlayer();
        *///?}
        player.getAbilities().instabuild = true;
        player.setShiftKeyDown(true);

        PanelLayout low = new PanelLayout();
        PanelElement deep = PanelElements.BUTTON.create();
        deep.setPos(2, 11);
        low.addElement(deep);
        ItemStack blueprint = new ItemStack(CCContent.PANEL_BLUEPRINT.get());
        PanelBlueprintItem.setDesign(blueprint, low, registries);
        PanelBlueprintItem.useOnPanel(blueprint, helper.getLevel(), helper.absolutePos(pos), player);
        check(half.getLayout().isEmpty(), "A design reaching past the half face was built");

        PanelLayout high = new PanelLayout();
        PanelElement shallow = PanelElements.BUTTON.create();
        shallow.setPos(2, 2);
        high.addElement(shallow);
        PanelBlueprintItem.setDesign(blueprint, high, registries);
        PanelBlueprintItem.useOnPanel(blueprint, helper.getLevel(), helper.absolutePos(pos), player);
        check(half.getLayout().elementCount() == 1, "A design that fits was refused");
        check(half.getLayout().isHalf(), "The pasted design lost the half face");
        helper.succeed();
    }
}
