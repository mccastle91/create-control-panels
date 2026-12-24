package dev.mccastle91.createcontrolling.api;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * One setting of a component that the Console Designer shows when the
 * component is selected, without the designer knowing the component. A
 * component lists its options from {@code PanelElement.options()} and takes
 * the new value in {@code PanelElement.setOption(key, value)}, on the server.
 *
 * A toggle is one button that reads {@code label} and is green while on; a
 * stepper is {@code label} between a - and a + button. In both, the label is
 * the whole text shown, so it carries the value where that helps
 * ("Delay: 5 t").
 * A text is a box with an Apply button (two rows); a picture or sound steps
 * through what the client's packs offer. These three arrive in
 * {@code setTextOption(key, value)}.
 * A choice opens a list of {@code choices}; its value is an index into them.
 *
 * @param key   what {@code setOption} is called with; unique within the component
 * @param value the current value; a toggle's is 0 or 1
 * @param min   lowest value a stepper sends
 * @param max   highest value a stepper sends; a text's longest length
 * @param step  how far one click of - or + moves a stepper
 * @param text   a text's, picture's or sound's current value
 * @param source a picture's texture folder or a sound's event prefix
 * @param choices what a choice's list shows, in order
 */
public record PartOption(String key, Kind kind, Component label, int value, int min, int max, int step,
                         String text, String source, boolean allowsNone, List<Component> choices) {

    public enum Kind { TOGGLE, STEPPER, TEXT, PICTURE, SOUND, CHOICE }

    public PartOption {
        choices = List.copyOf(choices);
    }

    public PartOption(String key, Kind kind, Component label, int value, int min, int max, int step,
                      String text, String source, boolean allowsNone) {
        this(key, kind, label, value, min, max, step, text, source, allowsNone, List.of());
    }

    public PartOption(String key, Kind kind, Component label, int value, int min, int max, int step) {
        this(key, kind, label, value, min, max, step, "", "", false);
    }

    public static PartOption toggle(String key, Component label, boolean on) {
        return new PartOption(key, Kind.TOGGLE, label, on ? 1 : 0, 0, 1, 1);
    }

    public static PartOption stepper(String key, Component label, int value, int min, int max, int step) {
        return new PartOption(key, Kind.STEPPER, label, value, min, max, Math.max(1, step));
    }

    /** A dropdown. {@code current} is the index of the picked choice, and so is what {@code setOption} gets. (API 4) */
    public static PartOption choice(String key, Component label, List<Component> choices, int current) {
        return new PartOption(key, Kind.CHOICE, label, current, 0, choices.size() - 1, 1, "", "", false, choices);
    }

    public static PartOption text(String key, Component label, String current, int maxLength) {
        return new PartOption(key, Kind.TEXT, label, 0, 0, Math.max(1, maxLength), 1,
                current == null ? "" : current, "", true);
    }

    public static PartOption picture(String key, Component label, String currentId, String folder, boolean allowsNone) {
        return new PartOption(key, Kind.PICTURE, label, 0, 0, 0, 1, currentId == null ? "" : currentId, folder,
                allowsNone);
    }

    public static PartOption sound(String key, Component label, String currentId, String prefix, boolean allowsNone) {
        return new PartOption(key, Kind.SOUND, label, 0, 0, 0, 1, currentId == null ? "" : currentId, prefix,
                allowsNone);
    }

    /** Whether the option's value arrives as text, in {@code setTextOption}. */
    public boolean takesText() {
        return kind == Kind.TEXT || kind == Kind.PICTURE || kind == Kind.SOUND;
    }

    /**
     * What the server passes on of a value a client sent for this option, or
     * null to refuse it. A text loses control and formatting characters and is
     * cut to {@code max}; a picture or sound id must parse as a resource id
     * (or be empty, where the option allows none), and is passed on written in
     * full, namespace and all. The server has no resource
     * packs, so it can't check that the picture or sound exists.
     */
    @org.jetbrains.annotations.Nullable
    public String accept(String value) {
        if (value == null)
            return null;
        if (kind == Kind.TEXT) {
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < value.length() && out.length() < max; i++) {
                char ch = value.charAt(i);
                if (ch >= ' ' && ch != 127 && ch != 167) // no control characters, no formatting codes
                    out.append(ch);
            }
            return out.toString();
        }
        if (kind != Kind.PICTURE && kind != Kind.SOUND)
            return null;
        if (value.isEmpty())
            return allowsNone ? "" : null;
        return PackMedia.clean(value, null);
    }

    /** How many of the designer's option rows it takes. */
    public int rows() {
        return kind == Kind.TEXT ? 2 : 1;
    }

    /** The value a click sends: a toggle flips; a stepper moves one step, staying within its range. */
    public int next(boolean up) {
        if (kind == Kind.TOGGLE)
            return value == 0 ? 1 : 0;
        return Math.max(min, Math.min(max, value + (up ? step : -step)));
    }
}
