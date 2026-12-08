package dev.mccastle91.createcontrolling.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;

/** Ids for picture and sound options: checked for their form only, as a server has no resource packs. */
public final class PackMedia {

    /** The longest id taken. */
    public static final int MAX_LENGTH = 128;

    private PackMedia() {
    }

    /** {@code id} if it parses as a resource id, written as one; otherwise {@code fallback}. */
    public static String clean(String id, String fallback) {
        ResourceLocation location = id == null || id.isEmpty() || id.length() > MAX_LENGTH ? null
                : ResourceLocation.tryParse(id);
        return location == null ? fallback : location.toString();
    }

    /**
     * What the designer calls a picture or sound: the lang key
     * {@code gui.create_controlling.media.<namespace>.<path with dots>}, else
     * the last word of the path.
     */
    public static Component displayName(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null)
            return Component.literal(id);
        String path = location.getPath();
        String key = "gui.create_controlling.media." + location.getNamespace() + "." + path.replace('/', '.');
        String last = path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('.')) + 1).replace('_', ' ');
        String fallback = last.isEmpty() ? path : last.substring(0, 1).toUpperCase(Locale.ROOT) + last.substring(1);
        return Component.translatableWithFallback(key, fallback);
    }

    /** The id after (or before) {@code current} in {@code ids}, going round; the first if it isn't there. */
    public static String step(List<String> ids, String current, boolean up) {
        int at = ids.indexOf(current);
        if (at < 0)
            return ids.get(0);
        return ids.get(Math.floorMod(at + (up ? 1 : -1), ids.size()));
    }
}
