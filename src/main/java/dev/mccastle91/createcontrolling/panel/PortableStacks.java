package dev.mccastle91.createcontrolling.panel;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Item stacks in a form every version of the game the mod runs on can read:
 * one of an item, by its id. 1.20.1 reads {@code Count} and 1.21 reads
 * {@code count}, and each ignores the other's. What else the stack carried
 * (a name, enchantments) is stored differently by each, so it is dropped.
 */
final class PortableStacks {

    private PortableStacks() {
    }

    /**
     * Rewrites every saved stack under {@code root} in the portable form, and
     * takes out those of items that don't exist here. Any compound with a
     * text {@code id} is taken for a stack, so add-on parts' stacks are
     * covered too. Its count is not asked for: 1.21 reads a stack without one,
     * and such a stack would keep whatever data a stranger's file gave it.
     * Returns how many were taken out.
     */
    static int normalize(CompoundTag root) {
        int removed = 0;
        for (String key : List.copyOf(root.getAllKeys())) {
            Tag child = root.get(key);
            if (child instanceof CompoundTag compound && isStack(compound)) {
                if (!rewrite(compound)) {
                    root.remove(key);
                    removed++;
                }
            } else {
                removed += descend(child);
            }
        }
        return removed;
    }

    private static int normalize(ListTag list) {
        int removed = 0;
        for (int i = list.size() - 1; i >= 0; i--) {
            Tag child = list.get(i);
            if (child instanceof CompoundTag compound && isStack(compound)) {
                if (!rewrite(compound)) {
                    list.remove(i);
                    removed++;
                }
            } else {
                removed += descend(child);
            }
        }
        return removed;
    }

    private static int descend(Tag child) {
        if (child instanceof CompoundTag compound)
            return normalize(compound);
        return child instanceof ListTag list ? normalize(list) : 0;
    }

    private static boolean isStack(CompoundTag tag) {
        return tag.contains("id", Tag.TAG_STRING);
    }

    /** False if there is no such item here. Air is in the registry, but no stack can be made of it. */
    private static boolean rewrite(CompoundTag stack) {
        ResourceLocation id = ResourceLocation.tryParse(stack.getString("id"));
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id) || BuiltInRegistries.ITEM.get(id) == Items.AIR)
            return false;
        for (String key : List.copyOf(stack.getAllKeys()))
            stack.remove(key);
        stack.putString("id", id.toString());
        stack.putByte("Count", (byte) 1);
        stack.putInt("count", 1);
        return true;
    }
}
