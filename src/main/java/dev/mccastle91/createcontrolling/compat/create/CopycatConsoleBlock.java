package dev.mccastle91.createcontrolling.compat.create;

import com.simibubi.create.AllBlocks;
import dev.mccastle91.createcontrolling.panel.ConsoleCasing;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The copycat console: a console that takes the look of a block applied to it,
 * the way Create's copycat panels and steps do. Its body wears that block's
 * textures; its face plate and the zinc trim of its parts stay as they are.
 *
 * Which blocks it accepts is Create's own rule (its allow and deny tags
 * included), asked of the Copycat Step. Sneak-clicking with a block applies
 * it to a bare console. Once it has a block, a click with a block is a click
 * like any other until the designer has taken the block off.
 * A Copycat Panel, the casing it was made from, parts it from the console
 * beside it or joins them again, as a console's own casing does on any console.
 */
public class CopycatConsoleBlock extends WrenchablePanelBlock {

    public CopycatConsoleBlock(Properties properties) {
        super(properties);
    }

    /** @param cabinet the cabinet this block is, or null for a console */
    public CopycatConsoleBlock(Properties properties,
                               @Nullable dev.mccastle91.createcontrolling.panel.CabinetKind cabinet) {
        super(properties, cabinet);
    }

    //? if >=1.21 {
    @Override
    protected com.mojang.serialization.MapCodec<? extends PanelBlock> codec() {
        return simpleCodec(properties -> new CopycatConsoleBlock(halfPanel() ? asHalfPanel(properties) : properties, cabinet()));
    }
    //?}

    @Override
    public ConsoleCasing fixedCasing() {
        return ConsoleCasing.COPYCAT;
    }

    /**
     * What this console counts as when a neighbour's connected texture asks
     * (the loaders' appearance hook): to another console, the block it copies,
     * so the copies connect to each other as the real blocks would. To any
     * other block it stays a console; a wall of real casing doesn't run its
     * texture into a wedge.
     */
    @Override
    public BlockState getAppearance(BlockState state, net.minecraft.world.level.BlockAndTintGetter level, BlockPos pos,
                                    net.minecraft.core.Direction side, @Nullable BlockState queryState,
                                    @Nullable BlockPos queryPos) {
        if (queryState == null || !(queryState.getBlock() instanceof PanelBlock))
            return state;
        if (!(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            return state;
        // of two consoles in the block, the one in line with the console that asks
        BlockState material = panel.material();
        for (PanelBlockEntity console : panel.consoles())
            if (samePlacement(console.getBlockState(), queryState))
                material = console.material();
        return material == null ? state : material;
    }

    private static boolean samePlacement(BlockState one, BlockState other) {
        return one.getValue(FACE) == other.getValue(FACE) && one.getValue(FACING) == other.getValue(FACING)
                && one.hasProperty(HALF) && other.hasProperty(HALF) && one.getValue(HALF) == other.getValue(HALF);
    }

    // A console copying a block that gives off light gives off the same light.

    //? if neoforge {
    @Override
    public boolean hasDynamicLightEmission(BlockState state) {
        return true;
    }

    /** The light the console's block entity noted with the chunk (see {@code PanelBlockEntity.updateMaterialLight}). */
    @Override
    public int getLightEmission(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        var lights = level.getAuxLightManager(pos);
        return lights != null ? lights.getLightAt(pos) : super.getLightEmission(state, level, pos);
    }
    //?} else {
    /*@Override
    public int getLightEmission(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            return super.getLightEmission(state, level, pos);
        int light = 0;
        for (PanelBlockEntity console : panel.consoles())
            if (console.material() != null)
                light = Math.max(light, console.material().getLightEmission(level, pos));
        return light;
    }
    *///?}

    /** The block state the console would copy from this item, or null if it can't be copied. */
    @Nullable
    public static BlockState acceptedMaterial(Level level, BlockPos pos, ItemStack stack, BlockHitResult hit) {
        if (stack.isEmpty())
            return null;
        return AllBlocks.COPYCAT_STEP.get().getAcceptedBlockState(level, pos, stack, hit.getDirection());
    }

    /**
     * On a sneak-click a copycat takes a dye, as a cabinet a glass pane, and
     * its own casing, the Copycat Panel, at an edge. Create's casings are
     * blocks to it.
     */
    @Override
    public boolean dresses(ItemStack stack, Level level, BlockPos pos, BlockHitResult hit) {
        if (stack.isEmpty())
            return false;
        if (stack.is(net.minecraft.world.item.Items.GLASS_PANE)
                || stack.getItem() instanceof dev.mccastle91.createcontrolling.item.KeyItem)
            return cabinet() != null;
        return net.minecraft.world.item.DyeColor.getColor(stack) != null || stack.is(AllBlocks.COPYCAT_PANEL.get().asItem());
    }

    /**
     * A plain click, as on Create's copycats: a bare console takes a block it
     * can copy. One that has its block takes no other, and says nothing: the
     * click works the console as an empty hand would. A sneaking click with
     * a block places the block.
     */
    @Override
    public boolean dressesOnPlainClick(ItemStack stack, Level level, BlockPos pos, BlockHitResult hit) {
        if (super.dressesOnPlainClick(stack, level, pos, hit))
            return true;
        if (stack.isEmpty() || dresses(stack, level, pos, hit) || acceptedMaterial(level, pos, stack, hit) == null)
            return false;
        PanelBlockEntity panel = consoleHit(level, pos, hit);
        return panel == null || panel.material() == null;
    }

    @Override
    protected boolean applyCasing(ItemStack stack, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // a Copycat Panel is this console's own casing: like any console's, it parts or joins the nearest edge
        if (stack.is(AllBlocks.COPYCAT_PANEL.get().asItem())) {
            if (!level.isClientSide)
                toggleEdge(level, pos, player, hit.getLocation());
            return true;
        }
        BlockState material = acceptedMaterial(level, pos, stack, hit);
        PanelBlockEntity panel = consoleHit(level, pos, hit);
        if (material == null || panel == null)
            return false;
        if (level.isClientSide)
            return true;

        // a console that already copies a block keeps it until that block is taken off
        if (panel.material() != null)
            return false;

        ItemStack previous = panel.setMaterial(material, stack);
        level.playSound(null, pos, material.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, .75f);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            if (!previous.isEmpty())
                player.getInventory().placeItemBackInInventory(previous);
        }
        return true;
    }
}
