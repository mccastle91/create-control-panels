package dev.mccastle91.createcontrolling.panel;

import com.mojang.serialization.MapCodec;
import dev.mccastle91.createcontrolling.client.CCClientHooks;
import dev.mccastle91.createcontrolling.item.PanelBlueprintItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import dev.mccastle91.createcontrolling.item.KeyItem;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Optional;

/**
 * A control console: a one-block sloped body that attaches to floors, walls
 * and ceilings lever-style, carrying player-designed components on its face.
 * Shape, casing and layout live on the {@link PanelBlockEntity}; the
 * blockstate holds placement plus which edges join an identical neighbour, so
 * the casing frame wraps a whole group (border connections, see the model).
 */
public class PanelBlock extends FaceAttachedHorizontalDirectionalBlock implements EntityBlock {

    // Model-space edge connections (see ConsoleOrientation): edges that meet an
    // identical neighbour lose their frame; diagonals keep a frame pixel at the
    // inner corner of an L unless the diagonal neighbour is there too
    public static final BooleanProperty CONNECT_N = BooleanProperty.create("connect_n");
    public static final BooleanProperty CONNECT_S = BooleanProperty.create("connect_s");
    public static final BooleanProperty CONNECT_W = BooleanProperty.create("connect_w");
    public static final BooleanProperty CONNECT_E = BooleanProperty.create("connect_e");
    public static final BooleanProperty DIAG_NE = BooleanProperty.create("diag_ne");
    public static final BooleanProperty DIAG_NW = BooleanProperty.create("diag_nw");
    public static final BooleanProperty DIAG_SE = BooleanProperty.create("diag_se");
    public static final BooleanProperty DIAG_SW = BooleanProperty.create("diag_sw");

    /** Whether a cabinet's doors stand open. Only cabinet blocks have it (see {@link #cabinet()}). */
    public static final BooleanProperty OPEN = net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

    /**
     * Which half of its block a half panel takes, chosen by where the player
     * aimed when placing it (see {@link #aimedHalf}): on a wall the top or the
     * bottom; on a floor or ceiling {@code TOP} is the back half (away from
     * the player) and {@code BOTTOM} the front. Only half panel blocks have
     * it (see {@link #halfPanel()}).
     */
    public static final EnumProperty<Half> HALF = net.minecraft.world.level.block.state.properties.BlockStateProperties.HALF;

    public static final BooleanProperty DOUBLE = BooleanProperty.create("double");

    /** How many joined cabinets open and shut as one. */
    private static final int MAX_DOOR_GROUP = 64;

    private static final VoxelShape FALLBACK_SHAPE = Block.box(0, 0, 0, 16, 2, 16);

    /**
     * The cabinet the block being constructed is to be. A block's state
     * definition is built inside {@code Block}'s constructor, before any field
     * of ours is set, and a cabinet's has one property more: so the kind
     * waits here from {@link #forCabinet} until the constructor has read it.
     */
    private static final ThreadLocal<CabinetKind> BUILDING = new ThreadLocal<>();
    /** The same for a half panel, which has {@link #HALF} (see {@link #asHalfPanel}). */
    private static final ThreadLocal<Boolean> BUILDING_HALF = new ThreadLocal<>();

    /** The cabinet this block is, or null for an ordinary console. */
    @org.jetbrains.annotations.Nullable
    private final CabinetKind cabinetKind;
    /** Whether this is a half panel: a console half a block deep (see {@link ConsoleShape#depth()}). */
    private final boolean half;

    /**
     * Notes that the block about to be constructed with these properties is
     * a half panel. Any console block class can be one, the copycat and the
     * cable and wire ones included, as any can be a cabinet.
     */
    public static Properties asHalfPanel(Properties properties) {
        BUILDING_HALF.set(true);
        return properties;
    }

    /** Notes the cabinet the block about to be constructed with these properties is; null for an ordinary console. */
    protected static Properties forCabinet(Properties properties, @org.jetbrains.annotations.Nullable CabinetKind kind) {
        if (kind == null)
            BUILDING.remove();
        else
            BUILDING.set(kind);
        return properties;
    }

    /** @param cabinet the cabinet this block is, or null for an ordinary console */
    public PanelBlock(Properties properties, @org.jetbrains.annotations.Nullable CabinetKind cabinet) {
        this(forCabinet(properties, cabinet));
    }

    public PanelBlock(Properties properties) {
        super(properties);
        cabinetKind = BUILDING.get();
        BUILDING.remove();
        half = Boolean.TRUE.equals(BUILDING_HALF.get());
        BUILDING_HALF.remove();
        registerDefaultState(stateDefinition.any()
                .setValue(FACE, AttachFace.FLOOR)
                .setValue(FACING, Direction.NORTH)
                .setValue(CONNECT_N, false).setValue(CONNECT_S, false)
                .setValue(CONNECT_W, false).setValue(CONNECT_E, false)
                .setValue(DIAG_NE, false).setValue(DIAG_NW, false)
                .setValue(DIAG_SE, false).setValue(DIAG_SW, false));
        if (cabinetKind != null)
            registerDefaultState(defaultBlockState().setValue(OPEN, false));
        if (half)
            registerDefaultState(defaultBlockState().setValue(HALF, Half.TOP).setValue(DOUBLE, false));
    }

    public static boolean isDouble(BlockState state) {
        return state.hasProperty(DOUBLE) && state.getValue(DOUBLE);
    }

    /**
     * The state of the second console in the block of {@code state}: in the
     * other half, and on a floor or ceiling facing the same way or turned round.
     */
    public static BlockState twinState(BlockState state, boolean sameWay) {
        if (sameWay || state.getValue(FACE) == AttachFace.WALL)
            return state.setValue(HALF, state.getValue(HALF) == Half.TOP ? Half.BOTTOM : Half.TOP);
        return state.setValue(FACING, state.getValue(FACING).getOpposite());
    }

    /** Whether this is a half panel: a console half a block deep, in the half of its block named by {@link #HALF}. */
    public boolean halfPanel() {
        return half;
    }

    /**
     * {@code shape} as a console of {@code state} may hold it: its placement's
     * slope (see {@link ConsoleShape#forFace}) and, on a half panel, the half
     * of the block it fills. Everything that sets or loads a console's shape
     * goes through here.
     */
    public static ConsoleShape fitShape(BlockState state, ConsoleShape shape) {
        AttachFace face = state.hasProperty(FACE) ? state.getValue(FACE) : AttachFace.FLOOR;
        ConsoleShape fitted = shape.forFace(face);
        if (!(state.getBlock() instanceof PanelBlock block) || !block.halfPanel())
            return fitted.isPartial() ? fitted.withSpan(ConsoleShape.BLOCK_PX, 0f) : fitted;
        return fitted.withSpan(ConsoleShape.HALF_DEPTH, halfOffset(state));
    }

