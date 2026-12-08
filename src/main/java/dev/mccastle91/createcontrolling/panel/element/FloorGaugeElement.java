package dev.mccastle91.createcontrolling.panel.element;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The half-dial over an old lift's door: a needle that sweeps from the
 * shaft's lowest floor to its highest as the cabin travels, with a mark at
 * each floor's height and its short name beside it. It needs no frequency.
 * On a console that rides an elevator, what carries the console writes the
 * cabin's place and the floors (see compat/create/contraption). On a placed
 * console it is a readout with a line: when a Display Link reading an
 * Elevator Contact writes that line, the console follows that shaft (see
 * compat/create/ElevatorFloors). With neither, the dial is bare and the
 * needle rests at the bottom.
 */
public class FloorGaugeElement extends ReadoutElement {

    /** The needle's steps from the lowest floor to the highest: one per degree of its sweep. */
    public static final int POSITIONS = 160;
    /** Half the needle's sweep, degrees either side of straight up. */
    public static final float HALF_SWEEP = 80f;
    /** As many floors as the dial marks; a taller shaft's are thinned out evenly. */
    public static final int MAX_MARKS = 24;

    private static final char FIELD = '\u001F', ENTRY = '\u001E';

    /** A floor on the dial: its short name and where the needle points when the cabin is there. */
    public record Mark(String name, int position) {
    }

    /** Runtime only: never saved, sent to clients beside the parts' strengths. */
    private int position;
    private String encoded = "";
    private List<Mark> marks = List.of();

    public FloorGaugeElement(PanelElementType<? extends FloorGaugeElement> type) {
        super(type, 1, 1);
    }

    // one size: the line is all a gauge has of a readout

    @Override
    public int minSize() {
        return 1;
    }

    @Override
    public int maxSize() {
        return 1;
    }

    @Override
    public float widthFor(int size) {
        return type().width();
    }

    /** A floor's short name is all a source need lay out for it. */
    @Override
    public int columns() {
        return 3;
    }

    /** Where the needle points for a height between the lowest floor's and the highest's. */
    public static int positionFor(double y, int lowest, int highest) {
        if (highest <= lowest)
            return 0;
        return Mth.clamp((int) Math.round((y - lowest) / (highest - lowest) * POSITIONS), 0, POSITIONS);
    }

    /** Needle angle for a position, degrees clockwise from straight up. */
    public static float angleFor(int position) {
        return -HALF_SWEEP + Mth.clamp(position, 0, POSITIONS) * 2 * HALF_SWEEP / POSITIONS;
    }

    /**
     * Shows the cabin at {@code position} in a shaft with these floors, lowest
     * first; no floors for a console that isn't on an elevator. True if
     * anything changed (the caller syncs).
     */
    public boolean show(int position, List<Mark> floors) {
        int clamped = Mth.clamp(position, 0, POSITIONS);
        String text = encode(floors);
        if (clamped == this.position && text.equals(encoded))
            return false;
        this.position = clamped;
        applyDisplayText(text);
        return true;
    }

    public int position() {
        return position;
    }

    /** The floors on the dial, lowest first. */
    public List<Mark> marks() {
        return marks;
    }

    private static String encode(List<Mark> floors) {
        StringBuilder out = new StringBuilder();
        // a shaft with more floors than the dial has room for keeps its first and last and thins the rest
        int count = Math.min(floors.size(), MAX_MARKS);
        for (int i = 0; i < count; i++) {
            Mark mark = floors.get(count == 1 ? 0 : Math.round(i * (floors.size() - 1) / (float) (count - 1)));
            if (out.length() > 0)
                out.append(ENTRY);
            out.append(mark.name().replace(FIELD, ' ').replace(ENTRY, ' ')).append(FIELD).append(mark.position());
        }
        return out.toString();
    }

    private static List<Mark> decode(String text) {
        List<Mark> marks = new ArrayList<>();
        if (text.isEmpty())
            return marks;
        for (String entry : text.split(String.valueOf(ENTRY))) {
            int cut = entry.lastIndexOf(FIELD);
            if (cut < 0 || marks.size() >= MAX_MARKS)
                continue;
            try {
                marks.add(new Mark(entry.substring(0, cut),
                        Mth.clamp(Integer.parseInt(entry.substring(cut + 1)), 0, POSITIONS)));
            } catch (NumberFormatException e) {
                // a mark that can't be read is left off the dial
            }
        }
        return marks;
    }

    @Override
    public int displayStrength() {
        return position;
    }

    @Override
    public void applyDisplayStrength(int strength) {
        position = Mth.clamp(strength, 0, POSITIONS);
    }

    @Override
    public String displayText() {
        return encoded;
    }

    @Override
    public void applyDisplayText(String text) {
        String safe = text == null ? "" : text;
        if (safe.equals(encoded))
            return;
        encoded = safe;
        marks = List.copyOf(decode(safe));
    }

    @Override
    public void describe(Map<String, Object> out) {
        out.put("position", position / (double) POSITIONS);
    }
}
