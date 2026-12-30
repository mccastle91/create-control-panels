package dev.mccastle91.createcontrolling.gametest;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.compat.create.WrenchablePanelBlock;
import dev.mccastle91.createcontrolling.panel.CreatePanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
//? if neoforge {
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
//?} else {
/*import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.registries.RegisterEvent;
*///?}

/**
 * An add-on's console block as in GitHub issue #25: whole flat consoles on
 * several faces of one block. It exists only in the game test server.
 */
public class CockpitTestBlock extends WrenchablePanelBlock {

    static CockpitTestBlock block;
    private static BlockEntityType<CreatePanelBlockEntity> type;

    private CockpitTestBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MIRRORED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MIRRORED);
    }

    @Override
    protected BlockEntityType<? extends PanelBlockEntity> blockEntityType() {
        return type;
    }

    @Override
    protected boolean piecesShareFace() {
        return false;
    }

    @EventBusSubscriber(modid = CreateControlling.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {

        @SubscribeEvent
        public static void register(RegisterEvent event) {
            // this mod's name is there in its own game test run alone, so players never get the block
            //? if neoforge {
            String testing = "neoforge.enabledGameTestNamespaces";
            //?} else {
            /*String testing = "forge.enabledGameTestNamespaces";
            *///?}
            if (!CreateControlling.MOD_ID.equals(System.getProperty(testing)))
                return;
            ResourceLocation id = McCompat.id(CreateControlling.MOD_ID, "test_cockpit_console");
            event.register(Registries.BLOCK, id, () -> block = new CockpitTestBlock(Properties.of().noOcclusion()));
            event.register(Registries.ITEM, id, () -> new BlockItem(block, new Item.Properties()));
            event.register(Registries.BLOCK_ENTITY_TYPE, id, () -> type = BlockEntityType.Builder
                    .of((BlockPos pos, BlockState state) -> new CreatePanelBlockEntity(type, pos, state), block).build(null));
        }
    }
}
