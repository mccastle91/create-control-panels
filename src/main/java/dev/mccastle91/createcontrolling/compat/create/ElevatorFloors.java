package dev.mccastle91.createcontrolling.compat.create;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.elevator.ElevatorColumn;
import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlockEntity;
import com.simibubi.create.content.contraptions.elevator.ElevatorContraption;
import dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.data.IntAttached;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * An elevator shaft as a console outside it sees it: the floors, and where
 * the cabin is among them. A Display Link reading an Elevator Contact names
 * the shaft (see {@link ConsoleDisplayTarget}); a Floor Gauge on that line
 * then draws from here. The floors are read again once a second, the cabin's
 * height every tick, so the needle sweeps as it does on a console that rides.
 */
public final class ElevatorFloors {

    /** What a gauge shows: the needle's position and the dial's marks, lowest floor first. */
    public record Reading(int position, List<FloorGaugeElement.Mark> marks) {
    }

    private static final int REFRESH_TICKS = 20;

    private final BlockPos contact;
    private List<FloorGaugeElement.Mark> marks = List.of();
    private int lowest, highest;
    @Nullable
    private ElevatorColumn.ColumnCoords coords;
    @Nullable
    private AbstractContraptionEntity cabin;
    private int untilRefresh;

    public ElevatorFloors(BlockPos contact) {
        this.contact = contact.immutable();
    }

    /** The Elevator Contact the Display Link reads. */
    public BlockPos contact() {
        return contact;
    }

    /** The shaft as it is now, or null while its contact is gone or not loaded. */
    @Nullable
    public Reading read(Level level) {
        if (!level.isLoaded(contact) || !(level.getBlockEntity(contact) instanceof ElevatorContactBlockEntity here))
            return null;
        if (untilRefresh-- <= 0 || coords == null) {
            untilRefresh = REFRESH_TICKS;
            if (!refresh(level, here))
                return null;
        }
        if (marks.isEmpty())
            return new Reading(0, marks);
        if (cabin != null && cabin.isAlive() && cabin.getContraption() instanceof ElevatorContraption elevator)
            return new Reading(FloorGaugeElement.positionFor(cabin.getY() + elevator.getContactYOffset(), lowest, highest),
                    marks);
        // no cabin in reach (it is not assembled, or not loaded): the floor it last reported
        String last = here.lastReportedCurrentFloor;
        for (FloorGaugeElement.Mark mark : marks)
            if (mark.name().equals(last))
                return new Reading(mark.position(), marks);
        return new Reading(0, marks);
    }

    /** Reads the shaft's floors and looks for its cabin; false if the contact has no shaft. */
    private boolean refresh(Level level, ElevatorContactBlockEntity here) {
        coords = here.columnCoords;
        ElevatorColumn column = coords == null ? null : ElevatorColumn.get(level, coords);
        if (column == null) {
            coords = null;
            return false;
        }
        List<IntAttached<Couple<String>>> floors = column.compileNamesList();
        lowest = Integer.MAX_VALUE;
        highest = Integer.MIN_VALUE;
        for (IntAttached<Couple<String>> floor : floors) {
            lowest = Math.min(lowest, floor.getFirst());
            highest = Math.max(highest, floor.getFirst());
        }
        List<FloorGaugeElement.Mark> read = new ArrayList<>();
        for (IntAttached<Couple<String>> floor : floors)
            read.add(new FloorGaugeElement.Mark(floor.getSecond().getFirst(),
                    FloorGaugeElement.positionFor(floor.getFirst(), lowest, highest)));
        read.sort(Comparator.comparingInt(FloorGaugeElement.Mark::position));
        marks = List.copyOf(read);
        if (cabin == null || !cabin.isAlive())
            cabin = floors.isEmpty() ? null : findCabin(level);
        return true;
    }

    /** The elevator of this shaft, if it is assembled and loaded: looked for in a box round the shaft. */
    @Nullable
    private AbstractContraptionEntity findCabin(Level level) {
        AABB shaft = new AABB(contact.getX() - 3, lowest - 3, contact.getZ() - 3,
                contact.getX() + 4, highest + 4, contact.getZ() + 4);
        for (AbstractContraptionEntity entity : level.getEntitiesOfClass(AbstractContraptionEntity.class, shaft))
            if (entity.getContraption() instanceof ElevatorContraption elevator && coords != null
                    && coords.equals(elevator.getGlobalColumn()))
                return entity;
        return null;
    }
}
