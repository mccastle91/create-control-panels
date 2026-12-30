package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.ConsoleHost;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CornerSize;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import dev.mccastle91.createcontrolling.panel.Quarters;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.SwitchElement;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import com.simibubi.create.AllItems;
import dev.mccastle91.createcontrolling.compat.computercraft.ConsoleGroup;
import dev.mccastle91.createcontrolling.compat.create.WrenchablePanelBlock;
import dev.mccastle91.createcontrolling.panel.FrequencyPair;
import dev.mccastle91.createcontrolling.panel.element.LampElement;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
//? if neoforge {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    private static BlockState half(Block block, Direction facing, Half half) {
        return at(block, facing).setValue(PanelBlock.HALF, half);
    }

    private static BlockState corner(Block block, Direction facing, CornerSize size) {
        return at(block, facing).setValue(PanelBlock.SIZE, size);
    }

    private static BlockState at(Block block, Direction facing) {
        return block.defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing);
    }

    /** Several consoles in one block, put there without a player, all with the same slope. */
    private static PanelBlockEntity mixed(GameTestHelper helper, BlockPos pos, BlockState first, BlockState... extras) {
        helper.setBlock(pos, Blocks.AIR.defaultBlockState());
        helper.setBlock(pos, first);
        PanelBlockEntity panel = console(helper, pos);
        for (BlockState extra : extras)
            check(panel.addPiece(extra) != null, "No room for " + extra);
        for (PanelBlockEntity one : panel.consoles())
            one.setShape(ConsoleShape.of(15, 2f));
        PanelBlock.refreshConnections(helper.getLevel(), helper.absolutePos(pos));
        return panel;
    }

    private static boolean joined(PanelBlockEntity console, BooleanProperty edge) {
        return PanelBlock.connected(console.getBlockState(), edge);
    }

    private static List<PanelBlockEntity> group(GameTestHelper helper, BlockPos pos) {
        return PanelBlock.joinedConsoles(helper.getLevel(), helper.absolutePos(pos), 32);
    }

    /** An empty console of {@code like}'s block, as the game makes one before it reads its data. */
    private static PanelBlockEntity fresh(PanelBlockEntity like) {
        return fresh(like, like.getBlockState());
    }

    private static PanelBlockEntity fresh(PanelBlockEntity like, BlockState state) {
        return (PanelBlockEntity) ((PanelBlock) state.getBlock()).newBlockEntity(like.getBlockPos(), state);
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

    private static final Block HALF = CCContent.HALF_CONTROL_PANEL.get();
    private static final Block OUTER = CCContent.HALF_OUTER_CORNER_PANEL.get();
    private static final Block INNER = CCContent.HALF_INNER_CORNER_PANEL.get();

    /** Two rings of consoles turn the same block: the short corner's inside the long one's. */
    @GameTest(template = EMPTY)
    public void eachPieceOfAMixedBlockJoinsItsOwnRun(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity west = mixed(helper, pos.west(), half(HALF, Direction.NORTH, Half.TOP), half(HALF, Direction.NORTH, Half.BOTTOM));
        PanelBlockEntity north = mixed(helper, pos.north(), half(HALF, Direction.WEST, Half.BOTTOM), half(HALF, Direction.WEST, Half.TOP));
        PanelBlockEntity block = mixed(helper, pos, corner(OUTER, Direction.NORTH, CornerSize.LONG),
                corner(OUTER, Direction.NORTH, CornerSize.SHORT));
        for (PanelBlockEntity one : block.consoles())
            check(joined(one, PanelBlock.CONNECT_W) && joined(one, PanelBlock.CONNECT_N)
                    && !joined(one, PanelBlock.CONNECT_E) && !joined(one, PanelBlock.CONNECT_S), "Wrong edges joined: " + one.getBlockState());
        for (PanelBlockEntity run : List.of(west, west.piece(2)))
            check(joined(run, PanelBlock.CONNECT_E) && !joined(run, PanelBlock.CONNECT_W), "West run: " + run.getBlockState());
        List<PanelBlockEntity> inner = group(helper, pos.west()), outer = group(helper, pos.north());
        check(inner.size() == 3 && inner.contains(west) && inner.contains(block.piece(2)) && inner.contains(north.piece(2)),
                "The short corner's ring is not its own: " + inner.size());
        check(outer.size() == 3 && outer.contains(north) && outer.contains(block) && outer.contains(west.piece(2)),
                "The long corner's ring is not its own: " + outer.size());
        helper.succeed();
    }

    /** Which console the game knows of a block must not decide what the others in it join. */
    @GameTest(template = EMPTY)
    public void aRunGoesPastTheFirstPiece(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity west = mixed(helper, pos.west(), half(HALF, Direction.NORTH, Half.TOP));
        PanelBlockEntity east = mixed(helper, pos.east(), half(HALF, Direction.NORTH, Half.BOTTOM));
        BlockState corner = corner(OUTER, Direction.NORTH, CornerSize.SHORT), console = half(HALF, Direction.NORTH, Half.BOTTOM);
        for (boolean cornerFirst : new boolean[] { true, false }) {
            String what = cornerFirst ? "Corner first" : "Half console first";
            PanelBlockEntity block = cornerFirst ? mixed(helper, pos, corner, console) : mixed(helper, pos, console, corner);
            PanelBlockEntity turning = cornerFirst ? block : block.piece(2), straight = cornerFirst ? block.piece(2) : block;
            check(joined(straight, PanelBlock.CONNECT_E) && joined(east, PanelBlock.CONNECT_W), what + ": the half consoles did not join");
            check(joined(turning, PanelBlock.CONNECT_W) && joined(west, PanelBlock.CONNECT_E), what + ": the corner did not join");
            List<PanelBlockEntity> fromWest = group(helper, pos.west()), fromEast = group(helper, pos.east());
            check(fromWest.size() == 2 && fromWest.contains(turning), what + ": the corner's group is " + fromWest.size());
            check(fromEast.size() == 2 && fromEast.contains(straight), what + ": the half consoles' group is " + fromEast.size());
        }
        helper.succeed();
    }

    /** A corner has the same facing and "half" as a back half console it does not touch; it is no match for it. */
    @GameTest(template = EMPTY)
    public void aGroupDoesNotLeakThroughAMixedBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity asking = mixed(helper, pos, half(HALF, Direction.NORTH, Half.TOP));
        BlockState corner = corner(INNER, Direction.NORTH, CornerSize.SHORT), console = half(HALF, Direction.NORTH, Half.TOP);
        for (boolean cornerFirst : new boolean[] { true, false }) {
            PanelBlockEntity beside = cornerFirst ? mixed(helper, pos.west(), corner, console) : mixed(helper, pos.west(), console, corner);
            PanelBlockEntity straight = cornerFirst ? beside.piece(2) : beside;
            List<PanelBlockEntity> group = group(helper, pos);
            check(group.size() == 2 && group.contains(asking) && group.contains(straight), "The group goes to the wrong console: " + group.size());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aMixedBlocksEdgeCanBeParted(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity west = mixed(helper, pos.west(), half(HALF, Direction.NORTH, Half.TOP));
        PanelBlockEntity east = mixed(helper, pos.east(), half(HALF, Direction.NORTH, Half.BOTTOM));
        PanelBlockEntity block = mixed(helper, pos, corner(OUTER, Direction.NORTH, CornerSize.SHORT), half(HALF, Direction.NORTH, Half.BOTTOM));
        BlockPos abs = helper.absolutePos(pos);
        Vec3 nearEast = Vec3.atLowerCornerOf(abs).add(15.5 / 16, 0.15, 0.75), nearWest = Vec3.atLowerCornerOf(abs).add(0.5 / 16, 0.15, 0.25);
        for (boolean parted : new boolean[] { true, false }) {
            check(((PanelBlock) OUTER).toggleEdge(helper.getLevel(), abs, null, nearEast), "No edge found beside the half console");
            check(joined(block.piece(2), PanelBlock.CONNECT_E) != parted && joined(east, PanelBlock.CONNECT_W) != parted,
                    "The half consoles are " + (parted ? "still joined" : "still parted"));
            check(joined(block, PanelBlock.CONNECT_W) && joined(west, PanelBlock.CONNECT_E), "The corner's edge changed with it");
        }
        check(((PanelBlock) OUTER).toggleEdge(helper.getLevel(), abs, null, nearWest), "No edge found beside the corner");
        check(!joined(block, PanelBlock.CONNECT_W) && !joined(west, PanelBlock.CONNECT_E) && joined(block.piece(2), PanelBlock.CONNECT_E),
                "The corner's edge was not parted");
        helper.succeed();
    }

    /** A copied block's connected texture asks for the block its own neighbour copies. */
    @GameTest(template = EMPTY)
    public void eachPieceShowsItsOwnCopiedBlock(GameTestHelper helper) {
        Block copyHalf = CCContent.COPYCAT_HALF_CONTROL_PANEL.get(), copyCorner = CCContent.COPYCAT_HALF_OUTER_CORNER_PANEL.get();
        BlockPos pos = new BlockPos(2, 1, 2), abs = helper.absolutePos(pos);
        mixed(helper, pos.west(), half(copyHalf, Direction.NORTH, Half.TOP));
        mixed(helper, pos.east(), half(copyHalf, Direction.NORTH, Half.BOTTOM));
        BlockState corner = corner(copyCorner, Direction.NORTH, CornerSize.SHORT), console = half(copyHalf, Direction.NORTH, Half.BOTTOM);
        for (boolean cornerFirst : new boolean[] { true, false }) {
            PanelBlockEntity block = cornerFirst ? mixed(helper, pos, corner, console) : mixed(helper, pos, console, corner);
            (cornerFirst ? block : block.piece(2)).setMaterial(Blocks.OAK_PLANKS.defaultBlockState(), new ItemStack(Blocks.OAK_PLANKS));
            (cornerFirst ? block.piece(2) : block).setMaterial(Blocks.GLASS.defaultBlockState(), new ItemStack(Blocks.GLASS));
            BlockState state = helper.getBlockState(pos);
            check(state.getAppearance(helper.getLevel(), abs, Direction.UP, helper.getBlockState(pos.west()), abs.west()).is(Blocks.OAK_PLANKS),
                    "The run beside the corner sees the wrong block, corner first: " + cornerFirst);
            check(state.getAppearance(helper.getLevel(), abs, Direction.UP, helper.getBlockState(pos.east()), abs.east()).is(Blocks.GLASS),
                    "The run beside the half console sees the wrong block, corner first: " + cornerFirst);
        }
        helper.succeed();
    }

    private static PanelBlockEntity fourShortCorners(GameTestHelper helper, BlockPos pos) {
        return mixed(helper, pos, corner(OUTER, Direction.NORTH, CornerSize.SHORT), corner(OUTER, Direction.EAST, CornerSize.SHORT),
                corner(OUTER, Direction.SOUTH, CornerSize.SHORT), corner(OUTER, Direction.WEST, CornerSize.SHORT));
    }

    @GameTest(template = EMPTY)
    public void aPointBelongsToThePieceStandingThere(GameTestHelper helper) {
        PanelBlockEntity block = fourShortCorners(helper, new BlockPos(2, 1, 2));
        for (PanelBlockEntity piece : block.consoles()) {
            Vec3 centre = Quarters.centre(piece.getBlockState(), Quarters.of(piece.getBlockState()));
            for (double height : new double[] { 0, 0.15, 0.9 })
                check(block.consoleAt(new Vec3(centre.x, height, centre.z)) == piece, "Not the console standing at " + centre + ", " + height + " up");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aPointOverAnEmptyQuarterBelongsToTheNearestPiece(GameTestHelper helper) {
        // the back left and front right quarters
        PanelBlockEntity block = mixed(helper, new BlockPos(2, 1, 2), corner(OUTER, Direction.NORTH, CornerSize.SHORT),
                corner(OUTER, Direction.SOUTH, CornerSize.SHORT));
        check(block.consoleAt(new Vec3(9 / 16.0, 0.1, 3 / 16.0)) == block, "A pixel right of the first console");
        check(block.consoleAt(new Vec3(3 / 16.0, 0.1, 9 / 16.0)) == block, "A pixel in front of the first console");
        check(block.consoleAt(new Vec3(13 / 16.0, 0.1, 7 / 16.0)) == block.piece(2), "A pixel behind the second console");
        check(block.consoleAt(new Vec3(7 / 16.0, 0.1, 13 / 16.0)) == block.piece(2), "A pixel left of the second console");
        helper.succeed();
    }

    /** A switch on that side, at the first spot it fits. */
    static SwitchElement switchOn(PanelBlockEntity console, int side) {
        SwitchElement toggle = PanelElements.TOGGLE_SWITCH.create();
        toggle.setSide(side);
        PanelLayout layout = console.getLayout();
        for (float y = 1; y + toggle.depth() <= layout.faceDepth(side) - 1; y += 0.5f)
            for (float x = 1; x + toggle.width() <= 15; x += 0.5f)
                if (layout.fits(side, x, y, toggle.width(), toggle.depth(), toggle.reach())) {
                    toggle.setPos(x, y);
                    check(layout.addElement(toggle), "The switch was not added to side " + side);
                    return toggle;
                }
        throw new GameTestAssertException("No room for a switch on side " + side + " of " + console.getBlockState());
    }

    @GameTest(template = EMPTY)
    public void clicksReachThePartsOfEveryPiece(GameTestHelper helper) {
        for (Block kind : new Block[] { OUTER, INNER }) {
            PanelBlockEntity block = mixed(helper, new BlockPos(2, 1, 2), corner(kind, Direction.NORTH, CornerSize.LONG),
                    corner(kind, Direction.NORTH, CornerSize.SHORT));
            Map<SwitchElement, PanelBlockEntity> switches = new LinkedHashMap<>();
            for (PanelBlockEntity piece : block.consoles())
                for (int side = 0; side < 2; side++)
                    switches.put(switchOn(piece, side), piece);
            for (SwitchElement aimed : switches.keySet()) {
                String which = kind + ", slot " + switches.get(aimed).slot() + ", side " + aimed.side();
                CornerGameTests.clickPart(helper, switches.get(aimed), aimed);
                for (SwitchElement each : switches.keySet())
                    check(each.isOn() == (each == aimed), which + ": the click worked slot " + switches.get(each).slot() + ", side " + each.side());
                CornerGameTests.clickPart(helper, switches.get(aimed), aimed);
                check(!aimed.isOn(), which + ": a second click did not turn it off");
            }
        }
        helper.succeed();
    }

    /**
     * One use of an item on the surface consoles stand on: over the quarter
     * {@code x}, {@code z} (0 or 1 each) of the block at {@code pos}, by a
     * player off its {@code px}, {@code pz} corner who looks towards {@code look}.
     */
    private record Click(int x, int z, int px, int pz, Direction look) {
    }

    private static final BlockPos SPOT = new BlockPos(2, 2, 2);

    private static void use(GameTestHelper helper, ItemStack stack, boolean ceiling, Click click) {
        BlockPos abs = helper.absolutePos(SPOT), support = ceiling ? abs.above() : abs.below();
        helper.setBlock(ceiling ? SPOT.above() : SPOT.below(), Blocks.STONE.defaultBlockState());
        Player player = DoubleHalfPanelGameTests.player(helper);
        player.setPos(abs.getX() + (click.px == 1 ? 2.5 : -1.5), abs.getY(), abs.getZ() + (click.pz == 1 ? 2.5 : -1.5));
        player.setYRot(click.look.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 at = new Vec3(abs.getX() + (click.x == 1 ? 0.75 : 0.25), abs.getY() + (ceiling ? 1 : 0), abs.getZ() + (click.z == 1 ? 0.75 : 0.25));
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(at, ceiling ? Direction.DOWN : Direction.UP, support, false)));
    }

    /** What the block at {@link #SPOT} covers; fails if two of its consoles cover the same quarter. */
    private static int covered(GameTestHelper helper) {
        int covered = 0;
        for (PanelBlockEntity piece : console(helper, SPOT).consoles()) {
            int quarters = Quarters.of(piece.getBlockState());
            check((covered & quarters) == 0, "Two consoles stand in one place: " + piece.getBlockState());
            covered |= quarters;
        }
        return covered;
    }

    @GameTest(template = EMPTY)
    public void everyMixCanBeBuiltByClicking(GameTestHelper helper) {
        record Step(Block block, Click click) {
        }
        Map<String, List<Step>> mixes = new LinkedHashMap<>();
        // an outer corner's short square is the quarter away from the player, an inner corner's the one nearest
        mixes.put("long and short", List.of(new Step(OUTER, new Click(1, 1, 1, 1, Direction.NORTH)),
                new Step(OUTER, new Click(0, 0, 1, 1, Direction.NORTH))));
        mixes.put("long inner and short outer", List.of(new Step(INNER, new Click(0, 0, 1, 1, Direction.NORTH)),
                new Step(OUTER, new Click(1, 1, 0, 0, Direction.SOUTH))));
        mixes.put("two half consoles", List.of(new Step(HALF, new Click(0, 0, 1, 1, Direction.NORTH)),
                new Step(HALF, new Click(1, 1, 0, 0, Direction.SOUTH))));
        mixes.put("a half console and two short corners", List.of(new Step(HALF, new Click(0, 0, 1, 1, Direction.NORTH)),
                new Step(OUTER, new Click(0, 1, 1, 0, Direction.SOUTH)), new Step(OUTER, new Click(1, 1, 0, 0, Direction.SOUTH))));
        mixes.put("four short corners", List.of(new Step(OUTER, new Click(0, 0, 1, 1, Direction.NORTH)),
                new Step(INNER, new Click(1, 0, 1, 0, Direction.SOUTH)), new Step(OUTER, new Click(1, 1, 0, 0, Direction.SOUTH)),
                new Step(INNER, new Click(0, 1, 0, 1, Direction.NORTH))));
        mixes.put("an offset corner and a half console", List.of(new Step(OUTER, new Click(0, 1, 1, 1, Direction.NORTH)),
                new Step(HALF, new Click(1, 1, 1, 1, Direction.EAST))));
        for (boolean ceiling : new boolean[] { false, true })
            for (Map.Entry<String, List<Step>> mix : mixes.entrySet()) {
                String what = mix.getKey() + (ceiling ? " on a ceiling" : " on a floor");
                helper.setBlock(SPOT, Blocks.AIR.defaultBlockState());
                helper.setBlock(ceiling ? SPOT.below() : SPOT.above(), Blocks.AIR.defaultBlockState());
                int placed = 0;
                for (Step step : mix.getValue()) {
                    ItemStack stack = new ItemStack(step.block, 5);
                    use(helper, stack, ceiling, step.click);
                    placed++;
                    check(stack.getCount() == 4, what + ": click " + placed + " used " + (5 - stack.getCount()));
                    check(console(helper, SPOT).consoles().size() == placed, what + ": click " + placed + " placed no console");
                    check(console(helper, SPOT).consoles().get(placed - 1).getBlockState().is(step.block), what + ": the wrong console at " + placed);
                }
                check(covered(helper) == Quarters.ALL, what + ": covers " + covered(helper));
            }
        helper.succeed();
    }

    private static void checkRefused(GameTestHelper helper, String what, ItemStack stack) {
        checkRefused(helper, what, stack, Quarters.ALL);
    }

    /** Uses the item over each of these quarters, from every side: nothing may change. */
    private static void checkRefused(GameTestHelper helper, String what, ItemStack stack, int quarters) {
        PanelBlockEntity block = console(helper, SPOT);
        BlockState state = helper.getBlockState(SPOT);
        int consoles = block.consoles().size(), count = stack.getCount();
        for (int quarter = 0; quarter < 4; quarter++)
            for (int from = 0; from < 4; from++) {
                if ((quarters & 1 << quarter) == 0)
                    continue;
                use(helper, stack, false, new Click(quarter & 1, quarter >> 1, from & 1, from >> 1, Direction.NORTH));
                check(stack.getCount() == count, what + ": the item was used up");
                check(console(helper, SPOT) == block && block.consoles().size() == consoles, what + ": it went into the block");
                check(helper.getBlockState(SPOT) == state, what + ": the block changed to " + helper.getBlockState(SPOT));
            }
    }

    @GameTest(template = EMPTY)
    public void nothingIsPlacedWhereNothingFits(GameTestHelper helper) {
        // a corner laid out long, with a part on it
        PanelBlockEntity drawn = mixed(helper, new BlockPos(0, 1, 0), corner(OUTER, Direction.NORTH, CornerSize.LONG));
        switchOn(drawn, 0);
        ItemStack designed = new ItemStack(OUTER, 3);
        drawn.writeToItem(designed);

        BlockState back = half(HALF, Direction.NORTH, Half.TOP);
        mixed(helper, SPOT, back);
        for (Block block : new Block[] { HALF, OUTER, INNER })
            checkRefused(helper, block + " where a console stands", new ItemStack(block, 3), Quarters.of(back));
        checkRefused(helper, "A designed long corner beside a half console", designed);
        for (Block block : new Block[] { CCContent.COPYCAT_HALF_CONTROL_PANEL.get(), CCContent.COPYCAT_HALF_OUTER_CORNER_PANEL.get(),
                CCContent.CONTROL_PANEL.get(), CCContent.OUTER_CORNER_PANEL.get(), CCContent.INNER_CORNER_PANEL.get(),
                CCContent.SURFACE_CABINET.get() })
            checkRefused(helper, block + " beside a half console", new ItemStack(block, 3));

        mixed(helper, SPOT, corner(OUTER, Direction.NORTH, CornerSize.LONG), corner(INNER, Direction.SOUTH, CornerSize.SHORT));
        check(covered(helper) == Quarters.ALL, "The block for the test is not full: " + covered(helper));
        for (Block block : new Block[] { HALF, OUTER, INNER })
            checkRefused(helper, block + " into a full block", new ItemStack(block, 3));
        helper.succeed();
    }

    private static final Click[] ROUND = { new Click(0, 0, 1, 1, Direction.NORTH), new Click(1, 0, 0, 1, Direction.NORTH),
            new Click(1, 1, 0, 0, Direction.NORTH), new Click(0, 1, 1, 0, Direction.NORTH) };

    /** As with any block: not into somebody standing there, but beside them. */
    @GameTest(template = EMPTY)
    public void aPieceIsNotPlacedIntoSomebody(GameTestHelper helper) {
        ItemStack stack = new ItemStack(OUTER, 8);
        use(helper, stack, false, ROUND[0]);
        Vec3 over = Quarters.centre(helper.getBlockState(SPOT), 1 << ROUND[1].x + 2 * ROUND[1].z);
        net.minecraft.world.entity.Entity chicken = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.CHICKEN,
                new Vec3(SPOT.getX() + over.x, SPOT.getY(), SPOT.getZ() + over.z));
        use(helper, stack, false, ROUND[1]);
        check(console(helper, SPOT).consoles().size() == 1, "A console went into the chicken");
        check(stack.getCount() == 7, "The console refused was used up");
        use(helper, stack, false, ROUND[2]);
        check(console(helper, SPOT).consoles().size() == 2, "The chicken keeps a console out of the quarter beside it");
        chicken.discard();
        use(helper, stack, false, ROUND[1]);
        check(console(helper, SPOT).consoles().size() == 3, "With the chicken gone there is still no room");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aClaimKeepsEveryLaterPieceOut(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(SPOT);
        ItemStack stack = new ItemStack(OUTER, 8);
        use(helper, stack, false, ROUND[0]);
        for (int i = 1; i < 4; i++) {
            DoubleHalfPanelGameTests.claim(abs);
            use(helper, stack, false, ROUND[i]);
            DoubleHalfPanelGameTests.unclaim(abs);
            check(console(helper, SPOT).consoles().size() == i, "Console " + (i + 1) + " went into a claimed block");
            check(stack.getCount() == 8 - i, "Console " + (i + 1) + " was used up in a claimed block");
            use(helper, stack, false, ROUND[i]);
            check(console(helper, SPOT).consoles().size() == i + 1 && stack.getCount() == 7 - i, "Console " + (i + 1) + " can't be placed at all");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void fourCopiesOfADesignKeepTheirPartsApart(GameTestHelper helper) {
        PanelBlockEntity drawn = mixed(helper, new BlockPos(0, 1, 0), corner(OUTER, Direction.NORTH, CornerSize.SHORT));
        SwitchElement part = switchOn(drawn, 0);
        ItemStack stack = new ItemStack(OUTER, 4);
        drawn.writeToItem(stack);
        for (Click click : ROUND)
            use(helper, stack, false, click);
        check(stack.isEmpty(), "Not every copy was placed: " + stack.getCount() + " left");
        Set<Object> ids = new HashSet<>();
        for (PanelBlockEntity piece : console(helper, SPOT).consoles()) {
            check(piece.getLayout().elements().size() == 1, "A copy lost its part");
            ids.add(piece.getLayout().elements().get(0).id());
        }
        check(ids.size() == 4, "Parts share an id: " + ids);
        check(console(helper, SPOT).getLayout().elements().get(0).id().equals(part.id()), "The first copy's part got another id");
        helper.succeed();
    }

    /** A half console and two short corners, each named after its slot, with a switch of that name on its own frequency. */
    private static PanelBlockEntity threeKinds(GameTestHelper helper) {
        helper.setBlock(SPOT.below(), Blocks.STONE.defaultBlockState());
        PanelBlockEntity block = mixed(helper, SPOT, half(HALF, Direction.NORTH, Half.TOP),
                corner(OUTER, Direction.WEST, CornerSize.SHORT), corner(INNER, Direction.NORTH, CornerSize.SHORT));
        for (PanelBlockEntity piece : block.consoles()) {
            SwitchElement toggle = switchOn(piece, 0);
            toggle.setName("Part " + piece.slot());
            toggle.setFrequency(frequency(piece.slot()));
            piece.setName("Desk " + piece.slot());
            piece.markLayoutChanged();
        }
        return block;
    }

    private static FrequencyPair frequency(int slot) {
        return FrequencyPair.of(new ItemStack(Items.STICK), new ItemStack(slot == 1 ? Items.COAL : slot == 2 ? Items.BONE : Items.APPLE));
    }

    private static final Block[] KINDS = { HALF, OUTER, INNER };

    private static BlockHitResult hitOn(GameTestHelper helper, int slot) {
        BlockState state = console(helper, SPOT).piece(slot).getBlockState();
        for (int quarter = 1; quarter < 16; quarter <<= 1)
            if ((Quarters.of(state) & quarter) != 0) {
                Vec3 centre = Quarters.centre(state, quarter);
                BlockPos abs = helper.absolutePos(SPOT);
                return new BlockHitResult(Vec3.atLowerCornerOf(abs).add(centre.x, 0.1, centre.z), Direction.UP, abs, false);
            }
        throw new GameTestAssertException("No quarters for " + state);
    }

    /** Whether that is the item of the console that had this slot in {@link #threeKinds}, with its design. */
    private static boolean isItemOf(ItemStack stack, int slot) {
        CompoundTag design = McCompat.blockEntityData(stack);
        return stack.is(KINDS[slot - 1].asItem()) && stack.getCount() == 1 && design != null
                && design.toString().contains("Part " + slot) && design.toString().contains("Desk " + slot)
                && !design.contains(PanelBlockEntity.TAG_PIECES);
    }

    /** That the console with this slot is still as {@link #threeKinds} made it. */
    private static void checkKept(GameTestHelper helper, int slot, BlockState was, String what) {
        PanelBlockEntity piece = console(helper, SPOT).piece(slot);
        check(piece != null, what + ": slot " + slot + " is gone");
        check(piece.getBlockState() == was, what + ": slot " + slot + " became " + piece.getBlockState() + ", was " + was);
        check(piece.name().equals("Desk " + slot), what + ": slot " + slot + " is called " + piece.name());
        check(piece.getLayout().elements().size() == 1 && piece.getLayout().elements().get(0).name().equals("Part " + slot),
                what + ": slot " + slot + " has other parts");
    }

    private static void wrench(GameTestHelper helper, Player player, int slot) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllItems.WRENCH.get()));
        player.setShiftKeyDown(true);
        BlockState state = helper.getBlockState(SPOT);
        ((WrenchablePanelBlock) state.getBlock()).onSneakWrenched(state, new UseOnContext(player, InteractionHand.MAIN_HAND, hitOn(helper, slot)));
        player.setShiftKeyDown(false);
    }

    @GameTest(template = EMPTY)
    public void anyPieceCanBeTaken(GameTestHelper helper) {
        for (int slot = 1; slot <= 3; slot++) {
            PanelBlockEntity block = threeKinds(helper);
            BlockState[] states = { null, block.piece(1).getBlockState(), block.piece(2).getBlockState(), block.piece(3).getBlockState() };
            ItemStack taken = PanelBlock.takePiece(helper.getLevel(), helper.absolutePos(SPOT), block.consoleAt(
                    hitOn(helper, slot).getLocation().subtract(Vec3.atLowerCornerOf(helper.absolutePos(SPOT)))));
            check(isItemOf(taken, slot), "Taking slot " + slot + " gave " + taken + " " + McCompat.blockEntityData(taken));
            check(console(helper, SPOT).consoles().size() == 2, "Taking slot " + slot + " left " + console(helper, SPOT).consoles().size());
            for (int other = 1; other <= 3; other++)
                if (other != slot)
                    checkKept(helper, other, states[other], "Slot " + slot + " taken");

            // and by hand, with the wrench
            threeKinds(helper);
            Player player = DoubleHalfPanelGameTests.player(helper);
            wrench(helper, player, slot);
            check(console(helper, SPOT).piece(slot) == null && console(helper, SPOT).consoles().size() == 2,
                    "The wrench did not take slot " + slot);
            boolean given = player.isCreative();
            for (int i = 0; i < player.getInventory().getContainerSize(); i++)
                given |= isItemOf(player.getInventory().getItem(i), slot);
            check(given, "The wrench did not give back the console from slot " + slot);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public void takingTheFirstPieceKeepsTheRest(GameTestHelper helper) {
        PanelBlockEntity block = threeKinds(helper);
        BlockState second = block.piece(2).getBlockState(), third = block.piece(3).getBlockState();
        PanelBlockEntity far = mixed(helper, new BlockPos(0, 1, 0), half(HALF, Direction.NORTH, Half.TOP));
        LampElement[] lamps = new LampElement[4];
        for (int slot = 1; slot <= 3; slot++) {
            lamps[slot] = PanelElements.LAMP.create();
            lamps[slot].setPos(3 * slot, 2);
            lamps[slot].setFrequency(frequency(slot));
            check(far.getLayout().addElement(lamps[slot]), "No room for the lamps");
        }
        far.markLayoutChanged();
        BlockPos abs = helper.absolutePos(SPOT);
        helper.startSequence()
                .thenExecuteAfter(2, () -> block.clickElement(block.getLayout().elements().get(0).id(), 1, 1, false))
                .thenExecuteAfter(3, () -> {
                    check(lamps[1].displayStrength() == 15, "The first console's switch does not light its lamp");
                    check(isItemOf(PanelBlock.takePiece(helper.getLevel(), abs, block), 1), "The wrong item");
                    check(helper.getBlockState(SPOT).is(OUTER), "The next console did not take over: " + helper.getBlockState(SPOT));
                    PanelBlockEntity now = console(helper, SPOT);
                    check(now.slot() == 2 && !now.isExtra() && now.consoles().size() == 2, "The block's first console is slot " + now.slot());
                    checkKept(helper, 2, second, "First one taken");
                    checkKept(helper, 3, third, "First one taken");
                    for (PanelBlockEntity piece : now.consoles())
                        check(piece.clickElement(piece.getLayout().elements().get(0).id(), 1, 1, false), "Slot " + piece.slot() + " can't be switched");
                })
                .thenExecuteAfter(3, () -> {
                    check(lamps[1].displayStrength() == 0, "The console taken out still sends");
                    check(lamps[2].displayStrength() == 15 && lamps[3].displayStrength() == 15, "The consoles left don't send: "
                            + lamps[2].displayStrength() + ", " + lamps[3].displayStrength());
                    PanelBlockEntity now = console(helper, SPOT);
                    PanelBlockEntity copy = fresh(now);
                    copy.loadDesign(now.saveConsole(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
                    check(copy.slot() == 2 && copy.piece(3) != null && copy.piece(3).getBlockState().is(INNER), "They don't save");
                    check(isItemOf(PanelBlock.takePiece(helper.getLevel(), abs, now), 2), "The wrong item from slot 2");
                    check(helper.getBlockState(SPOT).is(INNER) && console(helper, SPOT).slot() == 3, "The last one did not take over");
                    check(isItemOf(PanelBlock.takePiece(helper.getLevel(), abs, console(helper, SPOT)), 3), "The wrong item from slot 3");
                    check(helper.getBlockState(SPOT).isAir(), "The block stayed without a console: " + helper.getBlockState(SPOT));
                })
                .thenExecuteAfter(3, () -> check(lamps[2].displayStrength() == 0 && lamps[3].displayStrength() == 0,
                        "The consoles taken out still send"))
                .thenSucceed();
    }

    @GameTest(template = EMPTY)
    public void aBrokenBlockDropsEveryPiece(GameTestHelper helper) {
        threeKinds(helper);
        BlockPos abs = helper.absolutePos(SPOT);
        helper.getLevel().destroyBlock(abs, true);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(1));
        for (int slot = 1; slot <= 3; slot++) {
            int which = slot;
            check(drops.stream().filter(drop -> isItemOf(drop.getItem(), which)).count() == 1,
                    "Slot " + slot + " did not drop as itself: " + drops.stream().map(ItemEntity::getItem).toList());
        }
        check(drops.size() == 3, "Dropped " + drops.size() + " items");
        drops.forEach(ItemEntity::discard);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void pickingCopiesThePieceAimedAt(GameTestHelper helper) {
        threeKinds(helper);
        for (int slot = 1; slot <= 3; slot++) {
            ItemStack picked = helper.getBlockState(SPOT).getCloneItemStack(hitOn(helper, slot), helper.getLevel(),
                    helper.absolutePos(SPOT), DoubleHalfPanelGameTests.player(helper));
            check(isItemOf(picked, slot), "Picking slot " + slot + " gave " + picked + " " + McCompat.blockEntityData(picked));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aSchematicPaysForEveryPiece(GameTestHelper helper) {
        PanelBlockEntity block = threeKinds(helper);
        for (Block kind : KINDS)
            check(DoubleHalfPanelGameTests.paidFor(block.getBlockState(), block, kind) == 1, "The schematic does not ask for one " + kind);
        mixed(helper, SPOT, corner(OUTER, Direction.NORTH, CornerSize.SHORT), corner(OUTER, Direction.SOUTH, CornerSize.SHORT));
        check(DoubleHalfPanelGameTests.paidFor(helper.getBlockState(SPOT), console(helper, SPOT), OUTER) == 2, "Two of a kind should cost two");
        helper.succeed();
    }

    /** That each console of {@code turned} stands as the one of its slot in {@code expected}: turned the same way, and as large. */
    private static void checkStand(String what, PanelBlockEntity turned, Map<Integer, BlockState> expected) {
        check(turned.consoles().size() == expected.size(), what + ": " + turned.consoles().size() + " consoles");
        for (PanelBlockEntity piece : turned.consoles()) {
            BlockState is = piece.getBlockState(), wanted = expected.get(piece.slot());
            check(is.is(wanted.getBlock()) && Quarters.of(is) == Quarters.of(wanted)
                    && is.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == wanted.getValue(FaceAttachedHorizontalDirectionalBlock.FACING)
                    && is.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == wanted.getValue(FaceAttachedHorizontalDirectionalBlock.FACE)
                    && (!is.hasProperty(PanelBlock.SIZE) || is.getValue(PanelBlock.SIZE) == wanted.getValue(PanelBlock.SIZE))
                    && (!is.hasProperty(PanelBlock.HALF) || is.getValue(PanelBlock.HALF) == wanted.getValue(PanelBlock.HALF)),
                    what + ": slot " + piece.slot() + " stands as " + is + ", not " + wanted);
        }
    }

    private static Map<Integer, BlockState> states(PanelBlockEntity block, java.util.function.UnaryOperator<BlockState> turn) {
        Map<Integer, BlockState> states = new LinkedHashMap<>();
        for (PanelBlockEntity piece : block.consoles())
            states.put(piece.slot(), turn.apply(piece.getBlockState()));
        return states;
    }

    private static List<PanelBlockEntity> arrangements(GameTestHelper helper, AttachFace face) {
        BlockState[][] mixes = {
                { corner(OUTER, Direction.NORTH, CornerSize.LONG), corner(OUTER, Direction.NORTH, CornerSize.SHORT) },
                { half(HALF, Direction.NORTH, Half.TOP), corner(OUTER, Direction.WEST, CornerSize.SHORT), corner(INNER, Direction.NORTH, CornerSize.SHORT) },
                { corner(OUTER, Direction.NORTH, CornerSize.OFFSET), half(HALF, Direction.EAST, Half.TOP) },
                { half(HALF, Direction.EAST, Half.TOP), corner(OUTER, Direction.NORTH, CornerSize.OFFSET) } };
        List<PanelBlockEntity> blocks = new java.util.ArrayList<>();
        for (int i = 0; i < mixes.length; i++) {
            BlockState[] states = mixes[i];
            for (int j = 0; j < states.length; j++)
                states[j] = states[j].setValue(FaceAttachedHorizontalDirectionalBlock.FACE, face);
            BlockPos pos = new BlockPos(i % 2 * 2, 1, i / 2 * 2);
            blocks.add(mixed(helper, pos, states[0], java.util.Arrays.copyOfRange(states, 1, states.length)));
        }
        return blocks;
    }

    /** Structures turn and mirror the world's block, and then give it the data it was saved with. */
    @GameTest(template = EMPTY)
    public void aTurnedOrMirroredCopyKeepsItsArrangement(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
            for (PanelBlockEntity block : arrangements(helper, face)) {
                CompoundTag saved = block.saveConsole(registries);
                for (Mirror mirror : Mirror.values())
                    for (Rotation rotation : Rotation.values()) {
                        PanelBlockEntity copy = fresh(block, block.getBlockState().mirror(mirror).rotate(rotation));
                        copy.loadDesign(saved, registries);
                        String what = face + ", " + mirror + ", " + rotation + ", " + block.getBlockState();
                        Map<Integer, BlockState> expected = states(block, state -> state.mirror(mirror).rotate(rotation));
                        checkStand(what, copy, expected);
                        // and it stays that way when it is saved and loaded, whichever console is first by then
                        PanelBlockEntity again = fresh(copy);
                        again.loadDesign(copy.saveConsole(registries), registries);
                        checkStand(what + ", loaded again", again, expected);
                    }
            }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void mirroringTwiceChangesNothing(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (PanelBlockEntity block : arrangements(helper, AttachFace.FLOOR))
            for (Mirror mirror : Mirror.values()) {
                PanelBlockEntity once = fresh(block, block.getBlockState().mirror(mirror));
                once.loadDesign(block.saveConsole(registries), registries);
                PanelBlockEntity twice = fresh(once, once.getBlockState().mirror(mirror));
                twice.loadDesign(once.saveConsole(registries), registries);
                check(PanelBlock.withJoins(twice.getBlockState(), 0) == PanelBlock.withJoins(block.getBlockState(), 0),
                        mirror + " twice makes " + twice.getBlockState() + " of " + block.getBlockState());
                checkStand(mirror + " twice", twice, states(block, state -> state));
            }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aBlockTurnedInPlaceTurnsItsPieces(GameTestHelper helper) {
        PanelBlockEntity block = threeKinds(helper);
        BlockState was = block.getBlockState();
        Map<Integer, BlockState> expected = states(block, state -> state.rotate(Rotation.CLOCKWISE_90));
        helper.setBlock(SPOT, was.rotate(Rotation.CLOCKWISE_90));
        check(console(helper, SPOT) == block, "The block was replaced, not turned");
        checkStand("Turned in place", block, expected);
        // a client may hear of the turn from the block's data first, and only then from its state
        PanelBlockEntity client = fresh(block, was);
        client.loadDesign(block.saveConsole(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        client.setBlockState(block.getBlockState());
        checkStand("Told of the turn late", client, expected);
        helper.succeed();
    }

    /** A contraption can turn a floor into a wall, where only the two halves above one another are left. */
    @GameTest(template = EMPTY)
    public void aBlockTurnedOntoAWallKeepsBothHalves(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (Direction second : new Direction[] { Direction.NORTH, Direction.SOUTH }) {
            PanelBlockEntity block = mixed(helper, SPOT, half(HALF, Direction.NORTH, Half.TOP),
                    half(HALF, second, second == Direction.NORTH ? Half.BOTTOM : Half.TOP));
            PanelBlockEntity copy = fresh(block, block.getBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.WALL)
                    .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.EAST));
            copy.loadDesign(block.saveConsole(registries), registries);
            BlockState on = copy.piece(2).getBlockState();
            check(on.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == AttachFace.WALL
                    && on.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.EAST
                    && (Quarters.of(on) & Quarters.of(copy.getBlockState())) == 0, "The second console hangs as " + on);
        }
        helper.succeed();
    }

    /** An add-on's block (GitHub issue #25): consoles on the floor, two walls and the ceiling of one block. */
    private static PanelBlockEntity cockpit(GameTestHelper helper) {
        BlockState floor = at(CockpitTestBlock.block, Direction.EAST);
        BlockState wall = floor.setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.WALL);
        PanelBlockEntity block = mixed(helper, SPOT, floor, wall, wall.setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.SOUTH),
                floor.setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.CEILING));
        for (PanelBlockEntity piece : block.consoles())
            piece.setShape(ConsoleShape.FLAT);
        return block;
    }

    /** Clients read a block's pieces from its data the same way. */
    @GameTest(template = EMPTY)
    public void anAddOnsPiecesKeepTheirFacesWhenLoaded(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        PanelBlockEntity block = cockpit(helper), copy = fresh(block);
        copy.loadDesign(block.saveConsole(registries), registries);
        checkStand("Loaded", copy, states(block, state -> state));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void anAddOnsPiecesKeepTheirFacesInATurnedOrMirroredCopy(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        PanelBlockEntity block = cockpit(helper);
        CompoundTag saved = block.saveConsole(registries);
        for (Mirror mirror : Mirror.values())
            for (Rotation rotation : Rotation.values()) {
                PanelBlockEntity copy = fresh(block, block.getBlockState().mirror(mirror).rotate(rotation));
                copy.loadDesign(saved, registries);
                checkStand(mirror + ", " + rotation, copy, states(block, state -> state.mirror(mirror).rotate(rotation)));
            }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void anAddOnsPiecesKeepTheirFacesWhenTurnedInPlace(GameTestHelper helper) {
        PanelBlockEntity block = cockpit(helper);
        Map<Integer, BlockState> expected = states(block, state -> state.rotate(Rotation.CLOCKWISE_90));
        helper.setBlock(SPOT, block.getBlockState().rotate(Rotation.CLOCKWISE_90));
        check(console(helper, SPOT) == block, "The block was replaced, not turned");
        checkStand("Turned in place", block, expected);
        helper.succeed();
    }

    /** With the floor console gone, a wall console is the block's first. */
    @GameTest(template = EMPTY)
    public void takingAnAddOnsPieceKeepsTheOthersOnTheirFaces(GameTestHelper helper) {
        for (int slot = 1; slot <= 4; slot++) {
            PanelBlockEntity block = cockpit(helper);
            Map<Integer, BlockState> expected = states(block, state -> state);
            expected.remove(slot);
            PanelBlock.takePiece(helper.getLevel(), helper.absolutePos(SPOT), block.piece(slot));
            checkStand("Slot " + slot + " taken", console(helper, SPOT), expected);
        }
        helper.succeed();
    }

    /** The add-on API promises setShape alone, so nothing else may be needed for players to see the slope or the world to keep it. */
    @GameTest(template = EMPTY)
    public void aSlopeAnAddOnSetsIsSavedAndSent(GameTestHelper helper) {
        PanelBlockEntity block = fresh(cockpit(helper));
        block.setLevel(helper.getLevel());
        int[] told = new int[2];
        block.setHost(new ConsoleHost() {
            @Override
            public BlockPos position() {
                return block.getBlockPos();
            }

            @Override
            public void sync() {
                told[0]++;
            }

            @Override
            public void changed() {
                told[1]++;
            }

            @Override
            public boolean alive() {
                return true;
            }
        });
        PanelBlockEntity added = block.addPiece(block.getBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.CEILING));
        for (PanelBlockEntity piece : List.of(block, added)) {
            told[0] = told[1] = 0;
            check(piece.setShape(ConsoleShape.FLAT) && piece.shape().isFlat(), "Slot " + piece.slot() + " was not made flat");
            check(told[0] > 0, "Players are not sent the slope of slot " + piece.slot());
            check(told[1] > 0, "The slope of slot " + piece.slot() + " is not saved");
        }
        helper.succeed();
    }

    /** The next corner takes over a block of its own kind: nothing is made anew, and nothing may turn with it. */
    @GameTest(template = EMPTY)
    public void takingOneOfFourAlikeKeepsTheOthers(GameTestHelper helper) {
        for (int slot = 1; slot <= 4; slot++) {
            PanelBlockEntity block = fourShortCorners(helper, SPOT);
            Map<Integer, BlockState> expected = states(block, state -> state);
            expected.remove(slot);
            PanelBlock.takePiece(helper.getLevel(), helper.absolutePos(SPOT), block.piece(slot));
            checkStand("Slot " + slot + " taken", console(helper, SPOT), expected);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aComputerTellsEveryPieceApart(GameTestHelper helper) {
        PanelBlockEntity block = fourShortCorners(helper, SPOT);
        BlockPos abs = helper.absolutePos(SPOT);
        for (PanelBlockEntity piece : block.consoles()) {
            Object slot = ConsoleGroup.describe(piece).get("slot");
            check(piece.slot() == 1 ? slot == null : Integer.valueOf(piece.slot()).equals(slot), "Slot " + piece.slot() + " is described as " + slot);
            check(ConsoleGroup.select(block, ConsoleGroup.describe(piece)) == piece, "The table of slot " + piece.slot() + " selects another console");
        }
        // as Lua sends numbers
        check(ConsoleGroup.select(block, Map.of("x", (double) abs.getX(), "y", (double) abs.getY(), "z", (double) abs.getZ(), "slot", 3.0)) == block.piece(3),
                "Slot 3 is not found by its number");
        Map<String, Object> bare = Map.of("x", abs.getX(), "y", abs.getY(), "z", abs.getZ());
        check(ConsoleGroup.select(block, bare) == block, "A table without a slot is not the first console");

        Map<String, Object> third = ConsoleGroup.describe(block.piece(3));
        PanelBlock.takePiece(helper.getLevel(), abs, block.piece(3));
        String said = null;
        try {
            ConsoleGroup.select(block, third);
        } catch (IllegalArgumentException e) {
            said = e.getMessage();
        }
        check(("No joined console in slot 3 at " + abs.getX() + ", " + abs.getY() + ", " + abs.getZ()).equals(said), "An empty slot says: " + said);

        // slot 2 takes over the block, and the next console added gets slot 1
        PanelBlock.takePiece(helper.getLevel(), abs, console(helper, SPOT).piece(1));
        PanelBlockEntity left = console(helper, SPOT);
        check(left.slot() == 2 && ConsoleGroup.select(left, bare) == left, "Without slot 1 a table without a slot is not the block's first console");
        PanelBlockEntity added = left.addPiece(corner(OUTER, Direction.NORTH, CornerSize.SHORT));
        check(added.slot() == 1, "The new console is in slot " + added.slot());
        for (PanelBlockEntity piece : left.consoles())
            check(ConsoleGroup.select(left, ConsoleGroup.describe(piece)) == piece, "After the change the table of slot " + piece.slot() + " selects another");
        helper.succeed();
    }

    /** A run that goes on from a block's second console: from either end a computer reaches the same consoles. */
    @GameTest(template = EMPTY)
    public void aComputersGroupIsTheSameFromEveryConsole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        PanelBlockEntity west = mixed(helper, pos.west(), half(HALF, Direction.NORTH, Half.TOP));
        PanelBlockEntity east = mixed(helper, pos.east(), half(HALF, Direction.NORTH, Half.BOTTOM));
        PanelBlockEntity block = mixed(helper, pos, corner(OUTER, Direction.NORTH, CornerSize.SHORT), half(HALF, Direction.NORTH, Half.BOTTOM));
        List<PanelBlockEntity> all = List.of(west, east, block, block.piece(2));
        for (PanelBlockEntity from : all) {
            List<PanelBlockEntity> group = ConsoleGroup.of(from);
            check(group.get(0) == from, "The group does not start at the console asked");
            check(group.size() == all.size() && group.containsAll(all), "From " + ConsoleGroup.describe(from) + " a computer reaches "
                    + group.stream().map(ConsoleGroup::describe).toList());
        }
        helper.succeed();
    }

    /** Data with several consoles, put by a command or an edited schematic on a console that shares its block with none. */
    @GameTest(template = EMPTY)
    public void aWholeConsoleTakesNoPieces(GameTestHelper helper) {
        PanelBlockEntity block = fourShortCorners(helper, SPOT);
        CompoundTag data = block.saveConsole(helper.getLevel().registryAccess());
        PanelBlockEntity whole = fresh(block, CCContent.CONTROL_PANEL.getDefaultState());
        whole.loadDesign(data, helper.getLevel().registryAccess());
        check(whole.consoles().size() == 1, "A whole console holds " + whole.consoles().size());
        whole.saveConsole(helper.getLevel().registryAccess());
        helper.succeed();
    }

    /** Nor does a shared block take a whole console as one of its pieces. */
    @GameTest(template = EMPTY)
    public void aWholeConsoleIsNoPiece(GameTestHelper helper) {
        PanelBlockEntity block = fourShortCorners(helper, SPOT);
        CompoundTag data = block.saveConsole(helper.getLevel().registryAccess());
        data.getList("Pieces", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0)
                .put("State", net.minecraft.nbt.NbtUtils.writeBlockState(CCContent.CONTROL_PANEL.getDefaultState()));
        PanelBlockEntity read = fresh(block);
        read.loadDesign(data, helper.getLevel().registryAccess());
        check(read.consoles().size() == 3, "The block holds " + read.consoles().stream().map(PanelBlockEntity::getBlockState).toList());
        helper.succeed();
    }

    private static void checkOld(Block block, BlockState state, String from) {
        check(state.is(block) && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.EAST
                && state.getValue(PanelBlock.HALF) == Half.BOTTOM && state.getValue(PanelBlock.CONNECT_W),
                "A half console from a " + from + " came back as " + state);
    }
}
