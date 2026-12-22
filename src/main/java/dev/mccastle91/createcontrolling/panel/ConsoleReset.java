package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Takes a console back to blank, ready to go into a recipe: every part comes
 * off, the paint goes, the plate is the standard one again, a copycat's
 * block comes off and any other casing goes back to andesite (see
 * {@link ConsoleItemContents#blank}). The console's shape and name stay, as
 * they don't count for blank either.
 * <p>
 * What comes back is exactly what was paid: the items each part remembers
 * (none for a part mounted in creative or while components were free), the
 * copied block, and the casing taken off. The dye on the plate is spent, as
 * a dye always is. Putting the andesite casing back takes one from the
 * player, as dressing a console with any casing does; a creative player
 * pays nothing for it and, as with a casing click, gets nothing back.
 */
public final class ConsoleReset {

    /** The casing a reset puts back, as a cost line. */
    public static final ComponentCosts.Cost ANDESITE_CASING = new ComponentCosts.Cost("create:andesite_casing", 1);

    private ConsoleReset() {
    }

    /** Whether the console is blank already, so a reset would do nothing. */
    public static boolean blank(PanelBlockEntity panel) {
        return panel.getLayout().isBlank() && !needsCasing(panel) && panel.plateColor() == null && panel.material() == null;
    }

    /** Whether the console wears a casing a reset must replace with andesite. */
    public static boolean needsCasing(PanelBlockEntity panel) {
        ConsoleCasing casing = panel.casing();
        return casing != ConsoleCasing.DEFAULT && casing != ConsoleCasing.COPYCAT;
    }

    /** Everything a reset gives back to a player who paid for it (copies). */
    public static List<ItemStack> returns(PanelBlockEntity panel) {
        List<ItemStack> items = new ArrayList<>();
        for (PanelElement element : panel.getLayout().elements())
            for (ItemStack stack : element.paid())
                items.add(stack.copy());
        if (!panel.materialItem().isEmpty())
            items.add(panel.materialItem().copy());
        if (needsCasing(panel))
            panel.casing().item().ifPresent(item -> items.add(new ItemStack(item)));
        return items;
    }

    /**
     * Whether {@code items} all fit in {@code inventory} (the player's main
     * inventory and hotbar, copied, not changed), stacking onto what is there
     * first, as the game's own give-back does. {@code spent} is taken out
     * first: the casing the reset takes frees its room.
     */
    public static boolean fits(List<ItemStack> inventory, List<ItemStack> items, ComponentCosts.Cost spent) {
        List<ItemStack> slots = new ArrayList<>();
        for (ItemStack stack : inventory)
            slots.add(stack.copy());
        if (spent != null) {
            int remaining = spent.count();
            for (ItemStack stack : slots) {
                if (remaining == 0)
                    break;
                if (!spent.matches(stack))
                    continue;
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
        for (ItemStack item : items) {
            int left = item.getCount();
            for (ItemStack slot : slots) {
                if (left == 0)
                    break;
                if (slot.isEmpty() || !dev.mccastle91.createcontrolling.util.McCompat.sameItemSameData(slot, item))
                    continue;
                int room = Math.min(slot.getMaxStackSize(), 64) - slot.getCount();
                int put = Math.min(room, left);
                if (put > 0) {
                    slot.grow(put);
                    left -= put;
                }
            }
            for (int i = 0; i < slots.size() && left > 0; i++) {
                if (!slots.get(i).isEmpty())
                    continue;
                int put = Math.min(item.getMaxStackSize(), left);
                slots.set(i, item.copyWithCount(put));
                left -= put;
            }
            if (left > 0)
                return false;
        }
        return true;
    }

    /** How a reset ended. */
    public enum Result {
        /** Done: the console is blank and the items are given back. */
        DONE,
        /** Nothing to do: the console was blank already. */
        ALREADY_BLANK,
        /** Refused: the casing must go back to andesite and the player has no Andesite Casing. */
        NEEDS_CASING
    }

    /**
     * Resets the console, charging {@code payer} for the andesite casing and
     * giving it everything back; what doesn't fit is dropped at the player's
     * feet (the game's give-back does that). Nothing changes unless it is DONE.
     */
    public static Result reset(PanelBlockEntity panel, CostPayer payer) {
        if (blank(panel))
            return Result.ALREADY_BLANK;
        List<ItemStack> back = new ArrayList<>();
        if (needsCasing(panel)) {
            if (payer.tryPay(List.of(ANDESITE_CASING)) == null)
                return Result.NEEDS_CASING;
            panel.casing().item().ifPresent(item -> back.add(new ItemStack(item)));
            panel.setCasing(ConsoleCasing.DEFAULT);
        }
        PanelLayout layout = panel.getLayout();
        for (PanelElement element : List.copyOf(layout.elements()))
            layout.removeElement(element.id()).ifPresent(removed -> back.addAll(removed.paid()));
        for (int side = 0; side < layout.sides(); side++)
            layout.paint(side).clear();
        panel.markLayoutChanged();
        panel.setPlateColor(null);
        if (panel.material() != null) {
            ItemStack block = panel.clearMaterial();
            if (!block.isEmpty())
                back.add(block);
        }
        payer.refund(back);
        return Result.DONE;
    }
}
