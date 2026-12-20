package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import dev.mccastle91.createcontrolling.panel.element.PartSound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;

import java.util.UUID;

/**
 * One hold-and-drag on a knob, slider or analog lever: the value, the mouse
 * travel towards the next step, and the tap that steps up one. Both ways of
 * dragging share it: {@link AnalogDragScreen} (the dial window, and every drag
 * on Forge) and {@link HeldDrag} (NeoForge, no screen at all, so blocks that
 * let go of the player whenever a screen opens, such as Simulated's Linked
 * Typewriter, stay in use).
 *
 * Dragging right (up, for a vertical slider or a lever) raises the value, in
 * steps: the mouse has to travel a set distance for each of the 16 values,
 * and each one clicks, like the detents of a real rotary switch.
 */
final class AnalogDragger {

    /** Held no longer than this, without the value moving, is a tap: one step up. */
    static final int TAP_TICKS = 5;
    /** The first frames' mouse movement can be the cursor being captured, not the hand. */
    private static final int SETTLE_FRAMES = 2;

    private final AnalogDragScreen.Target target;
    private final UUID elementId;
    private final boolean vertical;

    private int value;
    /** The control's own limits (see AnalogElement): the drag stops where the control does. */
    private int min;
    private int max = AnalogElement.MAX_VALUE;
    /** Mouse travel towards the next step, in window pixels. */
    private double travel;
    private double lastX = Double.NaN;
    private double lastY = Double.NaN;
    private int frames;
    private int ticks;
    private boolean changed;

    AnalogDragger(AnalogDragScreen.Target target, AnalogElement element) {
        this.target = target;
        this.elementId = element.id();
        this.vertical = element.dragsVertically();
        this.value = element.value();
        this.min = element.min();
        this.max = element.max();
    }

    AnalogDragScreen.Target target() {
        return target;
    }

    /** The part as the client has it now, its limits read afresh; null once it is gone. */
    AnalogElement element() {
        PanelBlockEntity panel = target.console();
        if (panel == null)
            return null;
        if (!(panel.getLayout().elementById(elementId).orElse(null) instanceof AnalogElement analog))
            return null;
        min = analog.min();
        max = analog.max();
        return analog;
    }

    int value() {
        return value;
    }

    boolean changed() {
        return changed;
    }

    int ticks() {
        return ticks;
    }

    /**
     * A client tick with the use key {@code useHeld} or not. Returns whether the
     * drag is over: the part is gone, or the key was let go (a short hold that
     * moved nothing is a tap, which steps up one, as a click always has).
     */
    boolean tick(boolean useHeld) {
        ticks++;
        if (element() == null)
            return true;
        if (!useHeld) {
            if (!changed && ticks <= TAP_TICKS)
                setValue(value + 1);
            return true;
        }
        return false;
    }

    /** The mouse at ({@code x}, {@code y}) in window pixels, once a frame. */
    void trackMouse(double x, double y) {
        if (frames++ >= SETTLE_FRAMES && !Double.isNaN(lastX))
            travel += vertical ? lastY - y : x - lastX;
        lastX = x;
        lastY = y;

        double step = stepDistance();
        while (travel >= step && value < max) {
            travel -= step;
            setValue(value + 1);
        }
        while (travel <= -step && value > min) {
            travel += step;
            setValue(value - 1);
        }
        // pushing on past either end doesn't bank travel to be undone later
        if (value == max)
            travel = Math.min(travel, 0);
        if (value == min)
            travel = Math.max(travel, 0);
    }

    /** The wheel works too while held: one step a notch. */
    void scroll(double delta) {
        int step = (int) Math.signum(delta);
        if (step != 0)
            setValue(value + step);
    }

    /**
     * Window pixels of travel per step: a steady hand-width for the whole
     * range at any resolution, with steps wide enough to stop on.
     */
    private static double stepDistance() {
        return Math.max(10, Minecraft.getInstance().getWindow().getScreenHeight() / 64.0);
    }

    private void setValue(int requested) {
        int clamped = Mth.clamp(requested, min, max);
        if (clamped == value)
            return;
        value = clamped;
        changed = true;
        target.send(elementId, value);
        // a soft click per step, rising a little with the value; heard here at once,
        // while the console plays the same click to everyone else nearby
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(PartSound.Kind.DETENT.event(), PartSound.detentPitch(value), PartSound.detentVolume()));
    }
}
