package dev.mccastle91.createcontrolling.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4dc;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The space a block is in. Nearly always that is the world itself. On a
 * physics vehicle (a Sable sub-level: an airship, anything Create Aeronautics
 * builds; a Valkyrien Skies ship) a block sits in a plot of its own far from
 * where it is seen, turned and moved by its vehicle's pose, while the player
 * who aims at it stands in the world. A hit on it names the block in its
 * plot; the point of the hit comes in the plot's coordinates or the world's,
 * depending on the mod and on who asks.
 *
 * <p>Everything that measures a player's line of sight against a console goes
 * through here, so the eye and the hit are in the same space: without that
 * the ray still passes through the hit point but comes from the wrong
 * direction, and lands on whatever lies beside the part aimed at.
 *
 * <p>No other mod's types cross this seam; compat/sable and
 * compat/valkyrienskies install the mappers.
 */
public final class BlockSpace {

    /**
     * Moves points and directions of the world into the space of the block at
     * a position. A block that is not on one of this mapper's vehicles is left
     * alone, so mappers of different mods can follow one another.
     */
    public interface Mapper {
        /** A point already given in the block's own space stays as it is. */
        Vec3 point(Level level, BlockPos pos, Vec3 worldPoint);

        Vec3 direction(Level level, BlockPos pos, Vec3 worldDirection);

        default Vec3 worldPoint(Level level, BlockPos pos, Vec3 blockPoint) {
            return blockPoint;
        }

        default void vehiclesNear(Level level, BlockPos pos, AABB worldBox, Consumer<Vec3> out) {
        }

        default boolean aboard(Level level, BlockPos pos, Entity entity) {
            return false;
        }

        /**
         * Client only: where the block's space stands in the world as this
         * frame is drawn, for what a console draws itself at its block's
         * position. Null in the world itself, and where the vehicle's mod
         * already hands over a pose in the block's space (Sable does).
         */
        @Nullable
        default Matrix4dc toWorld(Level level, BlockPos pos) {
            return null;
        }
    }

    private static final Mapper WORLD = new Mapper() {
        @Override
        public Vec3 point(Level level, BlockPos pos, Vec3 worldPoint) {
            return worldPoint;
        }

        @Override
        public Vec3 direction(Level level, BlockPos pos, Vec3 worldDirection) {
            return worldDirection;
        }
    };

    /** The world's own space unless an integration says otherwise. */
    public static Mapper MAPPER = WORLD;

    /** Adds an integration's mapper after the ones already there. */
    public static void install(Mapper mapper) {
        Mapper first = MAPPER;
        MAPPER = first == WORLD ? mapper : new Mapper() {
            @Override
            public Vec3 point(Level level, BlockPos pos, Vec3 worldPoint) {
                return mapper.point(level, pos, first.point(level, pos, worldPoint));
            }

            @Override
            public Vec3 direction(Level level, BlockPos pos, Vec3 worldDirection) {
                return mapper.direction(level, pos, first.direction(level, pos, worldDirection));
            }

            @Override
            public Vec3 worldPoint(Level level, BlockPos pos, Vec3 blockPoint) {
                return first.worldPoint(level, pos, mapper.worldPoint(level, pos, blockPoint));
            }

            @Override
            public void vehiclesNear(Level level, BlockPos pos, AABB worldBox, Consumer<Vec3> out) {
                first.vehiclesNear(level, pos, worldBox, out);
                mapper.vehiclesNear(level, pos, worldBox, out);
            }

            @Override
            public boolean aboard(Level level, BlockPos pos, Entity entity) {
                return first.aboard(level, pos, entity) || mapper.aboard(level, pos, entity);
            }

            @Override
            public Matrix4dc toWorld(Level level, BlockPos pos) {
                Matrix4dc placed = first.toWorld(level, pos);
                return placed != null ? placed : mapper.toWorld(level, pos);
            }
        };
    }

    /**
     * Client only: the player's eye as this frame is drawn, between ticks,
     * which is where the game casts the crosshair's ray from. Null on a server.
     */
    @Nullable
    public static Function<Player, Vec3> FRAME_EYE;

    private BlockSpace() {
    }

    /** The player's eye, in the space of the block at {@code pos}. */
    public static Vec3 eye(Level level, BlockPos pos, Player player) {
        Vec3 eye = level.isClientSide && FRAME_EYE != null ? FRAME_EYE.apply(player) : player.getEyePosition();
        return MAPPER.point(level, pos, eye);
    }

    /**
     * The point a ray hit the block at {@code pos}, in that block's space.
     * Sable gives it there already; Valkyrien Skies gives the crosshair's in
     * the world's coordinates and a click's in the ship's.
     */
    public static Vec3 point(Level level, BlockPos pos, Vec3 hit) {
        return MAPPER.point(level, pos, hit);
    }

    /** Client only: see {@link Mapper#toWorld}. */
    @Nullable
    public static Matrix4dc toWorld(Level level, BlockPos pos) {
        return MAPPER.toWorld(level, pos);
    }

    public static Vec3 worldPoint(Level level, BlockPos pos, Vec3 blockPoint) {
        return MAPPER.worldPoint(level, pos, blockPoint);
    }

    public static void vehiclesNear(Level level, BlockPos pos, AABB worldBox, Consumer<Vec3> out) {
        MAPPER.vehiclesNear(level, pos, worldBox, out);
    }

    public static boolean aboard(Level level, BlockPos pos, Entity entity) {
        return MAPPER.aboard(level, pos, entity);
    }

    /** A direction of the world (where the player looks), in the space of the block at {@code pos}. */
    public static Vec3 direction(Level level, BlockPos pos, Vec3 worldDirection) {
        return MAPPER.direction(level, pos, worldDirection);
    }
}
