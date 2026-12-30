package dev.mccastle91.createcontrolling.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mccastle91.createcontrolling.api.client.ComponentRenderer;
import dev.mccastle91.createcontrolling.api.client.ConsoleClientApi;
import dev.mccastle91.createcontrolling.api.client.PartRenderContext;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelFaceGeometry;
import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import dev.mccastle91.createcontrolling.panel.element.AnalogLeverElement;
import dev.mccastle91.createcontrolling.panel.element.BarMeterElement;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.ColorableElement;
import dev.mccastle91.createcontrolling.panel.element.CoveredSwitchElement;
import dev.mccastle91.createcontrolling.panel.element.DisplayBoardElement;
import dev.mccastle91.createcontrolling.panel.element.KnobElement;
import dev.mccastle91.createcontrolling.panel.element.LabelElement;
import dev.mccastle91.createcontrolling.panel.element.LampElement;
import dev.mccastle91.createcontrolling.panel.element.LatchingButtonElement;
import dev.mccastle91.createcontrolling.panel.element.NeedleMeterElement;
import dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement;
import dev.mccastle91.createcontrolling.panel.element.FloorButtonElement;
import dev.mccastle91.createcontrolling.panel.element.FloorReadoutElement;
import dev.mccastle91.createcontrolling.panel.element.NixieElement;
import dev.mccastle91.createcontrolling.panel.element.NixieStripElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.ReadoutElement;
import dev.mccastle91.createcontrolling.panel.element.SliderElement;
import dev.mccastle91.createcontrolling.panel.element.SwitchElement;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * Draws a console's components as small 3D parts — metal bezels (in the casing's own metal), industrial
 * iron bodies, dye-coloured caps — standing on the sloped face. Everything is
 * placed through the same {@link PanelFaceGeometry} the click ray uses, so
 * what you see is exactly what you hit.
 */
public class PanelBlockEntityRenderer<T extends PanelBlockEntity> implements BlockEntityRenderer<T> {


    /** Board text font line height, px, and how far long text may shrink to fit before it's cut off. */
    private static final float BOARD_LINE = 2.6f;
    private static final float BOARD_LINE_MIN = 1.6f;
    private static final float BOARD_MARGIN = 0.5f;

    /** Lever rod length (px) shared by the toggle and guarded switches; the tip adds {@link #LEVER_TIP}. */
    private static final float LEVER_LENGTH = 1.1f;
    private static final float LEVER_TIP = 0.8f;
    /**
     * Height of a decal over the surface it lies on, px: enough for the depth
     * buffer to keep them apart at range, too little to see.
     */
    private static final float LIFT = 0.05f;

    /** {@code brass} is the parts' metal trim: brass by default, but it follows the console's casing. */
    private TextureAtlasSprite component, brass, iron, boardFront;
    private int light;
    /** Ceiling consoles: parts hang, so standing text turns to read from below. */
    private boolean hanging;
    /** Wall consoles: the player faces the face, so nixie digits face out of it. */
    private boolean onWall;
    /** The console being drawn, for the parts that show its display lines. */
    private T shown;

    @Override
    @SuppressWarnings("unchecked")
    public void render(T panel, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        for (PanelBlockEntity console : panel.consoles())
            renderConsole((T) console, partialTick, poseStack, buffers, packedLight, packedOverlay);
    }

    /** Draws this console's paint and parts, and not those of the others in its block. */
    public void renderConsole(T panel, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        BlockState state = panel.getBlockState();
        if (!(state.getBlock() instanceof PanelBlock) || panel.getLayout().isBlank())
            return;
        // behind a cabinet's shut doors there is nothing to see, unless they are glazed
        if (PanelBlock.doorsClosed(state) && !panel.windowed())
            return;
        renderParts(panel, partialTick, poseStack, buffers, packedLight, element -> true, true);
    }

    /** Draws only the parts {@code include} lets through, without the paint; for the designer. */
    public void renderParts(T panel, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                            java.util.function.Predicate<PanelElement> include) {
        renderParts(panel, partialTick, poseStack, buffers, packedLight, include, false);
    }

    private void renderParts(T panel, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                             java.util.function.Predicate<PanelElement> include, boolean withPaint) {
        BlockState state = panel.getBlockState();
        if (!(state.getBlock() instanceof PanelBlock))
            return;
        component = ComponentPainter.sprite(ComponentPainter.COMPONENT);
        brass = ComponentPainter.sprite(panel.casing().trimTexture());
        iron = ComponentPainter.sprite(ComponentPainter.IRON);
        boardFront = ComponentPainter.sprite(ComponentPainter.BOARD_FRONT);
        light = packedLight;
        shown = panel;
        AttachFace attach = state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE);
        hanging = attach == AttachFace.CEILING;
        onWall = attach == AttachFace.WALL;

