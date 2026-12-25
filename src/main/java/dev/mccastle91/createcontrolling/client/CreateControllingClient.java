package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.client.model.ConsoleBakedModel;
import dev.mccastle91.createcontrolling.client.model.CornerMesh;
import dev.mccastle91.createcontrolling.compat.ponder.CCPonderPlugin;
import dev.mccastle91.createcontrolling.item.PanelBlueprintItem;
import dev.mccastle91.createcontrolling.util.McCompat;
import dev.mccastle91.createcontrolling.network.CCNetwork;
import dev.mccastle91.createcontrolling.panel.ConsoleCasing;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import dev.mccastle91.createcontrolling.registry.CCContent;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
//? if neoforge {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;
//?} else {
/*import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
*///?}

import java.util.Map;

/** Client-only wiring; never classloaded on dedicated servers. */
public final class CreateControllingClient {

    private CreateControllingClient() {
    }

    public static void init(IEventBus modEventBus) {
        CCClientHooks.OPEN_DESIGNER = (pos, slot) -> Minecraft.getInstance().setScreen(new PanelDesignerScreen(pos, slot));
        CCClientHooks.SEND_EDIT = CCNetwork::sendEditToServer;
        CCClientHooks.OPEN_BLUEPRINT = hand -> Minecraft.getInstance().setScreen(new PanelDesignerScreen(hand));
        CCClientHooks.SEND_BLUEPRINT_EDIT = CCNetwork::sendBlueprintEditToServer;
        CCClientHooks.CLIENT_PLAYER = () -> Minecraft.getInstance().player;
        CCClientHooks.SHIFT_DOWN = net.minecraft.client.gui.screens.Screen::hasShiftDown;
        CCClientHooks.CLIENT_TICK = dev.mccastle91.createcontrolling.api.client.ConsoleClientApi::tickConsole;
        // the crosshair's ray starts at the eye as this frame is drawn
        dev.mccastle91.createcontrolling.util.BlockSpace.FRAME_EYE = player -> player.getEyePosition(
                net.createmod.catnip.animation.AnimationTickHolder.getPartialTicks());
        dev.mccastle91.createcontrolling.compat.create.contraption.ConsoleMovingInteraction.CLIENT_CLICK = ContraptionConsoles::click;
        dev.mccastle91.createcontrolling.network.ContraptionSyncPayload.CLIENT_HANDLER = ContraptionConsoles::sync;
        modEventBus.addListener(CreateControllingClient::clientSetup);
        modEventBus.addListener(CreateControllingClient::registerRenderers);
        modEventBus.addListener(CreateControllingClient::swapConsoleModels);
        modEventBus.addListener(CreateControllingClient::registerBlockColors);
        modEventBus.addListener(CreateControllingClient::registerItemColors);
        modEventBus.addListener(CreateControllingClient::registerReloadListeners);
        modEventBus.addListener(CreateControllingClient::registerKeys);
        modEventBus.addListener(CreateControllingClient::registerItemDecorations);
        //? if neoforge {
        HeldDrag.register();
        NeoForge.EVENT_BUS.addListener(CreateControllingClient::onMouseScroll);
        NeoForge.EVENT_BUS.addListener(CabinetDoors::onUseKey);
        NeoForge.EVENT_BUS.addListener(PiecePick::onPickKey);
        NeoForge.EVENT_BUS.addListener(AnalogDrag::onUseKey);
        NeoForge.EVENT_BUS.addListener(OperatePart::onAttackKey);
        NeoForge.EVENT_BUS.addListener(OperatePart::onClientTick);
        NeoForge.EVENT_BUS.addListener(CreateControllingClient::onHighlight);
        NeoForge.EVENT_BUS.addListener(ContraptionConsoles::onRenderStage);
        NeoForge.EVENT_BUS.addListener(CreateControllingClient::onPlaySound);
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener(CreateControllingClient::onPlaySound);
        MinecraftForge.EVENT_BUS.addListener(CreateControllingClient::onMouseScroll);
        MinecraftForge.EVENT_BUS.addListener(CabinetDoors::onUseKey);
        MinecraftForge.EVENT_BUS.addListener(PiecePick::onPickKey);
        MinecraftForge.EVENT_BUS.addListener(AnalogDrag::onUseKey);
        MinecraftForge.EVENT_BUS.addListener(OperatePart::onAttackKey);
        MinecraftForge.EVENT_BUS.addListener(OperatePart::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(CreateControllingClient::onHighlight);
        MinecraftForge.EVENT_BUS.addListener(ContraptionConsoles::onRenderStage);
        *///?}
        PonderIndex.addPlugin(new CCPonderPlugin());
    }

    /** The blueprint's icon shows whether it holds a design: its item model switches on this property. */
    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(
                CCContent.PANEL_BLUEPRINT.get(),
                McCompat.id(dev.mccastle91.createcontrolling.CreateControlling.MOD_ID, "filled"),
                (stack, level, entity, seed) -> PanelBlueprintItem.partCount(stack) > 0 ? 1f : 0f));
        // and a key's whether it is cut
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(
                CCContent.KEY.get(),
                McCompat.id(dev.mccastle91.createcontrolling.CreateControlling.MOD_ID, "cut"),
                (stack, level, entity, seed) -> dev.mccastle91.createcontrolling.item.KeyItem.cut(stack) != null ? 1f : 0f));
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(
                CCContent.KEY.get(),
                McCompat.id(dev.mccastle91.createcontrolling.CreateControlling.MOD_ID, "dyed"),
                (stack, level, entity, seed) -> dev.mccastle91.createcontrolling.item.KeyItem.color(stack) != null ? 1f : 0f));
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CCContent.CONTROL_PANEL_ENTITY.get(),
                context -> new PanelBlockEntityRenderer<>());
    }

    /**
     * The console body is generated, not modelled: wrap the placeholder JSON
     * model of every console blockstate (and the item) in the generator.
     */
    private static void swapConsoleModels(ModelEvent.ModifyBakingResult event) {
        @SuppressWarnings({ "unchecked", "rawtypes" })
        Map<Object, BakedModel> models = (Map) event.getModels();
        for (PanelBlock console : CCContent.consoles())
            swapModelsOf(models, console);
    }

    private static void swapModelsOf(Map<Object, BakedModel> models, PanelBlock block) {
        ConsoleCasing casing = block.fixedCasing() == null ? ConsoleCasing.DEFAULT : block.fixedCasing();
        BakedModel original = null;
        ConsoleBakedModel console = null;
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            ModelResourceLocation location = BlockModelShaper.stateToModelLocation(state);
            BakedModel model = models.get(location);
            if (model == null)
                continue;
            if (model != original) {
                // all states share one JSON model, so one generator (and one cache)
                original = model;
                console = new ConsoleBakedModel(model, casing, block.cabinet(), PanelBlock.defaultShape(block.defaultBlockState()),
                        CornerMesh.Corner.item(block));
            }
            models.put(location, console);
        }
        ModelResourceLocation item = new ModelResourceLocation(BuiltInRegistries.ITEM.getKey(block.asItem()), "inventory");
        BakedModel itemModel = models.get(item);
        if (itemModel != null)
            models.put(item, new ConsoleBakedModel(itemModel, casing, block.cabinet(), PanelBlock.defaultShape(block.defaultBlockState()),
                    CornerMesh.Corner.item(block)));
    }

    /** The Operate Console Part key: listed under Controls, bound to nothing until the player picks a key. */
    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OperatePart.KEY);
    }

    /** The mark on a console item's icon that says it isn't blank (cabinets have none). */
    private static void registerItemDecorations(RegisterItemDecorationsEvent event) {
        for (PanelBlock console : CCContent.consoles())
            if (console.asItem() instanceof dev.mccastle91.createcontrolling.item.ConsoleBlockItem)
                event.register(console, ConsoleItemDecorator.INSTANCE);
    }

    /** Colours and window textures a resource pack may have changed are read again on every reload. */
    private static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(ConsoleStyle.INSTANCE);
    }

    /** A copycat console is tinted as the block it copies is (grass, leaves, water). */
    /** A dyed key's bow is a second layer of its icon, tinted with the dye. */
    private static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> {
            net.minecraft.world.item.DyeColor dye = dev.mccastle91.createcontrolling.item.KeyItem.color(stack);
            return layer == 1 && dye != null ? McCompat.dyeRgb(dye) : -1;
        }, CCContent.KEY.get());
    }

    private static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> {
            if (level == null || pos == null || !(level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
                return -1;
            int slot = tintIndex / ConsoleBakedModel.SLOT_TINT; // 0 for the block's first console
            PanelBlockEntity console = slot > 0 ? panel.piece(slot) : panel;
            if (console == null || console.material() == null)
                return -1;
            return Minecraft.getInstance().getBlockColors().getColor(console.material(), level, pos,
                    tintIndex - slot * ConsoleBakedModel.SLOT_TINT);
        }, CCContent.COPYCAT_CONTROL_PANEL.get(), CCContent.COPYCAT_SURFACE_CABINET.get(),
                CCContent.COPYCAT_EMBEDDED_CABINET.get(), CCContent.COPYCAT_HALF_CONTROL_PANEL.get(),
                CCContent.COPYCAT_OUTER_CORNER_PANEL.get(), CCContent.COPYCAT_INNER_CORNER_PANEL.get(),
                CCContent.COPYCAT_HALF_OUTER_CORNER_PANEL.get(), CCContent.COPYCAT_HALF_INNER_CORNER_PANEL.get());
    }

    /** With part sounds switched off in the client config, the parts' sound events are dropped before they play. */
    private static void onPlaySound(PlaySoundEvent event) {
        if (dev.mccastle91.createcontrolling.config.CCConfig.partSounds || event.getSound() == null)
            return;
        net.minecraft.resources.ResourceLocation id = event.getSound().getLocation();
        if (id.getNamespace().equals(dev.mccastle91.createcontrolling.CreateControlling.MOD_ID) && id.getPath().startsWith("part."))
            event.setSound(null);
    }

    /** Consoles draw their own highlight: the aimed component, or the wedge. */
    private static void onHighlight(RenderHighlightEvent.Block event) {
        if (ConsoleOutline.render(event.getTarget(), event.getCamera().getPosition(),
                event.getPoseStack(), event.getMultiBufferSource()))
            event.setCanceled(true);
    }

    /**
     * Sneak + scroll while aiming at a knob or slider nudges it, analog-lever
     * style; a plain scroll over a floor selector on an elevator picks a floor.
     */
    private static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null)
            return;
        //? if neoforge {
        int delta = (int) Math.signum(event.getScrollDeltaY());
        //?} else {
        /*int delta = (int) Math.signum(event.getScrollDelta());
        *///?}
        if (delta == 0)
            return;
        // a console on a contraption is in front of whatever block of the world is behind it
        if (ContraptionConsoles.scroll(delta, mc.player.isShiftKeyDown())) {
            event.setCanceled(true);
            return;
        }
        if (!mc.player.isShiftKeyDown() || AnalogDrag.holdsCableTool(mc.player))
            return;
        AnalogDrag.Aim aim = AnalogDrag.aimedAnalog(mc);
        if (aim == null)
            return;
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_ADJUST);
        op.putUUID("Id", aim.element().id());
        op.putInt("Delta", delta);
        CCNetwork.sendEditToServer(aim.pos(), op);
        event.setCanceled(true);
    }
}
