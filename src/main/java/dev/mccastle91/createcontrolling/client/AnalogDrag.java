package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.config.CCConfig;
import dev.mccastle91.createcontrolling.item.PanelBlueprintItem;
import dev.mccastle91.createcontrolling.panel.ConsolePicker;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
//? if neoforge {
import net.neoforged.neoforge.client.event.InputEvent;
//?} else {
/*import net.minecraftforge.client.event.InputEvent;
*///?}

import java.util.Set;

/**
 * Holding the use key on a knob or slider: instead of the click going to the
 * server, a drag takes over until the key is let go (see {@link #begin}). A
 * quick tap still steps the control up one, as a click always did. Sneaking
 * is left alone (sneak-click steps down, sneak-scroll nudges), so nobody has
 * to sneak — and fall off a seat — to set a value.
 */
public final class AnalogDrag {

    /** Items whose right-click on a console means something else. */
    private static final Set<String> TOOLS = Set.of("create:wrench", "create:clipboard", "create:display_link",
            "create:copycat_panel");

    /**
     * Drive-By-Sable's Cable and Cable Cutter, Drive-By-Wire's Wire and Wire
     * Cutter: with one in hand a click on a part wires it (see compat/drivebysable
     * and compat/drivebywire), so the console leaves the part alone.
     */
    private static final Set<String> CABLE_TOOLS = Set.of("drivebysable:cable", "drivebysable:cable_cutter",
            "drivebywire:wire", "drivebywire:wire_cutter");

    /** The knob or slider under the crosshair, and the console it is on. */
    public record Aim(BlockPos pos, AnalogElement element) {
    }

    private AnalogDrag() {
    }

    public static Aim aimedAnalog(Minecraft mc) {
        if (mc.level == null || mc.player == null)
            return null;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof PanelBlock) || !(mc.level.getBlockEntity(pos) instanceof PanelBlockEntity panel))
            return null;
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        Vec3 eye = dev.mccastle91.createcontrolling.util.BlockSpace.eye(mc.level, pos, mc.player).subtract(origin);
        Vec3 direction = dev.mccastle91.createcontrolling.util.BlockSpace.point(mc.level, pos, hit.getLocation()).subtract(origin).subtract(eye);
        var pick = ConsolePicker.pick(panel, eye, direction, dev.mccastle91.createcontrolling.panel.element.PanelElement::takesClicks)
                .map(ConsolePicker.Aimed::pick);
        if (pick.isEmpty() || !(pick.get().element() instanceof AnalogElement analog))
            return null;
        return new Aim(pos, analog);
    }

    static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem())
            return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.player.isShiftKeyDown() || mc.player.isSpectator())
            return;
        if (usesConsoleItself(mc.player.getMainHandItem()) || holdsCableTool(mc.player))
            return;
        // a part on a contraption in front of everything: Create hands that click to ContraptionConsoles
        if (ContraptionConsoles.aim() != null)
            return;
        Aim aim = aimedAnalog(mc);
        if (aim == null)
            return;
        // a block held up to a copycat console is applied to it
        if (mc.hitResult instanceof BlockHitResult hit
                && mc.level.getBlockState(aim.pos()).getBlock() instanceof PanelBlock console
                && console.dressesOnPlainClick(mc.player.getMainHandItem(), mc.level, aim.pos(), hit))
            return;
        event.setCanceled(true);
        event.setSwingHand(false);
        begin(AnalogDragScreen.blockTarget(aim.pos(), aim.element().id()), aim.element());
    }

    /**
     * Starts dragging {@code element}: on NeoForge without a screen unless the
     * dial window is on (see {@link HeldDrag}), otherwise in an {@link AnalogDragScreen}.
     */
    public static void begin(AnalogDragScreen.Target target, AnalogElement element) {
        //? if neoforge {
        if (!CCConfig.analogPopup) {
            HeldDrag.start(target, element);
            return;
        }
        //?}
        Minecraft.getInstance().setScreen(new AnalogDragScreen(target, element, CCConfig.analogPopup));
    }

    /** Whether the player is wiring with Drive-By-Sable's tools: clicks and scrolls then belong to the cable. */
    public static boolean holdsCableTool(net.minecraft.world.entity.player.Player player) {
        ItemStack stack = player.getMainHandItem();
        return !stack.isEmpty() && CABLE_TOOLS.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    /** Blueprints and Create's tools act on the console, not on the part under them. */
    private static boolean usesConsoleItself(ItemStack stack) {
        if (stack.isEmpty())
            return false;
        if (stack.getItem() instanceof PanelBlueprintItem)
            return true;
        // dyes and casings only dress a console on a sneak-click, which never reaches here
        return TOOLS.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
}
