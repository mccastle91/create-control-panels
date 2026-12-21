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
        return helper.getBlockState(pos).getValue(property);
    }

    /** The four edge flags of the console at {@code pos} are n, s, w, e; every diagonal flag is false. */
    private static void edges(GameTestHelper helper, BlockPos pos, String what, boolean n, boolean s, boolean w, boolean e) {
        BlockState state = helper.getBlockState(pos);
        String seen = "n " + state.getValue(PanelBlock.CONNECT_N) + ", s " + state.getValue(PanelBlock.CONNECT_S)
                + ", w " + state.getValue(PanelBlock.CONNECT_W) + ", e " + state.getValue(PanelBlock.CONNECT_E);
        check(state.getValue(PanelBlock.CONNECT_N) == n && state.getValue(PanelBlock.CONNECT_S) == s
                && state.getValue(PanelBlock.CONNECT_W) == w && state.getValue(PanelBlock.CONNECT_E) == e,
                what + ": edges " + seen + ", wanted n " + n + ", s " + s + ", w " + w + ", e " + e);
        check(!state.getValue(PanelBlock.DIAG_NE) && !state.getValue(PanelBlock.DIAG_NW)
                && !state.getValue(PanelBlock.DIAG_SE) && !state.getValue(PanelBlock.DIAG_SW), what + ": a diagonal joined");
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
                        .setValue(PanelBlock.SHORT, isShort), 15);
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
    private static void clickPart(GameTestHelper helper, PanelBlockEntity console,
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
        var result = console.getBlockState().useWithoutItem(helper.getLevel(), player, hit);
        //?} else {
        /*var result = console.getBlockState().use(helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        *///?}
        check(result.consumesAction(), "A click on the part on side " + part.side() + " was not taken: " + result);
    }

    private static void clicksLandOnEachSide(GameTestHelper helper, PanelBlock block) {
        floor(helper);
        put(helper, CORNER, placed(block.defaultBlockState(), AttachFace.FLOOR, Direction.NORTH), 15);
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
        put(helper, CORNER, placed(block.defaultBlockState(), AttachFace.FLOOR, Direction.NORTH).setValue(PanelBlock.SHORT, true), 15);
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
}