    /** The shape a new console of {@code state} starts with. */
    public static ConsoleShape defaultShape(BlockState state) {
        CabinetKind cabinet = cabinetOf(state);
        if (cabinet != null)
            return cabinet.shape();
        return fitShape(state, ConsoleShape.defaultFor(state.hasProperty(FACE) ? state.getValue(FACE) : AttachFace.FLOOR));
    }

    /**
     * Where along model z a half panel's body starts, px: model z = 0 is the
     * far edge of a floor console (away from the player), the near edge of a
     * ceiling one (its design is turned to read from below) and the top of a
     * wall one.
     */
    private static float halfOffset(BlockState state) {
        AttachFace face = state.getValue(FACE);
        boolean second = state.hasProperty(HALF) && state.getValue(HALF) == Half.BOTTOM;
        // on a ceiling model z = 0 is the player's side, so the back half is the second
        if (face == AttachFace.CEILING)
            second = !second;
        return second ? ConsoleShape.HALF_DEPTH : 0f;
    }

    /**
     * The half of its block a half panel placed by a click at {@code local}
     * (within the block, 0-1) takes. On a wall {@link Half#TOP} is the top
     * half; on a floor or ceiling it is the back half (away from the player,
     * where {@code FACING} points), {@link Half#BOTTOM} the front.
     */
    public static Half aimedHalf(BlockState state, Vec3 local) {
        return pastMiddle(state, local) >= 0 ? Half.TOP : Half.BOTTOM;
    }

    /** How far a point within the block is into the {@link Half#TOP} half; negative in the other one. */
    private static double pastMiddle(BlockState state, Vec3 local) {
        if (state.getValue(FACE) == AttachFace.WALL)
            return local.y - 0.5;
        Direction facing = state.getValue(FACING);
        return (local.x - 0.5) * facing.getStepX() + (local.z - 0.5) * facing.getStepZ();
    }

    /** How near the line between the halves counts as on it: a click's position is rounded on its way to the server. */
    static final double BETWEEN = 1e-3;

    static boolean betweenHalves(BlockState state, Vec3 local) {
        return Math.abs(pastMiddle(state, local)) < BETWEEN;
    }

    /**
     * The casing every console of this block wears, or null where the player
     * chooses it by right-clicking with a Create casing.
     */
    @org.jetbrains.annotations.Nullable
    public ConsoleCasing fixedCasing() {
        return null;
    }

    /**
     * The cabinet this block is, or null for an ordinary console: a cabinet is
     * always flat, lies at the bottom of a recess and is shut behind doors.
     */
    @org.jetbrains.annotations.Nullable
    public CabinetKind cabinet() {
        return cabinetKind;
    }

    /** The cabinet a block state is of, or null if it is an ordinary console or no console at all. */
    @org.jetbrains.annotations.Nullable
    public static CabinetKind cabinetOf(BlockState state) {
        return state.getBlock() instanceof PanelBlock block ? block.cabinet() : null;
    }

    /**
     * Whether this is a cabinet with its doors shut. Its parts are then out
     * of reach: nothing aims at them, clicks them or edits them.
     */
    public static boolean doorsClosed(BlockState state) {
        return state.hasProperty(OPEN) && !state.getValue(OPEN);
    }

    /** The registered block entity type for consoles; set by registration. */
    protected BlockEntityType<? extends PanelBlockEntity> blockEntityType() {
        return CCTypes.PANEL_BLOCK_ENTITY.get();
    }

