package dev.mccastle91.createcontrolling.panel;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dev.mccastle91.createcontrolling.api.PartWorld;
import dev.mccastle91.createcontrolling.util.BlockSpace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** A console's {@link PartWorld}, worked out only when a part asks. */
final class ConsolePartWorld implements PartWorld {

    private final Level level;
    private final BlockPos pos;
    private final ConsoleOrientation orientation;
    @Nullable
    private Vec3 centre;
    private boolean contraptionLooked;
    @Nullable
    private Entity contraption;

    ConsolePartWorld(Level level, BlockPos pos, BlockState state) {
        this.level = level;
        this.pos = pos;
        this.orientation = state.hasProperty(FaceAttachedHorizontalDirectionalBlock.FACE)
                ? ConsoleOrientation.of(state) : ConsoleOrientation.of(AttachFace.FLOOR, Direction.NORTH);
    }

    @Override
    public Level level() {
        return level;
    }

    @Override
    public BlockPos position() {
        return pos;
    }

    @Override
    public Vec3 centre() {
        if (centre == null)
            centre = BlockSpace.worldPoint(level, pos, Vec3.atCenterOf(pos));
        return centre;
    }

    @Override
    public Vec3 toConsole(Vec3 worldDirection) {
        return BlockSpace.direction(level, pos, worldDirection);
    }

    @Override
    public Vec3 faceRight() {
        return orientation.rotate(new Vec3(1, 0, 0));
    }

    @Override
    public Vec3 faceOut() {
        return orientation.normal();
    }

    @Override
    public Vec3 faceDown() {
        return orientation.rotate(new Vec3(0, 0, 1));
    }

    @Override
    public boolean onWall() {
        return Math.abs(orientation.normal().y) < 0.5;
    }

    @Override
    public void otherVehicles(AABB worldBox, Consumer<Vec3> out) {
        BlockSpace.vehiclesNear(level, pos, worldBox, out);
    }

    @Override
    public boolean aboard(Entity entity) {
        Entity carrier = contraption();
        if (carrier != null && (entity == carrier || entity.getRootVehicle() == carrier))
            return true;
        return BlockSpace.aboard(level, pos, entity);
    }

    @Nullable
    private Entity contraption() {
        if (!contraptionLooked) {
            contraptionLooked = true;
            Vec3 at = centre();
            for (AbstractContraptionEntity entity : level.getEntitiesOfClass(AbstractContraptionEntity.class,
                    new AABB(at, at).inflate(1)))
                if (entity.getBoundingBox().inflate(0.5).contains(at))
                    contraption = entity;
        }
        return contraption;
    }
}
