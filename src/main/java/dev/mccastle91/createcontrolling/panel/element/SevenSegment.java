package dev.mccastle91.createcontrolling.panel.element;

import java.util.ArrayList;
import java.util.List;

/**
 * What a seven-segment digit can show, and how text is laid out on a row of
 * them. A cell is a set of segments: A the top bar, then clockwise B, C, D
 * (the bottom bar), E, F, and G the middle bar; POINT is the decimal point
 * at the digit's foot, which costs no cell of its own.
 */
public final class SevenSegment {

    public static final int A = 1, B = 2, C = 4, D = 8, E = 16, F = 32, G = 64, POINT = 128;

    /** One digit's cell and the bezel round the window, px: whole and half pixels, to sit on the face's grid. */
    public static final float DIGIT = 2f;
    public static final float BEZEL = 0.5f;

    private static final int[] DIGITS = { 63, 6, 91, 79, 102, 109, 125, 7, 127, 111 };
    /** A to Z as best seven segments can: some are lower case, a few (K, M, V, W, X) only a likeness. */
    private static final int[] LETTERS = { 119, 124, 57, 94, 121, 113, 61, 118, 48, 30, 117, 56, 55, 84, 63, 115, 103,
            80, 109, 120, 62, 62, 126, 118, 110, 91 };

    private SevenSegment() {
    }

    /** The footprint width of a row of {@code digits} digits, px. */
    public static float rowWidth(int digits) {
        return digits * DIGIT + 2 * BEZEL;
    }

    /** The segments that show a character; none for one seven segments can't draw. */
    public static int mask(char c) {
        if (c >= '0' && c <= '9')
            return DIGITS[c - '0'];
        char upper = Character.toUpperCase(c);
        if (upper >= 'A' && upper <= 'Z')
            return LETTERS[upper - 'A'];
        return switch (c) {
            case '-' -> G;
            case '_' -> D;
            case '=' -> D | G;
            case '°' -> A | B | F | G;
            default -> 0;
        };
    }

    /** The cells text takes, a point joining the digit before it. */
    private static List<Integer> layOut(String text) {
        List<Integer> cells = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int last = cells.size() - 1;
            if (c == '.' || c == ',') {
                if (last >= 0 && cells.get(last) != 0 && (cells.get(last) & POINT) == 0)
                    cells.set(last, cells.get(last) | POINT);
                else
                    cells.add(POINT);
            } else {
                cells.add(mask(c));
            }
        }
        return cells;
    }

    /**
     * Text as exactly {@code digits} cells, right-aligned. Numbers are fitted
     * as a row of nixie tubes fits them (decimals round away, then the unit
     * goes, and a number still too long shows dashes), except that a decimal
     * point takes no cell.
     */
    public static int[] cells(String text, int digits) {
        // one character more may fit when it holds a point
        List<Integer> laid = layOut(NixieStripElement.fit(text, digits + 1).trim());
        if (laid.size() > digits)
            laid = layOut(NixieStripElement.fit(text, digits).trim());
        int[] cells = new int[digits];
        int shown = Math.min(digits, laid.size());
        for (int i = 0; i < shown; i++)
            cells[digits - shown + i] = laid.get(i);
        return cells;
    }
}
