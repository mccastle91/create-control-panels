package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.compat.valkyrienskies.ShipSpace;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelFaceGeometry;
import dev.mccastle91.createcontrolling.panel.Quarters;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.registry.CCContent;
import dev.mccastle91.createcontrolling.util.BlockSpace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;

import java.util.Set;

//? if neoforge {
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
*///?}

/**
 * A console on a real Valkyrien Skies ship, in a running server. This only
 * means something with Valkyrien Skies on the dev runtime:
 * gradlew :1.20.1-forge:runGametest -Pships. Without it the test passes at once.
 */
@GameTestHolder(CreateControlling.MOD_ID)
@PrefixGameTestTemplate(false)
public class ShipGameTests {

    private static final String EMPTY = "empty";
    private static final BlockPos HULL_POS = new BlockPos(3, 2, 3);
    private static final BlockPos CONSOLE_POS = new BlockPos(3, 3, 3);

    /**
     * A block and the console on it become a ship. The console is then in the
     * shipyard, far from where it stands, and a click on it comes with the
     * hit in the shipyard's coordinates while the player is in the world's:
     * the eye has to follow, or the ray comes from nowhere near the player.
     * Parts that look at the world see the ship from outside it, not from on it.
     */
    @GameTest(template = EMPTY)
    public void aClickOnAShipLandsOnThePartAimedAt(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ShipSpace.MOD_ID)) {
            helper.succeed();
            return;
        }
        helper.setBlock(HULL_POS, Blocks.STONE.defaultBlockState());
        helper.setBlock(CONSOLE_POS, CCContent.CONTROL_PANEL.getDefaultState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR));
        if (!(helper.getBlockEntity(CONSOLE_POS) instanceof PanelBlockEntity built))
            throw new GameTestAssertException("Panel block entity missing");
        ButtonElement left = PanelElements.BUTTON.create();
        left.setPulseTicks(60);
        left.setPos(3, 6);
        ButtonElement right = PanelElements.BUTTON.create();
        right.setPulseTicks(60);
        right.setPos(9, 6);
        built.getLayout().addElement(left);
        built.getLayout().addElement(right);
        built.markLayoutChanged();

        ServerLevel level = helper.getLevel();
        BlockPos worldPos = helper.absolutePos(CONSOLE_POS);

        helper.startSequence()
                .thenExecuteAfter(2, () -> OnAShip.click(helper, level, worldPos, left, right))
                .thenSucceed();
    }

    /** The crosshair's hit on a ship comes in the world's coordinates: pick-block has to bring it aboard to tell the pieces apart. */
    @GameTest(template = EMPTY)
    public void pickingOnAShipCopiesThePieceAimedAt(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ShipSpace.MOD_ID)) {
            helper.succeed();
            return;
        }
        helper.setBlock(HULL_POS, Blocks.STONE.defaultBlockState());
        helper.setBlock(CONSOLE_POS, CCContent.HALF_CONTROL_PANEL.getDefaultState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR));
        PanelBlockEntity built = (PanelBlockEntity) helper.getBlockEntity(CONSOLE_POS);
        // a short corner of each kind, turned to stand in a quarter still free
        int covered = Quarters.of(built.getBlockState());
        for (var kind : java.util.List.of(CCContent.HALF_OUTER_CORNER_PANEL.getDefaultState(), CCContent.HALF_INNER_CORNER_PANEL.getDefaultState()))
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var corner = kind.setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                        .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing)
                        .setValue(dev.mccastle91.createcontrolling.panel.PanelBlock.SIZE,
                                dev.mccastle91.createcontrolling.panel.CornerSize.SHORT);
                if ((covered & Quarters.of(corner)) != 0)
                    continue;
                built.addPiece(corner);
                covered |= Quarters.of(corner);
                break;
            }
        if (covered != Quarters.ALL || built.consoles().size() != 3)
            throw new GameTestAssertException("The three consoles do not fill the block: " + covered);
        ServerLevel level = helper.getLevel();
        BlockPos worldPos = helper.absolutePos(CONSOLE_POS);
        helper.startSequence()
                .thenExecuteAfter(2, () -> OnAShip.pick(helper, level, worldPos))
                .thenSucceed();
    }

    /**
     * Everything that names Valkyrien Skies' classes, kept out of the test
     * class itself: the game looks through that one's methods to find the
     * tests, which fails on a signature whose class is not there.
     */
    private static final class OnAShip {

        static void click(GameTestHelper helper, ServerLevel level, BlockPos worldPos, ButtonElement left, ButtonElement right) {
            ServerShip ship = ShipAssembler.assembleToShip(level,
                    Set.of(helper.absolutePos(HULL_POS), worldPos), 1.0);
            ship.setStatic(true);

            Vector3d centre = ship.getWorldToShip().transformPosition(
                    new Vector3d(worldPos.getX() + 0.5, worldPos.getY() + 0.5, worldPos.getZ() + 0.5));
            BlockPos shipPos = BlockPos.containing(centre.x, centre.y, centre.z);
            if (shipPos.distManhattan(worldPos) < 10_000)
                throw new GameTestAssertException("The console is not in the shipyard: " + shipPos);
            if (!(level.getBlockEntity(shipPos) instanceof PanelBlockEntity aboard))
                throw new GameTestAssertException("No console on the ship at " + shipPos);

            // Where the ship stands once assembled is Valkyrien Skies' business, so the aim is
            // laid out aboard and taken out into the world: down onto the middle of the right
            // button from a block and a half over it. The click names a point halfway down that
            // line rather than the one on the button, so that only a ray that starts at the eye
            // gets there: one from an eye left in the world's coordinates passes through the same
            // point all but level, from millions of blocks away, and over the console
            Vec3 shipOrigin = Vec3.atLowerCornerOf(shipPos);
            PanelFaceGeometry face = PanelFaceGeometry.of(aboard.getBlockState(), aboard.shape());
            Vec3 aimed = shipOrigin.add(face.point(10.5, 7.5, right.height()));
            Vec3 eyeOnShip = aimed.add(face.normal().scale(1.5));
            Vec3 hitOnShip = aimed.add(face.normal().scale(0.75));
            Vec3 hitInWorld = toWorld(ship, hitOnShip);
            Vec3 eyeInWorld = toWorld(ship, eyeOnShip);
            if (eyeInWorld.distanceTo(Vec3.atCenterOf(worldPos)) > 8)
                throw new GameTestAssertException("The ship is not where it was assembled: " + eyeInWorld);

            // the crosshair's hit comes in the world's coordinates, a click's in the ship's
            near("a world point", BlockSpace.point(level, shipPos, hitInWorld), hitOnShip);
            near("a point on the ship", BlockSpace.point(level, shipPos, hitOnShip), hitOnShip);
            near("a point by a block of the world", BlockSpace.point(level, worldPos.below(5), hitInWorld), hitInWorld);

            //? if >=1.21 {
            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            //?} else {
            /*var player = helper.makeMockPlayer();
            *///?}
            player.setPos(eyeInWorld.x, eyeInWorld.y - player.getEyeHeight(), eyeInWorld.z);
            near("the eye", BlockSpace.eye(level, shipPos, player), eyeOnShip);

            // what a part's PartWorld reports: the ship is seen from the world, never from its own
            // console, and a player floating over it is not aboard
            net.minecraft.world.phys.AABB around = new net.minecraft.world.phys.AABB(eyeInWorld, eyeInWorld).inflate(6);
            java.util.List<Vec3> seen = new java.util.ArrayList<>();
            BlockSpace.vehiclesNear(level, worldPos.below(5), around, seen::add);
            if (seen.size() != 1 || seen.get(0).distanceTo(eyeInWorld) > 8)
                throw new GameTestAssertException("From the world the ship should be seen once, near it: " + seen);
            seen.clear();
            BlockSpace.vehiclesNear(level, shipPos, around, seen::add);
            if (!seen.isEmpty())
                throw new GameTestAssertException("A console should not see the ship it is on: " + seen);
            if (BlockSpace.aboard(level, shipPos, player))
                throw new GameTestAssertException("A player in the air over the ship is not aboard");

            var hitResult = new BlockHitResult(hitOnShip, Direction.UP, shipPos, false);
            //? if >=1.21 {
            var result = level.getBlockState(shipPos).useWithoutItem(level, player, hitResult);
            //?} else {
            /*var result = level.getBlockState(shipPos).use(level, player,
                    net.minecraft.world.InteractionHand.MAIN_HAND, hitResult);
            *///?}
            if (!result.consumesAction())
                throw new GameTestAssertException("Click on the ship's console was not consumed: " + result);
            boolean rightPressed = aboard.getLayout().elementById(right.id())
                    .map(part -> ((ButtonElement) part).isPressed()).orElse(false);
            boolean leftPressed = aboard.getLayout().elementById(left.id())
                    .map(part -> ((ButtonElement) part).isPressed()).orElse(false);
            if (!rightPressed || leftPressed)
                throw new GameTestAssertException("Aimed at the right button; pressed: left " + leftPressed
                        + ", right " + rightPressed);
            level.setBlockAndUpdate(shipPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(shipPos.below(), Blocks.AIR.defaultBlockState());
        }

        static void pick(GameTestHelper helper, ServerLevel level, BlockPos worldPos) {
            ServerShip ship = ShipAssembler.assembleToShip(level,
                    Set.of(helper.absolutePos(HULL_POS), worldPos), 1.0);
            ship.setStatic(true);
            Vector3d centre = ship.getWorldToShip().transformPosition(
                    new Vector3d(worldPos.getX() + 0.5, worldPos.getY() + 0.5, worldPos.getZ() + 0.5));
            BlockPos shipPos = BlockPos.containing(centre.x, centre.y, centre.z);
            if (!(level.getBlockEntity(shipPos) instanceof PanelBlockEntity aboard) || aboard.consoles().size() != 3)
                throw new GameTestAssertException("The three consoles are not on the ship at " + shipPos);
            //? if >=1.21 {
            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            //?} else {
            /*var player = helper.makeMockPlayer();
            *///?}
            for (PanelBlockEntity piece : aboard.consoles()) {
                int covered = Quarters.of(piece.getBlockState());
                Vec3 over = Vec3.atLowerCornerOf(shipPos).add(Quarters.centre(
                        piece.getBlockState(), Integer.lowestOneBit(covered)));
                var picked = level.getBlockState(shipPos).getCloneItemStack(
                        new BlockHitResult(toWorld(ship, over), Direction.UP, shipPos, false), level, shipPos, player);
                if (!picked.is(piece.getBlockState().getBlock().asItem()))
                    throw new GameTestAssertException("Picking " + piece.getBlockState().getBlock() + " aboard gave " + picked);
            }
            level.setBlockAndUpdate(shipPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(shipPos.below(), Blocks.AIR.defaultBlockState());
        }

        private static Vec3 toWorld(ServerShip ship, Vec3 onShip) {
            Vector3d world = ship.getShipToWorld().transformPosition(new Vector3d(onShip.x, onShip.y, onShip.z));
            return new Vec3(world.x, world.y, world.z);
        }

        private static void near(String what, Vec3 actual, Vec3 expected) {
            if (actual.distanceTo(expected) > 1e-6)
                throw new GameTestAssertException(what + ": expected " + expected + ", got " + actual);
        }
    }
}
