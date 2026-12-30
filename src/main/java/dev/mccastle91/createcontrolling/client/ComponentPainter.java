package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.PanelFaceGeometry;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Draws component geometry on a console face. Coordinates are face pixels:
 * x right, y down the slope towards the player, z out of the face. A small
 * transform stack places rotated parts (knob bodies, lever sticks, hinged
 * covers). Boxes are block-atlas textured, shaded like block faces by their
 * real normal, so components sit in the world like part of the block.
 */
public final class ComponentPainter {

    public static final int FULL_BRIGHT = 0xF000F0;

    public static final ResourceLocation COMPONENT = McCompat.id("create_controlling", "block/component");
    public static final ResourceLocation IRON = McCompat.id("create", "block/industrial_iron_block");
    public static final ResourceLocation BOARD_FRONT = McCompat.id("create", "block/flap_display_front");
    /**
     * The actor switch's own sheet: the arrows of Create's Contraption Controls alone, in white, to be
     * tinted, and the dark face of its button (see tools/actor_switch.py).
     */
    public static final ResourceLocation ACTOR_SWITCH = McCompat.id("create_controlling", "block/actor_switch");

    private static final float PX = 1 / 16f;

    private final PanelFaceGeometry face;
    private final Matrix4f pose;
    private final MultiBufferSource buffers;
    private final Deque<Matrix4f> stack = new ArrayDeque<>();
    private Matrix4f local = new Matrix4f();
    private RenderType renderType = RenderType.solid();

    public ComponentPainter(PanelFaceGeometry face, Matrix4f pose, MultiBufferSource buffers) {
        this.face = face;
        this.pose = pose;
        this.buffers = buffers;
    }

    /** The sprite for a texture named as "namespace:path" (as ConsoleCasing names its textures). */
    public static TextureAtlasSprite sprite(String texture) {
        int colon = texture.indexOf(':');
        return sprite(McCompat.id(texture.substring(0, colon), texture.substring(colon + 1)));
    }

    public static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    // --- Transform stack -------------------------------------------------------

    public void push() {
        stack.push(new Matrix4f(local));
    }

    public void pop() {
        local = stack.pop();
    }

    /** Back to the face's own frame and solid drawing, whatever was pushed: between parts drawn by other code. */
    public void reset() {
        stack.clear();
        local = new Matrix4f();
        renderType = RenderType.solid();
    }

    public void translate(float x, float y, float z) {
        local.translate(x, y, z);
    }

    /** Clockwise as seen from above the face, 0° pointing at the far edge. */
    public void rotateZ(float degrees) {
        local.rotateZ((float) Math.toRadians(degrees));
    }

    /** Positive tips +z towards the far edge (-y). */
    public void rotateX(float degrees) {
        local.rotateX((float) Math.toRadians(degrees));
    }

    /**
     * Draws following boxes as see-through glass (alpha from the colour), or
     * back to solid. Glass writes no depth, so text inside it still shows.
     */
    public void translucent(boolean on) {
        renderType = on ? CCRenderTypes.GLASS : RenderType.solid();
    }

    /**
     * Draws following quads with the clear texels of their texture left out
     * (an arrow with nothing around it), or back to solid.
     */
    public void cutout(boolean on) {
        renderType = on ? RenderType.cutout() : RenderType.solid();
    }

    // --- Geometry ------------------------------------------------------------

    public void box(float x0, float y0, float z0, float x1, float y1, float z1,
                    TextureAtlasSprite sprite, int argb, int light) {
        float w = x1 - x0, d = y1 - y0, h = z1 - z0;
        Vector3f ex = new Vector3f(w, 0, 0), ey = new Vector3f(0, d, 0), ez = new Vector3f(0, 0, h);
        // top, bottom
        face(new Vector3f(x0, y0, z1), ex, ey, new Vector3f(0, 0, 1), sprite, argb, light);
        face(new Vector3f(x0, y0, z0), ex, ey, new Vector3f(0, 0, -1), sprite, argb, light);
        // far (-y), near (+y)
        face(new Vector3f(x0, y0, z0), ex, ez, new Vector3f(0, -1, 0), sprite, argb, light);
        face(new Vector3f(x0, y1, z0), ex, ez, new Vector3f(0, 1, 0), sprite, argb, light);
        // left (-x), right (+x)
        face(new Vector3f(x0, y0, z0), ey, ez, new Vector3f(-1, 0, 0), sprite, argb, light);
        face(new Vector3f(x1, y0, z0), ey, ez, new Vector3f(1, 0, 0), sprite, argb, light);
    }

