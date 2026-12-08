package dev.mccastle91.createcontrolling.panel.element;

import dev.mccastle91.createcontrolling.api.PartOption;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

import java.util.List;

/**
 * Knife switch: a toggle switch as two blades on a hinge. It can be mounted
 * either way up: with its handle at the top of the face (the far edge) and
 * the hinge below, as it starts out, or turned round with the handle at the
 * bottom. That changes only how it looks.
 */
public class KnifeSwitchElement extends SwitchElement {

    public static final DyeColor DEFAULT_COLOR = DyeColor.BLACK;
    public static final String TAG_HANDLE_DOWN = "HandleDown";
    public static final String OPTION_HANDLE_DOWN = "handle_down";

    private boolean handleDown;

    public KnifeSwitchElement(PanelElementType<? extends KnifeSwitchElement> type) {
        super(type, DEFAULT_COLOR);
    }

    /** Whether the handle is at the bottom of the face (the near edge), the hinge at the top. */
    public boolean handleDown() {
        return handleDown;
    }

    public void setHandleDown(boolean handleDown) {
        this.handleDown = handleDown;
    }

    @Override
    public List<PartOption> options() {
        return List.of(PartOption.toggle(OPTION_HANDLE_DOWN, Component.translatable(handleDown
                ? "gui.create_controlling.knife_handle.down" : "gui.create_controlling.knife_handle.up"), handleDown));
    }

    @Override
    public boolean setOption(String key, int value) {
        if (!OPTION_HANDLE_DOWN.equals(key))
            return super.setOption(key, value);
        handleDown = value != 0;
        return true;
    }

    @Override
    protected void saveOptions(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveOptions(tag, registries);
        if (handleDown)
            tag.putBoolean(TAG_HANDLE_DOWN, true);
    }

    @Override
    protected void loadOptions(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadOptions(tag, registries);
        handleDown = tag.getBoolean(TAG_HANDLE_DOWN);
    }
}
