package dev.mccastle91.createcontrolling.panel;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What a console item carries from the console it was (see
 * {@link PanelBlockEntity#writeToItem}), read straight from its saved data:
 * the item's tooltip, its icon mark and a half corner's placement go by it.
 *
 * <p>A console is <b>blank</b> when it carries no parts, no paint, its block's
 * standard casing (andesite; a copycat's own on a copycat), the standard plate
 * and no copied block. Its shape and name don't count.
 *
 * @param parts how many parts its layout holds
 * @param painted whether paint is on either side of its face
 * @param casing its casing ({@link ConsoleCasing#DEFAULT} when none is saved)
 * @param plate the plate's dye, or null for the standard plate (gray is the standard plate)
 * @param copiedBlock whether a copycat's block is on it
 * @param corner the corner its layout was drawn for, or null
 */
public record ConsoleItemContents(int parts, boolean painted, ConsoleCasing casing, @Nullable DyeColor plate,
                                  boolean copiedBlock, @Nullable CornerKey corner) {

    /** What a freshly crafted console carries. */
    public static final ConsoleItemContents NOTHING = new ConsoleItemContents(0, false, ConsoleCasing.DEFAULT, null, false, null);

    /**
     * What {@code stack} carries. Only the counts and keys are read, not the
     * parts themselves, so {@code registries} may be null (it is the
     * signature callers with a level have).
     */
    public static ConsoleItemContents of(ItemStack stack, @Nullable HolderLookup.Provider registries) {
        CompoundTag data = PanelBlockEntity.readFromItem(stack);
        return data == null ? NOTHING : of(data);
    }

    /** What a console's item data (its block entity data) carries. */
    public static ConsoleItemContents of(CompoundTag data) {
        int parts = 0;
        boolean painted = false;
        CornerKey corner = null;
        if (data.contains(PanelBlockEntity.TAG_LAYOUT, Tag.TAG_COMPOUND)) {
            CompoundTag layout = data.getCompound(PanelBlockEntity.TAG_LAYOUT);
            // a layout older than the present format is dropped on load (see PanelLayout.load)
            if (layout.getInt(PanelLayout.TAG_VERSION) >= PanelLayout.FORMAT_VERSION) {
                parts = layout.getList(PanelLayout.TAG_ELEMENTS, Tag.TAG_COMPOUND).size();
                corner = PanelLayout.loadCorner(layout);
                FacePaint paint = new FacePaint();
                paint.load(layout);
                painted = !paint.isEmpty();
                if (!painted && corner != null) {
                    paint.load(layout, PanelLayout.TAG_PAINT_SIDE_1);
                    painted = !paint.isEmpty();
                }
            }
        }
        ConsoleCasing casing = data.contains(PanelBlockEntity.TAG_CASING)
                ? ConsoleCasing.byId(data.getString(PanelBlockEntity.TAG_CASING)) : ConsoleCasing.DEFAULT;
        DyeColor plate = data.contains(PanelBlockEntity.TAG_PLATE)
                ? DyeColor.byName(data.getString(PanelBlockEntity.TAG_PLATE), null) : null;
        if (plate == DyeColor.GRAY)
            plate = null;
        boolean copiedBlock = data.contains(PanelBlockEntity.TAG_MATERIAL, Tag.TAG_COMPOUND);
        return new ConsoleItemContents(parts, painted, casing, plate, copiedBlock, corner);
    }

    /**
     * Whether a corner item has to go on a ceiling (true), a floor (false), or
     * either (null): one with parts or paint keeps to the face its layout was
     * drawn on, since a ceiling corner's plan is the floor's turned round (see
     * {@link CornerKey}); a blank one, or any other console, goes by the click.
     */
    @Nullable
    public Boolean rememberedCeiling() {
        if ((parts == 0 && !painted) || corner == null)
            return null;
        return corner.ceiling();
    }

    /** Whether the casing is the block's own: andesite, or the copycat casing a copycat always wears. */
    public boolean standardCasing() {
        return casing == ConsoleCasing.DEFAULT || casing == ConsoleCasing.COPYCAT;
    }

    /** No parts, no paint, the standard casing and plate, no copied block (shape and name don't count). */
    public boolean blank() {
        return parts == 0 && !painted && standardCasing() && plate == null && !copiedBlock;
    }

    /**
     * The size a half corner item keeps wherever it is placed: the one its
     * layout was drawn at, when it has parts or paint (so they always fit);
     * null when it goes by the aim. Clearing parts and paint frees it.
     */
    @Nullable
    public CornerSize rememberedSize() {
        if ((parts == 0 && !painted) || corner == null || corner.size() == CornerSize.FULL)
            return null;
        return corner.size();
    }
}
