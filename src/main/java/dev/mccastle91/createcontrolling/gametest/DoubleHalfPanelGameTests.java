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

    static Player player(GameTestHelper helper) {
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
        return PanelBlock.addPiece(helper.getLevel(), player, InteractionHand.MAIN_HAND,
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
        check(first.consoles().size() == 2, "Block is not double: " + state);
        PanelBlockEntity second = first.piece(2);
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
        addSwitch.putInt(PanelEditOps.KEY_PIECE, 2);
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
                    check(saved.contains(PanelBlockEntity.TAG_PIECES), "Second console not saved");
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
        PanelBlockEntity second = first.piece(2);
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
        check(state.is(block) && console(helper, pos).consoles().size() == 1, "Block gone or still double: " + state);
        check(state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.SOUTH, "The one left is not the second: " + state);
        PanelBlockEntity left = console(helper, pos);
        check(left.slot() == 2 && left.getLayout().elementCount() == 2, "The second console's parts are not what is left");
        check(left.collisionShape().bounds().minZ > 0.5 - EPS, "What is left is not in the south half: " + left.collisionShape().bounds());
        check(player.isCreative() || player.getInventory().countItem(CCContent.HALF_CONTROL_PANEL.get().asItem()) == 1,
                "The wrench gave back no console");

        check(addOnFloor(helper, player, pos, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()), 0.5, 0.25), "No new second console");
        check(left.piece(1) != null && left.piece(2) == left, "New second console missing");
        BlockHitResult onSecond = new BlockHitResult(Vec3.atLowerCornerOf(abs).add(0.5, 0.125, 0.25), Direction.UP, abs, false);
        block.onSneakWrenched(helper.getBlockState(pos), new UseOnContext(player, InteractionHand.MAIN_HAND, onSecond));
        check(!(console(helper, pos).consoles().size() == 2) && console(helper, pos).getLayout().elementCount() == 2,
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
        check(PanelBlock.addPiece(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(wallAbs).add(0.5, 0.25, 0), Direction.NORTH, wallAbs, false)),
                "The wall console's other half took no console");
        PanelBlockEntity wallConsole = console(helper, onWall);
        check(wallConsole.piece(2) != null && wallConsole.piece(2).getBlockState().getValue(PanelBlock.HALF) == Half.BOTTOM
                        && wallConsole.piece(2).getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.NORTH,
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
        check(PanelBlock.addPiece(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(roofAbs).add(0.5, 0, 0.75), Direction.DOWN, roofAbs, false)),
                "The ceiling console's other half took no console");
        PanelBlockEntity ceilingConsole = console(helper, hanging);
        check(ceilingConsole.piece(2) != null
                        && ceilingConsole.piece(2).getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.SOUTH,
                "Second ceiling console does not face the other way");
        AABB ceilingBox = ceilingConsole.collisionShape().bounds();
        check(ceilingBox.minZ < EPS && ceilingBox.maxZ > 1 - EPS, "Ceiling bodies do not fill the block: " + ceilingBox);

        BlockPos copycat = new BlockPos(3, 1, 3);
        PanelBlockEntity firstCopy = placeHalf(helper, CCContent.COPYCAT_HALF_CONTROL_PANEL.get(), copycat);
        check(addOnFloor(helper, player, copycat, new ItemStack(CCContent.COPYCAT_HALF_CONTROL_PANEL.get()), 0.5, 0.75),
                "The copycat's other half took no console");
        check(!addOnFloor(helper, player, new BlockPos(1, 1, 1), new ItemStack(CCContent.COPYCAT_HALF_CONTROL_PANEL.get()), 0.5, 0.75),
                "A console went into an empty block");
        PanelBlockEntity secondCopy = firstCopy.piece(2);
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
        check(!a.piece(2).getBlockState().getValue(PanelBlock.CONNECT_W) && !a.piece(2).getBlockState().getValue(PanelBlock.CONNECT_E),
                "A second console joined a half that is empty");
        check(addOnFloor(helper, player, east, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()), 0.5, 0.75), "No second console in the east block");
        check(a.piece(2).getBlockState().getValue(PanelBlock.CONNECT_W), "Second consoles not joined (west block)");
        check(b.piece(2).getBlockState().getValue(PanelBlock.CONNECT_E), "Second consoles not joined (east block)");
        check(helper.getBlockState(west).getValue(PanelBlock.CONNECT_E) && helper.getBlockState(east).getValue(PanelBlock.CONNECT_W),
                "First consoles came apart");
        check(PanelBlock.joinedConsoles(helper.getLevel(), helper.absolutePos(west), 8).size() == 2, "Joined group is not two");
        helper.succeed();
    }

    /** A double block on a floor at {@code pos}: the first console faces north, the second south. */
    private static PanelBlockEntity placeDouble(GameTestHelper helper, Block block, BlockPos pos, Half half) {
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(pos, block.defaultBlockState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH)
                .setValue(PanelBlock.HALF, half));
        check(addOnFloor(helper, player(helper), pos, new ItemStack(block), 0.5, half == Half.TOP ? 0.75 : 0.25),
                "The free half took no console");
        return console(helper, pos);
    }

    private static UseOnContext wrenchAt(Player player, BlockPos abs, double z) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(abs).add(0.5, 0.125, z), Direction.UP, abs, false));
    }

    /** Both consoles set down from the same design: each part must still be told apart from its double. */
    @GameTest(template = EMPTY)
    public void theSameDesignTwiceKeepsItsPartsApart(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());
        PanelBlockEntity first = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), pos);
        SwitchElement lever = add(first, PanelElements.TOGGLE_SWITCH.create(), 3, 2, FrequencyPair.EMPTY);
        ItemStack copy = new ItemStack(CCContent.HALF_CONTROL_PANEL.get());
        first.writeToItem(copy);
        check(addOnFloor(helper, player(helper), pos, copy, 0.5, 0.75), "The free half took no console");
        PanelBlockEntity second = first.piece(2);
        PanelElement other = second.getLayout().elements().get(0);
        check(first.getLayout().elementById(lever.id()).isPresent(), "The console that was there got new ids");
        check(first.holding(other.id()) == second, "The second console's switch is taken for the first's");

        // a blueprint of the second drawn onto the first: again the same parts
        first.setLayout(dev.mccastle91.createcontrolling.panel.PanelLayout.load(
                second.getLayout().save(helper.getLevel().registryAccess()), helper.getLevel().registryAccess()));
        check(first.getLayout().elementCount() == 1, "The design was not taken over");
        check(first.holding(other.id()) == second, "A pasted design took the other console's ids");
        helper.succeed();
    }

    /** What carries a console tells it that it moved: both consoles then hear from the new place. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public void aCarriedSecondConsoleLosesALinkOutOfRange(GameTestHelper helper) {
        FrequencyPair frequency = freq(Items.PRISMARINE_SHARD, Items.RABBIT_HIDE);
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());
        PanelBlockEntity sender = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), pos);
        SwitchElement lever = add(sender, PanelElements.TOGGLE_SWITCH.create(), 3, 2, frequency);

        BlockPos near = helper.absolutePos(pos);
        BlockPos[] at = { near };
        boolean[] alive = { true };
        BlockState state = CCContent.HALF_CONTROL_PANEL.getDefaultState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR);
        PanelBlockEntity carried = (PanelBlockEntity) CCContent.HALF_CONTROL_PANEL.get().newBlockEntity(BlockPos.ZERO, state);
        carried.setHost(new dev.mccastle91.createcontrolling.panel.ConsoleHost() {
            @Override
            public BlockPos position() {
                return at[0];
            }

            @Override
            public void sync() {
            }

            @Override
            public void changed() {
            }

            @Override
            public boolean alive() {
                return alive[0];
            }
        });
        carried.addPiece(state.setValue(PanelBlock.HALF, Half.BOTTOM));
        carried.setLevel(helper.getLevel());
        LampElement one = add(carried, PanelElements.LAMP.create(), 3, 2, frequency);
        LampElement two = add(carried.piece(2), PanelElements.LAMP.create(), 3, 2, frequency);
        helper.startSequence()
                .thenExecuteAfter(2, () -> check(sender.clickElement(lever.id(), 1f, 1f, false), "The switch did not move"))
                .thenWaitUntil(() -> check(one.receivedStrength() == 15 && two.receivedStrength() == 15, "The lamps did not light"))
                .thenExecute(() -> {
                    at[0] = near.offset(100000, 0, 0);
                    carried.linkPositionChanged();
                    int first = one.receivedStrength(), second = two.receivedStrength();
                    alive[0] = false;
                    carried.unloadLinkPorts();
                    carried.piece(2).unloadLinkPorts();
                    check(first == 0, "The first console still hears a link out of range");
                    check(second == 0, "The second console still hears a link out of range");
                })
                .thenSucceed();
    }

    /** Two slopes back to back: a click on the near one never reaches a part on the far one. */
    @GameTest(template = EMPTY)
    public void theNearConsoleHidesThePartsBehindIt(GameTestHelper helper) {
        PanelBlockEntity first = placeDouble(helper, CCContent.HALF_CONTROL_PANEL.get(), new BlockPos(2, 1, 2), Half.BOTTOM);
        PanelBlockEntity second = first.piece(2);
        for (PanelBlockEntity one : first.consoles())
            one.setShape(dev.mccastle91.createcontrolling.panel.ConsoleShape.of(45, 1));
        ButtonElement far = add(second, PanelElements.BUTTON.create(), 6, 2, FrequencyPair.EMPTY);
        Vec3 part = PanelFaceGeometry.of(second.getBlockState(), second.shape())
                .point(far.x() + far.width() / 2, far.y() + far.depth() / 2, far.height() / 2);
        java.util.function.Function<Vec3, Boolean> reaches = from -> dev.mccastle91.createcontrolling.panel.ConsolePicker
                .pick(first, part.add(from), from.scale(-1), PanelElement::takesClicks).isPresent();
        // the first console's player stands south, the second's north
        check(reaches.apply(new Vec3(0, 0.5, -1.5)), "The part can't be aimed at from its own side");
        check(!reaches.apply(new Vec3(0, 0.15, 1.5)), "A part was picked through the console in front of it");
        check(reaches.apply(new Vec3(0, 2.5, 0.4)), "The part can't be aimed at from above");
        helper.succeed();
    }

    /** The back wall of the taller console stands exactly on the line between the two halves. */
    @GameTest(template = EMPTY)
    public void theTallerConsolesBackWallIsItsOwn(GameTestHelper helper) {
        for (Half half : Half.values()) {
            BlockPos pos = new BlockPos(half == Half.TOP ? 1 : 3, 1, 2);
            PanelBlockEntity first = placeDouble(helper, CCContent.HALF_CONTROL_PANEL.get(), pos, half);
            PanelBlockEntity second = first.piece(2);
            for (PanelBlockEntity taller : first.consoles()) {
                for (PanelBlockEntity one : first.consoles())
                    one.setShape(dev.mccastle91.createcontrolling.panel.ConsoleShape.of(0, one == taller ? 12 : 2));
                for (double off : new double[] { 0, 1e-7, -1e-7 })
                    check(first.consoleAt(new Vec3(0.5, 0.5, 0.5 + off)) == taller,
                            half + ": the wall of the " + (taller == second ? "second" : "first") + " console is taken for the other's");
            }
        }
        helper.succeed();
    }

    /** Create's Schematicannon has to be given both consoles it prints. */
    @GameTest(template = EMPTY)
    public void aSchematicPaysForBothConsoles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        for (Block block : new Block[] { CCContent.HALF_CONTROL_PANEL.get(), CCContent.COPYCAT_HALF_CONTROL_PANEL.get(),
                CCContent.CONTROL_PANEL.get() }) {
            check(paidFor(block.defaultBlockState(), null, block) == 1, "A single console should cost one: " + block);
            helper.setBlock(pos, Blocks.AIR.defaultBlockState());
            if (block == CCContent.CONTROL_PANEL.get())
                continue;
            PanelBlockEntity first = placeDouble(helper, block, pos, Half.TOP);
            BlockState state = helper.getBlockState(pos);
            check(paidFor(state, first, block) == 2, "Two consoles in a block should cost two: " + block);

            // and it gets both of them, blank as every printed console is
            add(first.piece(2), PanelElements.LAMP.create(), 3, 2, FrequencyPair.EMPTY);
            CompoundTag data = com.simibubi.create.foundation.utility.BlockHelper.prepareBlockEntityData(
                    //? if >=1.21
                    helper.getLevel(),
                    state, first);
            BlockPos printed = pos.east();
            com.simibubi.create.foundation.utility.BlockHelper.placeSchematicBlock(helper.getLevel(), state,
                    helper.absolutePos(printed), new ItemStack(block), data);
            PanelBlockEntity copy = console(helper, printed);
            check(copy.consoles().size() == 2 && copy.piece(2).getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING)
                    == first.piece(2).getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING), "The second console was not printed: " + block);
            check(copy.piece(2).getLayout().elementCount() == 0, "A printed console came with parts nobody paid for: " + block);
            helper.setBlock(printed, Blocks.AIR.defaultBlockState());
        }
        helper.succeed();
    }

    static int paidFor(BlockState state, PanelBlockEntity console, Block block) {
        int count = 0;
        for (var needed : com.simibubi.create.content.schematics.requirement.ItemRequirement.of(state, console).getRequiredItems())
            if (needed.stack.is(block.asItem()))
                count += needed.stack.getCount();
        return count;
    }

    //? if neoforge {
    private static final net.neoforged.bus.api.IEventBus EVENTS = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
    //?} else {
    /*private static final net.minecraftforge.eventbus.api.IEventBus EVENTS = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
    *///?}

    /** Where another mod (a land claim) refuses block changes; the game tests of one run share the event bus. */
    private static final java.util.Set<BlockPos> CLAIMED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static boolean claiming;

    //? if neoforge {
    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (CLAIMED.contains(event.getPos()))
            event.setCanceled(true);
    }

    private static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (CLAIMED.contains(event.getPos())
                || event instanceof net.neoforged.neoforge.event.level.BlockEvent.EntityMultiPlaceEvent several
                && several.getReplacedBlockSnapshots().stream().anyMatch(one -> CLAIMED.contains(one.getPos())))
            event.setCanceled(true);
    }
    //?} else {
    /*private static void onBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        if (CLAIMED.contains(event.getPos()))
            event.setCanceled(true);
    }

    private static void onPlace(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (CLAIMED.contains(event.getPos())
                || event instanceof net.minecraftforge.event.level.BlockEvent.EntityMultiPlaceEvent several
                && several.getReplacedBlockSnapshots().stream().anyMatch(one -> CLAIMED.contains(one.getPos())))
            event.setCanceled(true);
    }
    *///?}

    static void unclaim(BlockPos abs) {
        CLAIMED.remove(abs);
    }

    static void claim(BlockPos abs) {
        if (!claiming) {
            claiming = true;
            EVENTS.addListener(DoubleHalfPanelGameTests::onBreak);
            EVENTS.addListener(DoubleHalfPanelGameTests::onPlace);
        }
        CLAIMED.add(abs);
    }

    @GameTest(template = EMPTY)
    public void aClaimKeepsTheWrenchFromTakingOneOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity first = placeDouble(helper, CCContent.HALF_CONTROL_PANEL.get(), pos, Half.TOP);
        BlockPos abs = helper.absolutePos(pos);
        Player player = player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllItems.WRENCH.get()));
        player.setShiftKeyDown(true);
        WrenchablePanelBlock block = (WrenchablePanelBlock) helper.getBlockState(pos).getBlock();
        claim(abs);
        block.onSneakWrenched(helper.getBlockState(pos), wrenchAt(player, abs, 0.75));
        CLAIMED.remove(abs);
        check((console(helper, pos).consoles().size() == 2) && first.piece(2) != null, "A console was taken out of a claimed block");
        check(player.getInventory().countItem(CCContent.HALF_CONTROL_PANEL.get().asItem()) == 0, "The wrench gave a console away");
        helper.succeed();
    }

    /** As the game uses an item on a block, after the block itself has had the click. */
    private static net.minecraft.world.InteractionResult useItem(Player player, ItemStack stack, BlockPos below, double x, double z) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(
                Vec3.atLowerCornerOf(below).add(x, 1, z), Direction.UP, below, false)));
    }

    @GameTest(template = EMPTY)
    public void aClaimKeepsASecondConsoleOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());
        PanelBlockEntity first = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), pos);
        ButtonElement button = add(first, PanelElements.BUTTON.create(), 2, 2, FrequencyPair.EMPTY);
        BlockPos abs = helper.absolutePos(pos);
        Player player = player(helper);
        ItemStack stack = new ItemStack(CCContent.HALF_CONTROL_PANEL.get(), 2);
        claim(abs);
        useItem(player, stack, abs.below(), 0.5, 0.75);
        CLAIMED.remove(abs);
        check(!(console(helper, pos).consoles().size() == 2), "A console went into a claimed block");
        check(player.getMainHandItem().getCount() == 2, "A refused console was used up");
        check(console(helper, pos).getLayout().elementById(button.id()).isPresent(), "The first console lost its parts");
        useItem(player, player.getMainHandItem(), abs.below(), 0.5, 0.75);
        check((console(helper, pos).consoles().size() == 2), "Outside a claim the item should add the second console");
        check(player.getMainHandItem().getCount() == 1, "One console should be used up, "
                + player.getMainHandItem().getCount() + " left");
        check(console(helper, pos).getLayout().elementById(button.id()).isPresent() && console(helper, pos).piece(2) != null,
                "The two consoles are not both there");
        helper.succeed();
    }

    /** A claim next door refuses a change to its own block only: the piece is added and paid for all the same. */
    @GameTest(template = EMPTY)
    public void aNeighboursClaimDoesNotGiveThePieceBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2), beside = pos.east();
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());
        // in line with the console to come, so the claimed block's own state changes as the two join
        helper.setBlock(beside, CCContent.HALF_CONTROL_PANEL.getDefaultState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.SOUTH)
                .setValue(PanelBlock.HALF, Half.TOP));
        PanelBlockEntity alone = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), pos);
        Player player = player(helper);
        claim(helper.absolutePos(beside));
        useItem(player, new ItemStack(CCContent.HALF_CONTROL_PANEL.get(), 2), helper.absolutePos(pos.below()), 0.5, 0.75);
        CLAIMED.remove(helper.absolutePos(beside));
        check(alone.consoles().size() == 2, "The neighbour's claim kept the console out");
        check(player.getMainHandItem().getCount() == 1, "The console was added for free");
        check(helper.getBlockState(beside).getValue(PanelBlock.CONNECT_E), "The two did not join: " + helper.getBlockState(beside));
        helper.succeed();
    }

    /** The first console wrenched out next to a claim: it is in the player's hands or in the block, never both. */
    @GameTest(template = EMPTY)
    public void aNeighboursClaimDoesNotDoubleTheConsoleTaken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2), beside = pos.east();
        placeDouble(helper, CCContent.HALF_CONTROL_PANEL.get(), pos, Half.TOP);
        placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), beside);
        PanelBlock.refreshConnections(helper.getLevel(), helper.absolutePos(pos));
        check(PanelBlock.connected(helper.getBlockState(beside), PanelBlock.CONNECT_E)
                || PanelBlock.connected(helper.getBlockState(beside), PanelBlock.CONNECT_W), "The neighbour is not joined");
        Player player = player(helper);
        player.setShiftKeyDown(true);
        ItemStack wrench = new ItemStack(AllItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        claim(helper.absolutePos(beside));
        wrench.useOn(wrenchAt(player, helper.absolutePos(pos), 0.25));
        CLAIMED.remove(helper.absolutePos(beside));
        int held = player.getInventory().countItem(CCContent.HALF_CONTROL_PANEL.get().asItem());
        int standing = console(helper, pos).consoles().size();
        check(held == (player.isCreative() ? 0 : 1) && standing == 1, held + " in hand and " + standing + " in the block, of two consoles");
        helper.succeed();
    }

    /** The block a console stands on gets the click first, as it does before any block is placed. */
    @GameTest(template = EMPTY)
    public void theBlockClickedOnComesFirst(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos.below(), Blocks.CRAFTING_TABLE.defaultBlockState());
        placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), pos);
        BlockPos below = helper.absolutePos(pos.below());
        Player player = player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()));
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(below).add(0.5, 1, 0.75), Direction.UP, below, false);
        //? if neoforge {
        var event = net.neoforged.neoforge.common.CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, below, hit);
        //?} else {
        /*var event = net.minecraftforge.common.ForgeHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, below, hit);
        *///?}
        check(!event.isCanceled() && !(console(helper, pos).consoles().size() == 2),
                "The console was added before the crafting table had the click");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void takingOutAGlowingCopycatPutsItsLightOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity first = placeDouble(helper, CCContent.COPYCAT_HALF_CONTROL_PANEL.get(), pos, Half.TOP);
        first.piece(2).setMaterial(Blocks.GLOWSTONE.defaultBlockState(), new ItemStack(Items.GLOWSTONE));
        BlockPos abs = helper.absolutePos(pos);
        check(helper.getBlockState(pos).getLightEmission(helper.getLevel(), abs) == 15, "The glowstone copy gives no light");
        PanelBlock.takePiece(helper.getLevel(), abs, first.piece(2));
        check(helper.getBlockState(pos).getLightEmission(helper.getLevel(), abs) == 0, "The light stayed after its console was taken out");
        helper.succeed();
    }

    /** A joined copy's connected texture asks for the block its own neighbour copies, not the other half's. */
    @GameTest(template = EMPTY)
    public void eachCopycatShowsTheBlockItCopies(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity first = placeDouble(helper, CCContent.COPYCAT_HALF_CONTROL_PANEL.get(), pos, Half.TOP);
        PanelBlockEntity second = first.piece(2);
        first.setMaterial(Blocks.OAK_PLANKS.defaultBlockState(), new ItemStack(Items.OAK_PLANKS));
        second.setMaterial(Blocks.GLASS.defaultBlockState(), new ItemStack(Items.GLASS));
        BlockPos abs = helper.absolutePos(pos);
        BlockState state = helper.getBlockState(pos);
        check(state.getAppearance(helper.getLevel(), abs, Direction.UP, state, abs.east()).is(Blocks.OAK_PLANKS),
                "The first console does not show its planks");
        check(state.getAppearance(helper.getLevel(), abs, Direction.UP, second.getBlockState(), abs.east()).is(Blocks.GLASS),
                "The second console does not show its glass");
        helper.succeed();
    }

    /** A computer can name either console of a block, though both are at the same place. */
    @GameTest(template = EMPTY)
    public void aComputerTellsTheTwoApart(GameTestHelper helper) {
        PanelBlockEntity first = placeDouble(helper, CCContent.HALF_CONTROL_PANEL.get(), new BlockPos(2, 1, 2), Half.TOP);
        PanelBlockEntity second = first.piece(2);
        for (PanelBlockEntity one : first.consoles())
            check(dev.mccastle91.createcontrolling.compat.computercraft.ConsoleGroup.select(first,
                    dev.mccastle91.createcontrolling.compat.computercraft.ConsoleGroup.describe(one)) == one,
                    "The table of the " + (one == second ? "second" : "first") + " console selects the other one");
        helper.succeed();
    }

    /** On floors and ceilings the second console faces as one placed on its own would: the way the player looks. */
    @GameTest(template = EMPTY)
    public void theSecondConsoleFacesTheWayThePlayerLooks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos.below(), Blocks.STONE.defaultBlockState());
        for (Half half : Half.values())
            for (boolean sameWay : new boolean[] { true, false }) {
                String which = half + (sameWay ? ", same way" : ", turned round");
                helper.setBlock(pos, Blocks.AIR.defaultBlockState());
                PanelBlockEntity first = placeHalf(helper, CCContent.HALF_CONTROL_PANEL.get(), pos);
                if (half == Half.BOTTOM) {
                    helper.setBlock(pos, Blocks.AIR.defaultBlockState());
                    helper.setBlock(pos, CCContent.HALF_CONTROL_PANEL.getDefaultState()
                            .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                            .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH)
                            .setValue(PanelBlock.HALF, half));
                    first = console(helper, pos);
                }
                Player player = player(helper);
                // a little off north or south, as players stand
                player.setYRot(sameWay ? 150 : 30);
                check(addOnFloor(helper, player, pos, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()), 0.5,
                        half == Half.TOP ? 0.75 : 0.25), which + ": the free half took no console");
                Direction facing = sameWay ? Direction.NORTH : Direction.SOUTH;
                checkSecond(first, facing, half, which);

                // the same after a save and a load
                CompoundTag saved = first.saveConsole(helper.getLevel().registryAccess());
                PanelBlockEntity loaded = (PanelBlockEntity) CCContent.HALF_CONTROL_PANEL.get()
                        .newBlockEntity(helper.absolutePos(pos), helper.getBlockState(pos));
                loaded.loadDesign(saved, helper.getLevel().registryAccess());
                checkSecond(loaded, facing, half, which + ", loaded");

                // with the first taken out, the second stays as it stood
                BlockPos abs = helper.absolutePos(pos);
                AABB body = first.piece(2).collisionShape().bounds();
                PanelBlock.takePiece(helper.getLevel(), abs, first);
                PanelBlockEntity left = console(helper, pos);
                check(left.getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == facing
                                && left.collisionShape().bounds().equals(body),
                        which + ": the console left over moved or turned: " + left.getBlockState());
            }
        helper.succeed();
    }

    private static void checkSecond(PanelBlockEntity first, Direction facing, Half half, String which) {
        PanelBlockEntity second = first.piece(2);
        check(second != null, which + ": no second console");
        check(second.getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == facing,
                which + ": the second console should face " + facing + ": " + second.getBlockState());
        AABB box = second.collisionShape().bounds();
        check(half == Half.TOP ? box.minZ > 0.5 - EPS : box.maxZ < 0.5 + EPS, which + ": not in the free half: " + box);
    }
}
