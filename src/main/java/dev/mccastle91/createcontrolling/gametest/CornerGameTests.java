package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.ConsoleOrientation;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.CornerKind;
import dev.mccastle91.createcontrolling.panel.CornerSize;
import dev.mccastle91.createcontrolling.panel.FacePaint;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Half;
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

    /*
     * The quarter clicked picks a half corner's size: its short square gives a
     * short corner, the quarter diagonally across a long one, and each of the
     * other two the offset corner that runs through it. Model points (px) of a
     * floor corner, worked out by hand from the plans (see CornerGeometryTest):
     * an outer corner's offset runs down the west half, its mirror the north
     * half; an inner corner's the east half and its mirror the south half.
     */
    @GameTest(template = EMPTY)
    public void aHalfCornerTakesTheOffsetAimedAt(GameTestHelper helper) {
        floor(helper);
        var player = player(helper);
        BlockPos abs = helper.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(abs.getX() + 3.0, abs.getY(), abs.getZ() + 3.0);
        for (CornerKind kind : CornerKind.values()) {
            PanelBlock block = kind == CornerKind.OUTER ? CCContent.HALF_OUTER_CORNER_PANEL.get() : CCContent.HALF_INNER_CORNER_PANEL.get();
            double[][] points = kind == CornerKind.OUTER
                    ? new double[][] { { 4, 12 }, { 12, 4 }, { 4, 4 }, { 12, 12 } }
                    : new double[][] { { 12, 4 }, { 4, 12 }, { 12, 12 }, { 4, 4 } };
            CornerSize[] wanted = { CornerSize.OFFSET, CornerSize.OFFSET_MIRRORED, CornerSize.SHORT, CornerSize.LONG };
            for (boolean ceiling : new boolean[] { false, true })
                for (int i = 0; i < points.length; i++) {
                    Vec3 centre = new Vec3(abs.getX() + 0.5, abs.getY() + (ceiling ? 1 : 0), abs.getZ() + 0.5);
                    BlockState probe = place(helper, player, block, abs, ceiling ? Direction.DOWN : Direction.UP, centre);
                    check(probe != null, "No placement for " + kind);
                    // on a ceiling the plan is the floor's turned 180 degrees
                    double mx = ceiling ? 16 - points[i][0] : points[i][0], mz = ceiling ? 16 - points[i][1] : points[i][1];
                    Vec3 local = ConsoleOrientation.of(probe).apply(new Vec3(mx / 16.0, 0, mz / 16.0));
                    Vec3 at = new Vec3(abs.getX() + local.x, abs.getY() + (ceiling ? 1 : 0), abs.getZ() + local.z);
                    BlockState state = place(helper, player, block, abs, ceiling ? Direction.DOWN : Direction.UP, at);
                    check(state != null && PanelBlock.cornerSize(state) == wanted[i],
                            kind + (ceiling ? " ceiling" : " floor") + " click at model " + points[i][0] + "," + points[i][1]
                                    + " wanted " + wanted[i] + ": " + state);
                }
        }
        helper.succeed();
    }

    /** A mirror trades a corner's two sides, so an offset corner becomes its mirror image. */
    @GameTest(template = EMPTY)
    public void aMirroredOffsetCornerBecomesItsMirrorImage(GameTestHelper helper) {
        for (PanelBlock block : new PanelBlock[] { CCContent.HALF_OUTER_CORNER_PANEL.get(), CCContent.HALF_INNER_CORNER_PANEL.get() })
            for (CornerSize size : new CornerSize[] { CornerSize.OFFSET, CornerSize.OFFSET_MIRRORED, CornerSize.LONG, CornerSize.SHORT }) {
                BlockState state = placed(block.defaultBlockState(), AttachFace.FLOOR, Direction.NORTH).setValue(PanelBlock.SIZE, size);
                CornerSize after = PanelBlock.cornerSize(state.mirror(net.minecraft.world.level.block.Mirror.LEFT_RIGHT));
                CornerSize want = size == CornerSize.OFFSET ? CornerSize.OFFSET_MIRRORED : size == CornerSize.OFFSET_MIRRORED ? CornerSize.OFFSET : size;
                check(after == want, block + " " + size + " mirrored to " + after);
            }
        helper.succeed();
    }

    /** Where the corner's front point is in the block, block-local (x and z each 0 or 1). */
    private static Vec3 frontOf(BlockState state) {
        PanelBlock block = (PanelBlock) state.getBlock();
        AttachFace face = state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE);
        float[] front = dev.mccastle91.createcontrolling.panel.CornerGeometry.of(block.cornerKind(), CornerSize.FULL,
                ConsoleShape.defaultFor(face), face == AttachFace.CEILING).frontPoint();
        return ConsoleOrientation.of(state).apply(new Vec3(front[0] / 16.0, 0.5, front[1] / 16.0));
    }

    /**
     * A mirrored structure (a schematic) puts a corner's front point on the
     * mirrored block corner. The plan is symmetric about its crease, so the
     * mirror is a facing that swaps the two sides: model x and z trade places,
     * and so do the edge flags (west with north, east with south).
     * Mirror.LEFT_RIGHT swaps north and south (z), FRONT_BACK east and west (x).
     */
    @GameTest(template = EMPTY)
    public void aMirroredCornerKeepsItsFrontPointOnTheMirroredCorner(GameTestHelper helper) {
        for (PanelBlock block : new PanelBlock[] { CCContent.OUTER_CORNER_PANEL.get(), CCContent.HALF_INNER_CORNER_PANEL.get() })
            for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
                for (Direction facing : Direction.Plane.HORIZONTAL)
                    for (net.minecraft.world.level.block.Mirror mirror : new net.minecraft.world.level.block.Mirror[] {
                            net.minecraft.world.level.block.Mirror.LEFT_RIGHT, net.minecraft.world.level.block.Mirror.FRONT_BACK }) {
                        BlockState state = placed(block.defaultBlockState(), face, facing)
                                .setValue(PanelBlock.CONNECT_W, true).setValue(PanelBlock.CONNECT_N, false)
                                .setValue(PanelBlock.CONNECT_E, false).setValue(PanelBlock.CONNECT_S, false);
                        BlockState mirrored = state.mirror(mirror);
                        Vec3 before = frontOf(state), after = frontOf(mirrored);
                        boolean flipZ = mirror == net.minecraft.world.level.block.Mirror.LEFT_RIGHT;
                        double wantX = flipZ ? before.x : 1 - before.x, wantZ = flipZ ? 1 - before.z : before.z;
                        String what = block + " " + face + "/" + facing + " " + mirror;
                        check(Math.abs(after.x - wantX) < EPS && Math.abs(after.z - wantZ) < EPS,
                                what + ": front point " + before + " went to " + after);
                        check(mirrored.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == face, what + ": changed face");
                        check(PanelBlock.connected(mirrored, PanelBlock.CONNECT_N) && !PanelBlock.connected(mirrored, PanelBlock.CONNECT_W)
                                && !PanelBlock.connected(mirrored, PanelBlock.CONNECT_E) && !PanelBlock.connected(mirrored, PanelBlock.CONNECT_S),
                                what + ": the west edge's join did not move to the north edge");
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

    // --- Joining the runs -----------------------------------------------------

    private static final BlockPos CORNER = new BlockPos(2, 1, 2);

    private static BlockState placed(BlockState state, AttachFace face, Direction facing) {
        return state.setValue(FaceAttachedHorizontalDirectionalBlock.FACE, face)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing);
    }

    private static PanelBlockEntity console(GameTestHelper helper, BlockPos pos) {
        if (!(helper.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            throw new GameTestAssertException("Console block entity missing at " + pos);
        return panel;
    }

    /** Sets a fresh console at {@code pos} with a slope of {@code angle} degrees (fitted to its block). */
    private static void put(GameTestHelper helper, BlockPos pos, BlockState state, float angle) {
        helper.setBlock(pos, Blocks.AIR.defaultBlockState());
        helper.setBlock(pos, state);
        console(helper, pos).setShape(ConsoleShape.of(angle, 2f));
    }

    private static void refresh(GameTestHelper helper, BlockPos... positions) {
        for (BlockPos pos : positions)
            PanelBlock.refreshConnections(helper.getLevel(), helper.absolutePos(pos));
    }

    private static boolean flag(GameTestHelper helper, BlockPos pos, BooleanProperty property) {
        return PanelBlock.connected(helper.getBlockState(pos), property);
    }

    /** The four edge flags of the console at {@code pos} are n, s, w, e; every diagonal flag is false. */
    private static void edges(GameTestHelper helper, BlockPos pos, String what, boolean n, boolean s, boolean w, boolean e) {
        BlockState state = helper.getBlockState(pos);
        String seen = "n " + PanelBlock.connected(state, PanelBlock.CONNECT_N) + ", s " + PanelBlock.connected(state, PanelBlock.CONNECT_S)
                + ", w " + PanelBlock.connected(state, PanelBlock.CONNECT_W) + ", e " + PanelBlock.connected(state, PanelBlock.CONNECT_E);
        check(PanelBlock.connected(state, PanelBlock.CONNECT_N) == n && PanelBlock.connected(state, PanelBlock.CONNECT_S) == s
                && PanelBlock.connected(state, PanelBlock.CONNECT_W) == w && PanelBlock.connected(state, PanelBlock.CONNECT_E) == e,
                what + ": edges " + seen + ", wanted n " + n + ", s " + s + ", w " + w + ", e " + e);
        check(!PanelBlock.connected(state, PanelBlock.DIAG_NE) && !PanelBlock.connected(state, PanelBlock.DIAG_NW)
                && !PanelBlock.connected(state, PanelBlock.DIAG_SE) && !PanelBlock.connected(state, PanelBlock.DIAG_SW), what + ": a diagonal joined");
    }

    /*
     * A floor corner facing north has side 0 continuing a run that faces north
     * too, and side 1 a run facing west (the side's quarter turn: model north
     * becomes west). An outer corner's runs are west and north of it, an inner
     * corner's east and south. Worked out by hand from ConsoleOrientation, not
     * from the code under test.
     */

    @GameTest(template = EMPTY)
    public void anOuterCornerJoinsBothRuns(GameTestHelper helper) {
        floor(helper);
        BlockPos west = CORNER.west(), north = CORNER.north();
        put(helper, CORNER, placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        put(helper, west, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        put(helper, north, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.WEST), 15);
        refresh(helper, CORNER, west, north);
        edges(helper, CORNER, "Outer corner", true, false, true, false);
        // the west run faces north: the corner is on its east; the north run faces west: the corner is on its model west (world south)
        edges(helper, west, "Run west of the corner", false, false, false, true);
        edges(helper, north, "Run north of the corner", false, false, true, false);
        // paint over the frame: side 0 shows it on its left edge (model west), side 1 on its right (its own east, model north)
        BlockState corner = helper.getBlockState(CORNER);
        check(FacePaint.Edges.forSide(corner, 0).equals(new FacePaint.Edges(false, false, true, false, false, false, false, false)),
                "Side 0's paint edges: " + FacePaint.Edges.forSide(corner, 0));
        check(FacePaint.Edges.forSide(corner, 1).equals(new FacePaint.Edges(false, false, false, true, false, false, false, false)),
                "Side 1's paint edges: " + FacePaint.Edges.forSide(corner, 1));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void anInnerCornerJoinsBothRuns(GameTestHelper helper) {
        floor(helper);
        BlockPos east = CORNER.east(), south = CORNER.south();
        put(helper, CORNER, placed(CCContent.INNER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        put(helper, east, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        put(helper, south, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.WEST), 15);
        refresh(helper, CORNER, east, south);
        edges(helper, CORNER, "Inner corner", false, true, false, true);
        // facing west, model east is world north: the corner
        edges(helper, east, "Run east of the corner", false, false, true, false);
        edges(helper, south, "Run south of the corner", false, false, false, true);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aHalfCornerJoinsOnlyRunsInTheMatchingHalf(GameTestHelper helper) {
        floor(helper);
        BlockPos west = CORNER.west(), north = CORNER.north();
        for (boolean isShort : new boolean[] { false, true })
            for (Half half : Half.values()) {
                // a long outer corner keeps the front half of its runs (BOTTOM on a floor), a short one the back half
                boolean joined = isShort == (half == Half.TOP);
                put(helper, CORNER, placed(CCContent.HALF_OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH)
                        .setValue(PanelBlock.SIZE, isShort ? CornerSize.SHORT : CornerSize.LONG), 15);
                put(helper, west, placed(CCContent.HALF_CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH)
                        .setValue(PanelBlock.HALF, half), 15);
                put(helper, north, placed(CCContent.HALF_CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.WEST)
                        .setValue(PanelBlock.HALF, half), 15);
                refresh(helper, CORNER, west, north);
                String what = (isShort ? "Short" : "Long") + " outer corner with " + half + " halves";
                edges(helper, CORNER, what, joined, false, joined, false);
                edges(helper, west, what + ", west run", false, false, false, joined);
                edges(helper, north, what + ", north run", false, false, joined, false);
            }
        // a whole console never joins a half corner
        put(helper, west, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        refresh(helper, west);
        check(!flag(helper, west, PanelBlock.CONNECT_E) && !flag(helper, CORNER, PanelBlock.CONNECT_W), "A whole console joined a half corner");
        helper.succeed();
    }

    /**
     * A block of two half consoles offers a corner both: the long corner
     * continues the front one, the short corner the back one, and the group of
     * joined consoles goes on round the corner from that one only.
     */
    @GameTest(template = EMPTY)
    public void aHalfCornerJoinsEitherConsoleOfADoubleBlock(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        BlockPos west = CORNER.west(), north = CORNER.north();
        for (boolean isShort : new boolean[] { false, true }) {
            String what = isShort ? "Short corner" : "Long corner";
            put(helper, west, placed(CCContent.HALF_CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH)
                    .setValue(PanelBlock.HALF, Half.TOP), 15);
            var player = player(helper);
            player.setYRot(180); // looking north, so the second console faces north as the first does
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CCContent.HALF_CONTROL_PANEL.get()));
            check(PanelBlock.addPiece(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(
                    Vec3.atLowerCornerOf(helper.absolutePos(west)).add(0.5, 0, 0.75), Direction.UP,
                    helper.absolutePos(west.below()), false)), what + ": no second console");
            PanelBlockEntity back = console(helper, west), front = back.piece(2);
            check(front.getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.NORTH
                    && front.getBlockState().getValue(PanelBlock.HALF) == Half.BOTTOM, what + ": the second console faces the wrong way");
            front.setShape(ConsoleShape.of(15, 2f));
            put(helper, CORNER, placed(CCContent.HALF_OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH)
                    .setValue(PanelBlock.SIZE, isShort ? CornerSize.SHORT : CornerSize.LONG), 15);
            put(helper, north, placed(CCContent.HALF_CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.WEST)
                    .setValue(PanelBlock.HALF, isShort ? Half.TOP : Half.BOTTOM), 15);
            refresh(helper, CORNER, west, north);

            PanelBlockEntity joined = isShort ? back : front, other = isShort ? front : back;
            edges(helper, CORNER, what, true, false, true, false);
            check(joined.getBlockState().getValue(PanelBlock.CONNECT_E), what + ": the console in its half did not join");
            check(!other.getBlockState().getValue(PanelBlock.CONNECT_E), what + ": the console in the other half joined");
            BlockPos corner = helper.absolutePos(CORNER);
            for (BlockPos start : new BlockPos[] { corner, helper.absolutePos(north) }) {
                var group = PanelBlock.joinedConsoles(level, start, 8);
                check(group.size() == 3 && group.contains(joined) && !group.contains(other) && group.contains(console(helper, north)),
                        what + ": the joined group does not go round the corner: " + group.size());
            }

            Vec3 nearWest = Vec3.atLowerCornerOf(corner).add(0.5 / 16, 0.2, 0.5);
            check(CCContent.HALF_OUTER_CORNER_PANEL.get().toggleEdge(level, corner, null, nearWest), what + ": the edge was not parted");
            check(!flag(helper, CORNER, PanelBlock.CONNECT_W) && !joined.getBlockState().getValue(PanelBlock.CONNECT_E),
                    what + ": the parted edge is still joined");
            // and joined again from the double block's own side, aimed at that console
            BlockPos run = helper.absolutePos(west);
            Vec3 nearEast = Vec3.atLowerCornerOf(run).add(15.5 / 16, 0.1, isShort ? 0.25 : 0.75);
            check(CCContent.HALF_CONTROL_PANEL.get().toggleEdge(level, run, null, nearEast), what + ": the run's edge was not joined again");
            check(flag(helper, CORNER, PanelBlock.CONNECT_W) && joined.getBlockState().getValue(PanelBlock.CONNECT_E),
                    what + ": the edge did not join again");
        }
        helper.succeed();
    }

    /*
     * A half corner's sides are half a block deep, so it takes the slopes a
     * half console takes: at 45° its front may stand up to 8 px, where a whole
     * console's may not rise above its least thickness. Found in the dev
     * client: the half corner followed the whole block's limits.
     */
    @GameTest(template = EMPTY)
    public void aHalfCornerTakesTheSlopesOfAHalfConsole(GameTestHelper helper) {
        floor(helper);
        BlockPos west = CORNER.west(), north = CORNER.north();
        for (PanelBlock block : new PanelBlock[] { CCContent.HALF_OUTER_CORNER_PANEL.get(), CCContent.HALF_INNER_CORNER_PANEL.get() })
            for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
                for (boolean isShort : new boolean[] { false, true }) {
                    put(helper, CORNER, placed(block.defaultBlockState(), face, Direction.NORTH).setValue(PanelBlock.SIZE, isShort ? CornerSize.SHORT : CornerSize.LONG), 45);
                    PanelBlockEntity console = console(helper, CORNER);
                    // as the designer sends it: at the console's own depth (PanelEditOps set_shape)
                    console.setShape(ConsoleShape.of(45f, 8f, false, console.shape().depth(), console.shape().offset()));
                    String what = block.cornerKind() + (isShort ? " short " : " long ") + face;
                    check(Math.abs(console.shape().frontHeight() - 8f) < EPS, what + ": front at 45° is " + console.shape().frontHeight());
                    check(Math.abs(console.shape().depth() - ConsoleShape.HALF_DEPTH) < EPS, what + ": not half deep, " + console.shape());
                }
        // and it joins half consoles at that slope (a long outer corner keeps the front half of its runs)
        put(helper, CORNER, placed(CCContent.HALF_OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 45);
        put(helper, west, placed(CCContent.HALF_CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH)
                .setValue(PanelBlock.HALF, Half.BOTTOM), 45);
        put(helper, north, placed(CCContent.HALF_CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.WEST)
                .setValue(PanelBlock.HALF, Half.BOTTOM), 45);
        for (BlockPos pos : new BlockPos[] { CORNER, west, north }) {
            PanelBlockEntity console = console(helper, pos);
            console.setShape(ConsoleShape.of(45f, 8f, false, console.shape().depth(), console.shape().offset()));
        }
        refresh(helper, CORNER, west, north);
        edges(helper, CORNER, "Long outer corner at 45°, front 8", true, false, true, false);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aCornerWithAnotherSlopeDoesNotJoin(GameTestHelper helper) {
        floor(helper);
        BlockPos west = CORNER.west(), north = CORNER.north();
        put(helper, CORNER, placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 30);
        put(helper, west, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        put(helper, north, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.WEST), 15);
        refresh(helper, CORNER, west, north);
        edges(helper, CORNER, "Corner at 30 degrees", false, false, false, false);
        edges(helper, west, "Run west at 15 degrees", false, false, false, false);
        edges(helper, north, "Run north at 15 degrees", false, false, false, false);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void twoCornersJoinWhereTheirFacesMeet(GameTestHelper helper) {
        floor(helper);
        // an outer corner's side 0 runs on west, an inner corner's side 0 on east: side by side they make an S
        BlockPos inner = CORNER.west();
        put(helper, CORNER, placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        put(helper, inner, placed(CCContent.INNER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        refresh(helper, CORNER, inner);
        edges(helper, CORNER, "Outer corner of the S", false, false, true, false);
        edges(helper, inner, "Inner corner of the S", false, false, false, true);
        // two outer corners back to back do not meet with a joined edge each
        put(helper, inner, placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        refresh(helper, CORNER, inner);
        edges(helper, CORNER, "Outer corner beside an outer corner", false, false, false, false);
        helper.succeed();
    }

    /*
     * A ceiling corner facing north turns its plan 180 degrees: an outer
     * corner's runs are east and north of it; side 0's run faces north on the
     * ceiling, side 1's faces east (a ceiling console's model -z is the
     * opposite of its FACING, so a floor-style guess would say west).
     */
    @GameTest(template = EMPTY)
    public void ceilingCornerJoinsItsRuns(GameTestHelper helper) {
        floor(helper);
        BlockPos east = CORNER.east(), north = CORNER.north();
        put(helper, CORNER, placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.CEILING, Direction.NORTH), 15);
        put(helper, east, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.CEILING, Direction.NORTH), 15);
        put(helper, north, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.CEILING, Direction.EAST), 15);
        refresh(helper, CORNER, east, north);
        // ceiling north: model +x is world east, model +z world north
        edges(helper, CORNER, "Ceiling outer corner", false, true, false, true);
        edges(helper, east, "Ceiling run east of the corner", false, false, true, false);
        // facing east on a ceiling, model +x is world south: the corner
        edges(helper, north, "Ceiling run north of the corner", false, false, false, true);
        // turned plan: side 0's run is on its right (model east), side 1's on its left (its own west, model south)
        BlockState corner = helper.getBlockState(CORNER);
        check(FacePaint.Edges.forSide(corner, 0).equals(new FacePaint.Edges(false, false, false, true, false, false, false, false)),
                "Ceiling side 0's paint edges: " + FacePaint.Edges.forSide(corner, 0));
        check(FacePaint.Edges.forSide(corner, 1).equals(new FacePaint.Edges(false, false, true, false, false, false, false, false)),
                "Ceiling side 1's paint edges: " + FacePaint.Edges.forSide(corner, 1));
        // the facing a floor would give is not a run of this corner
        put(helper, north, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.CEILING, Direction.WEST), 15);
        refresh(helper, north);
        check(!flag(helper, CORNER, PanelBlock.CONNECT_S), "A ceiling corner joined a run facing the floor's way");
        helper.succeed();
    }

    /**
     * Every full corner, outer and inner, on a floor and on a ceiling, finds
     * a run to join on each of its two joined edges, and on no other edge:
     * one run facing per edge. Found in the dev client (2026-12-21): ceiling
     * corners showed their frame and a line of the walls behind along edges
     * that should have been joined.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public void everyCornerFindsARunOnBothJoinedEdges(GameTestHelper helper) {
        floor(helper);
        StringBuilder found = new StringBuilder();
        boolean ok = true;
        for (PanelBlock block : new PanelBlock[] { CCContent.OUTER_CORNER_PANEL.get(), CCContent.INNER_CORNER_PANEL.get() })
            for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
                for (Direction cornerFacing : Direction.Plane.HORIZONTAL) {
                    int joins = 0;
                    java.util.Set<Direction> edgesJoined = new java.util.HashSet<>();
                    for (Direction toward : Direction.Plane.HORIZONTAL)
                        for (Direction runFacing : Direction.Plane.HORIZONTAL) {
                            BlockPos run = CORNER.relative(toward);
                            put(helper, CORNER, placed(block.defaultBlockState(), face, cornerFacing), 15);
                            put(helper, run, placed(CCContent.CONTROL_PANEL.getDefaultState(), face, runFacing), 15);
                            refresh(helper, CORNER, run);
                            BlockState corner = helper.getBlockState(CORNER);
                            boolean joined = PanelBlock.connected(corner, PanelBlock.CONNECT_N) || PanelBlock.connected(corner, PanelBlock.CONNECT_S)
                                    || PanelBlock.connected(corner, PanelBlock.CONNECT_W) || PanelBlock.connected(corner, PanelBlock.CONNECT_E);
                            if (joined) {
                                joins++;
                                edgesJoined.add(toward);
                            }
                            helper.setBlock(run, Blocks.AIR.defaultBlockState());
                        }
                    String what = block.cornerKind() + " " + face + " " + cornerFacing + ": " + joins + " joins on " + edgesJoined;
                    found.append(what).append("; ");
                    if (joins != 2 || edgesJoined.size() != 2)
                        ok = false;
                }
        check(ok, "Each corner should join one run on each of two edges: " + found);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aPartedCornerEdgeStaysParted(GameTestHelper helper) {
        floor(helper);
        BlockPos west = CORNER.west(), north = CORNER.north();
        put(helper, CORNER, placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        put(helper, west, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH), 15);
        put(helper, north, placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.WEST), 15);
        refresh(helper, CORNER, west, north);
        var level = helper.getLevel();
        BlockPos corner = helper.absolutePos(CORNER);
        check(flag(helper, CORNER, PanelBlock.CONNECT_W), "The corner did not join its west run");
        // near the corner's west edge, halfway along it
        Vec3 nearWest = Vec3.atLowerCornerOf(corner).add(0.5 / 16, 0.2, 0.5);
        check(CCContent.OUTER_CORNER_PANEL.get().toggleEdge(level, corner, null, nearWest), "The corner's edge was not parted");
        check(!flag(helper, CORNER, PanelBlock.CONNECT_W) && !flag(helper, west, PanelBlock.CONNECT_E), "The parted edge is still joined");
        check(flag(helper, CORNER, PanelBlock.CONNECT_N) && flag(helper, north, PanelBlock.CONNECT_W), "Parting one edge parted the other side");
        level.blockUpdated(corner, level.getBlockState(corner).getBlock());
        level.blockUpdated(helper.absolutePos(west), level.getBlockState(helper.absolutePos(west)).getBlock());
        refresh(helper, CORNER, west);
        check(!flag(helper, CORNER, PanelBlock.CONNECT_W) && !flag(helper, west, PanelBlock.CONNECT_E), "A parted edge joined again by itself");
        // joined again from the run's side, near its east edge
        BlockPos run = helper.absolutePos(west);
        check(CCContent.CONTROL_PANEL.get().toggleEdge(level, run, null, Vec3.atLowerCornerOf(run).add(15.5 / 16, 0.2, 0.5)),
                "The run's edge toward the corner was not joined again");
        check(flag(helper, CORNER, PanelBlock.CONNECT_W) && flag(helper, west, PanelBlock.CONNECT_E), "The edge did not join again");
        // a free edge of the corner has nothing to part
        check(!CCContent.OUTER_CORNER_PANEL.get().toggleEdge(level, corner, null, Vec3.atLowerCornerOf(corner).add(15.5 / 16, 0.2, 0.5)),
                "A free edge of the corner was toggled");
        helper.succeed();
    }

    // --- Parts on both sides ---------------------------------------------------

    /**
     * A toggle switch put on that side of the corner's layout, at the first
     * spot (scanning from the side's far left) that fits clear of the crease
     * with a pixel to spare all round.
     */
    private static dev.mccastle91.createcontrolling.panel.element.SwitchElement switchOn(PanelBlockEntity console, int side) {
        var toggle = dev.mccastle91.createcontrolling.panel.element.PanelElements.TOGGLE_SWITCH.create();
        toggle.setSide(side);
        var layout = console.getLayout();
        float w = toggle.width(), d = toggle.depth();
        for (float y = 2; y + d <= layout.faceDepth(side) - 2; y += 1)
            for (float x = 2; x + w <= 14; x += 1)
                if (layout.fits(side, x - 1, y - 1, w + 2, d + 2, toggle.reach() + 1)) {
                    toggle.setPos(x, y);
                    check(layout.addElement(toggle), "The switch was not added to side " + side);
                    return toggle;
                }
        throw new GameTestAssertException("No room for a switch on side " + side);
    }

    /** A click from in front of that part's centre, along its side's face normal, through the block's use path. */
    static void clickPart(GameTestHelper helper, PanelBlockEntity console,
                                  dev.mccastle91.createcontrolling.panel.element.PanelElement part) {
        BlockPos abs = console.getBlockPos();
        Vec3 origin = Vec3.atLowerCornerOf(abs);
        var face = dev.mccastle91.createcontrolling.panel.PanelFaceGeometry.of(console.getBlockState(), console.shape(), part.side());
        Vec3 target = origin.add(face.point(part.x() + part.width() / 2, part.y() + part.depth() / 2, part.height()));
        Vec3 eye = target.add(face.normal().scale(0.6));
        var player = player(helper);
        player.setPos(eye.x, eye.y - player.getEyeHeight(), eye.z);
        BlockHitResult hit = new BlockHitResult(target, Direction.UP, abs, false);
        //? if >=1.21 {
        var result = helper.getLevel().getBlockState(abs).useWithoutItem(helper.getLevel(), player, hit);
        //?} else {
        /*var result = helper.getLevel().getBlockState(abs).use(helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        *///?}
        check(result.consumesAction(), "A click on the part on side " + part.side() + " was not taken: " + result);
    }

    private static void clicksLandOnEachSide(GameTestHelper helper, PanelBlock block) {
        clicksLandOnEachSide(helper, block, AttachFace.FLOOR, Direction.NORTH);
    }

    private static void clicksLandOnEachSide(GameTestHelper helper, PanelBlock block, AttachFace face, Direction facing) {
        floor(helper);
        put(helper, CORNER, placed(block.defaultBlockState(), face, facing), 15);
        PanelBlockEntity console = console(helper, CORNER);
        check(console.getLayout().sides() == 2, "The corner's layout has no second side");
        var first = switchOn(console, 0);
        var second = switchOn(console, 1);
        clickPart(helper, console, first);
        check(first.isOn() && !second.isOn(), "A click on side 0's switch: side 0 " + first.isOn() + ", side 1 " + second.isOn());
        clickPart(helper, console, second);
        check(first.isOn() && second.isOn(), "A click on side 1's switch: side 0 " + first.isOn() + ", side 1 " + second.isOn());
        clickPart(helper, console, first);
        check(!first.isOn() && second.isOn(), "A second click on side 0's switch: side 0 " + first.isOn() + ", side 1 " + second.isOn());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aClickLandsOnAPartOnEachSide(GameTestHelper helper) {
        clicksLandOnEachSide(helper, CCContent.OUTER_CORNER_PANEL.get());
    }

    @GameTest(template = EMPTY)
    public void aClickLandsOnAPartOnEachSideOfAnInnerCorner(GameTestHelper helper) {
        clicksLandOnEachSide(helper, CCContent.INNER_CORNER_PANEL.get());
    }

    @GameTest(template = EMPTY)
    public void aClickLandsOnAPartOnEachSideOfACeilingCorner(GameTestHelper helper) {
        clicksLandOnEachSide(helper, CCContent.OUTER_CORNER_PANEL.get(), AttachFace.CEILING, Direction.NORTH);
    }

    @GameTest(template = EMPTY)
    public void aClickLandsOnAPartOnEachSideOfACornerFacingEast(GameTestHelper helper) {
        clicksLandOnEachSide(helper, CCContent.OUTER_CORNER_PANEL.get(), AttachFace.FLOOR, Direction.EAST);
    }

    @GameTest(template = EMPTY)
    public void aClickLandsOnAPartOnEachSideOfACeilingInnerCornerFacingEast(GameTestHelper helper) {
        clicksLandOnEachSide(helper, CCContent.INNER_CORNER_PANEL.get(), AttachFace.CEILING, Direction.EAST);
    }

    /**
     * An outer corner is convex: a shallow ray that comes in over side 0 can
     * pass the ridge and reach a part on side 1 that the player cannot see,
     * because they are behind side 1's plane. Such a ray picks nothing; a ray
     * from in front of side 1 still picks the part.
     */
    private static void theRidgeHidesTheFarSide(GameTestHelper helper, AttachFace face, Direction facing) {
        floor(helper);
        put(helper, CORNER, placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), face, facing), 45);
        PanelBlockEntity console = console(helper, CORNER);
        var part = switchOn(console, 1);
        BlockState state = console.getBlockState();
        var near = dev.mccastle91.createcontrolling.panel.PanelFaceGeometry.of(state, console.shape(), 0);
        var far = dev.mccastle91.createcontrolling.panel.PanelFaceGeometry.of(state, console.shape(), 1);
        Vec3 target = far.point(part.x() + part.width() / 2, part.y() + part.depth() / 2, part.height());
        String where = face + "/" + facing;

        Vec3 front = target.add(far.normal().scale(0.6));
        var seen = dev.mccastle91.createcontrolling.panel.ConsolePicker.pick(state, console.shape(), console.getLayout(),
                front, target.subtract(front));
        check(seen.isPresent() && seen.get().element() == part, where + ": a ray from in front of side 1 missed its part");

        // in front of side 0, a pixel behind side 1's plane, looking at the part across the ridge
        double behind = 2 * near.normal().dot(far.normal()) + (part.height() + 1) / 16.0;
        Vec3 eye = target.add(near.normal().scale(2)).subtract(far.normal().scale(behind));
        check(near.toFace(eye).z > 0 && far.toFace(eye).z < 0,
                where + ": the eye is not in front of side 0 and behind side 1: " + near.toFace(eye) + ", " + far.toFace(eye));
        var hidden = dev.mccastle91.createcontrolling.panel.ConsolePicker.pick(state, console.shape(), console.getLayout(),
                eye, target.subtract(eye));
        check(hidden.isEmpty(), where + ": a ray over the ridge picked a part on the far side");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public void aRayOverTheRidgeMissesTheFarSide(GameTestHelper helper) {
        theRidgeHidesTheFarSide(helper, AttachFace.FLOOR, Direction.NORTH);
    }

    @GameTest(template = EMPTY)
    public void aRayOverTheRidgeMissesTheFarSideOfACeilingCorner(GameTestHelper helper) {
        theRidgeHidesTheFarSide(helper, AttachFace.CEILING, Direction.EAST);
    }

    // --- The item remembers its size --------------------------------------------

    /** A lamp put at the first spot on either side of the corner where it fits (a short half corner has little room). */
    private static void lampOnEitherSide(PanelBlockEntity console) {
        var layout = console.getLayout();
        for (int side = 0; side < layout.sides(); side++) {
            var lamp = dev.mccastle91.createcontrolling.panel.element.PanelElements.LAMP.create();
            lamp.setSide(side);
            float w = lamp.width(), d = lamp.depth();
            for (float y = 0; y + d <= layout.faceDepth(side); y += 0.5f)
                for (float x = 0; x + w <= 16; x += 0.5f)
                    if (layout.fits(side, x, y, w, d, lamp.reach())) {
                        lamp.setPos(x, y);
                        check(layout.addElement(lamp), "The lamp was not added to side " + side);
                        return;
                    }
        }
        throw new GameTestAssertException("No room for a lamp on the corner");
    }

    /**
     * Places {@code stack} through the item, as a player does, on the floor at
     * {@link #CORNER} with the click on the long area of a half outer corner.
     */
    private static BlockState placeOnTheLongArea(GameTestHelper helper, net.minecraft.world.entity.player.Player player, ItemStack stack) {
        PanelBlock block = CCContent.HALF_OUTER_CORNER_PANEL.get();
        BlockPos abs = helper.absolutePos(CORNER);
        // the facing is the one the placement chooses, so read it from a first placement
        BlockState probe = place(helper, player, block, abs, Direction.UP, new Vec3(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5));
        check(probe != null, "No placement for a half outer corner");
        // model (12, 12) px is outside an outer corner's short square (see aHalfCornerTakesTheSizeAimedAt)
        Vec3 local = ConsoleOrientation.of(probe).apply(new Vec3(12 / 16.0, 0, 12 / 16.0));
        Vec3 at = new Vec3(abs.getX() + local.x, abs.getY(), abs.getZ() + local.z);
        BlockHitResult hit = new BlockHitResult(at, Direction.UP, abs.below(), false);
        var result = ((net.minecraft.world.item.BlockItem) stack.getItem())
                .place(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
        check(result.consumesAction(), "The corner item was not placed: " + result);
        return helper.getBlockState(CORNER);
    }

    @GameTest(template = EMPTY)
    public void aDesignedHalfCornerKeepsItsSize(GameTestHelper helper) {
        floor(helper);
        var player = player(helper);
        BlockPos abs = helper.absolutePos(CORNER);
        player.setPos(abs.getX() + 3.0, abs.getY(), abs.getZ() + 3.0);
        PanelBlock block = CCContent.HALF_OUTER_CORNER_PANEL.get();
        put(helper, CORNER, placed(block.defaultBlockState(), AttachFace.FLOOR, Direction.NORTH).setValue(PanelBlock.SIZE, CornerSize.SHORT), 15);
        PanelBlockEntity console = console(helper, CORNER);
        check(PanelBlock.cornerSize(console.getBlockState()) == CornerSize.SHORT, "The corner was not set short");
        lampOnEitherSide(console);

        ItemStack dropped = ItemStack.EMPTY;
        for (ItemStack drop : net.minecraft.world.level.block.Block.getDrops(helper.getBlockState(CORNER),
                helper.getLevel(), abs, console))
            if (drop.is(block.asItem()))
                dropped = drop;
        check(!dropped.isEmpty(), "The half corner dropped no item");
        helper.setBlock(CORNER, Blocks.AIR.defaultBlockState());

        // the designed one comes down short, whatever the aim says, with its part
        BlockState state = placeOnTheLongArea(helper, player, dropped);
        check(state.is(block) && PanelBlock.cornerSize(state) == CornerSize.SHORT,
                "A designed short half corner aimed at the long area came down " + state);
        check(console(helper, CORNER).getLayout().elementCount() == 1,
                "The designed half corner lost its part: " + console(helper, CORNER).getLayout().elementCount());

        // a blank one goes by the aim
        helper.setBlock(CORNER, Blocks.AIR.defaultBlockState());
        BlockState blank = placeOnTheLongArea(helper, player, new ItemStack(block));
        check(PanelBlock.cornerSize(blank) == CornerSize.LONG, "A blank half corner aimed at the long area came down " + blank);
        helper.succeed();
    }

    // --- Floor and ceiling corners are not interchangeable --------------------------

    /** The item a corner placed on {@code face} drops, with a lamp drawn on it. */
    private static ItemStack designedOn(GameTestHelper helper, PanelBlock block, AttachFace face) {
        put(helper, CORNER, placed(block.defaultBlockState(), face, Direction.NORTH), 15);
        PanelBlockEntity console = console(helper, CORNER);
        lampOnEitherSide(console);
        ItemStack stack = new ItemStack(block);
        console.writeToItem(stack);
        helper.setBlock(CORNER, Blocks.AIR.defaultBlockState());
        return stack;
    }

    /** The state {@code stack} would be placed as on the floor (or the ceiling) at {@link #CORNER}, or null if refused. */
    private static BlockState placing(GameTestHelper helper, ItemStack stack, boolean ceiling) {
        var player = player(helper);
        BlockPos abs = helper.absolutePos(CORNER);
        player.setPos(abs.getX() + 3.0, abs.getY(), abs.getZ() + 3.0);
        Direction clicked = ceiling ? Direction.DOWN : Direction.UP;
        Vec3 at = new Vec3(abs.getX() + 0.5, abs.getY() + (ceiling ? 1 : 0), abs.getZ() + 0.5);
        BlockHitResult hit = new BlockHitResult(at, clicked, abs.relative(clicked.getOpposite()), false);
        return ((PanelBlock) ((net.minecraft.world.item.BlockItem) stack.getItem()).getBlock())
                .getStateForPlacement(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
    }

    /**
     * A ceiling corner's plan is the floor's turned 180 degrees, so a design
     * laid out on one would cross the other's crease: a corner item with parts
     * goes back only on the face it was designed on; a blank one goes on either.
     */
    @GameTest(template = EMPTY)
    public void aDesignedCornerGoesOnlyOnItsOwnFloorOrCeiling(GameTestHelper helper) {
        floor(helper);
        for (PanelBlock block : new PanelBlock[] { CCContent.OUTER_CORNER_PANEL.get(), CCContent.HALF_INNER_CORNER_PANEL.get() }) {
            ItemStack onFloor = designedOn(helper, block, AttachFace.FLOOR);
            check(placing(helper, onFloor, false) != null, block + " designed on a floor was refused on a floor");
            check(placing(helper, onFloor, true) == null, block + " designed on a floor was placed on a ceiling");
            ItemStack onCeiling = designedOn(helper, block, AttachFace.CEILING);
            check(placing(helper, onCeiling, true) != null, block + " designed on a ceiling was refused on a ceiling");
            check(placing(helper, onCeiling, false) == null, block + " designed on a ceiling was placed on a floor");
            ItemStack blank = new ItemStack(block);
            check(placing(helper, blank, false) != null && placing(helper, blank, true) != null,
                    "A blank " + block + " was refused on a floor or ceiling");
        }
        helper.succeed();
    }

    // --- Recipes take only blank consoles ------------------------------------------

    /** A console item carrying one part: drawn on a console, then saved to its item as breaking it does. */
    private static ItemStack designed(GameTestHelper helper, PanelBlock block) {
        BlockPos pos = new BlockPos(4, 1, 4);
        helper.setBlock(pos, block.defaultBlockState());
        PanelBlockEntity console = console(helper, pos);
        var lamp = dev.mccastle91.createcontrolling.panel.element.PanelElements.LAMP.create();
        lamp.setPos(2, 2);
        check(console.getLayout().addElement(lamp), "No lamp on the console");
        ItemStack stack = new ItemStack(block);
        console.writeToItem(stack);
        check(!dev.mccastle91.createcontrolling.panel.ConsoleItemContents.of(stack, null).blank(), "The designed item reads as blank");
        helper.setBlock(pos, Blocks.AIR.defaultBlockState());
        return stack;
    }

    /** What the crafting grid makes of these stacks ({@code width} wide, row by row); empty if no recipe takes them. */
    private static ItemStack craft(net.minecraft.server.level.ServerLevel level, int width, int height, ItemStack... stacks) {
        //? if >=1.21 {
        var input = net.minecraft.world.item.crafting.CraftingInput.of(width, height, java.util.List.of(stacks));
        return level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        //?} else {
        /*var input = new net.minecraft.world.inventory.TransientCraftingContainer(
                new net.minecraft.world.inventory.AbstractContainerMenu(null, -1) {
                    @Override
                    public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player who, int slot) {
                        return ItemStack.EMPTY;
                    }

                    @Override
                    public boolean stillValid(net.minecraft.world.entity.player.Player who) {
                        return true;
                    }
                }, width, height);
        for (int i = 0; i < stacks.length; i++)
            input.setItem(i, stacks[i]);
        return level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        *///?}
    }

    /** Everything the stonecutter offers for {@code stack}. */
    private static java.util.List<ItemStack> stonecut(net.minecraft.server.level.ServerLevel level, ItemStack stack) {
        java.util.List<ItemStack> results = new java.util.ArrayList<>();
        //? if >=1.21 {
        var input = new net.minecraft.world.item.crafting.SingleRecipeInput(stack);
        for (var recipe : level.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.STONECUTTING, input, level))
            results.add(recipe.value().assemble(input, level.registryAccess()));
        //?} else {
        /*var input = new net.minecraft.world.SimpleContainer(stack);
        for (var recipe : level.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.STONECUTTING, input, level))
            results.add(recipe.assemble(input, level.registryAccess()));
        *///?}
        return results;
    }

    private static boolean offers(java.util.List<ItemStack> results, PanelBlock block, int count) {
        for (ItemStack result : results)
            if (result.is(block.asItem()) && result.getCount() == count)
                return true;
        return false;
    }

    /** The first ingredient of a loaded recipe, or a failure if no recipe has that id. */
    private static net.minecraft.world.item.crafting.Ingredient firstIngredient(net.minecraft.server.level.ServerLevel level, String path) {
        var id = dev.mccastle91.createcontrolling.util.McCompat.id(CreateControlling.MOD_ID, path);
        //? if >=1.21 {
        var recipe = level.getRecipeManager().byKey(id).map(net.minecraft.world.item.crafting.RecipeHolder::value);
        //?} else {
        /*var recipe = level.getRecipeManager().byKey(id);
        *///?}
        check(recipe.isPresent(), "No recipe " + id);
        return recipe.get().getIngredients().get(0);
    }

    @GameTest(template = EMPTY)
    public void cornerRecipesTakeOnlyBlankConsoles(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        PanelBlock console = CCContent.CONTROL_PANEL.get();
        ItemStack fresh = new ItemStack(console);
        ItemStack drawn = designed(helper, console);

        // the L of three consoles makes three outer corners
        ItemStack corners = craft(level, 2, 2, fresh.copy(), ItemStack.EMPTY, fresh.copy(), fresh.copy());
        check(corners.is(CCContent.OUTER_CORNER_PANEL.get().asItem()) && corners.getCount() == 3,
                "Three fresh consoles in an L made " + corners);
        check(craft(level, 2, 2, fresh.copy(), ItemStack.EMPTY, drawn.copy(), fresh.copy()).isEmpty(),
                "An L with a designed console in it made something");
        // so does the copycat L, of copycat consoles
        ItemStack copycat = new ItemStack(CCContent.COPYCAT_CONTROL_PANEL.get());
        ItemStack copycatCorners = craft(level, 2, 2, copycat.copy(), ItemStack.EMPTY, copycat.copy(), copycat.copy());
        check(copycatCorners.is(CCContent.COPYCAT_OUTER_CORNER_PANEL.get().asItem()) && copycatCorners.getCount() == 3,
                "Three fresh copycat consoles in an L made " + copycatCorners);
        // and three half consoles in an L make three half outer corners
        ItemStack half = new ItemStack(CCContent.HALF_CONTROL_PANEL.get());
        ItemStack halfCorners = craft(level, 2, 2, half.copy(), ItemStack.EMPTY, half.copy(), half.copy());
        check(halfCorners.is(CCContent.HALF_OUTER_CORNER_PANEL.get().asItem()) && halfCorners.getCount() == 3,
                "Three fresh half consoles in an L made " + halfCorners);

        // a console halves only when blank
        ItemStack halves = craft(level, 1, 1, fresh.copy());
        check(halves.is(CCContent.HALF_CONTROL_PANEL.get().asItem()) && halves.getCount() == 2, "A fresh console halved into " + halves);
        check(craft(level, 1, 1, drawn.copy()).isEmpty(), "A designed console was halved");

        // an outer corner turns into an inner one only when blank
        ItemStack outer = new ItemStack(CCContent.OUTER_CORNER_PANEL.get());
        check(craft(level, 1, 1, outer).is(CCContent.INNER_CORNER_PANEL.get().asItem()), "A fresh outer corner did not turn inner");
        check(craft(level, 1, 1, designed(helper, CCContent.OUTER_CORNER_PANEL.get())).isEmpty(), "A designed outer corner turned inner");

        // the stonecutter: a blank console gives two halves or a corner; a designed one, nothing
        var cuts = stonecut(level, fresh);
        check(offers(cuts, CCContent.HALF_CONTROL_PANEL.get(), 2) && offers(cuts, CCContent.OUTER_CORNER_PANEL.get(), 1)
                && offers(cuts, CCContent.INNER_CORNER_PANEL.get(), 1), "The stonecutter offered " + cuts + " for a fresh console");
        check(stonecut(level, drawn).isEmpty(), "The stonecutter offered something for a designed console");

        // Create's saw: the same cuts, through the same ingredient
        var sawn = firstIngredient(level, "cutting/outer_corner_panel");
        check(sawn.test(fresh) && !sawn.test(drawn), "The saw's console ingredient: fresh " + sawn.test(fresh) + ", designed " + sawn.test(drawn));
        helper.succeed();
    }

    // --- Blueprints keep to their kind ---------------------------------------------

    private static net.minecraft.world.entity.player.Player builder(GameTestHelper helper) {
        //? if >=1.21 {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        //?} else {
        /*var player = helper.makeMockPlayer();
        *///?}
        player.getAbilities().instabuild = true;
        player.setShiftKeyDown(true);
        return player;
    }

    /** A sneaking paste of {@code blueprint} on the console at {@code pos}; true if its parts were built there. */
    private static boolean paste(GameTestHelper helper, ItemStack blueprint, BlockPos pos) {
        dev.mccastle91.createcontrolling.item.PanelBlueprintItem.useOnPanel(blueprint, helper.getLevel(), helper.absolutePos(pos), builder(helper));
        return !console(helper, pos).getLayout().isEmpty();
    }

    private static ItemStack blueprintOf(GameTestHelper helper, dev.mccastle91.createcontrolling.panel.PanelLayout design) {
        ItemStack blueprint = new ItemStack(CCContent.PANEL_BLUEPRINT.get());
        dev.mccastle91.createcontrolling.item.PanelBlueprintItem.setDesign(blueprint, design, helper.getLevel().registryAccess());
        return blueprint;
    }

    @GameTest(template = EMPTY)
    public void blueprintsPasteOnlyOnTheirOwnKind(GameTestHelper helper) {
        floor(helper);
        BlockPos source = new BlockPos(0, 1, 0), target = new BlockPos(2, 1, 0);
        BlockState outer = placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH);
        BlockState inner = placed(CCContent.INNER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH);
        BlockState plain = placed(CCContent.CONTROL_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH);

        // copied from an outer corner
        put(helper, source, outer, 15);
        lampOnEitherSide(console(helper, source));
        ItemStack blueprint = new ItemStack(CCContent.PANEL_BLUEPRINT.get());
        dev.mccastle91.createcontrolling.item.PanelBlueprintItem.useOnPanel(blueprint, helper.getLevel(), helper.absolutePos(source), null);
        check(dev.mccastle91.createcontrolling.item.PanelBlueprintItem.partCount(blueprint) == 1, "The blueprint copied nothing");

        put(helper, target, outer, 15);
        check(paste(helper, blueprint, target), "An outer corner's blueprint was refused on an outer corner");
        put(helper, target, inner, 15);
        check(!paste(helper, blueprint, target), "An outer corner's blueprint was pasted on an inner corner");
        put(helper, target, plain, 15);
        check(!paste(helper, blueprint, target), "An outer corner's blueprint was pasted on a console");

        // a console's blueprint never goes on a corner
        var flat = new dev.mccastle91.createcontrolling.panel.PanelLayout();
        var button = dev.mccastle91.createcontrolling.panel.element.PanelElements.BUTTON.create();
        button.setPos(2, 2);
        flat.addElement(button);
        ItemStack consoleBlueprint = blueprintOf(helper, flat);
        put(helper, target, outer, 15);
        check(!paste(helper, consoleBlueprint, target), "A console's blueprint was pasted on a corner");
        put(helper, target, plain, 15);
        check(paste(helper, consoleBlueprint, target), "A console's blueprint was refused on a console");

        // a half corner's blueprint goes only on a half corner of its size
        BlockState half = placed(CCContent.HALF_OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH);
        put(helper, source, half, 15);
        lampOnEitherSide(console(helper, source));
        ItemStack halfBlueprint = new ItemStack(CCContent.PANEL_BLUEPRINT.get());
        dev.mccastle91.createcontrolling.item.PanelBlueprintItem.useOnPanel(halfBlueprint, helper.getLevel(), helper.absolutePos(source), null);
        put(helper, target, half.setValue(PanelBlock.SIZE, CornerSize.SHORT), 15);
        check(!paste(helper, halfBlueprint, target), "A long half corner's blueprint was pasted on a short one");
        put(helper, target, half, 15);
        check(paste(helper, halfBlueprint, target), "A long half corner's blueprint was refused on a long one");
        helper.succeed();
    }

    /**
     * A blueprint copied from a ceiling corner is kept to the ceiling's crease
     * (its plan turned 180 degrees, front point at model (0, 0)) and goes only on a
     * ceiling corner of its kind.
     */
    @GameTest(template = EMPTY)
    public void aCeilingCornersBlueprintKeepsToTheCeiling(GameTestHelper helper) {
        floor(helper);
        BlockPos source = new BlockPos(0, 1, 0), target = new BlockPos(2, 1, 0);
        BlockState ceiling = placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.CEILING, Direction.NORTH);
        BlockState floor = placed(CCContent.OUTER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH);
        put(helper, source, ceiling, 15);
        lampOnEitherSide(console(helper, source));
        ItemStack blueprint = new ItemStack(CCContent.PANEL_BLUEPRINT.get());
        dev.mccastle91.createcontrolling.item.PanelBlueprintItem.useOnPanel(blueprint, helper.getLevel(), helper.absolutePos(source), null);
        check(dev.mccastle91.createcontrolling.item.PanelBlueprintItem.partCount(blueprint) == 1, "The blueprint copied nothing");

        var drawn = dev.mccastle91.createcontrolling.item.PanelBlueprintItem.design(blueprint, helper.getLevel().registryAccess());
        float[] front = drawn.cornerGeometry().frontPoint();
        check(front[0] == 0f && front[1] == 0f, "A ceiling corner's blueprint is drawn as a floor corner: front point "
                + front[0] + ", " + front[1]);

        put(helper, target, floor, 15);
        check(!paste(helper, blueprint, target), "A ceiling corner's blueprint was pasted on a floor corner");
        put(helper, target, ceiling, 15);
        check(paste(helper, blueprint, target), "A ceiling corner's blueprint was refused on a ceiling corner");
        helper.succeed();
    }

    /**
     * A blueprint is drawn on a corner at the default slope; pasted on a corner
     * sloped so that a part would cut into the crease, it is refused (the
     * target's own faces are checked, not the drawing's).
     */
    @GameTest(template = EMPTY)
    public void aCornerBlueprintMustFitTheTargetsSlope(GameTestHelper helper) {
        floor(helper);
        BlockPos target = new BlockPos(2, 1, 2);
        var design = new dev.mccastle91.createcontrolling.panel.PanelLayout();
        design.setCorner(new dev.mccastle91.createcontrolling.panel.CornerKey(CornerKind.INNER, CornerSize.FULL), null);
        // as CornerLayoutTest.aSlopeChangeThatWouldCutAPartInIsRefused: clear of the crease at 15 degrees, cut at 45
        var latch = dev.mccastle91.createcontrolling.panel.element.PanelElements.LARGE_LATCHING_BUTTON.create();
        latch.setPos(6.5f, 1f);
        design.addElement(latch);
        ItemStack blueprint = blueprintOf(helper, design);
        BlockState inner = placed(CCContent.INNER_CORNER_PANEL.getDefaultState(), AttachFace.FLOOR, Direction.NORTH);
        put(helper, target, inner, 45);
        check(console(helper, target).shape().angle() > 40, "The corner was not sloped steeply: " + console(helper, target).shape());
        check(!paste(helper, blueprint, target), "A design that cuts into this corner's crease was pasted");
        put(helper, target, inner, 15);
        check(paste(helper, blueprint, target), "A design that fits this corner's slope was refused");
        helper.succeed();
    }

    /** The server keeps a corner blueprint's parts off the crease as the designer draws it (a floor corner at the default slope). */
    @GameTest(template = EMPTY)
    public void partsAddedToACornerBlueprintStayOffTheCrease(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var key = new dev.mccastle91.createcontrolling.panel.CornerKey(CornerKind.OUTER, CornerSize.FULL);
        var design = new dev.mccastle91.createcontrolling.panel.PanelLayout();
        design.setCorner(key, null);
        ItemStack blueprint = blueprintOf(helper, design);
        for (int side = 0; side < 2; side++)
            for (float x = 1; x < 14; x += 3)
                for (float y = 1; y < 14; y += 3) {
                    net.minecraft.nbt.CompoundTag op = new net.minecraft.nbt.CompoundTag();
                    op.putString(dev.mccastle91.createcontrolling.panel.PanelEditOps.KEY_OP, dev.mccastle91.createcontrolling.panel.PanelEditOps.OP_ADD);
                    op.putString("Type", "button");
                    op.putInt(dev.mccastle91.createcontrolling.panel.PanelEditOps.KEY_SIDE, side);
                    op.putFloat("X", x);
                    op.putFloat("Y", y);
                    dev.mccastle91.createcontrolling.item.PanelBlueprintItem.edit(blueprint, op, registries);
                }
        var drawn = dev.mccastle91.createcontrolling.item.PanelBlueprintItem.design(blueprint, registries);
        check(drawn.elementCount() > 0, "No part was added to the blueprint");
        var crease = dev.mccastle91.createcontrolling.panel.CornerGeometry.drawn(key);
        check(drawn.fitsShape(crease), "A part added to a corner blueprint crosses the crease it is drawn with");
        helper.succeed();
    }
}