    /**
     * A bar along y that changes size on its way: {@code half} px to either side
     * of x = 0 and from {@code low} to {@code high} off the face, at each end.
     */
    void taper(float y0, float half0, float low0, float high0, float y1, float half1, float low1, float high1,
               TextureAtlasSprite sprite, int argb, int light) {
        // each end's corners in order round it, so that corner i of one end faces corner i of the other
        float[][] far = { { -half0, y0, low0 }, { half0, y0, low0 }, { half0, y0, high0 }, { -half0, y0, high0 } };
        float[][] near = { { -half1, y1, low1 }, { half1, y1, low1 }, { half1, y1, high1 }, { -half1, y1, high1 } };
        flat(far[0], far[1], far[2], far[3], sprite, argb, light);
        flat(near[1], near[0], near[3], near[2], sprite, argb, light);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            flat(far[next], far[i], near[i], near[next], sprite, argb, light);
        }
    }

    /** A quad through four points {x, y, z}, counter-clockwise as seen from the side it faces. */
    private void flat(float[] a, float[] b, float[] c, float[] d, TextureAtlasSprite sprite, int argb, int light) {
        Vector3f[] corners = { new Vector3f(a), new Vector3f(b), new Vector3f(c), new Vector3f(d) };
        Vector3f along = new Vector3f(corners[1]).sub(corners[0]), across = new Vector3f(corners[3]).sub(corners[0]);
        float u = Math.min(along.length(), 16f), v = Math.min(across.length(), 16f);
        quad(corners, along.cross(across, new Vector3f()), new float[] { 0, u, u, 0 }, new float[] { 0, 0, v, v }, sprite, argb, light);
    }

    /** A flat rectangle at height {@code z}, facing out of the face. */
    public void plate(float x0, float y0, float x1, float y1, float z, TextureAtlasSprite sprite, int argb, int light) {
        face(new Vector3f(x0, y0, z), new Vector3f(x1 - x0, 0, 0), new Vector3f(0, y1 - y0, 0),
                new Vector3f(0, 0, 1), sprite, argb, light);
    }

    /**
     * A flat convex polygon at height {@code z}: points {x, y} (face px) in
     * order round it, 3 to 5 of them (a rectangle cut by a straight line, see
     * {@code FacePaint#clip}), drawn as quads with a doubled point where
     * needed. The sprite is laid as {@link #plate} lays it, from the smallest
     * x and y.
     */
    public void polygon(float[][] points, float z, TextureAtlasSprite sprite, int argb, int light) {
        if (points.length < 3)
            return;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        for (float[] p : points) {
            minX = Math.min(minX, p[0]);
            minY = Math.min(minY, p[1]);
        }
        // a fan from the first point, two triangles to a quad
        for (int i = 1; i + 1 < points.length; i += 2) {
            float[][] quad = { points[0], points[i], points[i + 1], points[Math.min(i + 2, points.length - 1)] };
            Vector3f[] corners = new Vector3f[4];
            float[] us = new float[4], vs = new float[4];
            for (int k = 0; k < 4; k++) {
                corners[k] = new Vector3f(quad[k][0], quad[k][1], z);
                us[k] = Math.min(quad[k][0] - minX, 16f);
                vs[k] = Math.min(quad[k][1] - minY, 16f);
            }
            quad(corners, new Vector3f(0, 0, 1), us, vs, sprite, argb, light);
        }
    }

    /**
     * A flat rectangle at height {@code z} showing part of a texture: sprite
     * px ({@code u0}, {@code v0}) at its far left corner, ({@code u1}, {@code v1})
     * at its near right one.
     */
    public void textured(float x0, float y0, float x1, float y1, float z, TextureAtlasSprite sprite,
                         float u0, float v0, float u1, float v1, int argb, int light) {
        mapped(new Vector3f(x0, y0, z), new Vector3f(x1 - x0, 0, 0), new Vector3f(0, y1 - y0, 0), new Vector3f(0, 0, 1),
                new float[] { u0, u1, u1, u0 }, new float[] { v0, v0, v1, v1 }, sprite, argb, light);
    }

    /**
     * An item lying flat on the part, centred on ({@code x}, {@code y}) at
     * height {@code z} and about {@code size} px across, its top towards the
     * far edge: drawn as Create draws a filter's item on its block, pressed
     * nearly flat so a block item doesn't stand out of the part.
     */
    public void item(net.minecraft.world.item.ItemStack stack, float x, float y, float z, float size, int light) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 at = toBlock(new Vector3f(x, y, z));
        // the item's front faces -z, as in an item frame: so -z points out of the face, and x and y follow
        Vec3 right = face.u().scale(-1), up = face.v().scale(-1), back = face.normal().scale(-1);
        Matrix4f turned = new Matrix4f(pose)
                .translate((float) at.x, (float) at.y, (float) at.z)
                .mul(new Matrix4f(
                        (float) right.x, (float) right.y, (float) right.z, 0,
                        (float) up.x, (float) up.y, (float) up.z, 0,
                        (float) back.x, (float) back.y, (float) back.z, 0,
                        0, 0, 0, 1));
        // flat items fill the model's whole square, block items half of it
        boolean block = mc.getItemRenderer().getModel(stack, mc.level, null, 0).isGui3d();
        float k = size * PX * (block ? 2 : 1);
        com.mojang.blaze3d.vertex.PoseStack poses = new com.mojang.blaze3d.vertex.PoseStack();
        turned.normalize3x3(poses.last().normal());
        poses.last().pose().set(turned.scale(k, k, k / 32));
        mc.getItemRenderer().renderStatic(stack, net.minecraft.world.item.ItemDisplayContext.FIXED, light,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, poses, buffers, mc.level, 0);
    }

    /**
     * A slab dressed like Create's display board, {@code w} by {@code d} and
     * {@code h} tall from the face, at Create's own texel size: one texel of
     * its front texture to the px. That texture is two flap rows of eight
     * texels; a row here is as deep as the slab gives it (three px), so it
     * takes the top of a flap row: the bright line, the flap, the dark gap
     * under it. The same texels run on down the sides, and the far and near
     * edges take the dark lines that border a flap row.
     */
    public void displayBoard(float w, float d, float h, int rows, TextureAtlasSprite front, int light) {
        int white = 0xFFFFFFFF;
        float across = Math.min(w, 16f), rowDepth = d / rows;
        float[] along = { 0, across, across, 0 };
        for (int row = 0; row < rows; row++) {
            float y = row * rowDepth, v = 1 + 8 * (row % 2);
            float[] vs = { v, v, v + rowDepth, v + rowDepth };
            mapped(new Vector3f(0, y, h), new Vector3f(w, 0, 0), new Vector3f(0, rowDepth, 0), new Vector3f(0, 0, 1),
                    along, vs, front, white, light);
            // the sides fold down from the top's first and last texels
            mapped(new Vector3f(0, y, 0), new Vector3f(0, 0, h), new Vector3f(0, rowDepth, 0), new Vector3f(-1, 0, 0),
                    new float[] { h, 0, 0, h }, vs, front, white, light);
            mapped(new Vector3f(w, y, 0), new Vector3f(0, 0, h), new Vector3f(0, rowDepth, 0), new Vector3f(1, 0, 0),
                    new float[] { across - h, across, across, across - h }, vs, front, white, light);
        }
        mapped(new Vector3f(0, 0, 0), new Vector3f(w, 0, 0), new Vector3f(0, 0, h), new Vector3f(0, -1, 0),
                along, new float[] { h, h, 0, 0 }, front, white, light);
        mapped(new Vector3f(0, d, 0), new Vector3f(w, 0, 0), new Vector3f(0, 0, h), new Vector3f(0, 1, 0),
                along, new float[] { 8, 8, 8 - h, 8 - h }, front, white, light);
    }

    private void face(Vector3f corner, Vector3f e1, Vector3f e2, Vector3f normal,
                      TextureAtlasSprite sprite, int argb, int light) {
        float uSpan = Math.min(e1.length(), 16f), vSpan = Math.min(e2.length(), 16f);
        mapped(corner, e1, e2, normal, new float[] { 0, uSpan, uSpan, 0 }, new float[] { 0, 0, vSpan, vSpan },
                sprite, argb, light);
    }

    /** One quad; {@code us} and {@code vs} are sprite px at corner, +e1, +e1+e2 and +e2. */
    private void mapped(Vector3f corner, Vector3f e1, Vector3f e2, Vector3f normal, float[] us, float[] vs,
                        TextureAtlasSprite sprite, int argb, int light) {
        quad(new Vector3f[] { new Vector3f(corner), new Vector3f(corner).add(e1),
                new Vector3f(corner).add(e1).add(e2), new Vector3f(corner).add(e2) }, normal, us, vs, sprite, argb, light);
    }

    /** One quad through four points (face px, in order round it; the last may repeat the third). */
    private void quad(Vector3f[] corners, Vector3f normal, float[] us, float[] vs,
                      TextureAtlasSprite sprite, int argb, int light) {
        Vec3[] p = { toBlock(corners[0]), toBlock(corners[1]), toBlock(corners[2]), toBlock(corners[3]) };
        Vector3f fn = local.transformDirection(new Vector3f(normal)).normalize();
        Vec3 n = face.u().scale(fn.x).add(face.v().scale(fn.y)).add(face.normal().scale(fn.z)).normalize();

        int[] order = { 0, 1, 2, 3 };
        Vec3 winding = p[1].subtract(p[0]).cross(p[3].subtract(p[0]));
        if (winding.dot(n) < 0)
            order = new int[] { 0, 3, 2, 1 };

        int shaded = shade(argb, n);
        var consumer = buffers.getBuffer(renderType);
        for (int i : order)
            ClientCompat.blockVertex(consumer, pose, (float) p[i].x, (float) p[i].y, (float) p[i].z, shaded,
                    ClientCompat.spriteU(sprite, us[i]), ClientCompat.spriteV(sprite, vs[i]), light,
                    (float) n.x, (float) n.y, (float) n.z);
    }

    private Vec3 toBlock(Vector3f facePx) {
        local.transformPosition(facePx);
        return face.point(facePx.x, facePx.y, facePx.z);
    }

    /** Block-face style directional shading: top full, sides 0.8/0.6, bottom 0.5. */
    private static int shade(int argb, Vec3 n) {
        double k = Math.min(1.0, n.x * n.x * 0.6 + n.y * n.y * ((3 + n.y) / 4) + n.z * n.z * 0.8);
        int r = (int) (((argb >> 16) & 0xFF) * k);
        int g = (int) (((argb >> 8) & 0xFF) * k);
        int b = (int) ((argb & 0xFF) * k);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    // --- Text ----------------------------------------------------------------

    /**
     * Text lying on the face, its top-left at face px ({@code x}, {@code y}),
     * glyphs {@code lineHeight} px per font line.
     */
    public void faceText(Font font, String text, float x, float y, float lift, float lineHeight, int argb, int light) {
        Vec3 origin = face.point(x, y, lift);
        Vec3 into = face.u().cross(face.v());
        text(font, text, origin, face.u(), face.v(), into, lineHeight, argb, light);
    }

    /**
     * Text standing up from the face (a nixie digit), its glyphs' visible
     * height centred on {@code mid} px off the face, at depth {@code y}; it
     * shows from both sides, mirrored from behind like a real filament.
     *
     * Standing on a floor or wall it faces down the design (+y, towards the
     * player) and reads upright with its top away from the face. Hanging from
     * a ceiling the player sits up the design (-y) and "up" is towards the
     * face, so it is turned half a turn about x: facing -y, top at the face.
     */
    public void standingText(Font font, String text, float x, float y, float mid, float lineHeight,
                             int argb, int light, boolean hanging) {
        float half = lineHeight * GLYPH_HEIGHT / 2;
        Vec3 out = face.normal();
        Vec3 origin = face.point(x, y, hanging ? mid - half : mid + half);
        Vec3 down = hanging ? out : out.scale(-1);
        Vec3 into = hanging ? face.v() : face.v().scale(-1);
        text(font, text, origin, face.u(), down, into, lineHeight, argb, light, new DoubleSidedBuffers(buffers));
    }

    /**
     * Text floating parallel to the face, {@code lift} px off it and facing
     * out (a nixie digit read end-on, as on a wall console): its glyphs'
     * visible height centred on design depth {@code midY}, shown from both
     * sides like {@link #standingText}.
     */
    public void floatingText(Font font, String text, float x, float midY, float lift, float lineHeight,
                             int argb, int light) {
        Vec3 origin = face.point(x, midY - lineHeight * GLYPH_HEIGHT / 2, lift);
        text(font, text, origin, face.u(), face.v(), face.u().cross(face.v()), lineHeight, argb, light,
                new DoubleSidedBuffers(buffers));
    }

    /** Visible glyph height as a fraction of a font line (a line includes spacing below). */
    public static final float GLYPH_HEIGHT = 0.8f;

    private void text(Font font, String text, Vec3 origin, Vec3 xAxis, Vec3 yAxis, Vec3 zAxis,
                      float lineHeight, int argb, int light) {
        text(font, text, origin, xAxis, yAxis, zAxis, lineHeight, argb, light, buffers);
    }

    private void text(Font font, String text, Vec3 origin, Vec3 xAxis, Vec3 yAxis, Vec3 zAxis,
                      float lineHeight, int argb, int light, MultiBufferSource target) {
        float k = lineHeight / font.lineHeight * PX;
        Matrix4f m = new Matrix4f(pose)
                .translate((float) origin.x, (float) origin.y, (float) origin.z)
                .mul(new Matrix4f(
                        (float) xAxis.x, (float) xAxis.y, (float) xAxis.z, 0,
                        (float) yAxis.x, (float) yAxis.y, (float) yAxis.z, 0,
                        (float) zAxis.x, (float) zAxis.y, (float) zAxis.z, 0,
                        0, 0, 0, 1))
                .scale(k, k, k);
        font.drawInBatch(text, 0, 0, argb, false, m, target, Font.DisplayMode.NORMAL, 0, light);
    }
}
