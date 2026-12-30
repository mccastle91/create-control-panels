package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

/**
 * What the designer's part list shows for a search, and where: the titles of
 * the {@link PaletteGroup groups} and their tiles in two columns. Positions
 * are pixels from the list's top left corner, before scrolling.
 */
final class PaletteList {

    static final int TILE_WIDTH = 54;
    static final int TILE_HEIGHT = 36;
    static final int TILE_PITCH = TILE_HEIGHT + 2;
    static final int TITLE_HEIGHT = 12;
    static final int GROUP_GAP = 4;
    /** Shorter words of a title ("et", "of") say nothing about the group. */
    private static final int SHORTEST_WORD = 3;

    record Title(PaletteGroup group, int y) {}

    record Tile(PanelElementType<?> type, int x, int y) {}

    private final List<Title> titles = new ArrayList<>();
    private final List<Tile> tiles = new ArrayList<>();
    private int height;

    void fill(Collection<PanelElementType<?>> types, String query, UnaryOperator<String> translate) {
        String wanted = query.trim().toLowerCase(Locale.ROOT);
        fill(types, wanted, translate, false);
        // a title still being typed: only when nothing else matches, so "lever" doesn't bring the sliders along
        if (tiles.isEmpty() && wanted.length() >= SHORTEST_WORD)
            fill(types, wanted, translate, true);
    }

    private void fill(Collection<PanelElementType<?>> types, String wanted, UnaryOperator<String> translate, boolean unfinished) {
        titles.clear();
        tiles.clear();
        height = 0;
        int y = 0;
        for (PaletteGroup group : PaletteGroup.values()) {
            boolean whole = wanted.isEmpty() || names(group, wanted, translate, unfinished);
            List<PanelElementType<?>> shown = new ArrayList<>();
            for (PanelElementType<?> type : group == PaletteGroup.ADD_ONS ? types : group.parts())
                if (types.contains(type) && PaletteGroup.of(type) == group && (whole || matches(type, wanted, translate)))
                    shown.add(type);
            if (shown.isEmpty())
                continue;
            titles.add(new Title(group, y));
            y += TITLE_HEIGHT;
            for (int i = 0; i < shown.size(); i++)
                tiles.add(new Tile(shown.get(i), (i % 2) * (TILE_WIDTH + 2), y + (i / 2) * TILE_PITCH));
            y += (shown.size() + 1) / 2 * TILE_PITCH;
            height = y - TILE_PITCH + TILE_HEIGHT;
            y += GROUP_GAP;
        }
    }

    private static boolean matches(PanelElementType<?> type, String wanted, UnaryOperator<String> translate) {
        return translate.apply("gui.create_controlling.add." + type.langId()).toLowerCase(Locale.ROOT).contains(wanted)
                || translate.apply("gui.create_controlling.element." + type.langId()).toLowerCase(Locale.ROOT).contains(wanted);
    }

    /** Whether the search is the group's title or a whole word of it, or, if {@code unfinished}, the start of either. */
    private static boolean names(PaletteGroup group, String wanted, UnaryOperator<String> translate, boolean unfinished) {
        String title = translate.apply(group.titleKey()).toLowerCase(Locale.ROOT);
        if (title.equals(wanted) || unfinished && title.startsWith(wanted))
            return true;
        if (wanted.length() < SHORTEST_WORD)
            return false;
        for (String word : title.split("[^\\p{L}]+"))
            if (word.equals(wanted) || unfinished && word.startsWith(wanted))
                return true;
        return false;
    }

    List<Title> titles() {
        return titles;
    }

    List<Tile> tiles() {
        return tiles;
    }

    int height() {
        return height;
    }

    @Nullable
    PanelElementType<?> typeAt(double x, double y) {
        for (Tile tile : tiles)
            if (x >= tile.x() && x < tile.x() + TILE_WIDTH && y >= tile.y() && y < tile.y() + TILE_HEIGHT)
                return tile.type();
        return null;
    }
}