        Font font = Minecraft.getInstance().font;
        // a corner is two faces, one per side: each side's paint and parts are drawn in its own
        dev.mccastle91.createcontrolling.panel.CornerGeometry corner = PanelBlock.corner(state, panel.shape());
        int sides = corner != null ? dev.mccastle91.createcontrolling.panel.CornerGeometry.SIDES : 1;
        for (int side = 0; side < sides; side++) {
            PanelFaceGeometry face = PanelFaceGeometry.of(state, panel.shape(), side);
            ComponentPainter p = new ComponentPainter(face, poseStack.last().pose(), buffers);
            if (withPaint)
                paint(p, panel.getLayout(), side, dev.mccastle91.createcontrolling.panel.FacePaint.Edges.forSide(state, side),
                        corner != null ? corner.creaseLine(side) : null);
            parts(panel, p, font, side, partialTick, include);
        }
    }

    /** The parts on that side (every part, on a console that is not a corner) that {@code include} lets through, in that side's face. */
    private void parts(T panel, ComponentPainter p, Font font, int side, float partialTick,
                       java.util.function.Predicate<PanelElement> include) {
        PartRenderContext context = null;
        for (PanelElement element : panel.getLayout().elements()) {
            if (element.side() != side || !include.test(element))
                continue;
            p.push();
            p.translate(element.x(), element.y(), 0);
            float w = element.width(), d = element.depth(), h = element.height();
            // a renderer registered through the API draws the part, its own or one of ours
            ComponentRenderer<PanelElement> custom = ConsoleClientApi.rendererFor(element.type());
            if (custom != null) {
                if (context == null)
                    context = new PartRenderContext(p, panel, font, light, brass, iron, component, hanging, onWall, partialTick);
                try {
                    custom.render(element, context);
                } catch (RuntimeException e) {
                    complain(element, e);
                }
                // whatever the renderer left pushed, the next part starts clean
                p.reset();
                continue;
            }
            if (element instanceof LabelElement label)
                label(p, font, label);
            else if (variant(p, font, element, w, d, h, partialTick)) {
                // one of the parts that share a class with an older one and differ only in their look
            } else if (element instanceof CoveredSwitchElement covered)
                coveredSwitch(p, w, d, covered.lidTop(), covered.isGuardOpen(), covered.isOn(), color(covered));
            else if (element instanceof dev.mccastle91.createcontrolling.panel.element.KeySwitchElement keyed)
                keySwitch(p, w, d, keyed.isOn(), keyed.keyIn(), color(keyed));
            else if (element instanceof SwitchElement toggle)
                toggle(p, w, d, toggle.isOn(), color(toggle));
            else if (element instanceof LatchingButtonElement latching)
                button(p, w, d, h, latching.isOn(), color(latching));
            else if (element instanceof ButtonElement button)
                button(p, w, d, h, button.isPressed(), color(button));
            else if (element instanceof KnobElement knob)
                knob(p, w, d, h, knob, color(knob));
            else if (element instanceof dev.mccastle91.createcontrolling.panel.element.ThumbwheelElement wheel)
                thumbwheel(p, font, wheel, w, d, h, color(wheel));
            else if (element instanceof SliderElement slider)
                slider(p, w, d, h, slider, color(slider));
            else if (element instanceof AnalogLeverElement lever)
                analogLever(p, w, d, lever.value(), color(lever));
            else if (element instanceof LampElement lamp)
                lamp(p, w, d, h, lamp.glow(clock(partialTick)), color(lamp));
            else if (element instanceof NeedleMeterElement meter)
                needleMeter(p, w, d, meter.shownStrength());
            else if (element instanceof BarMeterElement meter)
                barMeter(p, w, d, meter.isVertical(), meter.fillsReversed(), meter.shownStrength(), color(meter));
            else if (element instanceof NixieElement nixie)
                nixie(p, font, element, nixie.digits());
            else if (element instanceof NixieStripElement strip)
                nixieStrip(p, font, panel, strip);
            else if (element instanceof DisplayBoardElement board)
                displayBoard(p, font, panel, board);
            else if (element instanceof ActorSwitchElement actors)
                actorSwitch(p, font, actors, w, d, h);
            else if (element instanceof FloorButtonElement floor)
                floorButton(p, font, floor, w, d, h, color(floor));
            else if (element instanceof FloorReadoutElement readout)
                tubes(p, font, readout, readout.glyphs());
            else if (element.type().id().indexOf(':') >= 0)
                // another mod's part with no renderer registered: a plain plate, so it can be seen and clicked
                p.box(0, 0, 0, w, d, Math.max(0.25f, h), iron, 0xFFFFFFFF, light);
            p.pop();
        }
    }

    /**
     * A side's paint, flat on the plate under every part: runs of one
     * colour along a row go down as one quad. Paint on the frame shows only
     * on the edges joined to another console, where plate lies over the frame;
     * on a corner, paint stops exactly on the crease (a run through cells the
     * crease cuts is drawn clipped to the side's half), as the plate does.
     */
    private void paint(ComponentPainter p, dev.mccastle91.createcontrolling.panel.PanelLayout layout, int side,
                       dev.mccastle91.createcontrolling.panel.FacePaint.Edges edges,
                       @org.jetbrains.annotations.Nullable float[] crease) {
        dev.mccastle91.createcontrolling.panel.FacePaint paint = layout.paint(side);
        if (paint.isEmpty())
            return;
        int n = dev.mccastle91.createcontrolling.panel.FacePaint.CELLS;
        float cell = dev.mccastle91.createcontrolling.panel.FacePaint.CELL_PX;
        float depth = layout.faceDepth(side);
        for (int y = 0; y < n; y++) {
            int x = 0;
            while (x < n) {
                net.minecraft.world.item.DyeColor color = paint.get(x, y);
                if (color == null || !dev.mccastle91.createcontrolling.panel.FacePaint.paintable(x, y, depth)
                        || !edges.shows(x, y, depth) || dev.mccastle91.createcontrolling.panel.FacePaint.cut(crease, x, y)
                        == dev.mccastle91.createcontrolling.panel.FacePaint.Cut.OUT) {
                    x++;
                    continue;
                }
                int end = x + 1;
                while (end < n && paint.get(end, y) == color && edges.shows(end, y, depth)
                        && dev.mccastle91.createcontrolling.panel.FacePaint.cut(crease, end, y)
                        != dev.mccastle91.createcontrolling.panel.FacePaint.Cut.OUT)
                    end++;
                int argb = 0xFF000000 | McCompat.dyeRgb(color);
                if (crease == null)
                    p.plate(x * cell, y * cell, end * cell, (y + 1) * cell, LIFT * 0.5f, component, argb, light);
                else
                    p.polygon(dev.mccastle91.createcontrolling.panel.FacePaint.clip(crease, x * cell, y * cell, end * cell, (y + 1) * cell),
                            LIFT * 0.5f, component, argb, light);
                x = end;
            }
        }
    }

    private static final java.util.Set<String> COMPLAINED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** A renderer that throws is reported once per component type, not once per frame. */
    private static void complain(PanelElement element, RuntimeException e) {
        if (COMPLAINED.add(element.type().id()))
            dev.mccastle91.createcontrolling.CreateControlling.LOGGER.error(
                    "The renderer for console component '{}' failed; it is skipped", element.type().id(), e);
    }

    /**
     * The world's clock in ticks, with the part of the tick this frame is at:
     * what blinking and pulsing lamps keep time by, so they do it together.
     */
    private static double clock(float partialTick) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() + (double) partialTick;
    }

    private static int color(ColorableElement element) {
        return 0xFF000000 | McCompat.dyeRgb(element.color());
    }

    private static int scale(int argb, float factor) {
        int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * factor));
        int g = Math.min(255, (int) (((argb >> 8) & 0xFF) * factor));
        int b = Math.min(255, (int) ((argb & 0xFF) * factor));
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    // --- Components ------------------------------------------------------------

    // --- The 2026-12 controls ---------------------------------------------------

    /**
     * Draws the parts that are an older part's class in another body (see
     * PanelElements) and the ones with a class of their own that would
     * otherwise be drawn as their parent. False if {@code element} is neither.
     */
    private boolean variant(ComponentPainter p, Font font, PanelElement element, float w, float d, float h, float partialTick) {
        var type = element.type();
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.SegmentDisplayElement display)
            segments(p, w, d, display.cells(), color(display));
        else if (element instanceof dev.mccastle91.createcontrolling.panel.element.SegmentReadoutElement readout)
            segments(p, w, d, readout.cells(panelLine(readout.line(0))), color(readout));
        else if (element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement placard)
            placard(p, w, d, placard);
        else if (element instanceof dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement gauge)
            floorGauge(p, font, gauge, w, d);
        else if (element instanceof dev.mccastle91.createcontrolling.panel.element.StartStopElement pair)
            startStop(p, w, d, h, pair.isOn(), color(pair));
        else if (element instanceof dev.mccastle91.createcontrolling.panel.element.EmergencyStopElement stop)
            emergencyStop(p, w, d, h, stop.isOn(), color(stop));
        else if (element instanceof dev.mccastle91.createcontrolling.panel.element.BeaconElement beacon)
            beacon(p, w, d, h, beacon, color(beacon), clock(partialTick));
        else if (type == PanelElements.SELECTOR_SWITCH && element instanceof SwitchElement sw)
            selector(p, w, d, sw.isOn(), color(sw));
        else if (type == PanelElements.PISTOL_GRIP && element instanceof SwitchElement sw)
            pistolGrip(p, w, d, h, sw.isOn(), color(sw));
        else if (type == PanelElements.ROCKER_SWITCH && element instanceof SwitchElement sw)
            rocker(p, w, d, sw.isOn(), color(sw));
        else if (element instanceof dev.mccastle91.createcontrolling.panel.element.KnifeSwitchElement knife)
            knifeSwitch(p, w, d, knife.isOn(), knife.handleDown(), color(knife));
        else if (type == PanelElements.PULL_HANDLE && element instanceof SwitchElement sw)
            pullHandle(p, w, d, sw.isOn(), color(sw));
        else if (type == PanelElements.MOMENTARY_TOGGLE && element instanceof ButtonElement button)
            momentaryToggle(p, w, d, button.isPressed(), color(button));
        else if (type == PanelElements.ROTARY_SELECTOR && element instanceof KnobElement knob)
            rotarySelector(p, w, d, knob, color(knob));
        else if (type == PanelElements.HANDWHEEL && element instanceof KnobElement wheel)
            handwheel(p, w, d, wheel, color(wheel));
        else if (type == PanelElements.T_LEVER && element instanceof AnalogLeverElement lever)
            gripLever(p, w, d, AnalogLeverElement.angleFor(lever.value()), color(lever), false);
        else if (type == PanelElements.BAR_LEVER && element instanceof AnalogLeverElement lever)
            gripLever(p, w, d, AnalogLeverElement.angleFor(lever.value()), color(lever), true);
        else if (type == PanelElements.T_SWITCH && element instanceof SwitchElement sw)
            gripLever(p, w, d, sw.isOn() ? AnalogLeverElement.HALF_SWING : -AnalogLeverElement.HALF_SWING, color(sw), false);
        else if (type == PanelElements.BAR_SWITCH && element instanceof SwitchElement sw)
            gripLever(p, w, d, sw.isOn() ? AnalogLeverElement.HALF_SWING : -AnalogLeverElement.HALF_SWING, color(sw), true);
        else if (type == PanelElements.T_SLIDER && element instanceof SliderElement slider)
            gripSlider(p, w, d, h, slider, color(slider), false);
        else if (type == PanelElements.BAR_SLIDER && element instanceof SliderElement slider)
            gripSlider(p, w, d, h, slider, color(slider), true);
        else
            return false;
        return true;
    }

    private static final int WHITE = 0xFFFFFFFF;

    /**
     * A row of seven-segment digits behind a dark window in an iron bezel.
     * Every segment shows faintly, as on a real display; the lit ones are
     * drawn bright whatever the light.
     */
    private void segments(ComponentPainter p, float w, float d, int[] cells, int color) {
        float bezel = dev.mccastle91.createcontrolling.panel.element.SevenSegment.BEZEL;
        float pitch = dev.mccastle91.createcontrolling.panel.element.SevenSegment.DIGIT;
        float top = 0.5f;
        p.box(0, 0, 0, w, d, top, iron, WHITE, light);
        p.plate(bezel, bezel, w - bezel, d - bezel, top + LIFT, component, StyleColor.SEGMENT_WINDOW.argb(), light);
        // a digit: 1.25 wide and 2.5 tall, of bars a quarter px thick
        float t = 0.25f, dw = 1.25f, dh = 2.5f, half = (dh - 3 * t) / 2;
        int lit = scale(color, 1.3f), dark = scale(color, 0.16f);
        for (int i = 0; i < cells.length; i++) {
            float x0 = bezel + i * pitch + (pitch - dw - 0.25f) / 2, x1 = x0 + dw;
            float y0 = (d - dh) / 2, y1 = y0 + dh, mid = y0 + t + half;
            float[][] bars = {
                    { x0 + t, y0, x1 - t, y0 + t },           // A
                    { x1 - t, y0 + t, x1, mid },              // B
                    { x1 - t, mid + t, x1, y1 - t },          // C
                    { x0 + t, y1 - t, x1 - t, y1 },           // D
                    { x0, mid + t, x0 + t, y1 - t },          // E
                    { x0, y0 + t, x0 + t, mid },              // F
                    { x0 + t, mid, x1 - t, mid + t },         // G
                    { x1 + 0.1f, y1 - t, x1 + 0.1f + t, y1 }, // the point
            };
            for (int bar = 0; bar < bars.length; bar++) {
                boolean on = (cells[i] & (1 << bar)) != 0;
                float[] b = bars[bar];
                p.plate(b[0], b[1], b[2], b[3], top + (on ? 3 : 2) * LIFT, component, on ? lit : dark,
                        on ? ComponentPainter.FULL_BRIGHT : light);
            }
        }
    }

    /**
     * A lift's floor dial: a wide half-circle with a mark at each floor's
     * height and the needle on the cabin's. Floors are named inside their
     * marks, as many as have room: the lowest and highest always, the rest
     * where they don't crowd the one before.
     */
    private void floorGauge(ComponentPainter p, Font font, dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement gauge, float w, float d) {
        float top = 0.5f;
        p.box(0, 0, 0, w, d, top, brass, WHITE, light);
        p.plate(0.5f, 0.5f, w - 0.5f, d - 0.5f, top + LIFT, component, StyleColor.DIAL_FACE.argb(), light);
        float px = w / 2, py = d - 1, reach = Math.min(px - 0.7f, py - 0.6f);
        java.util.List<dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark> marks = gauge.marks();
        float lineHeight = 0.9f, lastAngle = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < marks.size(); i++) {
            dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.Mark mark = marks.get(i);
            float angle = dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.angleFor(mark.position());
            p.push();
            p.translate(px, py, 0);
            p.rotateZ(angle);
            p.plate(-0.1f, -reach, 0.1f, -reach + 0.5f, top + 2 * LIFT, component, StyleColor.MARKING.argb(), light);
            p.pop();
            // names keep 20 degrees apart; the top floor's wins over the one before it
            boolean last = i == marks.size() - 1;
            float topAngle = dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.angleFor(marks.get(marks.size() - 1).position());
            if (mark.name().isEmpty() || !last && (angle - lastAngle < 20 || topAngle - angle < 20))
                continue;
            lastAngle = angle;
            double radians = Math.toRadians(angle);
            float r = reach - 1.05f;
            float cx = px + (float) Math.sin(radians) * r, cy = py - (float) Math.cos(radians) * r;
            float textWidth = font.width(mark.name()) * lineHeight / font.lineHeight;
            p.faceText(font, mark.name(), gauge.x() + cx - textWidth / 2,
                    gauge.y() + cy - lineHeight * ComponentPainter.GLYPH_HEIGHT / 2, top + 2 * LIFT, lineHeight,
                    StyleColor.MARKING.argb(), light);
        }
        p.push();
        p.translate(px, py, 0);
        p.rotateZ(dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement.angleFor(gauge.position()));
        p.box(-0.12f, -reach - 0.1f, top + 3 * LIFT, 0.12f, 0.3f, 0.75f, component, StyleColor.NEEDLE.argb(), light);
        p.pop();
        p.box(px - 0.4f, py - 0.4f, top, px + 0.4f, py + 0.4f, 0.85f, brass, WHITE, light);
    }

    /** The text of one of the console's display lines. */
    private String panelLine(int line) {
        return shown == null ? "" : shown.displayLine(line).getString();
    }

    /** A brass frame round a pale plate, as Create's Placard, with the item lying on it. */
    private void placard(ComponentPainter p, float w, float d, dev.mccastle91.createcontrolling.panel.element.PlacardElement placard) {
        float top = 0.5f, rim = 0.4f;
        p.box(0, 0, 0, w, d, top, brass, WHITE, light);
        p.plate(rim, rim, w - rim, d - rim, top + LIFT, component, StyleColor.PLACARD_PLATE.argb(), light);
        if (!placard.item().isEmpty())
            p.item(placard.item(), w / 2, d / 2, top + 2 * LIFT, Math.min(w, d) - 2 * rim - 0.2f, light);
    }

    /** A tick on a round part's plate, {@code radius} px out from its centre at {@code degrees}. */
    private void tick(ComponentPainter p, float cx, float cy, float radius, float degrees, float z, int argb) {
        p.push();
        p.translate(cx, cy, 0);
        p.rotateZ(degrees);
        p.box(-0.15f, -radius, z, 0.15f, -radius + 0.4f, z + 0.05f, component, argb, light);
        p.pop();
    }

    /** A selector's handle: a bar across its collar, longer towards where it points, with a pale stripe down that end. */
    private void pointerHandle(ComponentPainter p, float cx, float cy, float z, float degrees, float reach, int color) {
        p.push();
        p.translate(cx, cy, z);
        p.rotateZ(degrees);
        p.box(-0.45f, -reach, 0, 0.45f, reach * 0.7f, 1.3f, component, color, light);
        p.box(-0.15f, -reach - LIFT, 0.8f, 0.15f, -0.3f, 1.3f + LIFT, component, StyleColor.POINTER.argb(), light);
        p.pop();
    }

    /** Selector switch: a collar with a pointer handle that turns from upper left (off) to upper right (on), a tick at each. */
    private void selector(ComponentPainter p, float w, float d, boolean on, int color) {
        p.box(0, 0, 0, w, d, 0.25f, iron, WHITE, light);
        p.box(0.6f, 0.6f, 0.25f, w - 0.6f, d - 0.6f, 0.7f, brass, WHITE, light);
        tick(p, w / 2, d / 2, 1.75f, -45, 0.25f, StyleColor.MARKING.argb());
        tick(p, w / 2, d / 2, 1.75f, 45, 0.25f, StyleColor.MARKING.argb());
        pointerHandle(p, w / 2, d / 2, 0.7f, on ? 45 : -45, 1.2f, color);
    }

    /**
     * Pistol-grip switch, as on a control room's desk: a grip on a dark collar, wider
     * towards its end, that hangs down (off) or is turned to the right (on).
     */
    private void pistolGrip(ComponentPainter p, float w, float d, float h, boolean on, int color) {
        int dark = StyleColor.MARKING.argb();
        p.box(0, 0, 0, w, d, 0.25f, iron, WHITE, light);
        for (float x : new float[] { 0.2f, w - 0.5f })
            for (float y : new float[] { 0.2f, d - 0.5f })
                p.box(x, y, 0.25f, x + 0.3f, y + 0.3f, 0.35f, component, dark, light);
        p.push();
        p.translate(w / 2, d / 2, 0);
        // two crossed boxes for a round collar, their tops apart so they don't flicker
        p.box(-1.1f, -0.7f, 0.25f, 1.1f, 0.7f, 0.65f, component, dark, light);
        p.box(-0.7f, -1.1f, 0.25f, 0.7f, 1.1f, 0.7f, component, dark, light);
        p.rotateZ(on ? -90 : 0);
        p.box(-0.55f, -0.6f, 0.7f, 0.55f, 0.55f, h, component, color, light);
        p.box(-0.35f, 0.55f, 1.2f, 0.35f, 1.25f, h - 0.2f, component, color, light);
        p.box(-0.5f, 1.25f, 1.05f, 0.5f, 1.95f, h - 0.1f, component, color, light);
        p.pop();
    }

    /**
     * Rotary switch: a knob with a selector's pointer handle on a collar in
     * place of the round body. The same 270 degree sweep, the same ticks at
     * 0, 7 and 15, and a red one where a limited one stops.
     */
    private void rotarySelector(ComponentPainter p, float w, float d, KnobElement knob, int color) {
        p.box(0, 0, 0, w, d, 0.25f, iron, WHITE, light);
        p.box(0.9f, 0.9f, 0.25f, w - 0.9f, d - 0.9f, 0.7f, brass, WHITE, light);
        for (int mark : knob.ticks())
            tick(p, w / 2, d / 2, w / 2 - 0.05f, knob.angle(mark), 0.25f, StyleColor.MARKING.argb());
        for (int stop : knob.stops())
            tick(p, w / 2, d / 2, w / 2 - 0.05f, knob.angle(stop), 0.25f + LIFT, StyleColor.NEEDLE.argb());
        pointerHandle(p, w / 2, d / 2, 0.7f, knob.angle(knob.value()), 1.5f, color);
    }

    /** Rocker switch: a plain rocker in a low frame, its far end down when on. */
    private void rocker(ComponentPainter p, float w, float d, boolean on, int color) {
        float rim = 0.3f, hx = w / 2 - rim, hy = d / 2 - rim;
        p.box(0, 0, 0, w, d, 0.4f, iron, WHITE, light);
        p.push();
        p.translate(w / 2, d / 2, 0.45f);
        p.rotateX(on ? 12 : -12);
        p.box(-hx, -hy, -0.3f, hx, hy, 0.3f, component, on ? color : scale(color, 0.6f), light);
        p.pop();
    }

    /**
     * Knife switch: two blades hinged at the near end of a dark base, joined
     * by a bar with the handle on it. Off, they stand up out of their jaws;
     * on, they lie down into them.
     */
    private void knifeSwitch(ComponentPainter p, float w, float d, boolean on, boolean handleDown, int color) {
        // mounted the other way up it is the same switch turned half round on its base
        if (handleDown) {
            p.translate(w / 2, d / 2, 0);
            p.rotateZ(180);
            p.translate(-w / 2, -d / 2, 0);
        }
        float left = 0.75f, right = w - 0.75f, hinge = d - 1.2f, jaw = hinge - 2.4f;
        p.box(0, 0, 0, w, d, 0.3f, iron, 0xFF4A4A4A, light);
        for (float x : new float[] { left, right }) {
            // hinge post, and the jaw the blade closes into: two cheeks with a gap
            p.box(x - 0.3f, hinge - 0.3f, 0.3f, x + 0.3f, hinge + 0.3f, 0.95f, brass, WHITE, light);
            p.box(x - 0.4f, jaw - 0.3f, 0.3f, x - 0.18f, jaw + 0.3f, 1.05f, brass, WHITE, light);
            p.box(x + 0.18f, jaw - 0.3f, 0.3f, x + 0.4f, jaw + 0.3f, 1.05f, brass, WHITE, light);
        }
        p.push();
        p.translate(0, hinge, 0.8f);
        p.rotateX(on ? 0 : -33);
        float blade = 3.1f, grip = 1.1f;
        for (float x : new float[] { left, right })
            p.box(x - 0.12f, -blade, -0.15f, x + 0.12f, 0.2f, 0.15f, brass, WHITE, light);
        p.box(left - 0.12f, -blade, -0.2f, right + 0.12f, -blade + 0.4f, 0.2f, brass, WHITE, light);
        p.box(w / 2 - 0.35f, -blade - grip, -0.35f, w / 2 + 0.35f, -blade, 0.35f, component, color, light);
        p.pop();
    }

    /** Pull handle: a T grip on a stem, pushed in when off and pulled out when on. */
    private void pullHandle(ComponentPainter p, float w, float d, boolean on, int color) {
        p.box(0, 0, 0, w, d, 0.25f, iron, WHITE, light);
        p.box(w / 2 - 0.6f, d / 2 - 0.6f, 0.25f, w / 2 + 0.6f, d / 2 + 0.6f, 0.6f, brass, WHITE, light);
        float top = on ? 2.4f : 1.0f;
        p.box(w / 2 - 0.25f, d / 2 - 0.25f, 0.6f, w / 2 + 0.25f, d / 2 + 0.25f, top, iron, WHITE, light);
        p.box(0.3f, d / 2 - 0.4f, top, w - 0.3f, d / 2 + 0.4f, top + 0.8f, component, color, light);
    }

    /** Emergency stop: a mushroom head on a yellow plate, sitting low while it is hit. */
    private void emergencyStop(ComponentPainter p, float w, float d, float h, boolean down, int color) {
        p.box(0, 0, 0, w, d, 0.25f, component, StyleColor.ESTOP_PLATE.argb(), light);
        p.box(1.1f, 1.1f, 0.25f, w - 1.1f, d - 1.1f, 0.9f, iron, WHITE, light);
        float top = down ? h - 0.8f : h;
        p.box(1.4f, 1.4f, 0.9f, w - 1.4f, d - 1.4f, top - 0.8f, iron, WHITE, light);
        p.box(0.5f, 0.5f, top - 0.8f, w - 0.5f, d - 0.5f, top - 0.2f, component, down ? scale(color, 0.8f) : color, light);
        p.box(1.0f, 1.0f, top - 0.2f, w - 1.0f, d - 1.0f, top, component, down ? scale(color, 0.8f) : color, light);
    }

    /**
     * Start and stop buttons in one frame. Whichever had its way last sits
     * pressed in and the other stands out: stop while it is off, start (lit)
     * while it is on.
     */
    private void startStop(ComponentPainter p, float w, float d, float h, boolean on, int color) {
        float frame = 0.5f, rim = 0.4f, mid = d / 2, in = frame + 0.3f;
        p.box(0, 0, 0, w, d, frame, brass, WHITE, light);
        float start = on ? in : h, stop = on ? h : in;
        p.box(rim, rim, frame, w - rim, mid - 0.1f, start, component, on ? color : scale(color, 0.7f),
                on ? ComponentPainter.FULL_BRIGHT : light);
        p.plate(w / 2 - 0.1f, rim + 0.4f, w / 2 + 0.1f, mid - 0.5f, start + LIFT, component, StyleColor.POINTER.argb(), light);
        int red = on ? scale(StyleColor.STOP_BUTTON.argb(), 0.85f) : StyleColor.STOP_BUTTON.argb();
        p.box(rim, mid + 0.1f, frame, w - rim, d - rim, stop, component, red, light);
        float cy = (mid + 0.1f + d - rim) / 2;
        p.plate(w / 2 - 0.5f, cy - 0.5f, w / 2 + 0.5f, cy + 0.5f, stop + LIFT, component, StyleColor.POINTER.argb(), light);
        p.plate(w / 2 - 0.3f, cy - 0.3f, w / 2 + 0.3f, cy + 0.3f, stop + 2 * LIFT, component, red, light);
    }

    /** A toggle switch with a spring collar under its lever: thrown only while it is held. */
    private void momentaryToggle(ComponentPainter p, float w, float d, boolean on, int color) {
        toggleBase(p, w, d);
        p.box(w / 2 - 0.5f, d / 2 - 0.5f, 0.6f, w / 2 + 0.5f, d / 2 + 0.5f, 0.85f, iron, WHITE, light);
        lever(p, w / 2, d / 2, 0.5f, on, LEVER_LENGTH, color);
    }

    /**
     * Handwheel: a valve wheel on a hub, four spokes and an eight-sided rim
     * in the part's colour, with a pale mark on the rim to show how far it
     * is turned.
     */
    private void handwheel(ComponentPainter p, float w, float d, KnobElement wheel, int color) {
        float cx = w / 2, cy = d / 2;
        p.box(cx - 0.9f, cy - 0.9f, 0, cx + 0.9f, cy + 0.9f, 0.4f, brass, WHITE, light);
        p.box(cx - 0.45f, cy - 0.45f, 0.4f, cx + 0.45f, cy + 0.45f, 1.2f, iron, WHITE, light);
        for (int stop : wheel.stops())
            tick(p, cx, cy, w / 2 - 0.05f, wheel.angle(stop), 0, StyleColor.NEEDLE.argb());
        p.push();
        p.translate(cx, cy, 1.2f);
        p.rotateZ(wheel.angle(wheel.value()));
        p.box(-2.0f, -0.2f, 0.05f, 2.0f, 0.2f, 0.4f, component, color, light);
        p.box(-0.2f, -2.0f, 0.05f, 0.2f, 2.0f, 0.4f, component, color, light);
        for (int side = 0; side < 8; side++) {
            p.push();
            p.rotateZ(side * 45);
            // wide enough that the outer corners of neighbouring sides meet (2.3 x tan 22.5 degrees)
            p.box(-0.955f, -2.3f, 0, 0.955f, -1.85f, 0.5f, component, color, light);
            p.pop();
        }
        p.box(-0.3f, -2.3f - LIFT, 0.5f, 0.3f, -1.9f, 0.55f + LIFT, component, StyleColor.POINTER.argb(), light);
        p.box(-0.5f, -0.5f, 0, 0.5f, 0.5f, 0.55f, brass, WHITE, light);
        p.pop();
    }

    /** Thumbwheel: a housing with the value in a window, and the ridged edge of the wheel under it. */
    private void thumbwheel(ComponentPainter p, Font font, dev.mccastle91.createcontrolling.panel.element.ThumbwheelElement wheel,
                            float w, float d, float h, int color) {
        p.box(0, 0, 0, w, d, 0.6f, iron, WHITE, light);
        float x0 = 0.25f, x1 = w - 0.25f, y0 = 0.25f, y1 = 1.4f;
        p.plate(x0, y0, x1, y1, 0.6f + LIFT, component, StyleColor.DIAL_FACE.argb(), light);
        String number = Integer.toString(wheel.value());
        float lineHeight = Math.min(1.3f, (x1 - x0 - 0.1f) * font.lineHeight / font.width(number));
        float textWidth = font.width(number) * lineHeight / font.lineHeight;
        p.faceText(font, number, wheel.x() + (w - textWidth) / 2,
                wheel.y() + (y0 + y1 - lineHeight * ComponentPainter.GLYPH_HEIGHT) / 2, 0.6f + 2 * LIFT, lineHeight,
                StyleColor.MARKING.argb(), light);
        float top = 1.65f, bottom = d - 0.25f;
        p.box(0.45f, top, 0.6f, w - 0.45f, bottom, h, component, color, light);
        // the ridges move a step with every value, so a turn of the wheel can be seen
        float pitch = 0.4f, shift = (wheel.value() % 2) * pitch / 2;
        for (float y = top + 0.1f + shift; y + 0.1f < bottom; y += pitch)
            p.plate(0.45f, y, w - 0.45f, y + 0.1f, h + LIFT, component, scale(color, 1.6f) | 0xFF303030, light);
    }

    /**
     * A lever with a handle to close a hand round: a bar across the top of
     * one stem (a T), or carried between two stems that pivot on brackets at
     * the plate's sides. The analog levers lean by their value; the on/off
     * ones are thrown all the way forward (on) or back.
     */
    private void gripLever(ComponentPainter p, float w, float d, float angle, int color, boolean twoStems) {
        p.box(0, 0, 0, w, d, 0.25f, iron, WHITE, light);
        float stem = 2.2f, top = 2.9f;
        if (twoStems) {
            p.box(0.15f, d / 2 - 0.7f, 0.25f, 0.95f, d / 2 + 0.7f, 0.8f, brass, WHITE, light);
            p.box(w - 0.95f, d / 2 - 0.7f, 0.25f, w - 0.15f, d / 2 + 0.7f, 0.8f, brass, WHITE, light);
        } else {
            p.box(w / 2 - 0.8f, d / 2 - 0.8f, 0.25f, w / 2 + 0.8f, d / 2 + 0.8f, 0.75f, brass, WHITE, light);
        }
        p.push();
        p.translate(0, d / 2, 0.6f);
        p.rotateX(angle);
        if (twoStems) {
            p.box(0.3f, -0.25f, 0, 0.8f, 0.25f, stem, iron, WHITE, light);
            p.box(w - 0.8f, -0.25f, 0, w - 0.3f, 0.25f, stem, iron, WHITE, light);
            p.box(0.3f, -0.35f, stem, w - 0.3f, 0.35f, top, component, color, light);
        } else {
            p.box(w / 2 - 0.3f, -0.3f, 0, w / 2 + 0.3f, 0.3f, stem, iron, WHITE, light);
            p.box(0.4f, -0.35f, stem, w - 0.4f, 0.35f, top, component, color, light);
        }
        p.pop();
    }

    /**
     * A vertical slider with a handle to close a hand round: a bar across
     * the top of one stem in a slot down the middle (a T), or carried
     * between two stems, each in a slot of its own.
     */
    private void gripSlider(ComponentPainter p, float w, float d, float h, SliderElement slider, int color, boolean twoStems) {
        p.box(0, 0, 0, w, d, 0.25f, iron, WHITE, light);
        float m = SliderElement.END_MARGIN;
        float[] slots = twoStems ? new float[] { 0.9f, w - 0.9f } : new float[] { w / 2 };
        for (float x : slots)
            p.plate(x - 0.2f, m / 2, x + 0.2f, d - m / 2, 0.25f + LIFT, component, StyleColor.MARKING.argb(), light);
        for (float at : slider.stopLines())
            p.plate(0, at - SliderElement.STOP_LINE / 2, w, at + SliderElement.STOP_LINE / 2, 0.25f + 2 * LIFT, component,
                    StyleColor.NEEDLE.argb(), light);
        float cy = slider.handleCentre(slider.value());
        for (float x : slots)
            p.box(x - 0.3f, cy - 0.3f, 0.25f, x + 0.3f, cy + 0.3f, h - 0.7f, iron, WHITE, light);
        p.box(0.3f, cy - 0.4f, h - 0.7f, w - 0.3f, cy + 0.4f, h, component, color, light);
    }

    /**
     * Rotating beacon: a dome over a bulb with a reflector behind it. Lit,
     * the bulb and reflector turn and the side the reflector faces is bright.
     */
    private void beacon(ComponentPainter p, float w, float d, float h,
                        dev.mccastle91.createcontrolling.panel.element.BeaconElement beacon, int color, double time) {
        boolean lit = beacon.brightness() > 0;
        int glow = lit ? ComponentPainter.FULL_BRIGHT : light;
        float base = 0.8f;
        p.box(0, 0, 0, w, d, base, iron, WHITE, light);
        p.box(0.2f, 0.2f, base, w - 0.2f, d - 0.2f, base + 0.2f, brass, WHITE, light);
        p.push();
        p.translate(w / 2, d / 2, base + 0.2f);
        if (lit)
            p.rotateZ(beacon.sweep(time));
        float bulb = h - base - 0.7f;
        p.box(-0.3f, -0.3f, 0, 0.3f, 0.3f, bulb, component, lit ? scale(color, 1.3f) : scale(color, 0.45f), glow);
        p.box(-0.8f, 0.35f, 0, 0.8f, 0.5f, bulb, brass, WHITE, light);
        if (lit)
            p.box(-0.7f, -0.9f, 0.2f, 0.7f, -0.3f, bulb - 0.2f, component, scale(color, 1.3f), glow);
        p.pop();
        p.translucent(true);
        p.box(0.4f, 0.4f, base + 0.2f, w - 0.4f, d - 0.4f, h, component, (color & 0x00FFFFFF) | (lit ? 0x70000000 : 0x90000000),
                glow);
        p.translucent(false);
    }

    /** Small and large buttons share one profile: a 0.5 px bezel and a cap standing as high. */
    private void button(ComponentPainter p, float w, float d, float h, boolean down, int color) {
        float bezel = 0.5f;
        p.box(0, 0, 0, w, d, bezel, brass, 0xFFFFFFFF, light);
        float top = down ? h - bezel * 0.8f : h;
        p.box(bezel, bezel, bezel, w - bezel, d - bezel, top, component, down ? color : scale(color, 0.85f), light);
    }

    private void toggle(ComponentPainter p, float w, float d, boolean on, int color) {
        toggleBase(p, w, d);
        lever(p, w / 2, d / 2, 0.5f, on, LEVER_LENGTH, color);
    }

    /**
     * A key switch: an iron plate, a raised barrel in the trim metal, and its
     * key standing in it, blade down and bow up, in line with the console
     * when off and turned a quarter when on. The bow takes the part's colour, as
     * the key itself does when it is taken out. With the key taken out
     * it shows an empty slot, turned as the switch was left.
     */
    private void keySwitch(ComponentPainter p, float w, float d, boolean on, boolean keyed, int color) {
        p.box(0, 0, 0, w, d, 0.25f, iron, 0xFFFFFFFF, light);
        p.box(0.3f, 0.3f, 0.25f, w - 0.3f, d - 0.3f, 0.75f, brass, 0xFFFFFFFF, light);
        p.push();
        p.translate(w / 2, d / 2, 0.75f);
        p.rotateZ(on ? 90 : 0);
        if (keyed) {
            p.box(-0.12f, -0.3f, 0, 0.12f, 0.3f, 0.55f, brass, 0xFFFFFFFF, light);
            p.box(-0.15f, -0.6f, 0.55f, 0.15f, 0.6f, 1.5f, component, color, light);
        } else {
            p.box(-0.1f, -0.4f, 0, 0.1f, 0.4f, 0.03f, iron, 0xFF202020, light);
        }
        p.pop();
    }

    /** The toggle switch's iron plate and brass pivot block; the lever pivots 0.5 px off the face. */
    private void toggleBase(ComponentPainter p, float w, float d) {
        p.box(0, 0, 0, w, d, 0.25f, iron, 0xFFFFFFFF, light);
        p.box(w / 2 - 0.65f, d / 2 - 0.65f, 0.25f, w / 2 + 0.65f, d / 2 + 0.65f, 0.6f, brass, 0xFFFFFFFF, light);
    }

    /** A straight lever pivoting about x, its tip coloured; on throws it towards the far edge. */
    private void lever(ComponentPainter p, float x, float y, float z, boolean on, float length, int color) {
        float r = 0.4f;
        p.push();
        p.translate(x, y, z);
        p.rotateX(on ? 30 : -30);
        p.box(-r, -r, 0, r, r, length, iron, 0xFFFFFFFF, light);
        p.box(-r, -r, length, r, r, length + LEVER_TIP, component, color, light);
        p.pop();
    }

    /**
     * Literally a toggle switch with a cover on it: the same footprint, base
     * and lever, under a hollow lid hinged along its top far edge. Opened, the
     * lid flips up to stand upright over the far half of the base, so it never
     * reaches past the switch's own footprint. Two brass hinge posts with a pin
     * between them carry the hinge: hidden inside the closed lid, holding up
     * the open one.
     */
    private void coveredSwitch(ComponentPainter p, float w, float d, float top, boolean open, boolean on, int color) {
        toggleBase(p, w, d);
        lever(p, w / 2, d / 2, 0.5f, on, LEVER_LENGTH, StyleColor.GUARDED_LEVER.argb());
        float t = CoveredSwitchElement.LID_THICKNESS, post = 0.25f, base = 0.25f;
        // posts just inside the lid's side walls, clear of the lever and its
        // pivot block; they stop under the lid's top so no faces coincide
        p.box(t, 0.05f, base, t + post, 0.45f, top - t, brass, 0xFFFFFFFF, light);
        p.box(w - t - post, 0.05f, base, w - t, 0.45f, top - t, brass, 0xFFFFFFFF, light);
        p.box(t + post, 0.05f, top - t - 0.25f, w - t - post, 0.25f, top - t, brass, 0xFFFFFFFF, light);
        p.push();
        p.translate(0, 0, top);
        if (open)
            p.rotateX(90);
        // the walls stand on the base plate, not beside its edges
        p.box(0, 0, -t, w, d, 0, component, color, light);
        p.box(0, 0, base - top, t, d, -t, component, color, light);
        p.box(w - t, 0, base - top, w, d, -t, component, color, light);
        p.box(t, d - t, base - top, w - t, d, -t, component, color, light);
        p.pop();
    }

    /** A limited knob gets a red tick where it stops, at either end it stops short of. */
    private void knob(ComponentPainter p, float w, float d, float h, KnobElement knob, int color) {
        // (the handwheel and the rotary selector are knobs too, but drawn by variant())
        int value = knob.value();
        p.box(0, 0, 0, w, d, 0.25f, brass, 0xFFFFFFFF, light);
        float r = w / 2;
        for (int stop : stops(knob)) {
            p.push();
            p.translate(r, d / 2, 0);
            p.rotateZ(KnobElement.angleFor(stop));
            p.box(-0.15f, -r + 0.05f, 0.25f, 0.15f, -r + 0.45f, 0.3f + LIFT, component, StyleColor.NEEDLE.argb(), light);
            p.pop();
        }
        for (int tick : new int[] { 0, 15 / 2, 15 }) {
            p.push();
            p.translate(r, d / 2, 0);
            p.rotateZ(KnobElement.angleFor(tick));
            p.box(-0.15f, -r + 0.05f, 0.25f, 0.15f, -r + 0.45f, 0.3f, component, StyleColor.MARKING.argb(), light);
            p.pop();
        }
        p.push();
        p.translate(r, d / 2, 0);
        p.rotateZ(KnobElement.angleFor(value));
        float body = r - 0.5f, cap = body - 0.4f;
        p.box(-body, -body, 0.25f, body, body, h - 0.4f, component, color, light);
        p.box(-cap, -cap, h - 0.4f, cap, cap, h, component, color, light);
        p.box(-0.25f, -body - LIFT, h - 0.6f, 0.25f, -0.3f, h + LIFT, component, StyleColor.POINTER.argb(), light);
        p.pop();
    }

    /** A limited slider gets a red line across it where the handle stops, at either end it stops short of. */
    private void slider(ComponentPainter p, float w, float d, float h, SliderElement slider, int color) {
        boolean vertical = slider.isVertical();
        p.box(0, 0, 0, w, d, 0.25f, iron, 0xFFFFFFFF, light);
        float f = SliderElement.fractionFor(slider.value());
        float m = SliderElement.END_MARGIN;
        for (float at : slider.stopLines()) {
            float half = SliderElement.STOP_LINE / 2;
            if (vertical)
                p.plate(0, at - half, w, at + half, 0.25f + 2 * LIFT, component, StyleColor.NEEDLE.argb(), light);
            else
                p.plate(at - half, 0, at + half, d, 0.25f + 2 * LIFT, component, StyleColor.NEEDLE.argb(), light);
        }
        if (vertical) {
            p.plate(w / 2 - 0.2f, m / 2, w / 2 + 0.2f, d - m / 2, 0.25f + LIFT, component, StyleColor.MARKING.argb(), light);
            float cy = d - m - f * (d - 2 * m);
            p.box(0.15f, cy - m, 0.25f, w - 0.15f, cy + m, h, component, color, light);
            p.plate(0.15f, cy - 0.12f, w - 0.15f, cy + 0.12f, h + LIFT, component, StyleColor.MARKING.argb(), light);
        } else {
            p.plate(m / 2, d / 2 - 0.2f, w - m / 2, d / 2 + 0.2f, 0.25f + LIFT, component, StyleColor.MARKING.argb(), light);
            float cx = m + f * (w - 2 * m);
            p.box(cx - m, 0.15f, 0.25f, cx + m, d - 0.15f, h, component, color, light);
            p.plate(cx - 0.12f, 0.15f, cx + 0.12f, d - 0.15f, h + LIFT, component, StyleColor.MARKING.argb(), light);
        }
    }

    /**
     * Create's analog lever in miniature: an iron base, a brass pivot, a
     * handle that leans from pulled back (0) to pushed forward (15), and a
     * small lamp in the corner that glows brighter with the value.
     */
    private void analogLever(ComponentPainter p, float w, float d, int value, int color) {
        p.box(0, 0, 0, w, d, 0.25f, iron, 0xFFFFFFFF, light);
        p.box(w / 2 - 0.8f, d / 2 - 0.8f, 0.25f, w / 2 + 0.8f, d / 2 + 0.8f, 0.75f, brass, 0xFFFFFFFF, light);
        boolean lit = value > 0;
        int lamp = scale(StyleColor.LEVER_LAMP.argb(), lit ? 0.45f + 0.55f * value / AnalogElement.MAX_VALUE : 0.3f);
        p.box(0.3f, 0.3f, 0.25f, 1.0f, 1.0f, 0.45f, component, lamp, lit ? ComponentPainter.FULL_BRIGHT : light);
        // one thickness all the way up; only the colour changes at the grip
        float r = AnalogLeverElement.HANDLE_HALF_WIDTH;
        float rod = AnalogLeverElement.HANDLE_LENGTH - AnalogLeverElement.HANDLE_GRIP;
        p.push();
        p.translate(w / 2, d / 2, AnalogLeverElement.PIVOT_HEIGHT);
        p.rotateX(AnalogLeverElement.angleFor(value));
        p.box(-r, -r, 0, r, r, rod, iron, 0xFFFFFFFF, light);
        p.box(-r, -r, rod, r, r, AnalogLeverElement.HANDLE_LENGTH, component, color, light);
        p.pop();
    }

    /**
     * The top of Create's Contraption Controls cut down to the part's 8 x 4 px,
     * at Create's own texel size and without its dark plate: a 4 x 4 button,
     * rimmed in the console's trim like every other part, with the filter's
     * item on it, and an arrow either side lying flush on the console's own
     * plate. The arrows are Create's, texel for texel, in the colour the
     * player picked: dim while the actors run and lit while they are stopped,
     * as on Create's block.
     *
     * As an elevator's floor selector it shows the picked floor's name on
     * the button, the way Create does: white while that floor is where the
     * cabin is called to, orange while it is not, over a dark copy set off
     * behind. The arrows rest dark and sweep while the cabin travels.
     */
    private void actorSwitch(ComponentPainter p, Font font, ActorSwitchElement part, float w, float d, float h) {
        TextureAtlasSprite sheet = ComponentPainter.sprite(ComponentPainter.ACTOR_SWITCH);
        int white = 0xFFFFFFFF;
        // The sheet holds Create's eight frames of the arrows' sweep, four to a row, each 4 x 4 texels: the
        // left arrow, then the right. The two it rests on are the first of each row. A selector runs through
        // them while the cabin travels.
        boolean selector = !part.floorName().isEmpty();
        int frame = selector ? 0 : part.running() ? 0 : 4;
        if (selector && part.cabinTravel() != 0 && Minecraft.getInstance().level != null) {
            int step = (int) (Minecraft.getInstance().level.getGameTime() / 2 % 8);
            frame = part.cabinTravel() > 0 ? step : 7 - step;
        }
        float u = (frame % 4) * 4, v = (frame / 4) * 4;
        int glow = frame == 0 ? light : ComponentPainter.FULL_BRIGHT;
        // the arrows lie on the console's own plate, with nothing behind them, in the part's colour
        float arrow = 2, rim = 1;
        int tint = color(part);
        p.cutout(true);
        p.textured(0, 0, arrow, d, LIFT, sheet, u, v, u + 2, v + 4, tint, glow);
        p.textured(w - arrow, 0, w, d, LIFT, sheet, u + 2, v, u + 4, v + 4, tint, glow);
        p.cutout(false);
        // the button: a box in the console's trim, its rim one px wide around the dark face of Create's button
        float cx = w / 2, cy = d / 2, room = w - 2 * (arrow + rim);
        float top = part.isPressed() ? h / 2 : h;
        p.box(arrow, 0, 0, w - arrow, d, top, brass, white, light);
        p.textured(arrow + rim, rim, w - arrow - rim, d - rim, top + LIFT, sheet, 2, 10, 4, 12, white, light);
        if (selector) {
            String name = part.floorName();
            float lineHeight = Math.min(1.7f, room * font.lineHeight / Math.max(1, font.width(name)));
            float x = part.x() + cx - font.width(name) * lineHeight / font.lineHeight / 2;
            float y = part.y() + cy - lineHeight * ComponentPainter.GLYPH_HEIGHT / 2;
            int ink = (part.floorIsTarget() ? StyleColor.FLOOR_NUMBER_LIGHT : StyleColor.FLOOR_PICKED).argb();
            float off = 0.6f * lineHeight / font.lineHeight;
            p.faceText(font, name, x + off, y + off, top + 2 * LIFT, lineHeight, scale(ink, 0.25f), light);
            p.faceText(font, name, x, y, top + 3 * LIFT, lineHeight, ink, ComponentPainter.FULL_BRIGHT);
        } else if (!part.filter().isEmpty()) {
            p.item(part.filter(), cx, cy, top + 2 * LIFT, 1.7f, light);
        }
    }

    /**
     * A button with its floor's number on the cap, which glows while that
     * floor is where the cabin is going. The number is drawn as Create draws
     * a floor's name on its Contraption Controls: full-bright over a dark
     * copy set off behind it; or, for a pale cap, plainly in a dark ink.
     */
    private void floorButton(ComponentPainter p, Font font, FloorButtonElement button, float w, float d, float h, int color) {
        float bezel = 0.5f;
        boolean lit = button.isLit();
        int glow = lit ? ComponentPainter.FULL_BRIGHT : light;
        p.box(0, 0, 0, w, d, bezel, brass, 0xFFFFFFFF, light);
        float top = button.isPressed() ? h - bezel * 0.8f : h;
        p.box(bezel, bezel, bezel, w - bezel, d - bezel, top, component, lit ? color : scale(color, 0.55f), glow);
        String number = Integer.toString(button.floor());
        float lineHeight = number.length() > 1 ? 1.2f : 1.6f;
        // "-12" is wider than the cap at that size: it is drawn as small as it takes to fit
        float room = w - 2 * bezel - 0.2f;
        lineHeight = Math.min(lineHeight, room * font.lineHeight / font.width(number));
        float textWidth = font.width(number) * lineHeight / font.lineHeight;
        float x = button.x() + (w - textWidth) / 2, y = button.y() + (d - lineHeight * ComponentPainter.GLYPH_HEIGHT) / 2;
        if (button.lightNumber()) {
            int ink = StyleColor.FLOOR_NUMBER_LIGHT.argb();
            float off = 0.6f * lineHeight / font.lineHeight;
            p.faceText(font, number, x + off, y + off, top + LIFT, lineHeight, scale(ink, 0.25f), light);
            p.faceText(font, number, x, y, top + 2 * LIFT, lineHeight, ink, ComponentPainter.FULL_BRIGHT);
        } else {
            p.faceText(font, number, x, y, top + LIFT, lineHeight, StyleColor.FLOOR_NUMBER_DARK.argb(), glow);
        }
    }

    /** The limits a knob marks: its lowest and highest value, where they aren't the scale's own ends. */
    private static int[] stops(AnalogElement element) {
        return element.stops();
    }

    /** A lens set flush into a brass bezel: nothing stands proud of the rim, so it can't pass for a button. */
    private void lamp(ComponentPainter p, float w, float d, float h, float strength, int color) {
        float bezel = w >= 4 ? 0.5f : 0.25f;
        p.box(0, 0, 0, w, d, h, brass, 0xFFFFFFFF, light);
        boolean lit = strength > 0;
        // below 1 (a pulsing lamp fading out) the lens eases down to its unlit shade instead of jumping to it
        float shade = strength >= 1 ? 0.55f + 0.6f * strength / 15f : 0.35f + 0.24f * Math.max(0, strength);
        int lens = scale(color, shade);
        p.plate(bezel, bezel, w - bezel, d - bezel, h + LIFT, component, lens, lit ? ComponentPainter.FULL_BRIGHT : light);
    }

    private void needleMeter(ComponentPainter p, float w, float d, int strength) {
        p.box(0, 0, 0, w, d, 0.5f, brass, 0xFFFFFFFF, light);
        p.plate(0.5f, 0.5f, w - 0.5f, d - 0.5f, 0.5f + LIFT, component, StyleColor.DIAL_FACE.argb(), light);
        float px = w / 2, py = d - 1;
        for (int tick = 0; tick <= 4; tick++) {
            p.push();
            p.translate(px, py, 0);
            p.rotateZ(-NeedleMeterElement.HALF_SWEEP + tick * NeedleMeterElement.HALF_SWEEP / 2);
            p.plate(-0.1f, -2.5f, 0.1f, -2.0f, 0.5f + 2 * LIFT, component, StyleColor.MARKING.argb(), light);
            p.pop();
        }
        p.push();
        p.translate(px, py, 0);
        p.rotateZ(NeedleMeterElement.angleFor(strength));
        p.box(-0.12f, -2.6f, 0.5f + 3 * LIFT, 0.12f, 0.3f, 0.75f, component, StyleColor.NEEDLE.argb(), light);
        p.pop();
        p.box(px - 0.4f, py - 0.4f, 0.5f, px + 0.4f, py + 0.4f, 0.85f, brass, 0xFFFFFFFF, light);
    }

    /** Fills left to right, or from the near edge up when vertical (like a vertical slider's 0). */
    /** Upright bars fill from the near edge (bottom) up, or from the far edge down when reversed; flat ones left to right, or right to left. */
    private void barMeter(ComponentPainter p, float w, float d, boolean vertical, boolean reversed, int strength, int color) {
        p.box(0, 0, 0, w, d, 0.5f, iron, 0xFFFFFFFF, light);
        p.plate(0.5f, 0.5f, w - 0.5f, d - 0.5f, 0.5f + LIFT, component, StyleColor.MARKING.argb(), light);
        if (strength <= 0)
            return;
        float z = 0.5f + 2 * LIFT;
        if (vertical) {
            float fill = (d - 1) * strength / 15f;
            float y0 = reversed ? 0.5f : d - 0.5f - fill, y1 = reversed ? 0.5f + fill : d - 0.5f;
            p.plate(0.5f, y0, w - 0.5f, y1, z, component, color, ComponentPainter.FULL_BRIGHT);
        } else {
            float fill = (w - 1) * strength / 15f;
            float x0 = reversed ? w - 0.5f - fill : 0.5f, x1 = reversed ? w - 0.5f : 0.5f + fill;
            p.plate(x0, 0.5f, x1, d - 0.5f, z, component, color, ComponentPainter.FULL_BRIGHT);
        }
    }

    private void nixie(ComponentPainter p, Font font, PanelElement element, int[] digits) {
        String[] glyphs = new String[digits.length];
        for (int i = 0; i < digits.length; i++)
            glyphs[i] = digits[i] < 0 ? " " : Integer.toString(digits[i]);
        tubes(p, font, element, glyphs);
    }

    private void nixieStrip(ComponentPainter p, Font font, T panel, NixieStripElement strip) {
        String text = strip.glyphs(panel.displayLine(strip.line(0)).getString());
        String[] glyphs = new String[text.length()];
        for (int i = 0; i < glyphs.length; i++)
            glyphs[i] = text.substring(i, i + 1);
        tubes(p, font, strip, glyphs);
    }

    /**
     * A row of tubes like Create's nixie: square brass sockets, all-glass bulbs, characters floating in the
     * middle. Tubes and the gaps between them are whole px, so they sit on the face's pixel grid.
     */
    private void tubes(ComponentPainter p, Font font, PanelElement element, String[] glyphs) {
        float w = element.width(), d = element.depth(), h = element.height();
        p.box(0, 0, 0, w, d, 0.5f, iron, 0xFFFFFFFF, light);
        int count = glyphs.length;
        float tube = NixieStripElement.TUBE, pitch = tube + NixieStripElement.GAP;
        // the row is as wide as the part; were it not, it would stand centred
        float first = (w - NixieStripElement.rowWidth(count)) / 2;
        float y0 = (d - tube) / 2, y1 = y0 + tube;
        float socket = 0.9f;
        for (int i = 0; i < count; i++) {
            float x0 = first + i * pitch, x1 = x0 + tube;
            p.box(x0, y0, 0.5f, x1, y1, socket, brass, 0xFFFFFFFF, light);
        }
        // characters float in the middle of each tube, readable from either side: standing
        // and facing the player on floors and ceilings, read end-on through the glass
        // (like a top-view tube) on walls, where the player looks straight at the face
        float lineHeight = 2.4f;
        for (int i = 0; i < count; i++) {
            if (glyphs[i].isBlank())
                continue;
            String glyph = glyphs[i];
            float x0 = first + i * pitch;
            float textWidth = font.width(glyph) * lineHeight / font.lineHeight;
            float textX = element.x() + x0 + (tube - textWidth) / 2, midY = element.y() + (y0 + y1) / 2;
            if (onWall)
                p.floatingText(font, glyph, textX, midY, (socket + h) / 2, lineHeight, StyleColor.NIXIE_GLOW.argb(),
                        ComponentPainter.FULL_BRIGHT);
            else
                p.standingText(font, glyph, textX, midY, (socket + h) / 2, lineHeight, StyleColor.NIXIE_GLOW.argb(),
                        ComponentPainter.FULL_BRIGHT, hanging);
        }
        // the glass last and see-through, from the socket to the top
        p.translucent(true);
        for (int i = 0; i < count; i++) {
            float x0 = first + i * pitch, x1 = x0 + tube;
            p.box(x0, y0, socket, x1, y1, h, component, StyleColor.NIXIE_GLASS.argb(), light);
        }
        p.translucent(false);
    }

    /** No bezel: the board's own stripes run down its sides, as on Create's block. One line of text per flap row. */
    private void displayBoard(ComponentPainter p, Font font, T panel, DisplayBoardElement board) {
        float w = board.width(), d = board.depth(), h = board.height();
        p.displayBoard(w, d, h, board.rows(), boardFront, light);
        float rowDepth = d / board.rows(), room = w - 2 * BOARD_MARGIN;
        for (int row = 0; row < board.rows(); row++) {
            if (board.line(row) == ReadoutElement.NO_LINE)
                continue;
            String text = panel.displayLine(board.line(row)).getString().trim();
            if (text.isEmpty())
                continue;
            float lineHeight = Math.max(BOARD_LINE_MIN,
                    Math.min(BOARD_LINE, room * font.lineHeight / font.width(text)));
            int columns = (int) (room * font.lineHeight / lineHeight);
            if (font.width(text) > columns)
                text = font.plainSubstrByWidth(text, columns - font.width("…")) + "…";
            float y = board.y() + row * rowDepth + (rowDepth - lineHeight * ComponentPainter.GLYPH_HEIGHT) / 2;
            p.faceText(font, text, board.x() + BOARD_MARGIN, y, h + LIFT, lineHeight, StyleColor.BOARD_TEXT.argb(), light);
        }
    }

    /** One font line per text line of the footprint; nothing is drawn past the label's width. */
    private void label(ComponentPainter p, Font font, LabelElement label) {
        float lineHeight = label.lineHeight();
        float lift = LIFT;
        if (label.hasBackplate()) {
            // the plate lies on the face under the text: border, then the colour, then a rivet in each corner
            float x0 = 0, y0 = 0, x1 = label.width(), y1 = label.depth();
            float border = LabelElement.PLATE_BORDER, rivet = LabelElement.PLATE_RIVET;
            int plateLight = label.glow() == LabelElement.Glow.PLATE ? ComponentPainter.FULL_BRIGHT : light;
            p.plate(x0, y0, x1, y1, LIFT, brass, WHITE, plateLight);
            p.plate(x0 + border, y0 + border, x1 - border, y1 - border, 2 * LIFT, component,
                    0xFF000000 | McCompat.dyeRgb(label.plateColor()), plateLight);
            float inset = border + 0.05f;
            for (int corner = 0; corner < 4; corner++) {
                float rx = (corner & 1) == 0 ? x0 + inset : x1 - inset - rivet;
                float ry = (corner & 2) == 0 ? y0 + inset : y1 - inset - rivet;
                p.plate(rx, ry, rx + rivet, ry + rivet, 3 * LIFT, brass, WHITE, plateLight);
            }
            lift = 4 * LIFT;
        }
        int row = 0;
        for (String line : LabelText.lines(font, label)) {
            float textWidth = font.width(line) * lineHeight / font.lineHeight;
            float x = switch (label.alignment()) {
                case LEFT -> label.x() + label.textMargin();
                case RIGHT -> label.x() + label.width() - textWidth - label.textMargin();
                case CENTER -> label.x() + (label.width() - textWidth) / 2f;
            };
            // a font line includes descender space: nudge glyphs to sit centred
            p.faceText(font, line, x, label.y() + label.platePad() + (row + 0.12f) * lineHeight, lift, lineHeight,
                    0xFF000000 | label.color(), label.glowing() ? ComponentPainter.FULL_BRIGHT : light);
            row++;
        }
    }
}
