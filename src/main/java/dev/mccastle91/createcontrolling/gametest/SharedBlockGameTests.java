package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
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
import net.minecraft.world.phys.Vec3;
//? if neoforge {
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    private static SwitchElement switchOn(PanelBlockEntity console, int side) {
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

    private static void checkOld(Block block, BlockState state, String from) {
        check(state.is(block) && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.EAST
                && state.getValue(PanelBlock.HALF) == Half.BOTTOM && state.getValue(PanelBlock.CONNECT_W),
                "A half console from a " + from + " came back as " + state);
    }
}
