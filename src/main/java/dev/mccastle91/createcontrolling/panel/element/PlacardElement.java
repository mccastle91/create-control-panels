package dev.mccastle91.createcontrolling.panel.element;

import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/**
 * A small framed plate showing one item, as Create's Placard shows the item
 * put on it: a picture to mark what a control is for. The item is a copy,
 * set in the designer like a frequency; none is used up. It sends and
 * receives nothing and takes no clicks.
 */
public class PlacardElement extends PanelElement {

    public static final String TAG_ITEM = "Item";
    /** The item is set like a frequency, in the slot an Actor Switch's filter uses. */
    public static final int ITEM_SLOT = ActorSwitchElement.FILTER_SLOT;

    private ItemStack item = ItemStack.EMPTY;

    public PlacardElement(PanelElementType<? extends PlacardElement> type) {
        super(type);
    }

    @Override
    public boolean isTransmitter() {
        return false;
    }

    @Override
    public boolean isReceiver() {
        return false;
    }

    /** The item shown; empty for a bare plate. */
    public ItemStack item() {
        return item;
    }

    public void setItem(ItemStack item) {
        this.item = item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
    }

    @Override
    public void describe(Map<String, Object> out) {
        if (!item.isEmpty())
            out.put("item", BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
    }

    @Override
    protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
        if (!item.isEmpty())
            tag.put(TAG_ITEM, McCompat.saveStack(item, registries));
    }

    @Override
    protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
        setItem(tag.contains(TAG_ITEM) ? McCompat.loadStack(tag.getCompound(TAG_ITEM), registries) : ItemStack.EMPTY);
    }
}
