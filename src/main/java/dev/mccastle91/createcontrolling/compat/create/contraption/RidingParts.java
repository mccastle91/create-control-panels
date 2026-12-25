package dev.mccastle91.createcontrolling.compat.create.contraption;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.actors.contraptionControls.ContraptionControlsMovement;
import com.simibubi.create.content.contraptions.actors.contraptionControls.ContraptionDisableActorPacket;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.elevator.ElevatorColumn;
import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlock;
import com.simibubi.create.content.contraptions.elevator.ElevatorContraption;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement;
import dev.mccastle91.createcontrolling.panel.element.FloorButtonElement;
import dev.mccastle91.createcontrolling.panel.element.FloorReadoutElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.data.IntAttached;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.apache.commons.lang3.tuple.MutablePair;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The parts of a console that act on the contraption it rides, where a part
 * on a frequency acts on the link network: the Actor Switch, which does what
 * Create's Contraption Controls block does on any contraption, and the Floor
 * Button and Floor Readout, which do what it does on an elevator. Server
 * side; one per {@link MovingConsole}, ticked with it.
 *
 * <p>Nothing here keeps a state of its own to draw from. Which actors are
 * stopped is the contraption's own list, the one Create's block edits and
 * sends to clients, so a switch and a Contraption Controls block on the same
 * contraption show the same thing; where the cabin is and is going is the
 * elevator's column.
 */
final class RidingParts {

    /** What each actor switch asked for at the last tick: a change since then is the switch's own doing. */
    private final Map<UUID, Boolean> asked = new HashMap<>();
    /** The floor each floor selector has picked, counted from 0 at the lowest. */
    private final Map<UUID, Integer> picked = new HashMap<>();
    /** The floor the cabin was called to at the last tick; a new call brings every selector to it, as on Create's block. */
    private int lastTarget = -1;

    void tick(MovementContext context, PanelBlockEntity console) {
        AbstractContraptionEntity entity = context.contraption.entity;
        if (entity == null)
            return;
        boolean floors = false;
        for (PanelBlockEntity piece : console.consoles())
            for (PanelElement element : piece.getLayout().elements()) {
                if (element instanceof ActorSwitchElement actors && !selectsFloors(context, actors)) {
                    reconcile(entity, piece, actors);
                    if (actors.showFloor("", false, 0))
                        piece.syncRuntime();
                } else if (element instanceof ActorSwitchElement || element instanceof FloorButtonElement
                        || element instanceof FloorReadoutElement || element instanceof dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement) {
                    floors = true;
                }
            }
        if (floors)
            showFloors(context, entity, console);
    }

    /**
     * Whether an actor switch is a floor selector here: on an elevator with no
     * filter, where Create's own block picks floors and switches nothing.
     */
    static boolean selectsFloors(MovementContext context, ActorSwitchElement part) {
        return part.filter().isEmpty() && context.contraption instanceof ElevatorContraption;
    }

    // --- Actors ------------------------------------------------------------------

    /**
     * The filters of the switches that stop their actors, read from the saved
     * data of a console and those sharing its block. Asked while the contraption assembles, so that
     * no actor gets a first tick it should not have had.
     */
    static void stopAtAssembly(MovementContext context) {
        CompoundTag data = context.blockEntityData;
        if (data == null)
            return;
        stopAtAssembly(context, data);
        net.minecraft.nbt.ListTag pieces = data.getList(PanelBlockEntity.TAG_PIECES, net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < pieces.size(); i++)
            stopAtAssembly(context, pieces.getCompound(i));
    }

    private static void stopAtAssembly(MovementContext context, CompoundTag data) {
        if (!data.contains(PanelBlockEntity.TAG_LAYOUT))
            return;
        PanelLayout layout = PanelLayout.load(data.getCompound(PanelBlockEntity.TAG_LAYOUT), context.world.registryAccess());
        for (PanelElement element : layout.elements()) {
            if (element instanceof ActorSwitchElement actors && !selectsFloors(context, actors)
                    && actors.stoppedWhenSaved() && !context.contraption.isActorTypeDisabled(actors.filter()))
                context.contraption.getDisabledActors().add(actors.filter().copy());
        }
    }

    /**
     * Brings a switch and the contraption's list into step. A switch that was
     * just thrown, or whose signal just came or went, has its way; so does one
     * whose signal is holding the actors off. Otherwise a difference means
     * someone switched the actors another way (a Contraption Controls block,
     * a switch on another console), and the lever follows.
     */
    private void reconcile(AbstractContraptionEntity entity, PanelBlockEntity console, ActorSwitchElement part) {
        Contraption contraption = entity.getContraption();
        boolean want = part.running();
        Boolean before = asked.put(part.id(), want);
        if (want != stopped(contraption, part.filter()))
            return;
        if (before == null || before != want || part.held()) {
            set(entity, part.filter(), want);
            return;
        }
        if (part.setOn(!want)) {
            asked.put(part.id(), part.running());
            console.elementChanged(part);
        }
    }

