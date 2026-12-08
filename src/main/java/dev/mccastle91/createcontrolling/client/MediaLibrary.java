package dev.mccastle91.createcontrolling.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** The pictures and sounds this client's resource packs offer to picture and sound options. */
public final class MediaLibrary {

    private MediaLibrary() {
    }

    public static List<String> pictures(String folder) {
        List<String> ids = new ArrayList<>();
        if (folder.isEmpty())
            return ids;
        String root = "textures/" + folder;
        for (ResourceLocation file : Minecraft.getInstance().getResourceManager()
                .listResources(root, location -> location.getPath().endsWith(".png")).keySet()) {
            String path = file.getPath();
            ids.add(file.getNamespace() + ":" + path.substring("textures/".length(), path.length() - ".png".length()));
        }
        ids.sort(null);
        return ids;
    }

    public static List<String> sounds(String prefix) {
        List<String> ids = new ArrayList<>();
        if (prefix.isEmpty())
            return ids;
        for (ResourceLocation sound : Minecraft.getInstance().getSoundManager().getAvailableSounds())
            if (sound.getPath().startsWith(prefix))
                ids.add(sound.toString());
        ids.sort(null);
        return ids;
    }
}