    //? if >=1.21 {
    @Override
    protected MapCodec<? extends PanelBlock> codec() {
        return simpleCodec(properties -> new PanelBlock(halfPanel() ? asHalfPanel(properties) : properties, cabinet()));
    }
    //?}

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, CONNECT_N, CONNECT_S, CONNECT_W, CONNECT_E, DIAG_NE, DIAG_NW, DIAG_SE, DIAG_SW);
        if (BUILDING.get() != null)
            builder.add(OPEN);
        if (Boolean.TRUE.equals(BUILDING_HALF.get()))
            builder.add(HALF, DOUBLE);
    }

    // --- Shapes -------------------------------------------------------------

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof PanelBlockEntity panel ? panel.selectionShape() : fallbackShape(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof PanelBlockEntity panel ? panel.collisionShape() : fallbackShape(state);
    }

    private VoxelShape fallbackShape(BlockState state) {
        CabinetKind cabinet = cabinet();
        // the game keeps this one for the state, as a whole console keeps its 2 px slab: a flat one in its half
        if (cabinet == null && half) {
            VoxelShape shape = ConsoleShapes.collision(state, fitShape(state, ConsoleShape.FLAT));
            if (!isDouble(state))
                return shape;
            BlockState twin = twinState(state, false); // either way it fills the other half
            return net.minecraft.world.phys.shapes.Shapes.or(shape, ConsoleShapes.collision(twin, fitShape(twin, ConsoleShape.FLAT)));
        }
        return cabinet == null ? FALLBACK_SHAPE : ConsoleShapes.collision(state, cabinet.shape());
    }

    // --- Border connections -------------------------------------------------

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null)
            return null;
        // a half panel takes the half of the block the player aimed at: on a wall
        // the top or bottom, on a floor or ceiling the back or front
        if (half)
            state = state.setValue(HALF, aimedHalf(state, context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos()))));
        return withConnections(state, context.getLevel(), context.getClickedPos());
    }

    /**
     * A console item carries its old console's design, shape included (drops
     * and pick-block keep it). A wall console always starts flat, whatever
     * the item remembers — the layout comes along, the slope doesn't.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (cabinet() == null && state.getValue(FACE) == AttachFace.WALL && level.getBlockEntity(pos) instanceof PanelBlockEntity panel
                && panel.setShape(ConsoleShape.FLAT))
            panel.markLayoutChanged();
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        // not super: it pops the block off when what it was placed on goes (see canSurvive)
        if (isDouble(state) && level.getBlockEntity(pos) instanceof PanelBlockEntity panel && panel.twin() != null)
            updateTwinConnections(panel, level, pos);
        return withConnections(state, level, pos);
    }

    private void updateTwinConnections(PanelBlockEntity panel, BlockGetter level, BlockPos pos) {
        PanelBlockEntity twin = panel.twin();
        BlockState updated = withConnections(twin.getBlockState(), twin, level, pos);
        if (updated != twin.getBlockState())
            panel.twinStateChanged(updated);
    }

    /**
     * A console stays where it is when the block it was placed on is broken
     * or moved away (players asked for it, and a locked cabinet could
     * otherwise be had by breaking the block behind it). It can also be
     * placed against anything.
     */
    @Override
    public boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return true;
    }

    /**
     * Re-evaluates the connections of the console at {@code pos} and its
     * eight neighbours — after a change neighbours can't see through a block
     * update (shape, casing, or block entity data arriving after placement).
     */
    public static void refreshConnections(Level level, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos at = pos.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(at);
                    if (!(state.getBlock() instanceof PanelBlock block))
                        continue;
                    BlockState updated = block.withConnections(state, level, at);
                    if (updated != state)
                        level.setBlock(at, updated, Block.UPDATE_CLIENTS);
                    if (isDouble(state) && level.getBlockEntity(at) instanceof PanelBlockEntity panel && panel.twin() != null)
                        block.updateTwinConnections(panel, level, at);
                }
    }

    private BlockState withConnections(BlockState state, BlockGetter level, BlockPos pos) {
        return withConnections(state, null, level, pos);
    }

    private BlockState withConnections(BlockState state, @org.jetbrains.annotations.Nullable PanelBlockEntity self,
                                       BlockGetter level, BlockPos pos) {
        ConsoleOrientation orientation = ConsoleOrientation.of(state);
        return state
                .setValue(CONNECT_N, joins(state, self, orientation, level, pos, 0, -1))
                .setValue(CONNECT_S, joins(state, self, orientation, level, pos, 0, 1))
                .setValue(CONNECT_W, joins(state, self, orientation, level, pos, -1, 0))
                .setValue(CONNECT_E, joins(state, self, orientation, level, pos, 1, 0))
                .setValue(DIAG_NE, joins(state, self, orientation, level, pos, 1, -1))
                .setValue(DIAG_NW, joins(state, self, orientation, level, pos, -1, -1))
                .setValue(DIAG_SE, joins(state, self, orientation, level, pos, 1, 1))
                .setValue(DIAG_SW, joins(state, self, orientation, level, pos, -1, 1));
    }

    private record Placed(BlockState state, @org.jetbrains.annotations.Nullable PanelBlockEntity console) {
    }

    private static java.util.List<Placed> consolesAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PanelBlock))
            return java.util.List.of();
        PanelBlockEntity panel = level.getBlockEntity(pos) instanceof PanelBlockEntity found ? found : null;
        Placed first = new Placed(state, panel);
        if (panel == null || panel.twin() == null)
            return java.util.List.of(first);
        return java.util.List.of(first, new Placed(panel.twin().getBlockState(), panel.twin()));
    }

    @org.jetbrains.annotations.Nullable
    private static PanelBlockEntity matchAt(BlockGetter level, BlockPos pos, BlockState likeState, ConsoleShape likeShape) {
        for (Placed placed : consolesAt(level, pos))
            if (placed.console() != null && placed.state().getValue(FACE) == likeState.getValue(FACE)
                    && placed.state().getValue(FACING) == likeState.getValue(FACING)
                    && placed.console().shape().zStart() == likeShape.zStart())
                return placed.console();
        return null;
    }

    private static BlockPos step(BlockPos pos, ConsoleOrientation orientation, int mx, int mz) {
        Vec3 d = orientation.rotate(new Vec3(mx, 0, mz));
        return pos.offset((int) Math.round(d.x), (int) Math.round(d.y), (int) Math.round(d.z));
    }

    /**
     * Whether the console one step along model x/z joins this one: same
     * placement, shape, casing and copied block. Sloped consoles only join side by side —
     * front-to-back neighbours make a sawtooth, not one surface. In a double
     * block each console joins on its own, to whichever console beside it matches.
     */
    private boolean joins(BlockState state, @org.jetbrains.annotations.Nullable PanelBlockEntity self, ConsoleOrientation orientation,
                          BlockGetter level, BlockPos pos, int mx, int mz) {
        PanelBlockEntity own = self != null ? self : level.getBlockEntity(pos) instanceof PanelBlockEntity found ? found : null;
        ConsoleShape shape = self != null ? shapeOf(self, state) : shapeAt(level, pos, state);
        if (mz != 0 && !shape.isFlat())
            return false;
        // a half panel's front or back edge meets nothing: the other half of the block is empty
        if (mz != 0 && shape.isPartial())
            return false;
        BlockPos other = step(pos, orientation, mx, mz);
        for (Placed neighbor : consolesAt(level, other)) {
            if (!neighbor.state().is(this) || neighbor.state().getValue(FACE) != state.getValue(FACE)
                    || neighbor.state().getValue(FACING) != state.getValue(FACING))
                continue;
            ConsoleShape theirs = neighbor.console() != null ? shapeOf(neighbor.console(), neighbor.state()) : defaultShape(neighbor.state());
            if (!shape.equals(theirs))
                continue;
            // an edge a player has parted stays parted; a diagonal neighbour is only
            // part of the surface if it is joined to both consoles between
            if (mx == 0 || mz == 0) {
                if (sealedBetween(own, neighbor.console(), edgeIndex(mx, mz)))
                    continue;
            } else {
                PanelBlockEntity besideA = matchAt(level, step(pos, orientation, mx, 0), state, shape);
                PanelBlockEntity besideB = matchAt(level, step(pos, orientation, 0, mz), state, shape);
                if (sealedBetween(neighbor.console(), besideA, edgeIndex(0, -mz))
                        || sealedBetween(neighbor.console(), besideB, edgeIndex(-mx, 0)))
                    continue;
            }
            // cabinets join only where their doors make sense together
            if (cabinet() != null && !doorsOf(own).joins(doorsOf(neighbor.console()), mx))
                continue;
            if (casingOf(own) == casingOf(neighbor.console()) && materialOf(own) == materialOf(neighbor.console()))
                return true;
        }
        return false;
    }

    /**
     * Whether the console at {@code pos} is joined to one at {@code target}:
     * one of its eight neighbours in its own plane, and joining it by the same
     * rule the edge flags follow. Asked while a chunk is drawn, of whatever
     * view of the world the renderer has.
     */
    public boolean joinedToward(BlockState state, BlockGetter level, BlockPos pos, BlockPos target) {
        return joinedToward(state, null, level, pos, target);
    }

    public boolean joinedToward(BlockState state, @org.jetbrains.annotations.Nullable PanelBlockEntity self,
                                BlockGetter level, BlockPos pos, BlockPos target) {
        ConsoleOrientation orientation = ConsoleOrientation.of(state);
        for (int mx = -1; mx <= 1; mx++)
            for (int mz = -1; mz <= 1; mz++) {
                if (mx == 0 && mz == 0)
                    continue;
                if (step(pos, orientation, mx, mz).equals(target))
                    return joins(state, self, orientation, level, pos, mx, mz);
            }
        return false;
    }

    private static final BooleanProperty[] JOINS = { CONNECT_N, CONNECT_S, CONNECT_W, CONNECT_E, DIAG_NE, DIAG_NW, DIAG_SE, DIAG_SW };

    static int joinMask(BlockState state) {
        int mask = 0;
        for (int i = 0; i < JOINS.length; i++)
            if (state.getValue(JOINS[i]))
                mask |= 1 << i;
        return mask;
    }

    static BlockState withJoins(BlockState state, int mask) {
        for (int i = 0; i < JOINS.length; i++)
            state = state.setValue(JOINS[i], (mask & 1 << i) != 0);
        return state;
    }

    private static final BooleanProperty[] EDGES = { CONNECT_N, CONNECT_S, CONNECT_W, CONNECT_E };
    private static final int[][] EDGE_STEPS = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };

    /**
     * The console at {@code start} and every console joined to it edge by
     * edge, breadth-first from it (it comes first), at most {@code max}.
     * Only looks into loaded chunks; empty if there is no console at {@code start}.
     */
    public static java.util.List<PanelBlockEntity> joinedConsoles(Level level, BlockPos start, int max) {
        java.util.List<PanelBlockEntity> group = new java.util.ArrayList<>();
        if (!level.isLoaded(start) || !(level.getBlockEntity(start) instanceof PanelBlockEntity first))
            return group;
        java.util.Set<PanelBlockEntity> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.ArrayDeque<PanelBlockEntity> queue = new java.util.ArrayDeque<>();
        queue.add(first);
        seen.add(first);
        while (!queue.isEmpty() && group.size() < max) {
            PanelBlockEntity console = queue.poll();
            group.add(console);
            BlockState state = console.getBlockState();
            if (!(state.getBlock() instanceof PanelBlock))
                continue;
            ConsoleOrientation orientation = ConsoleOrientation.of(state);
            for (int i = 0; i < EDGES.length; i++) {
                if (!state.getValue(EDGES[i]))
                    continue;
                BlockPos next = step(console.getBlockPos(), orientation, EDGE_STEPS[i][0], EDGE_STEPS[i][1]);
                if (!level.isLoaded(next))
                    continue;
                PanelBlockEntity joined = matchAt(level, next, state, console.shape());
                if (joined != null && seen.add(joined))
                    queue.add(joined);
            }
        }
        return group;
    }

    private static ConsoleShape shapeAt(BlockGetter level, BlockPos pos, BlockState state) {
        CabinetKind cabinet = cabinetOf(state);
        if (cabinet != null)
            return cabinet.shape();
        if (level.getBlockEntity(pos) instanceof PanelBlockEntity panel)
            return panel.shape();
        return defaultShape(state);
    }

    private static ConsoleShape shapeOf(PanelBlockEntity console, BlockState state) {
        CabinetKind cabinet = cabinetOf(state);
        return cabinet != null ? cabinet.shape() : console.shape();
    }

    /** The index in {@link #EDGES} of the edge a step along model x or z crosses. */
    private static int edgeIndex(int mx, int mz) {
        return mz < 0 ? 0 : mz > 0 ? 1 : mx < 0 ? 2 : 3;
    }

    /** Whether the edge between two consoles, seen from {@code from}, was parted by a player on either side. */
    private static boolean sealedBetween(@org.jetbrains.annotations.Nullable PanelBlockEntity from,
                                         @org.jetbrains.annotations.Nullable PanelBlockEntity to, int edge) {
        return from != null && from.edgeSealed(edge) || to != null && to.edgeSealed(edge ^ 1);
    }

    /**
     * Parts the console at {@code pos} from the one beside it, or joins them
     * again: whichever edge of the face the click is nearest to. Server side.
     * Tells {@code player}, if there is one, what happened. Returns false if
     * there is no console of the same kind and placement on that side.
     */
    public boolean toggleEdge(Level level, BlockPos pos, @org.jetbrains.annotations.Nullable Player player, Vec3 hitLocation) {
        BlockState world = level.getBlockState(pos);
        if (level.isClientSide || !world.is(this) || !(level.getBlockEntity(pos) instanceof PanelBlockEntity block))
            return false;
        Vec3 local = hitLocation.subtract(Vec3.atLowerCornerOf(pos));
        PanelBlockEntity panel = block.consoleAt(local);
        BlockState state = panel.getBlockState();
        Vec3 onFace = PanelFaceGeometry.of(state, panel.shape()).toFace(local);
        double[] toEdge = { onFace.y, 16 - onFace.y, onFace.x, 16 - onFace.x };
        int edge = 0;
        for (int i = 1; i < toEdge.length; i++)
            if (toEdge[i] < toEdge[edge])
                edge = i;
        BlockPos other = step(pos, ConsoleOrientation.of(state), EDGE_STEPS[edge][0], EDGE_STEPS[edge][1]);
        PanelBlockEntity beside = level.getBlockState(other).is(this) ? matchAt(level, other, state, panel.shape()) : null;
        if (beside == null) {
            tell(player, "edge_none");
            return false;
        }
        boolean parted = panel.edgeSealed(edge) || beside.edgeSealed(edge ^ 1);
        panel.setEdgeSealed(edge, !parted);
        beside.setEdgeSealed(edge ^ 1, false);
        refreshConnections(level, pos);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ROTATE_ITEM,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, parted ? 1.1f : 0.8f);
        tell(player, parted ? "edge_joined" : "edge_parted");
        return true;
    }

    protected static void tell(@org.jetbrains.annotations.Nullable Player player, String key) {
        if (player != null)
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.create_controlling." + key), true);
    }

    private static DoorStyle doorsAt(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PanelBlockEntity panel ? panel.doorStyle() : DoorStyle.DEFAULT;
    }

    private static DoorStyle doorsOf(@org.jetbrains.annotations.Nullable PanelBlockEntity panel) {
        return panel != null ? panel.doorStyle() : DoorStyle.DEFAULT;
    }

    private static ConsoleCasing casingOf(@org.jetbrains.annotations.Nullable PanelBlockEntity panel) {
        return panel != null ? panel.casing() : ConsoleCasing.DEFAULT;
    }

    @org.jetbrains.annotations.Nullable
    private static BlockState materialOf(@org.jetbrains.annotations.Nullable PanelBlockEntity panel) {
        return panel != null ? panel.material() : null;
    }

    // --- Wrench and casing --------------------------------------------------

    /**
     * Wrench: steps the console through the angle presets; a wall
     * console runs through them with its top edge raised, then its bottom.
     */
    public InteractionResult cycleShapePreset(BlockState state, Level level, BlockPos pos) {
        return cycleShapePreset(state, level, pos, null);
    }

    public InteractionResult cycleShapePreset(BlockState state, Level level, BlockPos pos, @org.jetbrains.annotations.Nullable Vec3 hitLocation) {
        if (!(level.getBlockEntity(pos) instanceof PanelBlockEntity block))
            return InteractionResult.PASS;
        PanelBlockEntity panel = hitLocation == null ? block : block.consoleAt(hitLocation.subtract(Vec3.atLowerCornerOf(pos)));
        boolean bothWays = state.getValue(FACE) == AttachFace.WALL;
        if (!level.isClientSide && panel.setShape(panel.shape().nextPreset(bothWays)))
            panel.markLayoutChanged();
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Sneak-click with a Create casing re-dresses the console; the old casing
     * comes back. With the casing it already wears, the click instead parts
     * the console from the one beside it at the nearest edge, or joins them
     * again (see {@link #toggleEdge}). Returns true if the item was one that
     * dresses this console.
     */
    protected boolean applyCasing(ItemStack stack, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ConsoleCasing casing = ConsoleCasing.byItemId(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        PanelBlockEntity panel = consoleHit(level, pos, hit);
        if (casing == null || panel == null)
            return false;
        if (level.isClientSide)
            return true;
        if (panel.casing() == casing) {
            toggleEdge(level, pos, player, hit.getLocation());
            return true;
        }
        ConsoleCasing previous = panel.casing();
        panel.setCasing(casing);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            previous.item().ifPresent(item -> player.getInventory().placeItemBackInInventory(new ItemStack(item)));
        }
        return true;
    }

    // --- Drops ---------------------------------------------------------------

    // Broken consoles keep their design: the drop carries the block entity
    // data (shulker-box style), which vanilla BlockItem placement restores
    @Override
    public java.util.List<ItemStack> getDrops(BlockState state,
            net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        var drops = super.getDrops(state, params);
        if (params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY)
                instanceof PanelBlockEntity panel) {
            boolean dropped = false;
            for (ItemStack stack : drops)
                if (stack.is(asItem())) {
                    panel.writeToItem(stack);
                    dropped = true;
                }
            if (dropped && panel.twin() != null) {
                ItemStack second = new ItemStack(asItem());
                panel.twin().writeToItem(second);
                drops = new java.util.ArrayList<>(drops);
                drops.add(second);
            }
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(
            //? if >=1.21 {
            net.minecraft.world.level.LevelReader level,
            //?} else {
            /*BlockGetter level,
            *///?}
            BlockPos pos, BlockState state) {
        ItemStack stack = super.getCloneItemStack(level, pos, state);
        if (level.getBlockEntity(pos) instanceof PanelBlockEntity panel)
            panel.writeToItem(stack);
        return stack;
    }


    public static boolean addTwin(Level level, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (hit == null || !(stack.getItem() instanceof net.minecraft.world.item.BlockItem item)
                || !(item.getBlock() instanceof PanelBlock block) || !block.halfPanel() || block.cabinet() != null)
            return false;
        BlockPos pos = hit.getBlockPos().relative(hit.getDirection());
        BlockState state = level.getBlockState(pos);
        if (!state.is(block) || isDouble(state) || hit.getDirection() != supportSide(state)
                || !(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            return false;
        Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        if (aimedHalf(state, local) == state.getValue(HALF) || !player.mayUseItemAt(pos, hit.getDirection(), stack))
            return false;
        if (level.isClientSide)
            return true;
        // it faces as one placed on its own would, the way the player looks, along the line the halves allow
        Vec3 look = dev.mccastle91.createcontrolling.util.BlockSpace.direction(level, pos,
                Vec3.directionFromRotation(0, player.getYRot()));
        Direction facing = state.getValue(FACING);
        panel.setTwinSameWay(look.x * facing.getStepX() + look.z * facing.getStepZ() > 0);
        level.setBlock(pos, block.withConnections(state.setValue(DOUBLE, true), level, pos), Block.UPDATE_ALL);
        PanelBlockEntity twin = panel.twin();
        if (twin == null)
            return false;
        CompoundTag design = dev.mccastle91.createcontrolling.util.McCompat.blockEntityData(stack);
        if (design != null)
            twin.loadDesign(design, level.registryAccess());
        if (state.getValue(FACE) == AttachFace.WALL)
            twin.setShape(ConsoleShape.FLAT);
        twin.markLayoutChanged();
        refreshConnections(level, pos);
        net.minecraft.world.level.block.SoundType sound = state.getSoundType();
        level.playSound(null, pos, sound.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS,
                (sound.getVolume() + 1) / 2f, sound.getPitch() * 0.8f);
        level.gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE, pos);
        if (!player.getAbilities().instabuild)
            stack.shrink(1);
        return true;
    }

    private static Direction supportSide(BlockState state) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> Direction.UP;
            case CEILING -> Direction.DOWN;
            default -> state.getValue(FACING);
        };
    }

    public ItemStack takeTwin(Level level, BlockPos pos, PanelBlockEntity taken) {
        ItemStack item = new ItemStack(asItem());
        if (!(level.getBlockEntity(pos) instanceof PanelBlockEntity panel) || panel.twin() == null)
            return ItemStack.EMPTY;
        taken.writeToItem(item);
        BlockState state = level.getBlockState(pos);
        if (taken == panel.twin()) {
            level.setBlock(pos, withConnections(state.setValue(DOUBLE, false), level, pos), Block.UPDATE_ALL);
            // the block it copied may have been what lit the place
            panel.updateMaterialLight();
        } else {
            PanelBlockEntity kept = panel.twin();
            CompoundTag data = kept.saveConsole(level.registryAccess());
            BlockState alone = kept.getBlockState().setValue(DOUBLE, false);
            panel.clearDrivenSignals();
            level.setBlock(pos, alone, Block.UPDATE_ALL);
            panel.loadDesign(data, level.registryAccess());
            panel.markLayoutChanged();
            level.setBlock(pos, withConnections(alone, level, pos), Block.UPDATE_ALL);
        }
        refreshConnections(level, pos);
        return item;
    }

    @org.jetbrains.annotations.Nullable
    public static PanelBlockEntity consoleHit(Level level, BlockPos pos, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            return null;
        if (panel.twin() == null)
            return panel;
        Vec3 point = dev.mccastle91.createcontrolling.util.BlockSpace.point(level, pos, hit.getLocation());
        return panel.consoleAt(point.subtract(Vec3.atLowerCornerOf(pos)));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target,
            //? if >=1.21 {
            net.minecraft.world.level.LevelReader level,
            //?} else {
            /*BlockGetter level,
            *///?}
            BlockPos pos, Player player) {
        ItemStack stack = super.getCloneItemStack(state, target, level, pos, player);
        if (isDouble(state) && stack.is(asItem()) && level.getBlockEntity(pos) instanceof PanelBlockEntity panel)
            panel.consoleAt(target.getLocation().subtract(Vec3.atLowerCornerOf(pos))).writeToItem(stack);
        return stack;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return blockEntityType().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != blockEntityType())
            return null;
        if (level.isClientSide)
            return (lvl, pos, st, be) -> ((PanelBlockEntity) be).clientTick();
        return (lvl, pos, st, be) -> ((PanelBlockEntity) be).serverTick();
    }

    // --- Interaction --------------------------------------------------------

    //? if >=1.21 {
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hitResult) {
        if (useSpecialItem(stack, level, pos, player, hitResult))
            return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return interact(state, level, pos, player, hitResult);
    }
    //?} else {
    /*@Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hitResult) {
        if (useSpecialItem(player.getItemInHand(hand), level, pos, player, hitResult))
            return InteractionResult.sidedSuccess(level.isClientSide);
        return interact(state, level, pos, player, hitResult);
    }
    *///?}

    /**
     * A renamed name tag used on a readout writes its name on the line that
     * readout (or that row of a display board) shows, as on Create's nixie
     * tubes and display boards. The tag is kept. The text stays until a
     * Display Link writes the line. True if the click was the tag's.
     */
    private boolean nameReadout(ItemStack stack, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!stack.is(net.minecraft.world.item.Items.NAME_TAG) || !dev.mccastle91.createcontrolling.util.McCompat.hasCustomName(stack))
            return false;
        Optional<ConsolePicker.Aimed> aim = aim(level, pos, player, hit,
                part -> part instanceof dev.mccastle91.createcontrolling.panel.element.ReadoutElement
                        && !(part instanceof dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement));
        if (aim.isEmpty())
            return false;
        PanelBlockEntity panel = aim.get().console();
        Optional<ConsolePicker.Pick> aimed = Optional.of(aim.get().pick());
        dev.mccastle91.createcontrolling.panel.element.ReadoutElement readout =
                (dev.mccastle91.createcontrolling.panel.element.ReadoutElement) aimed.get().element();
        int row = Math.max(0, Math.min(readout.rows() - 1, (int) (aimed.get().localY() / (readout.depth() / readout.rows()))));
        int line = readout.line(row);
        if (line != dev.mccastle91.createcontrolling.panel.element.ReadoutElement.NO_LINE && !level.isClientSide) {
            panel.setFloorSource(line, null);
            if (panel.setDisplayLine(line, net.minecraft.network.chat.Component.literal(stack.getHoverName().getString())))
                panel.syncDisplayLines();
        }
        return true;
    }

    /** Items that act on the console itself rather than on a component. */
    private boolean useSpecialItem(ItemStack stack, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        boolean shut = doorsClosed(level.getBlockState(pos));
        // a key aimed at the key switch it belongs to goes into the switch, not to a cabinet's lock
        if (!shut && pick(level.getBlockState(pos), level, pos, player, hit)
                .map(aimed -> aimed.element() instanceof dev.mccastle91.createcontrolling.panel.element.KeySwitchElement keyed
                        && keyed.wants(stack, level.registryAccess())).orElse(false))
            return false;
        if (!shut && nameReadout(stack, level, pos, player, hit))
            return true;
        if (useKey(stack, level, pos, player))
            return true;
        // a locked cabinet is not dressed, glazed or parted from its neighbours
        if (shut && !stack.isEmpty() && lockedAt(level, pos)) {
            refuseLocked(level, pos, player);
            return true;
        }
        // dressing the console takes a sneak-click, so that a dye or a casing in the hand
        // while working the parts changes nothing by accident (see dresses); a copycat's
        // block stays on a plain click (see dressesOnPlainClick)
        if ((player.isShiftKeyDown() && dresses(stack, level, pos, hit)) || dressesOnPlainClick(stack, level, pos, hit)) {
            if (stack.is(net.minecraft.world.item.Items.GLASS_PANE)) {
                if (!level.isClientSide)
                    toggleWindow(level, pos, player, stack);
                return true;
            }
            // behind shut doors only the outside can be worked on
            if (!shut && applyPlateDye(stack, level, pos, player, hit))
                return true;
            if (applyCasing(stack, level, pos, player, hit))
                return true;
        }
        // any other click on a shut cabinet opens it
        if (shut)
            return false;
        if (stack.getItem() instanceof PanelBlueprintItem) {
            PanelBlueprintItem.useOnPanel(stack, level, consoleHit(level, pos, hit), player);
            return true;
        }
        return false;
    }

    /**
     * Whether a sneak-click with this item changes the console's look: a dye
     * (the plate), a casing (the body, or the join at an edge), a glass pane
     * on a cabinet (its doors). The game doesn't pass a sneaking click with
     * an item in hand to the block; for these items the mod asks it to (see
     * {@code CreateControllingMod.onRightClickBlock}).
     */
    public boolean dresses(ItemStack stack, Level level, BlockPos pos, BlockHitResult hit) {
        if (stack.isEmpty())
            return false;
        if (stack.is(net.minecraft.world.item.Items.GLASS_PANE) || stack.getItem() instanceof KeyItem)
            return cabinet() != null;
        return net.minecraft.world.item.DyeColor.getColor(stack) != null
                || ConsoleCasing.byItemId(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()) != null;
    }

    /**
     * Whether a plain click with this item acts on the console itself rather
     * than on the part under it. Nothing does on an ordinary console; a
     * copycat console takes its block this way.
     */
    public boolean dressesOnPlainClick(ItemStack stack, Level level, BlockPos pos, BlockHitResult hit) {
        // a key works the cabinet's lock, whatever part is under the crosshair
        return cabinet() != null && (stack.getItem() instanceof KeyItem
                || stack.getItem() instanceof dev.mccastle91.createcontrolling.item.KeyRingItem);
    }

    // --- Locks ---------------------------------------------------------------

    /** Obsidian's: what a locked cabinet is like to break for someone without its key. */
    private static final float LOCKED_HARDNESS = 50f;
    private static final float LOCKED_BLAST_RESISTANCE = 1200f;

    /** Whether the cabinet at {@code pos}, or one joined to it (they open as one), is locked. */
    public static boolean lockedAt(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).hasProperty(OPEN))
            return false;
        if (level.getBlockEntity(pos) instanceof PanelBlockEntity panel && panel.locked())
            return true;
        for (PanelBlockEntity cabinet : joinedConsoles(level, pos, MAX_DOOR_GROUP))
            if (cabinet.locked())
                return true;
        return false;
    }

    /** Whether the player has, in the off hand or on a worn Key Ring, the key of every locked cabinet joined into the one at {@code pos}. */
    public static boolean wearsKeys(Level level, BlockPos pos, Player player) {
        for (PanelBlockEntity cabinet : joinedConsoles(level, pos, MAX_DOOR_GROUP))
            if (cabinet.locked() && !KeyItem.ready(player, cabinet.lockId()))
                return false;
        return true;
    }

    /** Tells a player the cabinet is locked, with a locked chest's rattle. Server side. */
    public static void refuseLocked(Level level, BlockPos pos, @org.jetbrains.annotations.Nullable Player player) {
        if (level.isClientSide)
            return;
        tell(player, "locked");
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHEST_LOCKED,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1f);
    }

    /**
     * A click with a key on a cabinet; true if the item was a key and this is
     * a cabinet. On a cabinet without a lock it fits one: a blank key is cut
     * to the new lock, a cut key gets a lock that it (and every copy of it)
     * already works. On a cabinet with a lock, its key locks it (shutting the
     * doors) and unlocks it (opening them); a sneak-click with the key on an
     * unlocked cabinet takes the lock out. Any other key is refused, a blank
     * one too: keys are copied from a key, never from a lock. Cabinets joined
     * into one are worked together, each by the keys that fit it.
     */
    public boolean useKey(ItemStack stack, Level level, BlockPos pos, Player player) {
        boolean ring = stack.getItem() instanceof dev.mccastle91.createcontrolling.item.KeyRingItem;
        if (cabinet() == null || !(ring || stack.getItem() instanceof KeyItem)
                || !(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            return false;
        if (level.isClientSide)
            return true;
        // a ring works a lock with the key on it that fits; it fits no new lock and takes none out
        if (ring && !panel.hasLock()) {
            tell(player, "ring_no_lock");
            return true;
        }
        java.util.UUID cut = !ring ? KeyItem.cut(stack)
                : dev.mccastle91.createcontrolling.item.KeyRingItem.holds(stack, panel.lockId(), level.registryAccess())
                ? panel.lockId() : null;
        java.util.List<PanelBlockEntity> group = joinedConsoles(level, pos, MAX_DOOR_GROUP);
        float pitch;
        if (!panel.hasLock()) {
            if (cut == null) {
                cut = java.util.UUID.randomUUID();
                if (stack.getCount() == 1) {
                    KeyItem.setCut(stack, cut);
                } else {
                    ItemStack key = stack.copy();
                    key.setCount(1);
                    stack.shrink(1);
                    KeyItem.setCut(key, cut);
                    player.getInventory().placeItemBackInInventory(key);
                }
                tell(player, "lock_fitted_cut");
            } else {
                tell(player, "lock_fitted");
            }
            for (PanelBlockEntity cabinet : group)
                if (cabinet.cabinet() != null && !cabinet.hasLock())
                    cabinet.setLock(cut);
            pitch = 1.4f;
        } else if (!panel.lockId().equals(cut)) {
            tell(player, ring ? "ring_no_fit" : cut == null ? "key_blank_refused" : "key_wrong");
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHEST_LOCKED,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1f);
            return true;
        } else if (panel.locked()) {
            for (PanelBlockEntity cabinet : group)
                if (cut.equals(cabinet.lockId()))
                    cabinet.setLocked(false);
            tell(player, "unlocked");
            setDoors(level, pos, true, true);
            pitch = 1.2f;
        } else if (player.isShiftKeyDown() && !ring) {
            for (PanelBlockEntity cabinet : group)
                if (cut.equals(cabinet.lockId()))
                    cabinet.setLock(null);
            tell(player, "lock_removed");
            pitch = 0.7f;
        } else {
            setDoors(level, pos, false);
            for (PanelBlockEntity cabinet : group)
                if (cut.equals(cabinet.lockId()))
                    cabinet.setLocked(true);
            tell(player, "locked_now");
            pitch = 0.9f;
        }
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.TRIPWIRE_CLICK_ON,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.9f, pitch);
        return true;
    }

    /** Locked, a cabinet is as slow to break as obsidian for anyone who doesn't carry its key. */
    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        float progress = super.getDestroyProgress(state, player, level, pos);
        if (level.getBlockEntity(pos) instanceof PanelBlockEntity panel && panel.locked()
                && !KeyItem.holds(player, panel.lockId())) {
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness > 0 && hardness < LOCKED_HARDNESS)
                progress *= hardness / LOCKED_HARDNESS;
        }
        return progress;
    }

    /** And it stands up to a blast like obsidian. */
    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos,
                                        net.minecraft.world.level.Explosion explosion) {
        if (level.getBlockEntity(pos) instanceof PanelBlockEntity panel && panel.locked())
            return LOCKED_BLAST_RESISTANCE;
        return super.getExplosionResistance(state, level, pos, explosion);
    }

    /**
     * Sneak-click with a dye paints the face plate that colour; gray dye puts
     * the standard plate back. One dye is used up, unless the plate already
     * has that colour. Returns true if the item was a dye.
     */
    private boolean applyPlateDye(ItemStack stack, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        net.minecraft.world.item.DyeColor dye = net.minecraft.world.item.DyeColor.getColor(stack);
        PanelBlockEntity panel = consoleHit(level, pos, hit);
        if (dye == null || panel == null)
            return false;
        if (level.isClientSide || !panel.setPlateColor(dye))
            return true;
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.DYE_USE,
                net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        if (!player.getAbilities().instabuild)
            stack.shrink(1);
        return true;
    }

    /**
     * Opens or shuts the cabinet at {@code pos} and every cabinet joined to
     * it, with one sound. Server side; does nothing on a block without doors.
     */
    public static void setDoors(Level level, BlockPos pos, boolean open) {
        setDoors(level, pos, open, false);
    }

    /** @param withKey whether whoever opens them has the key: locked doors open to nothing else */
    public static void setDoors(Level level, BlockPos pos, boolean open, boolean withKey) {
        if (level.isClientSide || !level.getBlockState(pos).hasProperty(OPEN))
            return;
        if (open && !withKey && lockedAt(level, pos))
            return;
        boolean any = false;
        for (PanelBlockEntity cabinet : joinedConsoles(level, pos, MAX_DOOR_GROUP)) {
            BlockState state = cabinet.getBlockState();
            if (!state.hasProperty(OPEN) || state.getValue(OPEN) == open)
                continue;
            // the recess is too shallow for a guarded switch's lid standing open: the doors push it shut
            if (!open)
                cabinet.closeGuards();
            level.setBlock(cabinet.getBlockPos(), state.setValue(OPEN, open), Block.UPDATE_ALL);
            any = true;
        }
        if (any)
            level.playSound(null, pos, open ? net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN
                    : net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.15f);
    }

    /**
     * A glass pane on a cabinet glazes its doors, so what is inside shows
     * while they are shut; on glazed doors it takes the glass out again and
     * hands the pane back. Server side. Returns false on anything but a cabinet.
     */
    public boolean toggleWindow(Level level, BlockPos pos, @org.jetbrains.annotations.Nullable Player player, ItemStack pane) {
        if (level.isClientSide || cabinet() == null || !(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            return false;
        boolean glazed = !panel.windowed();
        panel.setWindowed(glazed);
        level.playSound(null, pos, glazed ? net.minecraft.sounds.SoundEvents.GLASS_PLACE
                : net.minecraft.sounds.SoundEvents.ITEM_FRAME_REMOVE_ITEM,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1f);
        if (player != null && !player.getAbilities().instabuild) {
            if (glazed)
                pane.shrink(1);
            else
                player.getInventory().placeItemBackInInventory(new ItemStack(net.minecraft.world.item.Items.GLASS_PANE));
        }
        return true;
    }

    /** Whether a click on an open cabinet landed on its rim or on a door leaf: that shuts it. */
    private static boolean hitsFrame(BlockState state, CabinetKind cabinet, DoorStyle doors, BlockPos pos, BlockHitResult hit) {
        Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        Vec3 onFace = PanelFaceGeometry.of(state, cabinet.shape()).toFace(local);
        return CabinetGeometry.onFrame(cabinet, doors, CabinetGeometry.Joins.of(state), onFace.x, onFace.y, onFace.z);
    }

    /** The part under the player's crosshair, if any. */
    public static Optional<ConsolePicker.Pick> pick(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return pick(state, level, pos, player, hitResult, dev.mccastle91.createcontrolling.panel.element.PanelElement::takesClicks);
    }

    /** As above, among the parts {@code pickable} accepts. */
    public static Optional<ConsolePicker.Pick> pick(BlockState state, Level level, BlockPos pos, Player player,
                                                     BlockHitResult hitResult, java.util.function.Predicate<dev.mccastle91.createcontrolling.panel.element.PanelElement> pickable) {
        return aim(level, pos, player, hitResult, pickable).map(ConsolePicker.Aimed::pick);
    }

    public static Optional<ConsolePicker.Aimed> aim(Level level, BlockPos pos, Player player, BlockHitResult hitResult,
                                                    java.util.function.Predicate<dev.mccastle91.createcontrolling.panel.element.PanelElement> pickable) {
        if (!(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            return Optional.empty();
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        // on a physics vehicle the console is in a space of its own; the eye and the hit have to be in it
        Vec3 eye = dev.mccastle91.createcontrolling.util.BlockSpace.eye(level, pos, player).subtract(origin);
        Vec3 direction = dev.mccastle91.createcontrolling.util.BlockSpace.point(level, pos, hitResult.getLocation()).subtract(origin).subtract(eye);
        return ConsolePicker.pick(panel, eye, direction, pickable);
    }

    private InteractionResult interact(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        boolean sneaking = player.isShiftKeyDown();
        // a shut cabinet does one thing: it opens
        if (doorsClosed(state)) {
            // locked, it opens only to someone with its key in the off hand or on a worn ring
            // (and stays locked: shut again, it is shut to the rest)
            if (!lockedAt(level, pos))
                setDoors(level, pos, true);
            else if (wearsKeys(level, pos, player))
                setDoors(level, pos, true, true);
            else
                refuseLocked(level, pos, player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        Optional<ConsolePicker.Aimed> aim = aim(level, pos, player, hitResult,
                dev.mccastle91.createcontrolling.panel.element.PanelElement::takesClicks);
        Optional<ConsolePicker.Pick> pick = aim.map(ConsolePicker.Aimed::pick);

        // Edit mode: sneak-use opens the designer (client screen), unless the
        // crosshair is on a component that takes sneak-clicks (knobs, sliders, guarded switches)
        if (sneaking && !pick.map(hit -> hit.element().takesSneakClicks()).orElse(false)) {
            PanelBlockEntity aimed = aim.map(ConsolePicker.Aimed::console).orElseGet(() -> consoleHit(level, pos, hitResult));
            if (level.isClientSide && aimed != null && aimed.isTwin() && CCClientHooks.OPEN_TWIN_DESIGNER != null)
                CCClientHooks.OPEN_TWIN_DESIGNER.accept(pos);
            else if (level.isClientSide && CCClientHooks.OPEN_DESIGNER != null)
                CCClientHooks.OPEN_DESIGNER.accept(pos);
            return InteractionResult.SUCCESS;
        }
        CabinetKind cabinet = cabinet();
        if (pick.isEmpty() && cabinet != null && hitsFrame(state, cabinet, doorsAt(level, pos), pos, hitResult)) {
            setDoors(level, pos, false);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (aim.isEmpty())
            return InteractionResult.PASS;

        // Play mode: the component under the crosshair acts, server-side
        if (!level.isClientSide) {
            ConsolePicker.Pick hit = aim.get().pick();
            aim.get().console().clickElement(hit.element().id(), hit.zone(), hit.localX(), hit.localY(), sneaking, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
