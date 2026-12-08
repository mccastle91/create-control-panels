package dev.mccastle91.createcontrolling.compat.valkyrienskies;

import dev.mccastle91.createcontrolling.util.BlockSpace;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.EntityDraggingInformation;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;

import java.util.function.Consumer;

/**
 * Optional Valkyrien Skies integration: tells {@link BlockSpace} where the
 * world's points are in the shipyard plot of a block on a ship, and where
 * that plot is drawn. Nothing outside this package refers to Valkyrien Skies'
 * classes, and this class is only ever loaded when the mod is present.
 *
 * <p>Valkyrien Skies gives the crosshair's hit point in the world's
 * coordinates and a click's in the ship's (it swaps the hit as the click is
 * sent), so a point is told apart by where it lies: the shipyard is far
 * outside anything a player can stand in. It draws vanilla's block outline
 * on the ship itself but leaves a highlight a mod draws at the plot, which is
 * why this hands out the ship's transform as well.
 *
 * <p>The transform is the one Valkyrien Skies casts its own rays with: on a
 * client the one the ship is drawn at this frame, on a server its current one.
 */
public final class ShipSpace implements BlockSpace.Mapper {

    public static final String MOD_ID = "valkyrienskies";

    private static final Logger LOGGER = LoggerFactory.getLogger("Create Controlling/Valkyrien Skies");

    /** Set once Valkyrien Skies turns out not to be the one this was built against. */
    private static boolean broken;

    private ShipSpace() {
    }

    public static void init() {
        BlockSpace.install(new ShipSpace());
    }

    @Override
    public Vec3 point(Level level, BlockPos pos, Vec3 worldPoint) {
        Matrix4dc worldToShip = transform(level, pos, false);
        if (worldToShip == null || inShipyard(level, worldPoint))
            return worldPoint;
        Vector3d mapped = worldToShip.transformPosition(new Vector3d(worldPoint.x, worldPoint.y, worldPoint.z));
        return new Vec3(mapped.x, mapped.y, mapped.z);
    }

    @Override
    public Vec3 direction(Level level, BlockPos pos, Vec3 worldDirection) {
        Matrix4dc worldToShip = transform(level, pos, false);
        if (worldToShip == null)
            return worldDirection;
        Vector3d mapped = worldToShip.transformDirection(new Vector3d(worldDirection.x, worldDirection.y, worldDirection.z));
        return new Vec3(mapped.x, mapped.y, mapped.z);
    }

    @Override
    public Vec3 worldPoint(Level level, BlockPos pos, Vec3 blockPoint) {
        Matrix4dc shipToWorld = transform(level, pos, true);
        if (shipToWorld == null)
            return blockPoint;
        Vector3d mapped = shipToWorld.transformPosition(new Vector3d(blockPoint.x, blockPoint.y, blockPoint.z));
        return new Vec3(mapped.x, mapped.y, mapped.z);
    }

    /** Every other ship whose box meets {@code worldBox}, at its position in the world. */
    @Override
    public void vehiclesNear(Level level, BlockPos pos, AABB worldBox, Consumer<Vec3> out) {
        if (broken || level == null)
            return;
        try {
            Ship own = VSGameUtilsKt.getShipManagingPos(level, pos);
            for (Ship ship : VSGameUtilsKt.getShipsIntersecting(level, worldBox)) {
                if (own != null && own.getId() == ship.getId())
                    continue;
                Vector3dc at = ship.getTransform().getPositionInWorld();
                out.accept(new Vec3(at.x(), at.y(), at.z()));
            }
        } catch (LinkageError e) {
            switchOff(e);
        }
    }

    /**
     * Whether an entity is on the ship the block is on: mounted to it, in its
     * shipyard, or standing on it (Valkyrien Skies' own record of the ship an
     * entity last stood on, while it still carries the entity along).
     */
    @Override
    public boolean aboard(Level level, BlockPos pos, Entity entity) {
        if (broken || level == null)
            return false;
        try {
            Ship own = VSGameUtilsKt.getShipManagingPos(level, pos);
            if (own == null)
                return false;
            if (same(own, VSGameUtilsKt.getShipMountedTo(entity)) || same(own, VSGameUtilsKt.getShipManaging(entity)))
                return true;
            if (entity instanceof IEntityDraggingInformationProvider provider) {
                EntityDraggingInformation dragging = provider.getDraggingInformation();
                Long stoodOn = dragging.getLastShipStoodOn();
                return stoodOn != null && stoodOn == own.getId()
                        && dragging.getTicksSinceStoodOnShip() < EntityDraggingInformation.TICKS_TO_DRAG_ENTITIES;
            }
            return false;
        } catch (LinkageError e) {
            switchOff(e);
            return false;
        }
    }

    private static boolean same(Ship own, @Nullable Ship other) {
        return other != null && other.getId() == own.getId();
    }

    @Override
    @Nullable
    public Matrix4dc toWorld(Level level, BlockPos pos) {
        return transform(level, pos, true);
    }

    /** The transform of the ship the block is on, one way or the other; null for a block of the world. */
    @Nullable
    private static Matrix4dc transform(Level level, BlockPos pos, boolean toWorld) {
        if (broken || level == null)
            return null;
        try {
            Ship ship = VSGameUtilsKt.getShipManagingPos(level, pos);
            if (ship == null)
                return null;
            if (level.isClientSide && ship instanceof ClientShip drawn)
                return toWorld ? drawn.getRenderTransform().getShipToWorld() : drawn.getRenderTransform().getWorldToShip();
            return toWorld ? ship.getShipToWorld() : ship.getWorldToShip();
        } catch (LinkageError e) {
            switchOff(e);
            return null;
        }
    }

    /**
     * Another Valkyrien Skies than the one this was built against: consoles on
     * ships go back to aiming as they did without this, and the game goes on.
     */
    private static void switchOff(LinkageError e) {
        if (broken)
            return;
        broken = true;
        LOGGER.error("Valkyrien Skies integration switched off: this version of it is not the one expected", e);
    }

    private static boolean inShipyard(Level level, Vec3 point) {
        return VSGameUtilsKt.getShipManagingPos(level, point.x, point.y, point.z) != null;
    }
}