    /** Whether the actors a filter names are stopped: under their own entry, or under the entry for all. */
    static boolean stopped(Contraption contraption, ItemStack filter) {
        return contraption.isActorTypeDisabled(filter)
                || !filter.isEmpty() && contraption.isActorTypeDisabled(ItemStack.EMPTY);
    }

    /**
     * Lets the actors a filter names run, or stops them: the edit Create's
     * Contraption Controls block makes to the contraption's list on a click,
     * with a state to reach in place of a toggle, sent to clients in Create's
     * own packet. Doors are switched on every carriage of a train, as Create does.
     */
    static void set(AbstractContraptionEntity entity, ItemStack filter, boolean run) {
        Contraption contraption = entity.getContraption();
        List<ItemStack> list = contraption.getDisabledActors();
        if (run) {
            boolean allWereStopped = list.removeIf(ItemStack::isEmpty);
            list.removeIf(present -> ContraptionControlsMovement.isSameFilter(present, filter));
            if (filter.isEmpty()) {
                list.clear();
            } else if (allWereStopped) {
                // only these start again: every other kind keeps its stop, under an entry of its own
                for (MutablePair<StructureBlockInfo, MovementContext> actor : contraption.getActors()) {
                    MovementBehaviour behaviour = MovementBehaviour.REGISTRY.get(actor.left.state());
                    ItemStack kind = behaviour == null || actor.right == null ? null : behaviour.canBeDisabledVia(actor.right);
                    if (kind == null || ContraptionControlsMovement.isSameFilter(kind, filter)
                            || contraption.isActorTypeDisabled(kind))
                        continue;
                    list.add(kind);
                    send(entity, kind, false);
                }
            }
        } else {
            if (filter.isEmpty())
                list.clear();
            else
                list.removeIf(present -> ContraptionControlsMovement.isSameFilter(present, filter));
            list.add(filter.copy());
        }
        contraption.setActorsActive(filter, run);
        send(entity, filter, run);

        if (entity instanceof CarriageContraptionEntity carriage && filter.is(ItemTags.DOORS)
                && carriage.getCarriage() != null && carriage.getCarriage().train != null) {
            for (Carriage other : carriage.getCarriage().train.carriages) {
                CarriageContraptionEntity there = other.anyAvailableEntity();
                if (there == null || there == entity || there.getContraption() == null)
                    continue;
                List<ItemStack> theirs = there.getContraption().getDisabledActors();
                theirs.removeIf(present -> ContraptionControlsMovement.isSameFilter(present, filter));
                if (!run)
                    theirs.add(filter.copy());
                there.getContraption().setActorsActive(filter, run);
                send(there, filter, run);
            }
        }
    }

    private static void send(AbstractContraptionEntity entity, ItemStack filter, boolean run) {
        ContraptionDisableActorPacket packet = new ContraptionDisableActorPacket(entity.getId(), filter, run);
        //? if neoforge {
        net.createmod.catnip.platform.CatnipServices.NETWORK.sendToClientsTrackingEntity(entity, packet);
        //?} else {
        /*com.simibubi.create.AllPackets.getChannel()
                .send(net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY.with(() -> entity), packet);
        *///?}
    }

    // --- Elevator floors -----------------------------------------------------------

