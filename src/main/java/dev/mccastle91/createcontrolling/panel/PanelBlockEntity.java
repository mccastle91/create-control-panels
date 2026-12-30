package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.link.CCLink;
import dev.mccastle91.createcontrolling.link.LinkPort;
import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PartSound;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A console: its sloped shape, its casing, and the components on its face.
 * All state is server-authoritative and synced to clients whole.
 */
public class PanelBlockEntity extends BlockEntity {

    public static final String TAG_LAYOUT = "Layout";
    public static final String TAG_SHAPE = "Shape";
    public static final String TAG_CASING = "Casing";
    public static final String TAG_PLATE = "Plate";
    public static final String TAG_MATERIAL = "Material";
    public static final String TAG_MATERIAL_ITEM = "MaterialItem";
    public static final String TAG_RUNTIME = "Runtime";
    public static final String TAG_RUNTIME_TEXT = "Text";
    public static final String TAG_RUNTIME_ID = "Id";
    public static final String TAG_RUNTIME_STRENGTH = "S";
    public static final String TAG_DISPLAY_LINES = "DisplayLines";
    public static final String TAG_INTEGRATIONS = "Integrations";
    public static final String TAG_DISPLAY_LINE = "L";
    public static final String TAG_DISPLAY_TEXT = "T";
    public static final String TAG_NAME = "Name";
    public static final String TAG_DOORS = "Doors";
    public static final String TAG_SEALED = "Sealed";
    public static final String TAG_WINDOW = "Window";
    public static final String TAG_LOCK = "Lock";
    public static final String TAG_LOCKED = "Locked";
    /** The other consoles of the block (see {@link #consoles}): each its {@link #TAG_SLOT}, {@link #TAG_STATE} and own data. */
    public static final String TAG_PIECES = "Pieces";
    public static final String TAG_SLOT = "Slot";
    public static final String TAG_STATE = "State";
    /** How the first console stood when the others were saved: a structure turns the block under its data, and they have to follow. */
    public static final String TAG_PIECES_FACING = "PiecesFacing";
    public static final String TAG_PIECES_MIRRORED = "PiecesMirrored";
    /** How many consoles fit one block: four short corners. */
    public static final int MAX_PIECES = 4;
    public static final int MAX_NAME_LENGTH = PanelElement.MAX_NAME_LENGTH;

    private PanelLayout layout = new PanelLayout();
    /** What computers can call this console by; empty when it has none. Not copied by blueprints. */
    private String name = "";
    private ConsoleShape shape = ConsoleShape.DEFAULT;
    private ConsoleCasing casing = ConsoleCasing.DEFAULT;
    /** The dye the face plate is painted with, or null for the standard plate. */
    @org.jetbrains.annotations.Nullable
    private net.minecraft.world.item.DyeColor plateColor;
    /** The block a copycat console looks like, or null: only the copycat console block sets one. */
    @org.jetbrains.annotations.Nullable
    private BlockState material;
    /** The item that block was applied with; it comes back when the block is swapped or removed. */
    private net.minecraft.world.item.ItemStack materialItem = net.minecraft.world.item.ItemStack.EMPTY;

    /**
     * The edges a player has parted from the console beside them, one bit
     * each in the order of {@code PanelBlock}'s edges (model n, s, w, e). An
     * edge is parted if either console says so. Not kept on the console's item.
     */
    private int sealedEdges;

    /** Whether a cabinet's doors are glazed: a frame around glass, which shows what is inside while they are shut. */
    private boolean windowed;
    /** The cut of the key that works this cabinet's lock; null while it has no lock. */
    @org.jetbrains.annotations.Nullable
    private java.util.UUID lockId;
    private boolean locked;

    /** How a cabinet is shut; an ordinary console has no doors and never saves this. */
    private DoorStyle doorStyle = DoorStyle.DEFAULT;

    /** Live network connections, one per linkable element; server only. */
    private final Map<UUID, LinkPort> linkPorts = new HashMap<>();
    private final java.util.List<LinkPort> inputPorts = new java.util.ArrayList<>();
    private final Map<UUID, java.util.List<LinkPort>> sendingExtras = new HashMap<>();

    /** What carries this console when it is not a block in the world (a contraption); null for a placed console. */
    @org.jetbrains.annotations.Nullable
    private ConsoleHost host;

    /**
     * The other consoles in this one's block, in the order of their slots.
     * The game knows one state and one block entity per block: that is the
     * first console, and it owns the rest. Replaced whole on every change,
     * since chunks are drawn from it on other threads.
     */
    private volatile List<PanelBlockEntity> extras = List.of();
    /** The console that owns this one, or null for the first of its block, which the game knows. */
    @org.jetbrains.annotations.Nullable
    private PanelBlockEntity owner;
    /** This console's number in its block, 1 to {@link #MAX_PIECES}; it keeps it whatever comes and goes beside it. */
    private int slot = 1;

    /** Text Display Links last sent, by line number. Saved with the console, but not on its item. */
    private final Map<Integer, Component> displayLines = new HashMap<>();
    /** Lines a Display Link fills from an Elevator Contact, and the shaft each names; saved as the contact's place. */
    private final Map<Integer, dev.mccastle91.createcontrolling.compat.create.ElevatorFloors> floorSources = new HashMap<>();
    public static final String TAG_FLOOR_SOURCES = "FloorSources";

    public PanelBlockEntity(BlockEntityType<? extends PanelBlockEntity> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        shape = PanelBlock.defaultShape(state);
        layout.setFaceDepth(shape.depth());
        syncCorner();
        ConsoleCasing fixed = fixedCasing();
        if (fixed != null)
            casing = fixed;
    }

    @org.jetbrains.annotations.Nullable
    private ConsoleCasing fixedCasing() {
        return getBlockState().getBlock() instanceof PanelBlock block ? block.fixedCasing() : null;
    }

