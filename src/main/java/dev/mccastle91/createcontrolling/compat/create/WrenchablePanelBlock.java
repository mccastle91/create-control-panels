package dev.mccastle91.createcontrolling.compat.create;

import com.simibubi.create.content.contraptions.ContraptionWorld;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.ConsoleShapes;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Create-wrench integration: wrenching a console steps its angle through the
 * presets (flat, 15°, 30°, 45°; a wall console runs through them with its top
 * edge raised, then with its bottom edge raised). Sneak-wrenching is left to
 * Create: it picks the console up into the player's inventory, design and all
 * (the drop carries it, see {@link PanelBlock#getDrops}) — unless the server
 * config {@code sneakWrenchOpensDesigner} gives it to the designer instead.
 *
 * The same class is the cabinets' block (see {@code CabinetKind}): a cabinet
 * has no angle, so on one the wrench steps through its doors instead.
 */
public class WrenchablePanelBlock extends PanelBlock implements IWrenchable,
        com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement {

    public WrenchablePanelBlock(Properties properties) {
        super(properties);
    }

    /** @param cabinet the cabinet this block is (see {@link dev.mccastle91.createcontrolling.panel.CabinetKind}), or null for a console */
    public WrenchablePanelBlock(Properties properties,
                                @org.jetbrains.annotations.Nullable dev.mccastle91.createcontrolling.panel.CabinetKind cabinet) {
        super(properties, cabinet);
    }

    //? if >=1.21 {
    @Override
    protected com.mojang.serialization.MapCodec<? extends PanelBlock> codec() {
        return simpleCodec(properties -> new WrenchablePanelBlock(flagged(properties), cabinet()));
    }
    //?}

    // On a contraption Create asks a block for its shapes with no block entity
    // to read the real one from, and for the click ray at a made-up position.
    // The ray gets the whole block (client/ContraptionConsoles then finds the
    // part, or passes the click on); walking into it, the console as it is first placed.

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level instanceof ContraptionWorld ? Shapes.block() : super.getShape(state, level, pos, context);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level instanceof ContraptionWorld)
            return ConsoleShapes.collision(state, PanelBlock.defaultShape(state));
        return super.getCollisionShape(state, level, pos, context);
    }

    /** What the Schematicannon needs to print this: every console in the block. */
    @Override
    public com.simibubi.create.content.schematics.requirement.ItemRequirement getRequiredItems(BlockState state,
            @org.jetbrains.annotations.Nullable net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        java.util.List<net.minecraft.world.item.ItemStack> items = new java.util.ArrayList<>();
        if (blockEntity instanceof dev.mccastle91.createcontrolling.panel.PanelBlockEntity panel)
            for (dev.mccastle91.createcontrolling.panel.PanelBlockEntity console : panel.consoles())
                items.add(new net.minecraft.world.item.ItemStack(console.getBlockState().getBlock()));
        else
            items.add(new net.minecraft.world.item.ItemStack(asItem()));
        return new com.simibubi.create.content.schematics.requirement.ItemRequirement(
                com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType.CONSUME, items);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        // a locked cabinet is not picked up
        if (lockedAt(context.getLevel(), context.getClickedPos())) {
            refuseLocked(context.getLevel(), context.getClickedPos(), context.getPlayer());
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        dev.mccastle91.createcontrolling.panel.PanelBlockEntity panel = context.getLevel().getBlockEntity(context.getClickedPos())
                instanceof dev.mccastle91.createcontrolling.panel.PanelBlockEntity found ? found : null;
        if (!dev.mccastle91.createcontrolling.config.CCConfig.sneakWrenchOpensDesigner)
            return panel != null && panel.consoles().size() > 1 ? pickUpOne(context) : IWrenchable.super.onSneakWrenched(state, context);
        var open = dev.mccastle91.createcontrolling.client.CCClientHooks.OPEN_DESIGNER;
        if (context.getLevel().isClientSide && open != null && panel != null)
            open.accept(context.getClickedPos(), panel.consoleAt(context.getClickLocation()
                    .subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(context.getClickedPos()))).slot());
        return InteractionResult.SUCCESS;
    }

    private InteractionResult pickUpOne(UseOnContext context) {
        net.minecraft.world.level.Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.isClientSide)
            return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof dev.mccastle91.createcontrolling.panel.PanelBlockEntity panel))
            return InteractionResult.PASS;
        // as Create does before its wrench picks a block up: a land claim may refuse
        if (context.getPlayer() != null && breakRefused(level, pos, context.getPlayer()))
            return InteractionResult.SUCCESS;
        var taken = panel.consoleAt(context.getClickLocation().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(pos)));
        net.minecraft.world.item.ItemStack item = takePiece(level, pos, taken);
        net.minecraft.world.entity.player.Player player = context.getPlayer();
        if (player != null && !player.isCreative() && !item.isEmpty())
            player.getInventory().placeItemBackInInventory(item);
        IWrenchable.playRemoveSound(level, pos);
        return InteractionResult.SUCCESS;
    }

    private static boolean breakRefused(net.minecraft.world.level.Level level, BlockPos pos,
                                        net.minecraft.world.entity.player.Player player) {
        //? if neoforge {
        return net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(
                level, pos, level.getBlockState(pos), player)).isCanceled();
        //?} else {
        /*return net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.level.BlockEvent.BreakEvent(
                level, pos, level.getBlockState(pos), player));
        *///?}
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        // a cabinet has no angle to step through: the wrench steps through the ways it can be shut
        if (cabinet() != null) {
            net.minecraft.world.level.Level level = context.getLevel();
            if (lockedAt(level, context.getClickedPos())) {
                refuseLocked(level, context.getClickedPos(), context.getPlayer());
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!(level.getBlockEntity(context.getClickedPos())
                    instanceof dev.mccastle91.createcontrolling.panel.PanelBlockEntity cabinet))
                return InteractionResult.PASS;
            if (!level.isClientSide && cabinet.setDoorStyle(cabinet.doorStyle().next()))
                IWrenchable.playRotateSound(level, context.getClickedPos());
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        InteractionResult cycled = cycleShapePreset(state, context.getLevel(), context.getClickedPos(), context.getClickLocation());
        if (cycled == InteractionResult.PASS)
            return IWrenchable.super.onWrenched(state, context);
        IWrenchable.playRotateSound(context.getLevel(), context.getClickedPos());
        return cycled;
    }
}
