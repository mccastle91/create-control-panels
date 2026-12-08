package dev.mccastle91.createcontrolling.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.mccastle91.createcontrolling.config.CCConfig;
import dev.mccastle91.createcontrolling.network.CCNetwork;
import dev.mccastle91.createcontrolling.network.ContraptionClickPayload;
import dev.mccastle91.createcontrolling.panel.ConsolePicker;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
//? if neoforge {
import net.neoforged.neoforge.client.event.InputEvent;
//?} else {
/*import net.minecraftforge.client.event.InputEvent;
*///?}

import java.util.Optional;
import java.util.Set;

/**
 * Working a part without the use key, for players who want it: a key of
 * their own choosing (unbound until they pick one), and, with the client
 * option {@code leftClickOperatesParts}, the left click. Both are off until
 * the player turns them on, and neither is anything the server has to allow:
 * the click is sent as a {@code click} op (a contraption's as the click it
 * already has) and lands in {@code PanelBlockEntity.clickElement}, where the
 * use key's click lands.
 *
 * <p>The key is a plain click. The left click is the same, except that it
 * steps a knob or slider down, the way back from the use key's step up.
 * Only a part that takes clicks holds a left click back from the console:
 * on a lamp, a label or the bare face it breaks the block as ever. Except
 * in creative, where that one click would break it at once: there a miss
 * does nothing unless {@code creativeLeftClickBreaksConsoles} is on, and a
 * pickaxe, axe or wrench in hand breaks it either way.
 */
public final class OperatePart {

    public static final KeyMapping KEY = new KeyMapping("key.create_controlling.operate_part",
            InputConstants.UNKNOWN.getValue(), "key.categories.create_controlling");

    /** Create's tools with a left click of their own on a console (the clipboard copies with it). */
    private static final Set<String> TOOLS = Set.of("create:wrench", "create:clipboard");

    /** Whether the attack key was already down: held, it fires every tick, and one press is one click. */
    private static boolean attackHeld;

    private OperatePart() {
    }

    static void onAttackKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack() || !CCConfig.leftClickOperatesParts)
            return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.screen != null || player.isSpectator()
                || leavesClickToBlock(player.getMainHandItem()) || AnalogDrag.holdsCableTool(player))
            return;
        Runnable work = aimed(mc, player, true);
        if (work == null) {
            // in creative one click breaks a block: a near miss must not cost the console
            if (player.getAbilities().instabuild && !CCConfig.creativeLeftClickBreaksConsoles && aimsAtConsole(mc)) {
                event.setCanceled(true);
                event.setSwingHand(false);
            }
            return;
        }
        // held on a part, the click neither repeats nor wears the console down
        event.setCanceled(true);
        event.setSwingHand(false);
        if (attackHeld)
            return;
        attackHeld = true;
        player.swing(InteractionHand.MAIN_HAND);
        work.run();
    }

    //? if neoforge {
    static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        tick();
    }
    //?} else {
    /*static void onClientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
            tick();
    }
    *///?}

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        attackHeld = mc.options.keyAttack.isDown();
        while (KEY.consumeClick()) {
            LocalPlayer player = mc.player;
            if (player == null || mc.level == null || mc.screen != null || player.isSpectator())
                continue;
            Runnable work = aimed(mc, player, false);
            if (work == null)
                continue;
            player.swing(InteractionHand.MAIN_HAND);
            work.run();
        }
    }

    private static boolean aimsAtConsole(Minecraft mc) {
        return mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof PanelBlock;
    }

    /** With these in hand a left click is the tool's, or meant to break the console. */
    public static boolean leavesClickToBlock(ItemStack held) {
        if (held.isEmpty())
            return false;
        return held.is(ItemTags.PICKAXES) || held.is(ItemTags.AXES)
                || TOOLS.contains(BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
    }

    /**
     * What clicking the part under the crosshair sends, or null if there is
     * none that takes clicks. {@code stepsBack}: a knob or slider goes down.
     */
    @Nullable
    private static Runnable aimed(Minecraft mc, LocalPlayer player, boolean stepsBack) {
        // a part on a contraption is in front of whatever block of the world is behind it
        ContraptionConsoles.Aim moving = ContraptionConsoles.aim();
        if (moving != null) {
            ConsolePicker.Pick pick = moving.pick();
            if (!pick.element().takesClicks())
                return null;
            boolean reverse = stepsBack && pick.element().stepsBackOnLeftClick();
            return () -> CCNetwork.sendToServer(new ContraptionClickPayload(moving.entity().getId(), moving.localPos(),
                    pick.element().id(), pick.zone(), pick.localX(), pick.localY(), reverse));
        }
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        // a shut cabinet has nothing to work: the click is the block's
        if (!(state.getBlock() instanceof PanelBlock) || PanelBlock.doorsClosed(state))
            return null;
        Optional<ConsolePicker.Pick> part = PanelBlock.pick(state, mc.level, pos, player, hit);
        if (part.isEmpty() || !part.get().element().takesClicks())
            return null;
        ConsolePicker.Pick pick = part.get();
        CompoundTag op = new CompoundTag();
        op.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_CLICK);
        op.putUUID("Id", pick.element().id());
        op.putInt("Zone", pick.zone());
        op.putFloat("X", pick.localX());
        op.putFloat("Y", pick.localY());
        op.putBoolean("Reverse", stepsBack && pick.element().stepsBackOnLeftClick());
        return () -> CCNetwork.sendEditToServer(pos, op);
    }
}