    private static AttachFace attachFace(BlockState state) {
        return state.hasProperty(FaceAttachedHorizontalDirectionalBlock.FACE)
                ? state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) : AttachFace.FLOOR;
    }

    public PanelLayout getLayout() {
        return layout;
    }

    /**
     * Hands this console to a host: from then on it never touches the world
     * at its own position (which is not a place in the world), and asks the
     * host instead. Set before the console is given its data and level.
     */
    public void setHost(ConsoleHost host) {
        this.host = host;
        for (PanelBlockEntity extra : extras)
            extra.host = host;
    }

    /** This console's number in its block (see {@link #slot}). */
    public int slot() {
        return slot;
    }

    /** Whether this console belongs to another one, the first of its block, rather than to the block itself. */
    public boolean isExtra() {
        return owner != null;
    }

    /** Every console of the block, this one first and the rest by slot; on one of the rest, only itself. (Add-on API, since version 5.) */
    public List<PanelBlockEntity> consoles() {
        List<PanelBlockEntity> others = extras;
        if (others.isEmpty())
            return List.of(this);
        List<PanelBlockEntity> all = new java.util.ArrayList<>(others.size() + 1);
        all.add(this);
        all.addAll(others);
        return all;
    }

    /** The console with this number, this one included; null if there is none. */
    @org.jetbrains.annotations.Nullable
    public PanelBlockEntity piece(int slot) {
        for (PanelBlockEntity console : consoles())
            if (console.slot == slot)
                return console;
        return null;
    }

    /**
     * Puts another console of {@code state} into the block, in the lowest
     * free slot; null if it holds {@link #MAX_PIECES}. Whether it fits beside
     * the others is the caller's to know (see {@code PanelBlock.addPiece}).
     * (Add-on API, since version 5.)
     */
    @org.jetbrains.annotations.Nullable
    public PanelBlockEntity addPiece(BlockState state) {
        int free = 1;
        while (free <= MAX_PIECES && piece(free) != null)
            free++;
        PanelBlockEntity made = free > MAX_PIECES ? null : makePiece(free, state);
        if (made == null)
            return null;
        List<PanelBlockEntity> all = new java.util.ArrayList<>(extras);
        all.add(made);
        setExtras(all);
        piecesChanged();
        return made;
    }

    /** Takes one of the other consoles out of the block. */
    public void removePiece(PanelBlockEntity extra) {
        List<PanelBlockEntity> left = new java.util.ArrayList<>(extras);
        if (!left.remove(extra))
            return;
        extras = List.copyOf(left);
        extra.setRemoved();
        piecesChanged();
        updateMaterialLight(); // the block it copied may have been what lit the place
    }

    @org.jetbrains.annotations.Nullable
    private PanelBlockEntity makePiece(int slot, BlockState state) {
        if (!(state.getBlock() instanceof PanelBlock block)
                || !(block.newBlockEntity(worldPosition, state) instanceof PanelBlockEntity made))
            return null;
        made.owner = this;
        made.slot = slot;
        made.host = host;
        if (level != null)
            made.setLevel(level);
        return made;
    }

    private void setExtras(List<PanelBlockEntity> pieces) {
        pieces.sort(java.util.Comparator.comparingInt(PanelBlockEntity::slot));
        extras = List.copyOf(pieces);
    }

    /** After a console came, went or changed its state: the block's shape and drawing hold all of them. */
    private void piecesChanged() {
        invalidateShapes();
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        } else {
            setChanged();
            syncToClients();
        }
    }

    /** Gives one of the other consoles a new state (its joined edges). */
    public void pieceStateChanged(PanelBlockEntity extra, BlockState state) {
        extra.setBlockState(state);
        piecesChanged();
    }

    /** The console of this block a point within it (0-1) belongs to: the one standing there, or the nearest over an empty quarter. */
    public PanelBlockEntity consoleAt(net.minecraft.world.phys.Vec3 local) {
        List<PanelBlockEntity> all = consoles();
        if (all.size() == 1)
            return this;
        double[] away = new double[all.size()];
        double least = Double.POSITIVE_INFINITY;
        for (int i = 0; i < away.length; i++)
            least = Math.min(least, away[i] = Quarters.distance(all.get(i).getBlockState(), local));
        // on the line between two consoles stands the wall of the taller one: the point is
        // on whichever body reaches it
        PanelBlockEntity reaching = null, standing = null, nearest = null;
        boolean several = false;
        int quarter = Quarters.at(getBlockState(), local);
        for (int i = 0; i < away.length; i++) {
            if (away[i] > least + PanelBlock.BETWEEN)
                continue;
            PanelBlockEntity console = all.get(i);
            if (console.reaches(local)) {
                several = reaching != null;
                reaching = console;
            }
            if ((Quarters.of(console.getBlockState()) & quarter) != 0)
                standing = console;
            if (nearest == null)
                nearest = console;
        }
        return reaching != null && !several ? reaching : standing != null ? standing : nearest;
    }

    /** Whether a point (within the block) is in or on this console's own body. */
    private boolean reaches(net.minecraft.world.phys.Vec3 local) {
        for (net.minecraft.world.phys.AABB box : ConsoleShapes.collision(getBlockState(), shape).toAabbs())
            if (box.inflate(PanelBlock.BETWEEN).contains(local))
                return true;
        return false;
    }

    /**
     * Gives the parts here that share an id with one of another console in
     * the block an id of their own (one design can be used for several):
     * clicks and edits find a part, and its console, by its id.
     */
    private void keepPartsApart() {
        if (level == null || level.isClientSide)
            return;
        for (PanelBlockEntity other : (owner != null ? owner : this).consoles()) {
            if (other == this)
                continue;
            for (PanelElement element : layout.elements())
                if (other.layout.elementById(element.id()).isPresent())
                    element.renewId();
        }
    }

    /** The console of this block that has the part; this one if none has. */
    public PanelBlockEntity holding(UUID elementId) {
        for (PanelBlockEntity console : consoles())
            if (console.layout.elementById(elementId).isPresent())
                return console;
        return this;
    }

    /**
     * The console of this block an edit is for: the one it names (see
     * {@link PanelEditOps#KEY_PIECE}; null if that one is gone), else the one
     * with the part it names, else the first.
     */
    @org.jetbrains.annotations.Nullable
    public PanelBlockEntity addressedBy(CompoundTag op) {
        if (op.contains(PanelEditOps.KEY_PIECE))
            return piece(op.getInt(PanelEditOps.KEY_PIECE));
        return op.hasUUID("Id") ? holding(op.getUUID("Id")) : this;
    }

    public void loadDesign(CompoundTag data, HolderLookup.Provider registries) {
        readData(data, registries);
    }

    public CompoundTag saveConsole(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeData(tag, registries);
        return tag;
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        for (PanelBlockEntity extra : extras)
            extra.setLevel(level);
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        for (PanelBlockEntity extra : extras)
            extra.clearRemoved();
    }

    /** Where the console is in the world: its own position, or wherever its host has carried it. */
    private BlockPos placeInWorld() {
        return host != null ? host.position() : worldPosition;
    }

    private boolean linkAlive() {
        if (owner != null)
            return !isRemoved() && owner.linkAlive();
        return !isRemoved() && (host == null || host.alive());
    }

    @Override
    public void setChanged() {
        if (owner != null)
            owner.setChanged();
        else if (host == null)
            super.setChanged();
        else if (level != null && !level.isClientSide)
            host.changed();
    }

    public void setLayout(PanelLayout layout) {
        this.layout = layout;
        layout.setFaceDepth(shape.depth());
        syncCorner();
        keepPartsApart();
        markLayoutChanged();
    }

    public ConsoleShape shape() {
        return shape;
    }

    /** Tells the layout which corner this console is, and its faces at the present shape (nothing, if not a corner). */
    private void syncCorner() {
        CornerGeometry corner = PanelBlock.corner(getBlockState(), shape);
        layout.setCorner(corner == null ? null : new CornerKey(corner.kind(), corner.size(), corner.turned()), corner);
    }

    /**
     * Sets the shape as this console's placement allows it (see
     * {@link ConsoleShape#forFace}), saves it and sends it to clients. Returns true
     * if the shape changed. A corner refuses a shape that would put one of its
     * parts over the crease. (Add-on API, since version 5.)
     */
    public boolean setShape(ConsoleShape newShape) {
        if (cabinet() != null)
            return false; // a cabinet is always flat, at its own depth
        ConsoleShape target = PanelBlock.fitShape(getBlockState(), newShape);
        if (target.equals(shape))
            return false;
        CornerGeometry corner = PanelBlock.corner(getBlockState(), target);
        if (corner != null && !layout.fitsShape(corner))
            return false;
        shape = target;
        layout.setFaceDepth(shape.depth());
        syncCorner();
        invalidateShapes();
        refreshNeighbourConnections();
        setChanged();
        syncToClients();
        return true;
    }

    public ConsoleCasing casing() {
        return casing;
    }

    /** Whether this console keeps the given edge (0-3: model n, s, w, e) from joining its neighbour. */
    public boolean edgeSealed(int edge) {
        return (sealedEdges & 1 << edge) != 0;
    }

    /** Parts an edge from its neighbour or lets it join again; the caller refreshes the connections. */
    public void setEdgeSealed(int edge, boolean sealed) {
        int updated = sealed ? sealedEdges | 1 << edge : sealedEdges & ~(1 << edge);
        if (updated == sealedEdges)
            return;
        sealedEdges = updated;
        setChanged();
        syncToClients();
    }

    /** The cabinet this console is, or null for an ordinary one. */
    @org.jetbrains.annotations.Nullable
    public CabinetKind cabinet() {
        return PanelBlock.cabinetOf(getBlockState());
    }

    /** Whether this is a cabinet with its doors shut: its parts are out of reach. */
    public boolean doorsClosed() {
        return PanelBlock.doorsClosed(getBlockState());
    }

    public DoorStyle doorStyle() {
        return doorStyle;
    }

    /** Changes how a cabinet is shut; true if that changed anything. */
    public boolean setDoorStyle(DoorStyle style) {
        if (cabinet() == null || style == doorStyle)
            return false;
        doorStyle = style;
        invalidateShapes();
        setChanged();
        syncToClients();
        // which cabinets join depends on their doors
        refreshNeighbourConnections();
        return true;
    }

    public boolean windowed() {
        return windowed;
    }

    /** Glazes a cabinet's doors or takes the glass out; true if that changed anything. */
    public boolean setWindowed(boolean windowed) {
        if (cabinet() == null || windowed == this.windowed)
            return false;
        this.windowed = windowed;
        setChanged();
        syncToClients();
        return true;
    }

    /** The cut a key needs to work this cabinet's lock, or null if it has no lock. */
    @org.jetbrains.annotations.Nullable
    public java.util.UUID lockId() {
        return lockId;
    }

    public boolean hasLock() {
        return lockId != null;
    }

    /** Whether the cabinet is locked: its doors stay shut, and nothing about it can be changed. */
    public boolean locked() {
        return locked && lockId != null;
    }

    /** Fits a lock for keys of this cut, or takes the lock out (null); true if that changed anything. */
    public boolean setLock(@org.jetbrains.annotations.Nullable java.util.UUID cut) {
        if (cabinet() == null || java.util.Objects.equals(cut, lockId))
            return false;
        lockId = cut;
        if (cut == null)
            locked = false;
        setChanged();
        syncToClients();
        return true;
    }

    /** Locks or unlocks a cabinet that has a lock; true if that changed anything. */
    public boolean setLocked(boolean locked) {
        if (lockId == null || locked == this.locked)
            return false;
        this.locked = locked;
        setChanged();
        syncToClients();
        return true;
    }

    /** Shuts the lid of every guarded switch, as a hand would: a cabinet's doors do it as they shut. */
    public void closeGuards() {
        for (PanelElement element : layout.elements())
            if (element instanceof dev.mccastle91.createcontrolling.panel.element.CoveredSwitchElement guarded
                    && guarded.setGuardOpen(false))
                onElementStateChanged(element);
    }

    public String name() {
        return name;
    }

    /** Sets the console's name (cleaned, see {@link #cleanName}); true if it changed. */
    public boolean setName(String requested) {
        String clean = cleanName(requested);
        if (clean.equals(name))
            return false;
        name = clean;
        setChanged();
        syncToClients();
        return true;
    }

    /** Printable characters only, no formatting codes, trimmed, at most {@link #MAX_NAME_LENGTH}. */
    public static String cleanName(String requested) {
        return PanelElement.cleanName(requested);
    }

    /** The dye the face plate is painted with, or null for the standard plate. */
    @org.jetbrains.annotations.Nullable
    public net.minecraft.world.item.DyeColor plateColor() {
        return plateColor;
    }

    /**
     * Paints the face plate. Gray is the standard plate's own colour, so gray
     * dye (like null) puts the standard plate back. Returns true if the plate changed.
     */
    public boolean setPlateColor(@org.jetbrains.annotations.Nullable net.minecraft.world.item.DyeColor color) {
        net.minecraft.world.item.DyeColor plate = color == net.minecraft.world.item.DyeColor.GRAY ? null : color;
        if (plate == plateColor)
            return false;
        plateColor = plate;
        setChanged();
        syncToClients();
        return true;
    }

    public void setCasing(ConsoleCasing casing) {
        this.casing = casing;
        setChanged();
        syncToClients();
        refreshNeighbourConnections();
    }

    /** The block this console looks like, or null if it wears its casing. */
    @org.jetbrains.annotations.Nullable
    public BlockState material() {
        return material;
    }

    /** The item the copied block was applied with; empty if there is none. */
    public net.minecraft.world.item.ItemStack materialItem() {
        return materialItem;
    }

    /**
     * Makes the console look like {@code material}, keeping {@code item} (one
     * of it) to hand back later. Returns the item kept for the block before, which
     * the caller owes the player.
     */
    public net.minecraft.world.item.ItemStack setMaterial(BlockState material, net.minecraft.world.item.ItemStack item) {
        net.minecraft.world.item.ItemStack previous = materialItem;
        this.material = material;
        this.materialItem = item.copyWithCount(1);
        materialChanged();
        return previous;
    }

    /** Turns the copied block to another of its states (the axis of a log); the item stays. */
    public void turnMaterial(BlockState material) {
        this.material = material;
        materialChanged();
    }

    /** Back to the bare console. Returns the item kept for the block, which the caller owes the player. */
    public net.minecraft.world.item.ItemStack clearMaterial() {
        net.minecraft.world.item.ItemStack previous = materialItem;
        material = null;
        materialItem = net.minecraft.world.item.ItemStack.EMPTY;
        materialChanged();
        return previous;
    }

    private void materialChanged() {
        setChanged();
        syncToClients();
        refreshNeighbourConnections();
        updateMaterialLight();
    }

    /**
     * Has the world light this console as the block it copies is lit: a
     * console copying glowstone shines like glowstone. Called on both sides
     * whenever the copied block changes, and when the console loads. A
     * console that copies nothing gives off no light.
     */
    public void updateMaterialLight() {
        if (owner != null) {
            owner.updateMaterialLight();
            return;
        }
        if (level == null || host != null || fixedCasing() != ConsoleCasing.COPYCAT)
            return;
        //? if neoforge {
        var lights = level.getAuxLightManager(worldPosition);
        if (lights != null)
            lights.setLightAt(worldPosition, materialLight());
        //?} else {
        /*level.getChunkSource().getLightEngine().checkBlock(worldPosition);
        *///?}
    }

    public int materialLight() {
        int light = 0;
        for (PanelBlockEntity console : consoles())
            if (console.material != null && level != null)
                light = Math.max(light, console.material.getLightEmission(level, worldPosition));
        return light;
    }

    /**
     * Layout state is server-authoritative: call after any server-side
     * mutation to persist, resync clients, and re-key network connections
     * (element frequencies may have changed).
     */
    public void markLayoutChanged() {
        invalidateShapes();
        setChanged();
        syncToClients();
        rebuildLinkPorts();
        for (PanelElement element : layout.elements()) {
            playSound(element, null); // a part worked through an edit op (a scrolled knob)
            signalMayHaveChanged(element);
        }
    }

    /** The text on a line, or nothing if no Display Link has sent it any. */
    public Component displayLine(int line) {
        return displayLines.getOrDefault(line, Component.empty());
    }

    /** Stores a line's text; true if that changed it (the caller syncs once all are set). */
    public boolean setDisplayLine(int line, Component text) {
        if (text.getString().isEmpty())
            return displayLines.remove(line) != null;
        return !text.equals(displayLines.put(line, text));
    }

    /**
     * Names the Elevator Contact a line's Display Link reads, or with null
     * says the line is no shaft's. Floor Gauges showing that line follow the
     * shaft from the next tick.
     */
    public void setFloorSource(int line, @org.jetbrains.annotations.Nullable BlockPos contact) {
        dev.mccastle91.createcontrolling.compat.create.ElevatorFloors had = floorSources.get(line);
        if (contact == null ? had == null : had != null && had.contact().equals(contact))
            return;
        if (contact == null)
            floorSources.remove(line);
        else
            floorSources.put(line, new dev.mccastle91.createcontrolling.compat.create.ElevatorFloors(contact));
        setChanged();
    }

    /** The Elevator Contact whose shaft a line follows, or null. */
    @org.jetbrains.annotations.Nullable
    public BlockPos floorSource(int line) {
        dev.mccastle91.createcontrolling.compat.create.ElevatorFloors source = floorSources.get(line);
        return source == null ? null : source.contact();
    }

    /**
     * A placed console's Floor Gauges: each shows the shaft its line names,
     * or a bare dial. One that rides an elevator is fed by what carries it.
     */
    private void feedFloorGauges() {
        boolean changed = false;
        for (PanelElement element : layout.elements()) {
            if (!(element instanceof dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement gauge))
                continue;
            dev.mccastle91.createcontrolling.compat.create.ElevatorFloors source = floorSources.get(gauge.line(0));
            dev.mccastle91.createcontrolling.compat.create.ElevatorFloors.Reading reading =
                    source == null || level == null ? null : source.read(level);
            changed |= reading == null ? gauge.show(0, java.util.List.of()) : gauge.show(reading.position(), reading.marks());
        }
        if (changed)
            syncRuntime();
    }

    public void syncDisplayLines() {
        setChanged();
        syncToClients();
    }

    private void refreshNeighbourConnections() {
        if (level != null && !level.isClientSide && host == null)
            PanelBlock.refreshConnections(level, worldPosition);
    }

    // --- Shapes (cached; rebuilt when shape or layout change) ---------------

    private volatile net.minecraft.world.phys.shapes.VoxelShape selectionShape;
    private volatile net.minecraft.world.phys.shapes.VoxelShape collisionShape;

    private void invalidateShapes() {
        selectionShape = null;
        collisionShape = null;
        if (owner != null)
            owner.invalidateShapes();
    }

    public net.minecraft.world.phys.shapes.VoxelShape selectionShape() {
        var cached = selectionShape;
        if (cached == null) {
            cached = ConsoleShapes.selection(getBlockState(), shape, layout, doorStyle);
            for (PanelBlockEntity extra : extras)
                cached = net.minecraft.world.phys.shapes.Shapes.or(cached, extra.selectionShape());
            selectionShape = cached;
        }
        return cached;
    }

    public net.minecraft.world.phys.shapes.VoxelShape collisionShape() {
        var cached = collisionShape;
        if (cached == null) {
            cached = ConsoleShapes.collision(getBlockState(), shape);
            for (PanelBlockEntity extra : extras)
                cached = net.minecraft.world.phys.shapes.Shapes.or(cached, extra.collisionShape());
            collisionShape = cached;
        }
        return cached;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        BlockState before = getBlockState();
        super.setBlockState(state);
        for (PanelBlockEntity extra : extras) {
            BlockState carried = PanelBlock.carried(extra.getBlockState(), before, state);
            if (carried != extra.getBlockState()) {
                extra.setBlockState(carried);
                if (level != null && level.isClientSide)
                    requestModelDataUpdate();
            }
        }
        syncCorner();
        invalidateShapes();
    }

    private void syncToClients() {
        if (owner != null) {
            owner.syncToClients();
            return;
        }
        if (level == null || level.isClientSide)
            return;
        if (host != null)
            host.sync();
        else
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // --- Link network lifecycle -------------------------------------------
    // Loader block entities call rebuild/unload from their load and
    // chunk-unload hooks; the first server tick doubles as a lazy fallback.

    private boolean portsInitialized;

    @Override
    public void setRemoved() {
        unloadLinkPorts();
        super.setRemoved();
        for (PanelBlockEntity extra : extras)
            extra.setRemoved();
    }

    public void unloadLinkPorts() {
        linkPorts.values().forEach(LinkPort::remove);
        linkPorts.clear();
        inputPorts.forEach(LinkPort::remove);
        inputPorts.clear();
        sendingExtras.clear();
        drivePorts.values().forEach(LinkPort::remove);
        drivePorts.clear();
        portsInitialized = false;
        for (PanelBlockEntity extra : extras)
            extra.unloadLinkPorts();
    }

    public void rebuildLinkPorts() {
        java.util.Set<UUID> wasLinked = new java.util.HashSet<>(linkPorts.keySet());
        linkPorts.values().forEach(LinkPort::remove);
        linkPorts.clear();
        inputPorts.forEach(LinkPort::remove);
        inputPorts.clear();
        sendingExtras.clear();
        drivePorts.values().forEach(LinkPort::remove);
        drivePorts.clear();
        if (level == null || level.isClientSide || CCLink.PLATFORM == null)
            return;
        portsInitialized = true;
        // runs after every load; the first console's ids are left alone, cables may be on them
        if (owner != null)
            keepPartsApart();
        // Signals a computer is sending follow their component's frequency,
        // and end with a component that was removed or unlinked
        drivenStrengths.keySet().removeIf(id -> layout.elementById(id)
                .filter(element -> element.isReceiver() && !element.frequency().isEmpty()).isEmpty());
        drivenStrengths.keySet().forEach(id -> openDrivePort(layout.elementById(id).orElseThrow()));
        for (PanelElement element : layout.elements()) {
            if (element.frequency().isEmpty())
                continue;
            if (!element.isTransmitter() && !element.isReceiver())
                continue;
            LinkPort port = CCLink.PLATFORM.createPort(level, this::placeInWorld,
                    element.frequency(), element.isReceiver(),
                    element::outputStrength,
                    strength -> onStrengthReceived(element, strength),
                    this::linkAlive);
            linkPorts.put(element.id(), port);
        }
        for (PanelElement element : layout.elements()) {
            for (int i = 0; i < Math.min(element.inputCount(), PanelElement.MAX_EXTRA_LINKS); i++) {
                int index = i;
                FrequencyPair frequency = element.inputFrequency(i);
                if (frequency.isEmpty()) {
                    element.receiveInput(i, 0);
                    continue;
                }
                if (element.extraLinkSends(i)) {
                    LinkPort sending = CCLink.PLATFORM.createPort(level, this::placeInWorld, frequency, false,
                            () -> element.extraLinkStrength(index), strength -> { }, this::linkAlive);
                    inputPorts.add(sending);
                    sendingExtras.computeIfAbsent(element.id(), id -> new java.util.ArrayList<>()).add(sending);
                    continue;
                }
                inputPorts.add(CCLink.PLATFORM.createPort(level, this::placeInWorld, frequency, true,
                        () -> 0, strength -> element.receiveInput(index, strength), this::linkAlive));
            }
        }
        // A receiver just unlinked forgets the network's last value: from now
        // on only a computer sets what it shows
        boolean anyReset = false;
        for (PanelElement element : layout.elements()) {
            if (element.isReceiver() && element.frequency().isEmpty() && wasLinked.contains(element.id())
                    && element.receiveStrength(0)) {
                signalMayHaveChanged(element);
                anyReset = true;
            }
        }
        if (anyReset)
            syncToClients();
        // listeners know consoles by their place in the world, which a hosted one doesn't have
        if (host == null)
            for (LayoutListener listener : layoutListeners)
                listener.layoutReady(this);
    }

    /**
     * The console has been carried to another block position: what its parts
     * hear, and who hears them, is measured from there.
     */
    public void linkPositionChanged() {
        linkPorts.values().forEach(LinkPort::positionChanged);
        inputPorts.forEach(LinkPort::positionChanged);
        for (PanelBlockEntity extra : extras)
            extra.linkPositionChanged();
    }

    private void onStrengthReceived(PanelElement element, int strength) {
        if (element.receiveStrength(strength)) {
            syncToClients();
            signalMayHaveChanged(element);
        }
    }

    private void notifyStrengthChanged(UUID elementId) {
        LinkPort port = linkPorts.get(elementId);
        if (port != null)
            port.notifyStrengthChanged();
        java.util.List<LinkPort> extras = sendingExtras.get(elementId);
        if (extras != null)
            extras.forEach(LinkPort::notifyStrengthChanged);
    }

    // --- Server-side interaction --------------------------------------------

    /**
     * A play-mode click at ({@code localX}, {@code localY}) px within the
     * element's footprint. Returns true if the element reacted.
     */
    public boolean clickElement(UUID elementId, float localX, float localY, boolean sneaking) {
        return clickElement(elementId, 0, localX, localY, sneaking);
    }

    /** As above, on one of the element's click zones (see {@link PanelElement#pickBoxes}). */
    public boolean clickElement(UUID elementId, int zone, float localX, float localY, boolean sneaking) {
        return clickElement(elementId, zone, localX, localY, sneaking, null);
    }

    /** As above, by a player: a key switch turns only for one with its key. */
    public boolean clickElement(UUID elementId, int zone, float localX, float localY, boolean sneaking,
                                @org.jetbrains.annotations.Nullable Player actor) {
        PanelElement element = layout.elementById(elementId).orElse(null);
        if (doorsClosed() || element == null || !element.takesClicks()
                || !element.click(zone, localX, localY, sneaking, actor))
            return false;
        onElementStateChanged(element);
        return true;
    }

    /**
     * A hand setting a knob or slider straight to a value. Returns true if it
     * moved. {@code actor}, if given, isn't sent the sound: a player dragging
     * the control hears each step from their own client as it happens.
     */
    public boolean setAnalogValue(UUID elementId, int value, @org.jetbrains.annotations.Nullable Player actor) {
        if (doorsClosed() && actor != null)
            return false; // no hand reaches a knob behind shut doors
        if (!(layout.elementById(elementId).orElse(null) instanceof AnalogElement analog) || !analog.turnTo(value))
            return false;
        playSound(analog, actor);
        onElementStateChanged(analog);
        return true;
    }

    public boolean setAnalogValue(UUID elementId, int value) {
        return setAnalogValue(elementId, value, null);
    }

    /** Plays the sound of the part's last change, if any, from the console to everyone near it but {@code except}. */
    private void playSound(PanelElement element, @org.jetbrains.annotations.Nullable Player except) {
        PartSound sound = element.takeSound();
        if (sound != null && level != null && !level.isClientSide)
            level.playSound(except, placeInWorld(), sound.event(), SoundSource.BLOCKS, sound.volume(), sound.pitch());
    }

    /**
     * A part's state was changed from outside the console, by what carries it
     * (a lever that follows the contraption): the same path a click's change takes.
     */
    public void elementChanged(PanelElement element) {
        onElementStateChanged(element);
    }

    /** Sends clients the parts' transient state after something outside the console changed it (a floor's lamp). */
    public void syncRuntime() {
        syncToClients();
    }

    private void onElementStateChanged(PanelElement element) {
        playSound(element, null);
        notifyStrengthChanged(element.id());
        if (element.hasPersistentState())
            setChanged();
        syncToClients();
        signalMayHaveChanged(element);
    }

    // --- Automation (computers) ----------------------------------------------
    // A computer works a console through the same link network as everything
    // else: it operates controls like a hand would, and "writes" to a lamp or
    // meter by sending on that component's frequency from the console. Parts
    // without a frequency are the computer's alone: it reads and sets them
    // directly, and nothing reaches the network.

    /**
     * Told when the signal on a component of any console changes; server only.
     * Listeners are global so that one computer can follow a whole group of
     * joined consoles, whichever of them it touches.
     */
    public interface SignalListener {
        void signalChanged(PanelBlockEntity console, PanelElement element, int strength);
    }

    /**
     * Told when a console's components are (re)connected: on load and after
     * every change to its layout; server only. For integrations that keep
     * their own record of a console's parts (see compat/drivebysable).
     */
    public interface LayoutListener {
        void layoutReady(PanelBlockEntity console);
    }

    private static final List<SignalListener> signalListeners = new CopyOnWriteArrayList<>();
    private static final List<LayoutListener> layoutListeners = new CopyOnWriteArrayList<>();
    private final Map<UUID, Integer> lastSignals = new HashMap<>();

    /** What a computer sends on receiver components' frequencies. Never saved: it ends with the program. */
    private final Map<UUID, Integer> drivenStrengths = new HashMap<>();
    private final Map<UUID, LinkPort> drivePorts = new HashMap<>();

    /** The strength (0-15) a component sends, or the one it reads off its frequency. */
    public static int signalOf(PanelElement element) {
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.ReceiverElement receiver)
            return receiver.receivedStrength();
        return element.isTransmitter() ? element.outputStrength() : element.displayStrength();
    }

    public static void addSignalListener(SignalListener listener) {
        signalListeners.add(listener);
    }

    public static void removeSignalListener(SignalListener listener) {
        signalListeners.remove(listener);
    }

    public static void addLayoutListener(LayoutListener listener) {
        layoutListeners.add(listener);
    }

    private void signalMayHaveChanged(PanelElement element) {
        if (signalListeners.isEmpty() || level == null || level.isClientSide || host != null
                || !element.isTransmitter() && !element.isReceiver())
            return;
        int strength = signalOf(element);
        Integer previous = lastSignals.put(element.id(), strength);
        if (previous != null && previous == strength)
            return;
        for (SignalListener listener : signalListeners)
            listener.signalChanged(this, element, strength);
    }

    /**
     * Sets a component's signal from outside: a control is operated to send
     * {@code strength}; for a lamp, meter or other receiver with a frequency
     * the console itself sends {@code strength} on it (0 stops sending). A
     * receiver without a frequency has no network to listen to, so it shows
     * {@code strength} directly and nothing leaves the console.
     * Returns false if there is no such component or it has nothing to set.
     */
    public boolean setSignal(UUID elementId, int strength) {
        PanelElement element = layout.elementById(elementId).orElse(null);
        if (element == null || level == null || level.isClientSide)
            return false;
        strength = Math.max(0, Math.min(15, strength));
        if (element.isTransmitter()) {
            // an inverted control is set the other way round, so that it sends what was asked for
            if (element.operate(element.inverted() ? PanelElement.flip(strength) : strength))
                onElementStateChanged(element);
            return true;
        }
        if (!element.isReceiver())
            return false;
        if (element.frequency().isEmpty()) {
            if (element.receiveStrength(strength)) {
                syncToClients();
                signalMayHaveChanged(element);
            }
            return true;
        }
        if (strength == 0) {
            drivenStrengths.remove(elementId);
            closeDrivePort(drivePorts.remove(elementId));
            return true;
        }
        drivenStrengths.put(elementId, strength);
        LinkPort port = drivePorts.get(elementId);
        if (port != null)
            port.notifyStrengthChanged();
        else
            openDrivePort(element);
        return true;
    }

    /**
     * The signal of a cable wired to a lamp, meter or other receiver (another
     * mod's wiring, see compat/drivebysable); 0 when the cable is dead or gone.
     * The part shows the stronger of this and what its frequency or a computer
     * gives it. Never saved: the wiring mod resends it on load.
     * Returns false if there is no such receiver.
     */
    public boolean setWiredSignal(UUID elementId, int strength) {
        PanelElement element = layout.elementById(elementId).orElse(null);
        if (element == null || !element.isReceiver() || level == null || level.isClientSide)
            return false;
        if (element.receiveWired(strength)) {
            syncToClients();
            signalMayHaveChanged(element);
        }
        return true;
    }

    /**
     * Ends everything {@link #setSignal} did to receivers: stops sending on
     * their frequencies and darkens the unlinked ones, which only a computer drives.
     */
    public void clearDrivenSignals() {
        drivenStrengths.clear();
        drivePorts.values().forEach(this::closeDrivePort);
        drivePorts.clear();
        boolean anyChanged = false;
        for (PanelElement element : layout.elements()) {
            if (element.isReceiver() && element.frequency().isEmpty() && element.receiveStrength(0)) {
                signalMayHaveChanged(element);
                anyChanged = true;
            }
        }
        if (anyChanged)
            syncToClients();
    }

    /** Its strength must already read 0: listeners are told before the port leaves the network. */
    private void closeDrivePort(LinkPort port) {
        if (port == null)
            return;
        port.notifyStrengthChanged();
        port.remove();
    }

    private void openDrivePort(PanelElement element) {
        if (CCLink.PLATFORM == null)
            return;
        UUID id = element.id();
        drivePorts.put(id, CCLink.PLATFORM.createPort(level, this::placeInWorld, element.frequency(), false,
                () -> drivenStrengths.getOrDefault(id, 0), strength -> { }, this::linkAlive));
    }

    /** Optional integrations' per-console objects, one of each kind (see compat/computercraft). */
    private final Map<Class<?>, Object> integrationData = new HashMap<>();

    public <T> T integrationData(Class<T> kind, java.util.function.Function<PanelBlockEntity, T> factory) {
        return kind.cast(integrationData.computeIfAbsent(kind, ignored -> factory.apply(this)));
    }

    /**
     * What optional integrations keep with a console across saves, one
     * compound each (see compat/drivebywire); not carried onto its item.
     * Whoever changes one calls {@link #setChanged()}.
     */
    private CompoundTag savedIntegrationData = new CompoundTag();

    public CompoundTag savedIntegrationData(String key) {
        if (!savedIntegrationData.contains(key, Tag.TAG_COMPOUND))
            savedIntegrationData.put(key, new CompoundTag());
        return savedIntegrationData.getCompound(key);
    }

    /** Whether an integration has anything saved here; asking does not make room for it. */
    public boolean hasSavedIntegrationData(String key) {
        return !savedIntegrationData.getCompound(key).isEmpty();
    }

    /** An integration's per-console object (see {@link #integrationData}) that wants the console's server tick. */
    public interface Ticked {
        void serverTick();
    }

    /** Client tick: runs the add-on part tickers (see {@code ConsoleClientApi.registerTicker}). */
    public void clientTick() {
        java.util.function.Consumer<PanelBlockEntity> tick = dev.mccastle91.createcontrolling.client.CCClientHooks.CLIENT_TICK;
        if (tick != null)
            tick.accept(this);
        for (PanelBlockEntity extra : extras)
            extra.clientTick();
    }

    /** Lets elements run timers (button pulses); registered by PanelBlock server-side only. */
    public void serverTick() {
        if (!portsInitialized)
            rebuildLinkPorts();
        if (!integrationData.isEmpty())
            for (Object data : integrationData.values())
                if (data instanceof Ticked ticked)
                    ticked.serverTick();
        boolean anyChanged = false;
        ConsolePartWorld partWorld = null; // made for the first part that looks at the world
        for (PanelElement element : layout.elements()) {
            boolean changed = element.tick();
            if (changed)
                playSound(element, null); // a button coming back up
            if (level != null && element.type().ticksInWorld()) {
                if (partWorld == null)
                    partWorld = new ConsolePartWorld(level, placeInWorld(), getBlockState());
                if (element.tickInWorld(partWorld)) {
                    playSound(element, null);
                    changed = true;
                }
            }
            if (changed) {
                notifyStrengthChanged(element.id());
                signalMayHaveChanged(element);
                anyChanged = true;
            }
            if (element.takeUnsavedTick())
                setChanged();
        }
        if (anyChanged)
            syncToClients();
        if (host == null)
            feedFloorGauges();
        for (PanelBlockEntity extra : extras)
            extra.serverTick();
    }

    // --- Persistence & sync ------------------------------------------------

    //? if >=1.21 {
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeData(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readData(tag, registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return buildUpdateTag(saveWithoutMetadata(registries), registries);
    }

    /** Stores this panel's design on a dropped or picked item (restored on placement). */
    public void writeToItem(net.minecraft.world.item.ItemStack stack) {
        if (level != null)
            saveToItem(stack, level.registryAccess());
    }

    /** The design a console item carries (see {@link #writeToItem}), or null if it carries none. */
    @org.jetbrains.annotations.Nullable
    public static CompoundTag readFromItem(net.minecraft.world.item.ItemStack stack) {
        net.minecraft.world.item.component.CustomData data =
                stack.get(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA);
        return data == null ? null : data.copyTag();
    }

    @Override
    public void saveToItem(net.minecraft.world.item.ItemStack stack, HolderLookup.Provider registries) {
        savingToItem = true;
        try {
            super.saveToItem(stack, registries);
        } finally {
            savingToItem = false;
        }
    }
    //?} else {
    /*@Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeData(tag, null);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readData(tag, null);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return buildUpdateTag(saveWithoutMetadata(), null);
    }

    public void writeToItem(net.minecraft.world.item.ItemStack stack) {
        saveToItem(stack);
    }

    @org.jetbrains.annotations.Nullable
    public static CompoundTag readFromItem(net.minecraft.world.item.ItemStack stack) {
        CompoundTag data = net.minecraft.world.item.BlockItem.getBlockEntityData(stack);
        return data == null ? null : data.copy();
    }

    @Override
    public void saveToItem(net.minecraft.world.item.ItemStack stack) {
        savingToItem = true;
        try {
            super.saveToItem(stack);
        } finally {
            savingToItem = false;
        }
    }
    *///?}

    /** An item carries the design, not what a Display Link last wrote on it. */
    private boolean savingToItem;

    private void writeData(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(TAG_LAYOUT, layout.save(registries));
        tag.put(TAG_SHAPE, shape.save());
        tag.putString(TAG_CASING, casing.id());
        if (plateColor != null)
            tag.putString(TAG_PLATE, plateColor.getName());
        if (!name.isEmpty())
            tag.putString(TAG_NAME, name);
        if (cabinet() != null)
            tag.putString(TAG_DOORS, doorStyle.id());
        if (windowed)
            tag.putBoolean(TAG_WINDOW, true);
        // the lock stays with the cabinet as an item too: picked up locked, it is set down locked
        if (lockId != null) {
            tag.putUUID(TAG_LOCK, lockId);
            if (locked)
                tag.putBoolean(TAG_LOCKED, true);
        }
        if (material != null) {
            tag.put(TAG_MATERIAL, net.minecraft.nbt.NbtUtils.writeBlockState(material));
            if (!materialItem.isEmpty())
                tag.put(TAG_MATERIAL_ITEM, McCompat.saveStack(materialItem, registries));
        }
        // Saved like Create's own displays keep their text: a console taken along
        // by a contraption is rebuilt from this data, and no Display Link reaches it there
        if (savingToItem)
            return;
        if (slot != 1)
            tag.putInt(TAG_SLOT, slot);
        if (sealedEdges != 0)
            tag.putInt(TAG_SEALED, sealedEdges);
        ListTag lines = new ListTag();
        displayLines.forEach((line, text) -> {
            CompoundTag entry = new CompoundTag();
            entry.putInt(TAG_DISPLAY_LINE, line);
            entry.putString(TAG_DISPLAY_TEXT, McCompat.componentToJson(text, registries));
            lines.add(entry);
        });
        if (!lines.isEmpty())
            tag.put(TAG_DISPLAY_LINES, lines);
        ListTag shafts = new ListTag();
        floorSources.forEach((line, source) -> {
            CompoundTag entry = new CompoundTag();
            entry.putInt(TAG_DISPLAY_LINE, line);
            entry.putLong("P", source.contact().asLong());
            shafts.add(entry);
        });
        if (!shafts.isEmpty())
            tag.put(TAG_FLOOR_SOURCES, shafts);
        CompoundTag integrations = new CompoundTag();
        for (String key : savedIntegrationData.getAllKeys())
            if (!savedIntegrationData.getCompound(key).isEmpty())
                integrations.put(key, savedIntegrationData.getCompound(key).copy());
        if (!integrations.isEmpty())
            tag.put(TAG_INTEGRATIONS, integrations);
        writePieces(tag, getBlockState(), extras, registries, false);
    }

    /** Saves the consoles beside the one that stands as {@code first}; {@code blank}, only which there are and how they stand. */
    private static void writePieces(CompoundTag tag, BlockState first, List<PanelBlockEntity> pieces, HolderLookup.Provider registries,
                                    boolean blank) {
        if (pieces.isEmpty())
            return;
        ListTag saved = new ListTag();
        for (PanelBlockEntity extra : pieces) {
            CompoundTag piece = new CompoundTag();
            if (!blank)
                extra.writeData(piece, registries);
            piece.putInt(TAG_SLOT, extra.slot);
            piece.put(TAG_STATE, net.minecraft.nbt.NbtUtils.writeBlockState(extra.getBlockState()));
            saved.add(piece);
        }
        tag.put(TAG_PIECES, saved);
        tag.putString(TAG_PIECES_FACING, first.getValue(PanelBlock.FACING).getSerializedName());
        tag.putBoolean(TAG_PIECES_MIRRORED, first.getValue(PanelBlock.MIRRORED));
    }

    /** The other consoles as the Schematicannon prints them: blank, like this one, which it prints from its state alone. */
    protected void writeBlankPieces(CompoundTag tag, HolderLookup.Provider registries) {
        writePieces(tag, getBlockState(), extras, registries, true);
    }

    /** What is left of the block without this, its first console, saved as one: the next takes over the block and keeps its slot. */
    CompoundTag saveRest(HolderLookup.Provider registries) {
        CompoundTag tag = extras.get(0).saveConsole(registries);
        writePieces(tag, extras.get(0).getBlockState(), extras.subList(1, extras.size()), registries, false);
        return tag;
    }

    /** Leaves this console alone in its block. */
    void dropExtras() {
        for (PanelBlockEntity extra : extras)
            removePiece(extra);
    }

    /** Takes over the other consoles saved, keeping the ones that were there already: a screen may be open on them. */
    private void readPieces(CompoundTag data, HolderLookup.Provider registries) {
        // only half consoles and half corners share a block: a command or an edited schematic may say otherwise
        ListTag saved = getBlockState().hasProperty(PanelBlock.MIRRORED) ? data.getList(TAG_PIECES, Tag.TAG_COMPOUND) : new ListTag();
        List<PanelBlockEntity> before = extras;
        if (saved.isEmpty() && before.isEmpty())
            return;
        BlockState first = getBlockState();
        net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(data.getString(TAG_PIECES_FACING));
        BlockState savedUnder = facing == null || facing.getAxis().isVertical() ? null
                : first.setValue(PanelBlock.FACING, facing).setValue(PanelBlock.MIRRORED, data.getBoolean(TAG_PIECES_MIRRORED));
        Map<PanelBlockEntity, CompoundTag> read = new java.util.LinkedHashMap<>();
        boolean changed = false;
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag tag = saved.getCompound(i);
            int at = tag.getInt(TAG_SLOT);
            BlockState state = net.minecraft.nbt.NbtUtils.readBlockState(
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), tag.getCompound(TAG_STATE));
            if (at < 1 || at > MAX_PIECES || at == slot || !(state.getBlock() instanceof PanelBlock) || !state.hasProperty(PanelBlock.MIRRORED)
                    || read.keySet().stream().anyMatch(other -> other.slot == at))
                continue;
            if (savedUnder != null)
                state = PanelBlock.carried(state, savedUnder, first);
            PanelBlockEntity piece = piece(at);
            if (piece == null || !state.is(piece.getBlockState().getBlock())) {
                piece = makePiece(at, state);
                if (piece == null)
                    continue;
                changed = true;
            } else if (piece.getBlockState() != state) {
                piece.setBlockState(state);
                changed = true;
            }
            read.put(piece, tag);
        }
        setExtras(new java.util.ArrayList<>(read.keySet()));
        for (PanelBlockEntity gone : before)
            if (!read.containsKey(gone)) {
                gone.setRemoved();
                changed = true;
            }
        read.forEach((piece, tag) -> piece.readData(tag, registries));
        if (!changed)
            return;
        invalidateShapes();
        updateMaterialLight();
        if (level != null && level.isClientSide)
            piecesChanged();
    }

    private void readData(CompoundTag tag, HolderLookup.Provider registries) {
        // a server never reads its own update tags, and a client has no use for these
        if (level == null || !level.isClientSide)
            savedIntegrationData = tag.getCompound(TAG_INTEGRATIONS).copy();
        ConsoleShape previousShape = shape;
        ConsoleCasing previousCasing = casing;
        BlockState previousMaterial = material;
        net.minecraft.world.item.DyeColor previousPlate = plateColor;
        // the block's first console goes by the slot it was saved with; the others are given theirs
        if (owner == null)
            slot = tag.contains(TAG_SLOT) ? Math.max(1, Math.min(MAX_PIECES, tag.getInt(TAG_SLOT))) : 1;
        // every full save and update tag carries the parted edges when there are any
        sealedEdges = tag.getInt(TAG_SEALED);
        // kept as they are when the data is the same: a source holds what it last read of its shaft
        ListTag shafts = tag.getList(TAG_FLOOR_SOURCES, Tag.TAG_COMPOUND);
        Map<Integer, BlockPos> named = new HashMap<>();
        for (int i = 0; i < shafts.size(); i++)
            named.put(shafts.getCompound(i).getInt(TAG_DISPLAY_LINE), BlockPos.of(shafts.getCompound(i).getLong("P")));
        floorSources.keySet().removeIf(line -> !floorSources.get(line).contact().equals(named.get(line)));
        named.forEach((line, contact) -> floorSources.computeIfAbsent(line,
                l -> new dev.mccastle91.createcontrolling.compat.create.ElevatorFloors(contact)));
        boolean previousWindow = windowed;
        windowed = tag.getBoolean(TAG_WINDOW) && cabinet() != null;
        // every full save and update tag carries the lock when there is one
        boolean previousLock = lockId != null;
        lockId = tag.hasUUID(TAG_LOCK) && cabinet() != null ? tag.getUUID(TAG_LOCK) : null;
        locked = lockId != null && tag.getBoolean(TAG_LOCKED);
        DoorStyle previousDoors = doorStyle;
        doorStyle = DoorStyle.byId(tag.getString(TAG_DOORS));
        // every full save and update tag carries the plate's dye when it has one
        plateColor = tag.contains(TAG_PLATE) ? net.minecraft.world.item.DyeColor.byName(tag.getString(TAG_PLATE), null) : null;
        if (plateColor == net.minecraft.world.item.DyeColor.GRAY)
            plateColor = null;
        if (tag.contains(TAG_SHAPE))
            shape = PanelBlock.fitShape(getBlockState(), ConsoleShape.load(tag.getCompound(TAG_SHAPE)));
        CabinetKind cabinet = cabinet();
        if (cabinet != null)
            shape = cabinet.shape();
        if (tag.contains(TAG_CASING))
            casing = ConsoleCasing.byId(tag.getString(TAG_CASING));
        // a block with a casing of its own keeps it, and no other block may wear that one
        ConsoleCasing fixed = fixedCasing();
        if (fixed != null)
            casing = fixed;
        else if (casing == ConsoleCasing.COPYCAT)
            casing = ConsoleCasing.DEFAULT;
        // every full save and update tag carries the copied block when there is one
        material = null;
        materialItem = net.minecraft.world.item.ItemStack.EMPTY;
        if (fixed == ConsoleCasing.COPYCAT && tag.contains(TAG_MATERIAL)) {
            BlockState read = net.minecraft.nbt.NbtUtils.readBlockState(
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), tag.getCompound(TAG_MATERIAL));
            if (!read.isAir()) {
                material = read;
                if (tag.contains(TAG_MATERIAL_ITEM))
                    materialItem = McCompat.loadStack(tag.getCompound(TAG_MATERIAL_ITEM), registries);
            }
        }
        if (tag.contains(TAG_LAYOUT))
            layout = PanelLayout.load(tag.getCompound(TAG_LAYOUT), registries);
        layout.setFaceDepth(shape.depth());
        syncCorner();
        // every full save and update tag carries the name when there is one
        name = cleanName(tag.getString(TAG_NAME));
        invalidateShapes();
        if (level != null && !level.isClientSide) {
            // Placing a console item with stored data loads after onLoad ran
            // with an empty layout — re-key the network, and neighbours can
            // now see this console's real shape and casing
            rebuildLinkPorts();
            refreshNeighbourConnections();
        } else if (level != null && (!shape.equals(previousShape) || casing != previousCasing
                || material != previousMaterial || plateColor != previousPlate || doorStyle != previousDoors
                || windowed != previousWindow || (lockId != null) != previousLock)) {
            // The body is generated from this data: refresh it and re-mesh
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        }
        if (material != previousMaterial)
            updateMaterialLight();
        // Transient element state piggybacks on update tags (never on disk)
        if (tag.contains(TAG_RUNTIME)) {
            ListTag runtime = tag.getList(TAG_RUNTIME, Tag.TAG_COMPOUND);
            for (int i = 0; i < runtime.size(); i++) {
                CompoundTag entry = runtime.getCompound(i);
                layout.elementById(entry.getUUID(TAG_RUNTIME_ID)).ifPresent(element -> {
                    element.applyDisplayStrength(entry.getInt(TAG_RUNTIME_STRENGTH));
                    element.applyDisplayText(entry.getString(TAG_RUNTIME_TEXT));
                });
            }
        }
        displayLines.clear();
        ListTag lines = tag.getList(TAG_DISPLAY_LINES, Tag.TAG_COMPOUND);
        for (int i = 0; i < lines.size(); i++) {
            CompoundTag entry = lines.getCompound(i);
            displayLines.put(entry.getInt(TAG_DISPLAY_LINE),
                    McCompat.componentFromJson(entry.getString(TAG_DISPLAY_TEXT), registries));
        }
        // every full save and update tag carries the block's other consoles when there are any
        if (owner == null)
            readPieces(tag, registries);
    }

    // Full layout goes to clients with chunk data / block updates. Panels are
    // capped at MAX_ELEMENTS, so whole-layout sync stays small; revisit with
    // targeted packets only if profiling ever says otherwise.
    private CompoundTag buildUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag runtime = new ListTag();
        for (PanelElement element : layout.elements()) {
            int strength = element.displayStrength();
            String text = element.displayText();
            if (strength == 0 && text.isEmpty())
                continue;
            CompoundTag entry = new CompoundTag();
            entry.putUUID(TAG_RUNTIME_ID, element.id());
            entry.putInt(TAG_RUNTIME_STRENGTH, strength);
            if (!text.isEmpty())
                entry.putString(TAG_RUNTIME_TEXT, text);
            runtime.add(entry);
        }
        if (!runtime.isEmpty())
            tag.put(TAG_RUNTIME, runtime);
        ListTag pieces = tag.getList(TAG_PIECES, Tag.TAG_COMPOUND);
        for (int i = 0; i < pieces.size(); i++) {
            PanelBlockEntity extra = piece(pieces.getCompound(i).getInt(TAG_SLOT));
            if (extra != null)
                extra.buildUpdateTag(pieces.getCompound(i), registries);
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
