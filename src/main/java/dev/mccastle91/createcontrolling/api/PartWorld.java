package dev.mccastle91.createcontrolling.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * What a console tells its parts about its place in the world, on the
 * server; see {@code PanelElement.tickInWorld} (API 3).
 *
 * <p>A console on a physics vehicle (a Sable sub-level, a Valkyrien Skies
 * ship) is a block in a plot far from where it is seen; one on a Create
 * contraption has no block at all. {@link #centre} is where the console
 * really is, and {@link #toConsole} turns a direction of the world into the
 * console's own block space, the space the face directions are given in.
 * A Create contraption's rotation is not applied: on one, the face
 * directions are those the console had when the contraption was assembled.
 */
public interface PartWorld {

    Level level();

    /** The block the console counts as being in: its own, or where a contraption carries it. */
    BlockPos position();

    /** The console's centre in the world, through any vehicle carrying it. */
    Vec3 centre();

    /** A direction of the world in the console's block space (turned with a Sable or Valkyrien Skies vehicle). */
    Vec3 toConsole(Vec3 worldDirection);

    /** Across the face, to its user's right, in block space; unit length. */
    Vec3 faceRight();

    /** Out of the face, in block space; unit length. */
    Vec3 faceOut();

    /** Down the face towards its user (on a wall console, towards the floor), in block space; unit length. */
    Vec3 faceDown();

    /** Whether the console hangs on a wall: its face stands upright. */
    boolean onWall();

    /**
     * Where the other Sable sub-levels and Valkyrien Skies ships meeting
     * {@code worldBox} are in the world, not counting the one carrying this
     * console. Nothing without those mods; Create contraptions are entities
     * and are not reported here.
     */
    void otherVehicles(AABB worldBox, Consumer<Vec3> out);

    /**
     * Whether an entity is the vehicle carrying this console or rides on it: a
     * Create contraption and its passengers, anyone a Sable sub-level carries,
     * or anyone mounted to, or standing on, a Valkyrien Skies ship. False for a
     * console that stands still.
     */
    boolean aboard(Entity entity);
}
