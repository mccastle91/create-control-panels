package dev.mccastle91.createcontrolling.gametest;

import com.simibubi.create.AllItems;
import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.compat.create.WrenchablePanelBlock;
import dev.mccastle91.createcontrolling.panel.CostPayer;
import dev.mccastle91.createcontrolling.panel.FrequencyPair;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import dev.mccastle91.createcontrolling.panel.PanelFaceGeometry;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.LampElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.SwitchElement;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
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

import java.util.List;

@GameTestHolder(CreateControlling.MOD_ID)
@PrefixGameTestTemplate(false)
public class DoubleHalfPanelGameTests {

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

    private static FrequencyPair freq(ItemLike first, ItemLike second) {
        return FrequencyPair.of(new ItemStack(first), new ItemStack(second));
    }

    private static Player player(GameTestHelper helper) {
        //? if >=1.21 {
        return helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        //?} else {
        /*return helper.makeMockPlayer();
        *///?}
    }

    private static PanelBlockEntity placeHalf(GameTestHelper helper, Block block, BlockPos pos) {
        helper.setBlock(pos, block.defaultBlockState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH)
                .setValue(PanelBlock.HALF, Half.TOP));
        return console(helper, pos);
    }

    private static boolean addOnFloor(GameTestHelper helper, Player player, BlockPos pos, ItemStack stack, double x, double z) {
        BlockPos below = helper.absolutePos(pos.below());
        Vec3 at = Vec3.atLowerCornerOf(helper.absolutePos(pos)).add(x, 0, z);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return PanelBlock.addTwin(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(at, Direction.UP, below, false));
    }

    private static void clickPart(GameTestHelper helper, BlockPos pos, PanelBlockEntity panel, PanelElement element,
                                  Vec3 standAt) {
        BlockPos abs = helper.absolutePos(pos);
        Vec3 origin = Vec3.atLowerCornerOf(abs);
        PanelFaceGeometry face = PanelFaceGeometry.of(panel.getBlockState(), panel.shape());
        Vec3 target = origin.add(face.point(element.x() + element.width() / 2, element.y() + element.depth() / 2, element.height()));
        BlockHitResult hit = new BlockHitResult(target, Direction.UP, abs, false);
        Player player = player(helper);
        player.setPos(origin.x + standAt.x, origin.y + standAt.y, origin.z + standAt.z);
        //? if >=1.21 {
        var result = helper.getLevel().getBlockState(abs).useWithoutItem(helper.getLevel(), player, hit);
        //?} else {
        /*var result = helper.getLevel().getBlockState(abs).use(helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        *///?}
        check(result.consumesAction(), "Click on " + element.type().id() + " not taken: " + result);
    }

    private static <T extends PanelElement> T add(PanelBlockEntity panel, T element, float x, float y, FrequencyPair frequency) {
        element.setPos(x, y);
        element.setFrequency(frequency);
        panel.getLayout().addElement(element);
        panel.markLayoutChanged();
        return element;
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public void twoHalfConsolesShareABlockBackToBack(GameTestHelper helper) {
        floor(helper);
        BlockPos pos = new BlockPos(1, 1, 1);
        PanelBlockEntity first = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), pos);
        ButtonElement button = add(first, PanelElements.BUTTON.create(), 2, 2, freq(Items.AMETHYST_SHARD, Items.BONE));
        button.setPulseTicks(100);

        BlockPos elsewhere = new BlockPos(3, 1, 3);
        PanelBlockEntity drawn = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), elsewhere);
        LampElement lamp = add(drawn, PanelElements.LAMP.create(), 10, 3, freq(Items.AMETHYST_SHARD, Items.BONE));
        ItemStack item = new ItemStack(CCContent.HALF_CONTROL_PANEL.get());
        drawn.writeToItem(item);
        helper.setBlock(elsewhere, Blocks.AIR.defaultBlockState());

        Player player = player(helper);
        check(!addOnFloor(helper, player, pos, item.copy(), 0.5, 0.25), "A console was added over the first");
        check(!addOnFloor(helper, player, pos, new ItemStack(CCContent.CONTROL_PANEL.get()), 0.5, 0.75),
                "A whole console went into the free half");
        check(addOnFloor(helper, player, pos, item, 0.5, 0.75), "The free half took no console");
        check(item.isEmpty(), "The item was not used up");

        BlockState state = helper.getBlockState(pos);
        check(PanelBlock.isDouble(state), "Block is not double: " + state);
        PanelBlockEntity second = first.twin();
        check(second != null, "No second console");
        check(second.getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.SOUTH,
                "Second console does not face the other way: " + second.getBlockState());
        check(first.getLayout().elementCount() == 1 && second.getLayout().elementCount() == 1,
                "Parts not kept apart: " + first.getLayout().elementCount() + " / " + second.getLayout().elementCount());
        check(second.getLayout().elements().get(0) instanceof LampElement, "Second console lost its design");
        AABB box = console(helper, pos).collisionShape().bounds();
        check(box.minZ < EPS && box.maxZ > 1 - EPS, "Bodies do not fill the block: " + box);

        CompoundTag addSwitch = new CompoundTag();
        addSwitch.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_ADD);
        addSwitch.putString("Type", PanelElements.TOGGLE_SWITCH.id());
        addSwitch.putFloat("X", 3);
        addSwitch.putFloat("Y", 2);
        addSwitch.putBoolean(PanelEditOps.KEY_TWIN, true);
        check(PanelEditOps.apply(first.addressedBy(addSwitch), addSwitch, helper.getLevel().registryAccess(), CostPayer.FREE),
                "Switch refused");
        check(first.getLayout().elementCount() == 1 && second.getLayout().elementCount() == 2, "Edit went to the wrong console");
        SwitchElement lever = (SwitchElement) second.getLayout().elements().stream()
                .filter(part -> part instanceof SwitchElement).findFirst().orElseThrow();
        lever.setFrequency(freq(Items.CACTUS, Items.FEATHER));
        second.markLayoutChanged();
        LampElement firstLamp = add(first, PanelElements.LAMP.create(), 11, 3, freq(Items.CACTUS, Items.FEATHER));
        LampElement secondLamp = (LampElement) second.getLayout().elementById(lamp.id()).orElseThrow();

        helper.startSequence()
                .thenExecuteAfter(2, () -> clickPart(helper, pos, first, button, new Vec3(0.5, 0.3, 2.0)))
                .thenWaitUntil(() -> check(button.isPressed() && secondLamp.receivedStrength() == 15,
                        "Second console's lamp did not light: " + secondLamp.receivedStrength()))
                .thenExecute(() -> clickPart(helper, pos, second, lever, new Vec3(0.5, 0.3, -1.0)))
                .thenWaitUntil(() -> check(lever.isOn() && firstLamp.receivedStrength() == 15,
                        "First console's lamp did not light: " + firstLamp.receivedStrength()))
                .thenExecute(() -> {
                    CompoundTag saved = first.saveConsole(helper.getLevel().registryAccess());
                    check(saved.contains(PanelBlockEntity.TAG_TWIN), "Second console not saved");
                    BlockPos abs = helper.absolutePos(pos);
                    helper.getLevel().destroyBlock(abs, true);
                    List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2));
                    check(drops.size() == 2, "Expected two consoles to drop, got " + drops.size());
                    int parts = 0;
                    for (ItemEntity drop : drops) {
                        check(drop.getItem().is(CCContent.HALF_CONTROL_PANEL.get().asItem()), "Dropped " + drop.getItem());
                        CompoundTag design = dev.mccastle91.createcontrolling.util.McCompat.blockEntityData(drop.getItem());
                        check(design != null, "A dropped console lost its design");
                        parts += design.getCompound(PanelBlockEntity.TAG_LAYOUT).getList("Elements", 10).size();
                    }
                    check(parts == 4, "The two designs hold " + parts + " parts, not 4");
                    drops.forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }

    @GameTest(template = EMPTY)
    public void theWrenchTakesOutOnlyTheConsoleAimedAt(GameTestHelper helper) {
        floor(helper);
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity first = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), pos);
        add(first, PanelElements.BUTTON.create(), 2, 2, FrequencyPair.EMPTY);
        Player player = player(helper);
        check(addOnFloor(helper, player, pos, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()), 0.5, 0.75), "No second console");
        PanelBlockEntity second = first.twin();
        add(second, PanelElements.LAMP.create(), 4, 2, FrequencyPair.EMPTY);
        add(second, PanelElements.LAMP.create(), 8, 2, FrequencyPair.EMPTY);

        BlockPos abs = helper.absolutePos(pos);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllItems.WRENCH.get()));
        player.setShiftKeyDown(true);
        BlockHitResult onFirst = new BlockHitResult(Vec3.atLowerCornerOf(abs).add(0.5, 0.125, 0.25), Direction.UP, abs, false);
        WrenchablePanelBlock block = (WrenchablePanelBlock) helper.getBlockState(pos).getBlock();
        block.onSneakWrenched(helper.getBlockState(pos), new UseOnContext(player, InteractionHand.MAIN_HAND, onFirst));
        BlockState state = helper.getBlockState(pos);
        check(state.is(block) && !PanelBlock.isDouble(state), "Block gone or still double: " + state);
        check(state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.SOUTH, "The one left is not the second: " + state);
        PanelBlockEntity left = console(helper, pos);
        check(left.twin() == null && left.getLayout().elementCount() == 2, "The second console's parts are not what is left");
        check(left.collisionShape().bounds().minZ > 0.5 - EPS, "What is left is not in the south half: " + left.collisionShape().bounds());
        check(player.isCreative() || player.getInventory().countItem(CCContent.HALF_CONTROL_PANEL.get().asItem()) == 1,
                "The wrench gave back no console");

        check(addOnFloor(helper, player, pos, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()), 0.5, 0.25), "No new second console");
        check(left.twin() != null, "New second console missing");
        BlockHitResult onSecond = new BlockHitResult(Vec3.atLowerCornerOf(abs).add(0.5, 0.125, 0.25), Direction.UP, abs, false);
        block.onSneakWrenched(helper.getBlockState(pos), new UseOnContext(player, InteractionHand.MAIN_HAND, onSecond));
        check(!PanelBlock.isDouble(helper.getBlockState(pos)) && console(helper, pos).getLayout().elementCount() == 2,
                "Wrenching the second console took the wrong one");
        player.setShiftKeyDown(false);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void onWallsAndCeilingsAndAsCopycats(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper);

        BlockPos wall = new BlockPos(1, 1, 3);
        helper.setBlock(wall, Blocks.STONE.defaultBlockState());
        helper.setBlock(wall.above(), Blocks.STONE.defaultBlockState());
        BlockPos onWall = wall.north();
        helper.setBlock(onWall, CCContent.HALF_CONTROL_PANEL.getDefaultState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.WALL)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH)
                .setValue(PanelBlock.HALF, Half.TOP));
        BlockPos wallAbs = helper.absolutePos(wall);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()));
        check(PanelBlock.addTwin(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(wallAbs).add(0.5, 0.25, 0), Direction.NORTH, wallAbs, false)),
                "The wall console's other half took no console");
        PanelBlockEntity wallConsole = console(helper, onWall);
        check(wallConsole.twin() != null && wallConsole.twin().getBlockState().getValue(PanelBlock.HALF) == Half.BOTTOM
                        && wallConsole.twin().getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.NORTH,
                "Second wall console not in the bottom half facing out");
        AABB wallBox = wallConsole.collisionShape().bounds();
        check(wallBox.minY < EPS && wallBox.maxY > 1 - EPS, "Wall bodies do not fill the block's height: " + wallBox);

        BlockPos roof = new BlockPos(3, 3, 1);
        helper.setBlock(roof, Blocks.STONE.defaultBlockState());
        BlockPos hanging = roof.below();
        helper.setBlock(hanging, CCContent.HALF_CONTROL_PANEL.getDefaultState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.CEILING)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH)
                .setValue(PanelBlock.HALF, Half.TOP));
        BlockPos roofAbs = helper.absolutePos(roof);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()));
        check(PanelBlock.addTwin(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(roofAbs).add(0.5, 0, 0.75), Direction.DOWN, roofAbs, false)),
                "The ceiling console's other half took no console");
        PanelBlockEntity ceilingConsole = console(helper, hanging);
        check(ceilingConsole.twin() != null
                        && ceilingConsole.twin().getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.SOUTH,
                "Second ceiling console does not face the other way");
        AABB ceilingBox = ceilingConsole.collisionShape().bounds();
        check(ceilingBox.minZ < EPS && ceilingBox.maxZ > 1 - EPS, "Ceiling bodies do not fill the block: " + ceilingBox);

        BlockPos copycat = new BlockPos(3, 1, 3);
        PanelBlockEntity firstCopy = placeHalf(helper, CCContent.COPYCAT_HALF_CONTROL_PANEL.get(), copycat);
        check(addOnFloor(helper, player, copycat, new ItemStack(CCContent.COPYCAT_HALF_CONTROL_PANEL.get()), 0.5, 0.75),
                "The copycat's other half took no console");
        check(!addOnFloor(helper, player, new BlockPos(1, 1, 1), new ItemStack(CCContent.COPYCAT_HALF_CONTROL_PANEL.get()), 0.5, 0.75),
                "A console went into an empty block");
        PanelBlockEntity secondCopy = firstCopy.twin();
        check(secondCopy != null, "No second copycat console");
        firstCopy.setMaterial(Blocks.OAK_PLANKS.defaultBlockState(), new ItemStack(Items.OAK_PLANKS));
        secondCopy.setMaterial(Blocks.GLOWSTONE.defaultBlockState(), new ItemStack(Items.GLOWSTONE));
        check(firstCopy.material().is(Blocks.OAK_PLANKS) && secondCopy.material().is(Blocks.GLOWSTONE), "Copied blocks mixed up");
        check(firstCopy.materialLight() == 15, "The second console's glowstone gives the block no light");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void doubleBlocksSideBySideJoinHalfByHalf(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper);
        BlockPos west = new BlockPos(1, 1, 1), east = new BlockPos(2, 1, 1);
        PanelBlockEntity a = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), west);
        PanelBlockEntity b = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), east);
        check(addOnFloor(helper, player, west, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()), 0.5, 0.75), "No second console in the west block");
        check(helper.getBlockState(east).getValue(PanelBlock.CONNECT_W), "First consoles not joined");
        check(!a.twin().getBlockState().getValue(PanelBlock.CONNECT_W) && !a.twin().getBlockState().getValue(PanelBlock.CONNECT_E),
                "A second console joined a half that is empty");
        check(addOnFloor(helper, player, east, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()), 0.5, 0.75), "No second console in the east block");
        check(a.twin().getBlockState().getValue(PanelBlock.CONNECT_W), "Second consoles not joined (west block)");
        check(b.twin().getBlockState().getValue(PanelBlock.CONNECT_E), "Second consoles not joined (east block)");
        check(helper.getBlockState(west).getValue(PanelBlock.CONNECT_E) && helper.getBlockState(east).getValue(PanelBlock.CONNECT_W),
                "First consoles came apart");
        check(PanelBlock.joinedConsoles(helper.getLevel(), helper.absolutePos(west), 8).size() == 2, "Joined group is not two");
        helper.succeed();
    }
}
