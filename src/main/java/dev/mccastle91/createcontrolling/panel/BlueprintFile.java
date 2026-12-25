package dev.mccastle91.createcontrolling.panel;

import dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement;
import dev.mccastle91.createcontrolling.panel.element.KeySwitchElement;
import dev.mccastle91.createcontrolling.panel.element.LabelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * A console design as a file, to take to another world or give to another
 * player: gzipped NBT holding {@link PanelLayout#save} under {@code Layout},
 * less what belongs to one world (the items paid, the parts' ids), with its
 * item stacks in a form both game versions read ({@link PortableStacks}).
 *
 * Files come from strangers, and a server gets them from its players, so
 * {@link #decode} takes nothing on trust: it bounds what it unpacks, and lets
 * a part in only if the designer would have let it be placed there.
 */
public final class BlueprintFile {

    /** Raised only when an older version of the mod could not make sense of a newer file. */
    public static final int FORMAT = 1;
    /** A file goes to the server in one packet, which 1.20.1 and 1.21.1 both cap at 32 KiB. */
    public static final int MAX_FILE_BYTES = 30_000;
    public static final long MAX_UNPACKED_BYTES = 2_097_152L;

    /** How many of a file's parts are tried, fitting or not: four times what a console can be set to hold. */
    private static final int MAX_PARTS_TRIED = 1024;

    private static final String TAG_FORMAT = "Format";
    private static final String TAG_LAYOUT = "Layout";

    public enum Reason { UNREADABLE, NEWER, TOO_LARGE }

    /** A file that can't be used, and why. */
    public static final class BadFile extends Exception {

        private final Reason reason;

        BadFile(Reason reason, @Nullable Throwable cause) {
            super("Console blueprint file refused: " + reason, cause);
            this.reason = reason;
        }

        public Reason reason() {
            return reason;
        }
    }

    /** A design read from a file, with how many of its parts and items could not be brought along. */
    public record Loaded(PanelLayout layout, int partsLeftOut, int itemsLeftOut) {
    }

    private BlueprintFile() {
    }

    public static byte[] encode(PanelLayout layout, HolderLookup.Provider registries) throws BadFile {
        CompoundTag saved = layout.save(registries);
        clean(saved);
        CompoundTag root = new CompoundTag();
        root.putInt(TAG_FORMAT, FORMAT);
        root.put(TAG_LAYOUT, saved);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            NbtIo.write(root, out);
        } catch (IOException e) {
            throw new BadFile(Reason.UNREADABLE, e);
        }
        byte[] file = bytes.toByteArray();
        checkSize(file);
        return file;
    }

    public static void checkSize(byte[] file) throws BadFile {
        if (file.length > MAX_FILE_BYTES)
            throw new BadFile(Reason.TOO_LARGE, null);
    }

    /** How many parts the file lists, whether or not they exist here. */
    public static int partCount(byte[] file) throws BadFile {
        return elements(unpack(file)).size();
    }

    public static Loaded decode(byte[] file, HolderLookup.Provider registries) throws BadFile {
        CompoundTag saved = unpack(file);
        int itemsLeftOut = clean(saved);
        ListTag parts = elements(saved);

        // the face first, without parts; then each part as if it were being placed
        saved.put(PanelLayout.TAG_ELEMENTS, new ListTag());
        PanelLayout layout = PanelLayout.load(saved, registries);
        // a corner's parts are held to its crease as the designer draws it (see PanelBlueprintItem.design)
        CornerKey corner = layout.corner();
        if (corner != null)
            layout.setCorner(corner, CornerGeometry.drawn(corner));
        int partsLeftOut = 0;
        for (int i = 0; i < parts.size(); i++) {
            PanelElement element = i < MAX_PARTS_TRIED && layout.elementCount() < PanelLayout.maxElements()
                    ? loadPart(parts.getCompound(i), registries) : null;
            if (element == null || !layout.isAreaFree(element.side(), element.x(), element.y(), element.width(),
                    element.depth(), element.reach(), element.id(), element instanceof LabelElement)) {
                partsLeftOut++;
                continue;
            }
            // as when a console is copied: the design gives nobody a key to the original
            if (element instanceof KeySwitchElement keyed)
                keyed.renew();
            if (element instanceof ActorSwitchElement actors && !ActorSwitchElement.acceptsFilter(actors.filter())) {
                actors.setFilter(ItemStack.EMPTY);
                itemsLeftOut++;
            }
            layout.addElement(element);
        }
        return new Loaded(layout, partsLeftOut, itemsLeftOut);
    }

    /** The part as {@link PanelLayout#load} reads it (older saves' parts included), or null if it can't be had here. */
    @Nullable
    private static PanelElement loadPart(CompoundTag tag, HolderLookup.Provider registries) {
        // asked first: the layout logs each type it doesn't know, and a file may list thousands
        if (PanelElementType.byId(tag.getString(PanelElement.TAG_TYPE)) == null)
            return null;
        ListTag alone = new ListTag();
        alone.add(tag);
        CompoundTag holder = new CompoundTag();
        holder.putInt(PanelLayout.TAG_VERSION, PanelLayout.FORMAT_VERSION);
        holder.put(PanelLayout.TAG_ELEMENTS, alone);
        try {
            PanelLayout loaded = PanelLayout.load(holder, registries);
            return loaded.isEmpty() ? null : loaded.elements().get(0);
        } catch (RuntimeException e) {
            return null; // an add-on's part that can't read what the file says
        }
    }

    /** Takes out what belongs to one world and makes the stacks portable; returns how many stacks' items don't exist here. */
    private static int clean(CompoundTag layout) {
        ListTag parts = elements(layout);
        for (int i = 0; i < parts.size(); i++) {
            parts.getCompound(i).remove(PanelElement.TAG_PAID);
            parts.getCompound(i).remove(PanelElement.TAG_ID);
        }
        return PortableStacks.normalize(layout);
    }

    private static ListTag elements(CompoundTag layout) {
        return layout.getList(PanelLayout.TAG_ELEMENTS, Tag.TAG_COMPOUND);
    }

    /** The file's layout tag. */
    private static CompoundTag unpack(byte[] file) throws BadFile {
        checkSize(file);
        CompoundTag root;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(new ByteArrayInputStream(file))))) {
            root = NbtIo.read(in, McCompat.nbtAccounter(MAX_UNPACKED_BYTES));
        } catch (IOException | RuntimeException e) {
            throw new BadFile(Reason.UNREADABLE, e);
        }
        int format = root.getInt(TAG_FORMAT);
        if (format > FORMAT)
            throw new BadFile(Reason.NEWER, null);
        if (format < 1 || !root.contains(TAG_LAYOUT, Tag.TAG_COMPOUND))
            throw new BadFile(Reason.UNREADABLE, null);
        return root.getCompound(TAG_LAYOUT);
    }
}
