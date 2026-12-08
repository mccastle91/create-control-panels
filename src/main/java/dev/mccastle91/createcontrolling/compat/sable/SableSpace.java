//? if neoforge {
package dev.mccastle91.createcontrolling.compat.sable;

import dev.mccastle91.createcontrolling.util.BlockSpace;
import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;

import java.util.function.Consumer;

/**
 * Optional Sable integration (NeoForge 1.21.1): tells {@link BlockSpace}
 * where the world's points are in the plot of a block on a physics
 * sub-level, through Sable's companion library, the API it publishes for
 * other mods. Nothing outside this package refers to Sable's classes, and
 * this class is only ever loaded when they are present: with Sable itself,
 * which carries the companion's classes, or with the companion on its own.
 *
 * <p>The pose is the one Sable casts its own rays with: on a client the one
 * the sub-level is drawn at this frame, on a server its current one.
 */
public final class SableSpace implements BlockSpace.Mapper {

    public static final String MOD_ID = "sable";
    public static final String COMPANION_ID = "sablecompanion";

    private SableSpace() {
    }

    public static void init() {
        BlockSpace.install(new SableSpace());
    }

    @Override
    public Vec3 point(Level level, BlockPos pos, Vec3 worldPoint) {
        SubLevelAccess plot = containing(level, pos);
        // a point already given in that plot's own coordinates stays as it is
        if (plot == null || SableCompanion.INSTANCE.getContaining(level, worldPoint) == plot)
            return worldPoint;
        return pose(level, plot).transformPositionInverse(worldPoint);
    }

    @Override
    public Vec3 direction(Level level, BlockPos pos, Vec3 worldDirection) {
        SubLevelAccess plot = containing(level, pos);
        return plot == null ? worldDirection : pose(level, plot).transformNormalInverse(worldDirection);
    }

    @Override
    public Vec3 worldPoint(Level level, BlockPos pos, Vec3 blockPoint) {
        SubLevelAccess plot = containing(level, pos);
        return plot == null ? blockPoint : pose(level, plot).transformPosition(blockPoint);
    }

    @Override
    public void vehiclesNear(Level level, BlockPos pos, AABB worldBox, Consumer<Vec3> out) {
        SubLevelAccess own = containing(level, pos);
        for (SubLevelAccess other : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(worldBox))) {
            if (own != null && own.getUniqueId().equals(other.getUniqueId()))
                continue;
            Vector3dc at = pose(level, other).position();
            out.accept(new Vec3(at.x(), at.y(), at.z()));
        }
    }

    @Override
    public boolean aboard(Level level, BlockPos pos, Entity entity) {
        SubLevelAccess own = containing(level, pos);
        if (own == null)
            return false;
        SubLevelAccess on = SableCompanion.INSTANCE.getTrackingOrVehicleSubLevel(entity);
        return on != null && own.getUniqueId().equals(on.getUniqueId());
    }

    @Nullable
    private static SubLevelAccess containing(Level level, BlockPos pos) {
        return level.isClientSide ? SableCompanion.INSTANCE.getContainingClient(pos)
                : SableCompanion.INSTANCE.getContaining(level, pos);
    }

    private static Pose3dc pose(Level level, SubLevelAccess plot) {
        return level.isClientSide && plot instanceof ClientSubLevelAccess drawn ? drawn.renderPose() : plot.logicalPose();
    }
}
//?}