    /**
     * Lights the button of the floor the cabin is called to, names the floor
     * it is nearest to, and has each floor selector show the floor it has picked.
     */
    private void showFloors(MovementContext context, AbstractContraptionEntity entity, PanelBlockEntity console) {
        int target = -1;
        int travel = 0;
        String here = "";
        int needle = 0;
        List<dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark> marks = new java.util.ArrayList<>();
        List<IntAttached<Couple<String>>> floors = List.of();
        if (context.contraption instanceof ElevatorContraption elevator) {
            floors = elevator.namesList;
            Integer targetY = elevator.getCurrentTargetY(context.world);
            // the height of the cabin's own contact, which is level with a floor's contact when it stops there
            int cabinY = (int) Math.round(entity.getY()) + elevator.getContactYOffset();
            int nearest = Integer.MAX_VALUE;
            for (int i = 0; i < floors.size(); i++) {
                int y = floors.get(i).getFirst();
                if (targetY != null && y == targetY)
                    target = i;
                if (Math.abs(y - cabinY) < nearest) {
                    nearest = Math.abs(y - cabinY);
                    here = floors.get(i).getSecond().getFirst();
                }
            }
            if (targetY != null && targetY != cabinY)
                travel = targetY > cabinY ? 1 : -1;
            // the gauge's dial runs from the lowest floor to the highest, by height; the needle follows the cabin between them
            int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
            for (IntAttached<Couple<String>> floor : floors) {
                lowest = Math.min(lowest, floor.getFirst());
                highest = Math.max(highest, floor.getFirst());
            }
            for (IntAttached<Couple<String>> floor : floors)
                marks.add(new dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark(floor.getSecond().getFirst(),
                        dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.positionFor(floor.getFirst(), lowest, highest)));
            marks.sort(java.util.Comparator.comparingInt(dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark::position));
            if (!floors.isEmpty())
                needle = dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.positionFor(entity.getY() + elevator.getContactYOffset(), lowest, highest);
        }
        // a new call brings every selector to the called floor
        boolean called = target >= 0 && target != lastTarget;
        lastTarget = target;
        boolean changed = false;
        for (PanelBlockEntity piece : console.consoles())
            for (PanelElement element : piece.getLayout().elements()) {
                if (element instanceof FloorButtonElement button) {
                    changed |= button.setLit(target >= 0 && button.calls(floors.get(target).getSecond().getFirst()));
                } else if (element instanceof FloorReadoutElement readout) {
                    changed |= readout.setText(here);
                } else if (element instanceof dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement gauge) {
                    changed |= gauge.show(needle, marks);
                } else if (element instanceof ActorSwitchElement selector && selectsFloors(context, selector)) {
                    if (floors.isEmpty()) {
                        // Create's block shows the same in a shaft with no floors yet
                        changed |= selector.showFloor("X", true, 0);
                        continue;
                    }
                    Integer was = picked.get(selector.id());
                    int floor = Math.max(0, Math.min(floors.size() - 1, was == null || called ? Math.max(target, 0) : was));
                    picked.put(selector.id(), floor);
                    changed |= selector.showFloor(floors.get(floor).getSecond().getFirst(), floor == target, travel);
                }
            }
        if (changed)
            console.syncRuntime();
    }

    /** A scroll over a floor selector: picks the next floor up or down. */
    void scrollFloor(MovementContext context, PanelBlockEntity console, ActorSwitchElement selector, int step) {
        if (!(context.contraption instanceof ElevatorContraption elevator) || elevator.namesList.isEmpty())
            return;
        int was = picked.getOrDefault(selector.id(), Math.max(lastTarget, 0));
        int floor = Math.max(0, Math.min(elevator.namesList.size() - 1, was + Integer.signum(step)));
        if (floor == was)
            return;
        picked.put(selector.id(), floor);
        selector.noteScroll(floor);
        console.elementChanged(selector);
    }

    /** A press on a floor selector: the cabin is sent to the floor it has picked, unless it is called there already. */
    void pressFloor(MovementContext context, PanelBlockEntity console, ActorSwitchElement selector) {
        selector.press();
        console.elementChanged(selector);
        Integer floor = picked.get(selector.id());
        if (floor != null && floor != lastTarget)
            callFloor(context, floor);
    }

    /**
     * A press on a floor button: the cabin is sent to the floor whose short
     * name is the button's number. Nothing happens in a shaft with no such
     * floor; floors named in letters are the floor selector's to call.
     */
    static void callFloor(MovementContext context, FloorButtonElement button) {
        if (!(context.contraption instanceof ElevatorContraption elevator))
            return;
        List<IntAttached<Couple<String>>> floors = elevator.namesList;
        for (int i = 0; i < floors.size(); i++) {
            if (button.calls(floors.get(i).getSecond().getFirst())) {
                callFloor(context, i);
                return;
            }
        }
    }

    /**
     * Sends the cabin to a floor by its place in the shaft, 0 for the lowest:
     * what the server does when a player picks a floor on a Contraption
     * Controls block. Nothing happens off an elevator, or for a floor the
     * shaft doesn't have or the cabin can't reach.
     */
    static void callFloor(MovementContext context, int floor) {
        if (!(context.contraption instanceof ElevatorContraption elevator))
            return;
        List<IntAttached<Couple<String>>> floors = elevator.namesList;
        if (floor < 0 || floor >= floors.size())
            return;
        int y = floors.get(floor).getFirst();
        Level level = context.world;
        ElevatorColumn column = ElevatorColumn.get(level, elevator.getGlobalColumn());
        if (column == null || elevator.isTargetUnreachable(y))
            return;
        BlockPos contact = column.contactAt(y);
        BlockState state = level.getBlockState(contact);
        if (state.getBlock() instanceof ElevatorContactBlock block)
            block.callToContactAndUpdate(column, state, level, contact, false);
    }
}
