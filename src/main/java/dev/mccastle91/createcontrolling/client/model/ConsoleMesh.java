package dev.mccastle91.createcontrolling.client.model;

import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import dev.mccastle91.createcontrolling.client.ClientCompat;
import dev.mccastle91.createcontrolling.panel.CabinetGeometry;
import dev.mccastle91.createcontrolling.panel.CabinetKind;
import dev.mccastle91.createcontrolling.panel.DoorStyle;
import dev.mccastle91.createcontrolling.panel.ConsoleOrientation;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelFaceGeometry;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a console body as baked quads: the sloped wedge in model space
 * (see {@link ConsoleOrientation}), rotated into its placement. The sides,
 * back and bottom wear the casing texture; the face is a control plate inside
 * a 1 px frame sampled from the casing's own border, both at one texel to the
 * px however long the slope makes the face. Frame edges that meet an
 * identical neighbour are replaced by plate, so a group of consoles reads as
 * one framed surface (the inner corner of an L keeps its frame pixel). Where
 * the casing has Create connected textures, the outer walls of joined
 * consoles use them too, so a row's back reads as one casing.
 *
 * A copycat console swaps the casing texture for a {@link Skin}: the textures
 * of the block it copies, each wedge face taking those of the world side it
 * points to. The plate stays the plate.
 *
 * A cabinet (see {@link CabinetKind}) is the same flat console with its walls
 * carried up past the plate to the cabinet's front: a rim around a recess,
 * where an ordinary console has the frame of its face, and the doors that
 * shut it, drawn shut or swung open (see {@link CabinetGeometry}).
 *
 * Quads are packed directly in the vanilla BLOCK vertex layout, which is the
 * same on 1.20.1 and 1.21.1, and lit by the normal chunk pipeline.
 */
public final class ConsoleMesh {

    /** Band of the casing texture used as frame colour: its second row/column. */
    private static final float FRAME_BAND_MIN = 1f;
    private static final float FRAME_BAND_MAX = 2f;

    public record Connections(boolean n, boolean s, boolean w, boolean e,
                              boolean ne, boolean nw, boolean se, boolean sw) {

        public static final Connections NONE = new Connections(false, false, false, false, false, false, false, false);

        public static Connections of(@Nullable BlockState state) {
            if (state == null || !(state.getBlock() instanceof PanelBlock))
                return NONE;
            return new Connections(PanelBlock.connected(state, PanelBlock.CONNECT_N), PanelBlock.connected(state, PanelBlock.CONNECT_S),
                    PanelBlock.connected(state, PanelBlock.CONNECT_W), PanelBlock.connected(state, PanelBlock.CONNECT_E),
                    PanelBlock.connected(state, PanelBlock.DIAG_NE), PanelBlock.connected(state, PanelBlock.DIAG_NW),
                    PanelBlock.connected(state, PanelBlock.DIAG_SE), PanelBlock.connected(state, PanelBlock.DIAG_SW));
        }
    }

    /**
     * The quads of one console. The bottom covers its whole block face, so it
     * is culled against the supporting block like any full face.
     */
    public record Mesh(List<BakedQuad> quads, Direction bottomSide, List<BakedQuad> bottom) {
    }

    /**
     * One texture layer of a copied block's face (grass has two on its sides), with its tint index.
     *
     * @param map how the block's model lays that texture on the side (see {@link SkinMapping}),
     *            or null to spread the whole sprite over it
     */
    public record Layer(TextureAtlasSprite sprite, int tintIndex, @Nullable float[] map) {

        public Layer(TextureAtlasSprite sprite, int tintIndex) {
            this(sprite, tintIndex, null);
        }
    }

    /**
     * What makes a console a cabinet.
     *
     * @param trim      the metal of the door handles: the casing's trim, as on the parts
     * @param windowed  whether the doors are glazed: a frame around a pane of {@code glass}
     * @param drawGlass whether this mesh is for a render layer the glass is drawn in
     * @param lock      whether a lock is fitted: its plate shows under the handle of one leaf
     */
    public record Cabinet(CabinetKind kind, DoorStyle doors, boolean open, TextureAtlasSprite trim,
                          boolean windowed, TextureAtlasSprite glass, boolean drawGlass, boolean lock) {
    }

    /**
     * A place on the surface a block's consoles stand on, block px, where the
     * walls of two of them that both face {@code side} meet end to end. The
     * casing runs through there as on one wall (see {@link #framedWall}).
     */
    public record Seam(Direction side, int x, int y, int z) {
    }

    /** One of the consoles sharing a block, as {@link #seams} takes it; {@code casing} null for one in a copied block's skin. */
    public record Body(ConsoleOrientation orientation, ConsoleShape shape, Connections connections,
                       @Nullable CornerMesh.Corner corner, @Nullable Object casing) {
    }

    /**
     * For each of a block's consoles, the seams its walls have with the
     * others': where both have a wall end, in the same casing and at the same
     * height. Where one is taller it keeps its border, or its end would stand
     * over the other without one.
     */
    public static List<java.util.Set<Seam>> seams(List<Body> bodies) {
        List<java.util.Map<Seam, Double>> ends = new ArrayList<>();
        for (Body body : bodies)
            ends.add(body.casing() == null ? java.util.Map.of() : wallEnds(body));
        List<java.util.Set<Seam>> all = new ArrayList<>();
        for (int i = 0; i < bodies.size(); i++) {
            java.util.Set<Seam> met = new java.util.HashSet<>();
            for (int j = 0; j < bodies.size(); j++) {
                if (i == j || !java.util.Objects.equals(bodies.get(i).casing(), bodies.get(j).casing()))
                    continue;
                java.util.Map<Seam, Double> others = ends.get(j);
                ends.get(i).forEach((seam, height) -> {
                    if (others.containsKey(seam) && Math.abs(others.get(seam) - height) < 1e-3)
                        met.add(seam);
                });
            }
            all.add(java.util.Set.copyOf(met));
        }
        return all;
    }

    /** The ends of a console's walls that are shorter than the block, with the wall's height there, blocks. */
    private static java.util.Map<Seam, Double> wallEnds(Body body) {
        ConsoleMesh mesh = new ConsoleMesh(body.orientation(), body.shape());
        mesh.ends = new java.util.HashMap<>();
        if (body.corner() != null)
            CornerMesh.walls(mesh, body.corner().geometry(body.shape()), body.connections(), null);
        else
            mesh.body(body.shape(), body.connections(), null);
        return mesh.ends;
    }

    private Seam seam(Vec3 modelNormal, Vec3 modelPoint) {
        Vec3 side = orientation.rotate(modelNormal), at = orientation.apply(modelPoint).scale(16);
        return new Seam(Direction.getNearest(side.x, side.y, side.z),
                (int) Math.round(at.x), (int) Math.round(at.y), (int) Math.round(at.z));
    }

    /** Lightmap value baked into a quad that glows whatever the light around it (magma, a lit lamp). */
    private static final int FULL_BRIGHT = 0xF000F0;

    /** What a copied block shows on each side of the world, bottom layer first. */
    public interface Skin {
        List<Layer> layers(Direction worldSide);
    }

    private final ConsoleOrientation orientation;
    /** The face being drawn: the console's, or the side of a corner being drawn (see {@link CornerMesh}). */
    private PanelFaceGeometry face;
    /**
     * {a, b, c}: the face's quads are cut to {@code a·x + b·y + c >= 0} (design
     * px), the crease of the corner side being drawn; null for no cut.
     */
    @Nullable
    private float[] clip;
    private final List<BakedQuad> quads = new ArrayList<>();
    private final List<BakedQuad> bottom = new ArrayList<>();
    private List<BakedQuad> target = quads;
    /** Connected-texture sheet index for the quad being emitted, or -1 for the plain sprite. */
    private int ctIndex = -1;
    @Nullable
    private CTSpriteShiftEntry ct;
    /** The face's extent down the slope, design px: the design area is 0-16, a slope adds a margin at each end. */
    private float plateTop = 0, plateBottom = 16;
    /** The copied block's textures, drawn wherever the casing's would be; null for a console in its casing. */
    @Nullable
    private Skin skin;
    /** Whether the console's own textures (plate, casing) are drawn; false leaves only the skin's. */
    private boolean ownTextures = true;
    /** Lightmap baked into the skin's quads: {@link #FULL_BRIGHT} for a copied block that glows, else 0. */
    private int skinLight;
    private TextureAtlasSprite plateSprite;
    /** The world side whose skin the quads being emitted take, or null for the one each faces. */
    @Nullable
    private Direction skinSide;
    /** The open door leaf being emitted, or null: its skin is laid where the leaf is when shut. */
    @Nullable
    private CabinetGeometry.Leaf openLeaf;
    /** Where the next quad's corners take a copied block's texture from (model space), or null for where they are. */
    @Nullable
    private Vec3[] skinAt;
    /** The recess and doors to build around the face, or null for an ordinary console. */
    @Nullable
    private Cabinet cabinet;

    /** Where this console's walls go on into those of others in its block. */
    private java.util.Set<Seam> seams = java.util.Set.of();
    /** Set while only the ends of the walls are asked for (see {@link #wallEnds}): nothing is drawn then. */
    @Nullable
    private java.util.Map<Seam, Double> ends;

    private ConsoleMesh(ConsoleOrientation orientation, ConsoleShape shape) {
        this.orientation = orientation;
        this.face = PanelFaceGeometry.model(shape);
    }

    public static Mesh build(ConsoleOrientation orientation, ConsoleShape shape, Connections c,
                             TextureAtlasSprite casing, @Nullable CTSpriteShiftEntry casingCt,
                             TextureAtlasSprite plate) {
        return build(orientation, shape, c, casing, casingCt, plate, null, true, false, null);
    }

    /**
     * @param skin        the copied block's textures in place of the casing's, or null
     * @param ownTextures false to leave out everything but the skin: the pass for a
     *                    render layer only the copied block draws in
     * @param glowingSkin true if the copied block draws at full brightness whatever the light
     */
    public static Mesh build(ConsoleOrientation orientation, ConsoleShape shape, Connections c,
                             TextureAtlasSprite casing, @Nullable CTSpriteShiftEntry casingCt,
                             TextureAtlasSprite plate, @Nullable Skin skin, boolean ownTextures, boolean glowingSkin) {
        return build(orientation, shape, c, casing, casingCt, plate, skin, ownTextures, glowingSkin, null);
    }

    /** @param cabinet the recess and doors of a cabinet, whose {@code shape} is the flat console inside; or null */
    public static Mesh build(ConsoleOrientation orientation, ConsoleShape shape, Connections c,
                             TextureAtlasSprite casing, @Nullable CTSpriteShiftEntry casingCt,
                             TextureAtlasSprite plate, @Nullable Skin skin, boolean ownTextures, boolean glowingSkin,
                             @Nullable Cabinet cabinet) {
        return build(orientation, shape, c, casing, casingCt, plate, skin, ownTextures, glowingSkin, cabinet, null);
    }

    /** @param corner what makes the console a corner (see {@link CornerMesh}), or null; never with a cabinet */
    public static Mesh build(ConsoleOrientation orientation, ConsoleShape shape, Connections c,
                             TextureAtlasSprite casing, @Nullable CTSpriteShiftEntry casingCt,
                             TextureAtlasSprite plate, @Nullable Skin skin, boolean ownTextures, boolean glowingSkin,
                             @Nullable Cabinet cabinet, @Nullable CornerMesh.Corner corner) {
        return build(orientation, shape, c, casing, casingCt, plate, skin, ownTextures, glowingSkin, cabinet, corner, java.util.Set.of());
    }

    /** @param seams where its walls go on into those of others in the block (see {@link #seams}) */
    public static Mesh build(ConsoleOrientation orientation, ConsoleShape shape, Connections c,
                             TextureAtlasSprite casing, @Nullable CTSpriteShiftEntry casingCt,
                             TextureAtlasSprite plate, @Nullable Skin skin, boolean ownTextures, boolean glowingSkin,
                             @Nullable Cabinet cabinet, @Nullable CornerMesh.Corner corner, java.util.Set<Seam> seams) {
        ConsoleMesh mesh = new ConsoleMesh(orientation, shape);
        mesh.seams = seams;
        mesh.cabinet = cabinet;
        mesh.skinLight = glowingSkin ? FULL_BRIGHT : 0;
        mesh.ct = skin == null ? casingCt : null;
        mesh.skin = skin;
        mesh.ownTextures = ownTextures;
        mesh.plateSprite = plate;
        if (corner != null && cabinet == null) {
            CornerMesh.build(mesh, corner.geometry(shape), corner, c, casing, plate);
            return new Mesh(List.copyOf(mesh.quads), orientation.rotate(Direction.DOWN), List.copyOf(mesh.bottom));
        }
        if (cabinet != null)
            mesh.cabinetBody(cabinet.kind(), c, casing);
        else
            mesh.body(shape, c, casing);
        // the sloped face is the block's top, however steep
        mesh.skinSide = orientation.rotate(Direction.UP);
        mesh.face(shape, c, casing, plate);
        if (cabinet != null) {
            mesh.skinSide = null;
            mesh.rim(cabinet.kind(), c, casing);
            mesh.doors(cabinet, c, casing);
        }
        return new Mesh(List.copyOf(mesh.quads), orientation.rotate(Direction.DOWN), List.copyOf(mesh.bottom));
    }

    // --- Body ----------------------------------------------------------------

    private void body(ConsoleShape shape, Connections c, TextureAtlasSprite casing) {
        // model-space edge heights: far edge at z = z0, near edge at z = z1 (0 and 1 but on a half panel)
        double b = shape.farHeight() / 16.0;
        double f = shape.nearHeight() / 16.0;
        double z0 = shape.zStart(), z1 = shape.zEnd();
        // texture u along z, as the block's own: a half panel shows the half of the casing it covers
        float u0 = (float) (z0 * 16), u1 = (float) (z1 * 16);
        // a half panel's bottom doesn't cover its block face, so it is never culled
        target = shape.isPartial() ? quads : bottom;
        quad(casing, new Vec3(0, -1, 0),
                p(0, 0, z0), 0, u0, p(1, 0, z0), 16, u0, p(1, 0, z1), 16, u1, p(0, 0, z1), 0, u1);
        target = quads;
        // walls: u = 0 is each quad's texture-left, so that side's neighbour is "left"
        // back (far edge); either end is absent where the console has a knife edge
        connect(c.e(), c.w());
        if (!c.n() && b > 1e-4)
            quad(casing, new Vec3(0, 0, -1),
                    p(1, 0, z0), 0, 16, p(0, 0, z0), 16, 16, p(0, b, z0), 16, side(b), p(1, b, z0), 0, side(b));
        // front (near edge)
        connect(c.w(), c.e());
        if (!c.s() && f > 1e-4)
            quad(casing, new Vec3(0, 0, 1),
                    p(0, 0, z1), 0, 16, p(1, 0, z1), 16, 16, p(1, f, z1), 16, side(f), p(0, f, z1), 0, side(f));
        // sides: trapezoids following the slope (they only join on flat consoles)
        // (a half panel's are half a block long: framedWall keeps the casing's border at both ends)
        connect(c.n(), c.s());
        if (!c.w())
            framedWall(casing, new Vec3(-1, 0, 0), p(0, 0, z0), p(0, 0, z1), b, f, u0, u1, u0, u1);
        connect(c.s(), c.n());
        if (!c.e())
            framedWall(casing, new Vec3(1, 0, 0), p(1, 0, z1), p(1, 0, z0), f, b, 16 - u1, 16 - u0, 16 - u1, 16 - u0);
        ctIndex = -1;
    }

    /**
     * A cabinet's body: walls as high as its front, not its plate. A wall
     * lower than the block (the surface cabinet's) takes the casing's top half
     * rows for its upper half and the bottom rows for its lower half, so the
     * casing's border runs all the way round it.
     */
    private void cabinetBody(CabinetKind kind, Connections c, TextureAtlasSprite casing) {
        float front = kind.frontHeight();
        target = bottom;
        quad(casing, new Vec3(0, -1, 0),
                p(0, 0, 0), 0, 0, p(1, 0, 0), 16, 0, p(1, 0, 1), 16, 16, p(0, 0, 1), 0, 16);
        target = quads;
        connect(c.e(), c.w());
        if (!c.n())
            cabinetWall(casing, new Vec3(0, 0, -1), 1, 0, 0, 0, front);
        connect(c.w(), c.e());
        if (!c.s())
            cabinetWall(casing, new Vec3(0, 0, 1), 0, 1, 1, 1, front);
        connect(c.n(), c.s());
        if (!c.w())
            cabinetWall(casing, new Vec3(-1, 0, 0), 0, 0, 0, 1, front);
        connect(c.s(), c.n());
        if (!c.e())
            cabinetWall(casing, new Vec3(1, 0, 0), 1, 1, 1, 0, front);
        ctIndex = -1;
    }

    /** One outer wall from (xa, za), the texture's left, to (xb, zb), in two bands (see {@link #cabinetBody}). */
    private void cabinetWall(TextureAtlasSprite casing, Vec3 normal, double xa, double za, double xb, double zb, float front) {
        float half = front / 2f;
        wallBand(casing, normal, xa, za, xb, zb, 0, half, 16, 16 - half);
        wallBand(casing, normal, xa, za, xb, zb, half, front, half, 0);
    }

    private void wallBand(TextureAtlasSprite casing, Vec3 normal, double xa, double za, double xb, double zb,
                          float h0, float h1, float v0, float v1) {
        quad(casing, normal, p(xa, h0 / 16, za), 0, v0, p(xb, h0 / 16, zb), 16, v0,
                p(xb, h1 / 16, zb), 16, v1, p(xa, h1 / 16, za), 0, v1);
    }

    /** How many columns of the casing's border a cut wall end takes (the user's call: "the last three pixels"). */
    static final float WALL_BORDER = 3f;

    /**
     * A wall standing on the floor from {@code a} to {@code b} (model space,
     * y 0; {@code ha} and {@code hb} its heights there, blocks), its texture
     * laid as on a whole block's side: u {@code ua} at a and {@code ub} at b,
     * the casing's bottom row at the floor. It is one piece of a straight
     * wall that runs from u {@code runLeft} to {@code runRight} (a regular
     * console's wall is a whole run). A run shorter than the block ends
     * somewhere inside the block, where the casing has no border, so the last
     * {@link #WALL_BORDER} px at each end take the border's columns instead
     * (u 0-3 at the left end, 13-16 at the right) and everything between
     * keeps its own place in the casing: the border runs round the wall and
     * nothing is squeezed. Where such an end meets another console's wall
     * (a {@link Seam}) the two fill the block's side together, and each is
     * laid as its part of a whole one. A copycat skin lays itself by world
     * position and ignores these u.
     */
    void framedWall(TextureAtlasSprite casing, Vec3 normal, Vec3 a, Vec3 b, double ha, double hb, float ua, float ub,
                    float runLeft, float runRight) {
        float length = runRight - runLeft;
        if (ends != null) {
            if (length < 16f - 1e-4f) {
                noteEnd(normal, a, ha, ua, runLeft, runRight);
                noteEnd(normal, b, hb, ub, runLeft, runRight);
            }
            return;
        }
        boolean runsOn = false;
        if (!seams.isEmpty())
            for (float end : new float[] { runLeft, runRight })
                runsOn |= seams.contains(seam(normal, a.add(b.subtract(a).scale((end - ua) / (ub - ua)))));
        if (runsOn || length >= 16f - 1e-4f) {
            quad(casing, normal, a, ua, 16, b, ub, 16, b.add(0, hb, 0), ub, side(hb), a.add(0, ha, 0), ua, side(ha));
            return;
        }
        float border = Math.min(WALL_BORDER, length / 2f);
        // split the piece where the border columns end, so each part's u runs on without a jump
        for (float cut : new float[] { runLeft + border, runRight - border }) {
            if ((ua - cut) * (ub - cut) < -1e-8f) {
                double t = (cut - ua) / (ub - ua);
                Vec3 m = a.add(b.subtract(a).scale(t));
                double hm = ha + (hb - ha) * t;
                framedWall(casing, normal, a, m, ha, hm, ua, cut, runLeft, runRight);
                framedWall(casing, normal, m, b, hm, hb, cut, ub, runLeft, runRight);
                return;
            }
        }
        float mid = (ua + ub) / 2f;
        float ma = framedU(ua, mid, runLeft, runRight, border), mb = framedU(ub, mid, runLeft, runRight, border);
        quad(casing, normal, a, ma, 16, b, mb, 16, b.add(0, hb, 0), mb, side(hb), a.add(0, ha, 0), ma, side(ha));
    }

    private void noteEnd(Vec3 normal, Vec3 at, double height, float u, float runLeft, float runRight) {
        if (height > 1e-4 && (Math.abs(u - runLeft) < 1e-3f || Math.abs(u - runRight) < 1e-3f))
            ends.put(seam(normal, at), height);
    }

    /**
     * u at {@code u} on a run shorter than the block: the border's columns in
     * the end {@code border} px, its own place elsewhere. {@code mid} is the
     * middle of the piece it belongs to, which says which band a point on a
     * band's edge counts in.
     */
    static float framedU(float u, float mid, float runLeft, float runRight, float border) {
        if (mid < runLeft + border)
            return u - runLeft;
        if (mid > runRight - border)
            return 16f - (runRight - u);
        return u;
    }

    /** As {@link #connect}, for a strip that runs down its texture: joined above and below. */
    private void connectVertical(boolean up, boolean down) {
        if (ct == null) {
            ctIndex = -1;
            return;
        }
        ConnectedTextureBehaviour.CTContext context = new ConnectedTextureBehaviour.CTContext();
        context.up = up;
        context.down = down;
        ctIndex = ct.getType().getTextureIndex(context);
    }

    /** Picks the connected-texture tile for the next wall: joined left/right, never up/down (one block tall). */
    void connect(boolean left, boolean right) {
        if (ct == null) {
            ctIndex = -1;
            return;
        }
        ConnectedTextureBehaviour.CTContext context = new ConnectedTextureBehaviour.CTContext();
        context.left = left;
        context.right = right;
        ctIndex = ct.getType().getTextureIndex(context);
    }

    /** Texture v for a height on a side face: the texture's bottom sits at the console's base. */
    static float side(double height) {
        return (float) (16 - height * 16);
    }

    // --- Face ----------------------------------------------------------------

    void face(ConsoleShape shape, Connections c, TextureAtlasSprite casing, TextureAtlasSprite plate) {
        // the whole face in design px: a steep face runs past the 16 px design
        // area by the same margin at both ends, and the frame stays 1 px
        float top = -shape.designMargin();
        // the design area is the body's depth down the face: 16 px, or 8 on a half panel
        float bottom = shape.depth() + shape.designMargin();
        plateTop = top;
        plateBottom = bottom;

        // centre
        facePlate(plate, 1, top + 1, 15, bottom - 1);
        // a copycat console's body may be see-through (glass, the bare frame's
        // gaps): give the face an underside, or it vanishes seen through a wall
        if (skin != null)
            for (float[] tile : plateTiles(top, bottom)) {
                float v0 = tile[2], v1 = tile[2] + tile[1] - tile[0];
                faceArea(plate, face.normal().scale(-1), 0, tile[0], 16, tile[1], 0, v0, 16, v1);
            }

        // edges: frame unless an identical neighbour continues the surface. A
        // horizontal frame strip owns its corners, so the vertical ones stop
        // short of it rather than overlapping (coplanar quads z-fight)
        // (a cabinet has its rim standing where the frame would lie, see rim)
        boolean framed = cabinet == null;
        if (c.n()) facePlate(plate, 1, top, 15, top + 1); else if (framed) faceFrameH(casing, 0, top, 16, top + 1);
        if (c.s()) facePlate(plate, 1, bottom - 1, 15, bottom); else if (framed) faceFrameH(casing, 0, bottom - 1, 16, bottom);
        float vTop = c.n() ? top : top + 1, vBottom = c.s() ? bottom : bottom - 1;
        if (c.w()) facePlate(plate, 0, top + 1, 1, bottom - 1); else if (framed) faceFrameV(casing, 0, vTop, 1, vBottom);
        if (c.e()) facePlate(plate, 15, top + 1, 16, bottom - 1); else if (framed) faceFrameV(casing, 15, vTop, 16, vBottom);

        // corners where both edges connect: plate if the diagonal is there too,
        // else one frame pixel — the inner corner of an L
        corner(c.n() && c.w(), c.nw(), casing, plate, 0, top);
        corner(c.n() && c.e(), c.ne(), casing, plate, 15, top);
        corner(c.s() && c.w(), c.sw(), casing, plate, 0, bottom - 1);
        corner(c.s() && c.e(), c.se(), casing, plate, 15, bottom - 1);
    }

    private void corner(boolean bothConnected, boolean diagonal, TextureAtlasSprite casing,
                        TextureAtlasSprite plate, float x, float y) {
        if (!bothConnected)
            return; // covered by the full-length frame strips
        if (diagonal)
            facePlate(plate, x, y, x + 1, y + 1);
        else if (cabinet == null)
            faceRect(casing, x, y, x + 1, y + 1, FRAME_BAND_MIN, FRAME_BAND_MIN, FRAME_BAND_MAX, FRAME_BAND_MAX);
    }

    /**
     * Plate texture at one texel to the px, however long the slope: its 16
     * rows lie on the 16 px design area, so parts sit on the plate's own
     * pixel grid, and repeat into the bare margin above and below it.
     */
    private void facePlate(TextureAtlasSprite plate, float x0, float y0, float x1, float y1) {
        for (float[] tile : plateTiles(y0, y1))
            faceRect(plate, x0, tile[0], x1, tile[1], x0, tile[2], x1, tile[2] + tile[1] - tile[0]);
    }

    /** Horizontal frame strip: casing texture along its length, one band thick. */
    private void faceFrameH(TextureAtlasSprite casing, float x0, float y0, float x1, float y1) {
        faceRect(casing, x0, y0, x1, y1, x0, FRAME_BAND_MIN, x1, FRAME_BAND_MAX);
    }

    /** Vertical frame strip, the casing's band at one texel to the px along the face (see {@link #frameTiles}). */
    private void faceFrameV(TextureAtlasSprite casing, float x0, float y0, float x1, float y1) {
        for (float[] tile : frameTiles(y0 - plateTop, y1 - plateTop, plateBottom - plateTop))
            faceRect(casing, x0, plateTop + tile[0], x1, plateTop + tile[1],
                    FRAME_BAND_MIN, tile[2], FRAME_BAND_MAX, tile[2] + tile[1] - tile[0]);
    }

    /** Anything thinner than this (px) isn't worth a quad. */
    private static final float SLIVER = 1e-3f;

    /**
     * A stretch of the face down the slope, {@code y0} to {@code y1} in design
     * px, cut where the plate's texture starts over (every 16 px, counted from
     * the design area's top): each piece is {from, to, v at from}, v rising one
     * texel per px. A quad can only show a run of its texture, so a face longer
     * than the texture takes one piece per run.
     */
    static List<float[]> plateTiles(float y0, float y1) {
        List<float[]> tiles = new ArrayList<>();
        float from = y0;
        while (y1 - from > SLIVER) {
            float start = (float) Math.floor((from + SLIVER) / 16f) * 16f;
            float to = Math.min(y1, start + 16f);
            tiles.add(new float[] { from, to, Math.max(0f, from - start) });
            from = to;
        }
        return tiles;
    }

    /**
     * The same for a side frame strip, measured from the face's top end
     * ({@code t0} to {@code t1} of a face {@code length} px long). The casing's
     * first and last rows are its own border, so they stay at the face's two
     * ends: rows 0-14 lie as they are from the top, the last row sits at the
     * bottom end, and what a slope adds between them repeats rows 1-14. On a
     * flat console that is the texture as it is.
     */
    static List<float[]> frameTiles(float t0, float t1, float length) {
        List<float[]> tiles = new ArrayList<>();
        float last = length - 1f;
        float from = t0;
        while (t1 - from > SLIVER) {
            float to, v;
            if (from < 15f - SLIVER) {
                to = Math.min(t1, 15f);
                v = from;
            } else if (from >= last - SLIVER) {
                to = t1;
                v = 15f + Math.max(0f, from - last);
            } else {
                float into = (from - 15f) % 14f;
                to = Math.min(Math.min(t1, last), from + 14f - into);
                v = 1f + into;
            }
            tiles.add(new float[] { from, to, v });
            from = to;
        }
        return tiles;
    }

    /** A rectangle of the face (design px) with the given texture region. */
    private void faceRect(TextureAtlasSprite sprite, float x0, float y0, float x1, float y1,
                          float u0, float v0, float u1, float v1) {
        faceArea(sprite, face.normal(), x0, y0, x1, y1, u0, v0, u1, v1);
    }

    /**
     * As {@link #faceRect}, facing {@code normal}, and cut to {@link #clip}
     * when there is one, its texture laid as on the whole rectangle.
     * <p>
     * Smooth lighting shades a quad's corners by its bounds, not by where they
     * are (see {@link #vanillaStart}), so a piece cut by the crease, whose
     * corners on the cut are nowhere near its bounds' corners, takes the light
     * of a place up to a block away: under a ceiling, or by a wall, the two
     * halves of a corner showed a dark wedge along the crease (the user's
     * screenshots, 2026-12-21). A rectangle the crease crosses is therefore
     * cut into cells about {@link #CREASE_STRIP} px square where the crease
     * runs through it (see {@link #cutArea}), each then cut to the crease, so
     * no corner sits more than about a pixel from the bounds corner it is
     * shaded as; what the crease misses is sent as few rectangles as it can.
     */
    private void faceArea(TextureAtlasSprite sprite, Vec3 normal, float x0, float y0, float x1, float y1,
                          float u0, float v0, float u1, float v1) {
        if (clip == null) {
            rect(sprite, normal, x0, y0, x1, y1, u0, v0, u1, v1);
            return;
        }
        cutArea(sprite, normal, x0, y0, x1, y1, u0, v0, u1, v1, true, false);
    }

    /** Width of the cells a crease-cut rectangle is sent in, px (see {@link #faceArea}). */
    static final float CREASE_STRIP = 1f;

    /**
     * The rectangle, cut to {@link #clip}: whole if the crease misses it;
     * else in strips of {@link #CREASE_STRIP} px along x (or y), the strips
     * the crease misses gathered into one, and each crossed strip cut the
     * other way the same way ({@code across}), so what the crease cuts is a
     * cell at most a pixel square.
     */
    private void cutArea(TextureAtlasSprite sprite, Vec3 normal, float x0, float y0, float x1, float y1,
                         float u0, float v0, float u1, float v1, boolean alongX, boolean across) {
        int whole = clipSide(x0, y0, x1, y1);
        if (whole > 0) {
            rect(sprite, normal, x0, y0, x1, y1, u0, v0, u1, v1);
            return;
        }
        if (whole < 0)
            return;
        float from = alongX ? x0 : y0, to = alongX ? x1 : y1;
        if (to - from <= CREASE_STRIP + 1e-4f) {
            if (across)
                cell(sprite, normal, x0, y0, x1, y1, u0, v0, u1, v1);
            else
                cutArea(sprite, normal, x0, y0, x1, y1, u0, v0, u1, v1, !alongX, true);
            return;
        }
        float runStart = Float.NaN;
        float s0 = from;
        while (s0 < to - 1e-5f) {
            float s1 = Math.min(to, (float) Math.floor(s0 / CREASE_STRIP + 1e-4f) * CREASE_STRIP + CREASE_STRIP);
            int side = alongX ? clipSide(s0, y0, s1, y1) : clipSide(x0, s0, x1, s1);
            if (side > 0) {
                if (Float.isNaN(runStart))
                    runStart = s0;
            } else {
                if (!Float.isNaN(runStart)) {
                    part(sprite, normal, alongX, runStart, s0, x0, y0, x1, y1, u0, v0, u1, v1, -1, across);
                    runStart = Float.NaN;
                }
                if (side == 0)
                    part(sprite, normal, alongX, s0, s1, x0, y0, x1, y1, u0, v0, u1, v1, 0, across);
            }
            s0 = s1;
        }
        if (!Float.isNaN(runStart))
            part(sprite, normal, alongX, runStart, to, x0, y0, x1, y1, u0, v0, u1, v1, -1, across);
    }

    /**
     * The part of the rectangle from {@code s0} to {@code s1} along x (or y),
     * its texture interpolated: drawn whole ({@code mode} -1, the crease
     * misses it) or cut on (0: the other way, unless this already is the
     * second cut, when it is a cell).
     */
    private void part(TextureAtlasSprite sprite, Vec3 normal, boolean alongX, float s0, float s1,
                      float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int mode, boolean across) {
        float sx0 = x0, sx1 = x1, sy0 = y0, sy1 = y1, su0 = u0, su1 = u1, sv0 = v0, sv1 = v1;
        if (alongX) {
            sx0 = s0;
            sx1 = s1;
            su0 = u0 + (u1 - u0) * (s0 - x0) / (x1 - x0);
            su1 = u0 + (u1 - u0) * (s1 - x0) / (x1 - x0);
        } else {
            sy0 = s0;
            sy1 = s1;
            sv0 = v0 + (v1 - v0) * (s0 - y0) / (y1 - y0);
            sv1 = v0 + (v1 - v0) * (s1 - y0) / (y1 - y0);
        }
        if (mode < 0)
            rect(sprite, normal, sx0, sy0, sx1, sy1, su0, sv0, su1, sv1);
        else if (across)
            cell(sprite, normal, sx0, sy0, sx1, sy1, su0, sv0, su1, sv1);
        else
            cutArea(sprite, normal, sx0, sy0, sx1, sy1, su0, sv0, su1, sv1, !alongX, true);
    }

    /** 1 if the rectangle is wholly on the kept side of {@link #clip}, -1 if wholly off it, 0 if the crease crosses it. */
    private int clipSide(float x0, float y0, float x1, float y1) {
        boolean in = false, out = false;
        for (float[] p : new float[][] { { x0, y0 }, { x0, y1 }, { x1, y1 }, { x1, y0 } }) {
            float value = clip[0] * p[0] + clip[1] * p[1] + clip[2];
            if (value > 1e-5f)
                in = true;
            else if (value < -1e-5f)
                out = true;
        }
        return in && !out ? 1 : out && !in ? -1 : in ? 0 : -1;
    }

    private void rect(TextureAtlasSprite sprite, Vec3 normal, float x0, float y0, float x1, float y1,
                      float u0, float v0, float u1, float v1) {
        quad(sprite, normal,
                face.point(x0, y0, 0), u0, v0,
                face.point(x0, y1, 0), u0, v1,
                face.point(x1, y1, 0), u1, v1,
                face.point(x1, y0, 0), u1, v0);
    }

    /**
     * A small rectangle cut to the crease: a convex polygon of up to five
     * corners, sent as quads (a triangle is a quad with two corners in one
     * place), its texture laid as on the whole rectangle.
     */
    private void cell(TextureAtlasSprite sprite, Vec3 normal, float x0, float y0, float x1, float y1,
                      float u0, float v0, float u1, float v1) {
        // {x, y, u, v} per corner, in faceRect's order
        float[][] rect = { { x0, y0, u0, v0 }, { x0, y1, u0, v1 }, { x1, y1, u1, v1 }, { x1, y0, u1, v0 } };
        List<float[]> poly = clipped(rect, clip);
        if (poly.size() < 3 || area(poly) < SLIVER * SLIVER)
            return;
        float[] a = poly.get(0);
        for (int k = 1; k + 1 < poly.size(); k += 2) {
            float[] b = poly.get(k), c = poly.get(k + 1), d = poly.get(Math.min(k + 2, poly.size() - 1));
            quad(sprite, normal,
                    face.point(a[0], a[1], 0), a[2], a[3],
                    face.point(b[0], b[1], 0), b[2], b[3],
                    face.point(c[0], c[1], 0), c[2], c[3],
                    face.point(d[0], d[1], 0), d[2], d[3]);
        }
    }

    /** The part of a convex polygon ({x, y, ...} corners, the rest interpolated) where {@code a·x + b·y + c >= 0}. */
    static List<float[]> clipped(float[][] polygon, float[] line) {
        List<float[]> out = new ArrayList<>();
        for (int i = 0; i < polygon.length; i++) {
            float[] p = polygon[i], q = polygon[(i + 1) % polygon.length];
            float vp = line[0] * p[0] + line[1] * p[1] + line[2];
            float vq = line[0] * q[0] + line[1] * q[1] + line[2];
            if (vp >= 0)
                out.add(p);
            if ((vp > 0 && vq < 0) || (vp < 0 && vq > 0)) {
                float t = vp / (vp - vq);
                float[] r = new float[p.length];
                for (int k = 0; k < p.length; k++)
                    r[k] = p[k] + (q[k] - p[k]) * t;
                out.add(r);
            }
        }
        // corners a cut leaves on top of each other
        List<float[]> clean = new ArrayList<>();
        for (float[] p : out)
            if (clean.isEmpty() || !samePoint(clean.get(clean.size() - 1), p))
                clean.add(p);
        while (clean.size() > 1 && samePoint(clean.get(0), clean.get(clean.size() - 1)))
            clean.remove(clean.size() - 1);
        return clean;
    }

    private static boolean samePoint(float[] a, float[] b) {
        return Math.abs(a[0] - b[0]) < SLIVER && Math.abs(a[1] - b[1]) < SLIVER;
    }

    /** Area of a polygon of {x, y, ...} corners. */
    private static float area(List<float[]> poly) {
        float sum = 0;
        for (int i = 0; i < poly.size(); i++) {
            float[] a = poly.get(i), b = poly.get((i + 1) % poly.size());
            sum += a[0] * b[1] - b[0] * a[1];
        }
        return Math.abs(sum) / 2;
    }

    // --- Corner ----------------------------------------------------------------

    /** Draws the face of a corner side from here on: {@code face} cut to {@code clip} (see {@link #clip}). */
    void drawOn(PanelFaceGeometry face, @Nullable float[] clip) {
        this.face = face;
        this.clip = clip;
    }

    /** Sends the quads that follow to the culled bottom ({@code true}) or the rest. */
    void toBottom(boolean bottom) {
        target = bottom ? this.bottom : quads;
    }

    /** The plain casing for the walls that follow, not its connected tiles. */
    void unconnected() {
        ctIndex = -1;
    }

    /** The world side a copied block's texture is taken from for the quads that follow (see {@link #skinSide}). */
    void skinFrom(@Nullable Direction modelSide) {
        skinSide = modelSide == null ? null : orientation.rotate(modelSide);
    }

    // --- Cabinet -------------------------------------------------------------

    /** A corner of a quad in face coordinates: design x and y, px above the plate, and its texture px. */
    private record Corner(float x, float y, float lift, float u, float v) {
    }

    private static Corner at(float x, float y, float lift, float u, float v) {
        return new Corner(x, y, lift, u, v);
    }

    private void faceQuad(TextureAtlasSprite sprite, Vec3 normal, Corner a, Corner b, Corner c, Corner d) {
        // an open leaf's skin is laid as on the shut leaf (see quad)
        if (openLeaf != null && skin != null) {
            Corner[] corners = { a, b, c, d };
            skinAt = new Vec3[4];
            // a thin side of the leaf lies end-on to the cabinet's front, where its texture would be
            // a single line of the block's, taken right on the seam between two texels (it flickers
            // like z-fighting): it takes the band of the block its thickness covers instead
            double alongY = normal.dot(face.v()), alongLift = normal.dot(face.normal());
            float outY = Math.abs(alongY) > 0.5 ? (float) Math.signum(alongY) : 0;
            float outX = Math.abs(alongLift) > 0.5 ? (float) Math.signum(alongLift) * (openLeaf.hingeLeft() ? 1 : -1) : 0;
            for (int i = 0; i < 4; i++) {
                float[] shut = openLeaf.shut(corners[i].x, corners[i].lift);
                float depth = openLeaf.doorLift() - shut[1];
                skinAt[i] = face.point(shut[0] - outX * depth, corners[i].y - outY * depth, shut[1]);
            }
        }
        quad(sprite, normal,
                face.point(a.x, a.y, a.lift), a.u, a.v, face.point(b.x, b.y, b.lift), b.u, b.v,
                face.point(c.x, c.y, c.lift), c.u, c.v, face.point(d.x, d.y, d.lift), d.u, d.v);
        skinAt = null;
    }

    /**
     * The rim: on every edge that meets no other cabinet, a 1 px wall from the
     * plate up to the cabinet's front. Its outer side is the body's own wall;
     * here are its top, which wears the casing's own border, and its inner
     * side, which wears the casing from its top row down. Both use the
     * casing's connected textures, so a row of cabinets is one recess inside
     * as it is one casing outside.
     */
    private void rim(CabinetKind kind, Connections c, TextureAtlasSprite casing) {
        float lift = kind.rimLift();
        // texture row of the casing at the cabinet's front, and at the plate
        float vFront = 0, vPlate = lift;
        Vec3 up = face.normal(), right = face.u(), down = face.v();
        float left = c.w() ? 0 : 1, rightEnd = c.e() ? 16 : 15, top = c.n() ? 0 : 1, bottom = c.s() ? 16 : 15;
        // the top and bottom strips own the corners, as the frame's do
        connect(c.w(), c.e());
        if (!c.n()) {
            faceQuad(casing, up, at(0, 0, lift, 0, 0), at(0, 1, lift, 0, 1), at(16, 1, lift, 16, 1), at(16, 0, lift, 16, 0));
            faceQuad(casing, down, at(left, 1, lift, left, vFront), at(left, 1, 0, left, vPlate),
                    at(rightEnd, 1, 0, rightEnd, vPlate), at(rightEnd, 1, lift, rightEnd, vFront));
        }
        if (!c.s()) {
            faceQuad(casing, up, at(0, 15, lift, 0, 15), at(0, 16, lift, 0, 16), at(16, 16, lift, 16, 16), at(16, 15, lift, 16, 15));
            faceQuad(casing, down.scale(-1), at(left, 15, lift, left, vFront), at(left, 15, 0, left, vPlate),
                    at(rightEnd, 15, 0, rightEnd, vPlate), at(rightEnd, 15, lift, rightEnd, vFront));
        }
        if (!c.w()) {
            connectVertical(c.n(), c.s());
            faceQuad(casing, up, at(0, top, lift, 0, top), at(0, bottom, lift, 0, bottom), at(1, bottom, lift, 1, bottom), at(1, top, lift, 1, top));
            connect(c.n(), c.s());
            faceQuad(casing, right, at(1, top, lift, top, vFront), at(1, top, 0, top, vPlate),
                    at(1, bottom, 0, bottom, vPlate), at(1, bottom, lift, bottom, vFront));
        }
        if (!c.e()) {
            connectVertical(c.n(), c.s());
            faceQuad(casing, up, at(15, top, lift, 15, top), at(15, bottom, lift, 15, bottom), at(16, bottom, lift, 16, bottom), at(16, top, lift, 16, top));
            connect(c.n(), c.s());
            faceQuad(casing, right.scale(-1), at(15, top, lift, top, vFront), at(15, top, 0, top, vPlate),
                    at(15, bottom, 0, bottom, vPlate), at(15, bottom, lift, bottom, vFront));
        }
        ctIndex = -1;
        // the inner corner of an L keeps a post of rim, as an ordinary console keeps a frame pixel there
        for (float[] post : joins(c).posts()) {
            float x = post[0], y = post[1];
            faceBox(casing, new float[] { x, y, 0, x + 1, y + 1, lift },
                    new float[] { 1, 0 }, new float[] { 1, 0 }, new float[] { -1, lift }, false);
        }
    }

    private static CabinetGeometry.Joins joins(Connections c) {
        return new CabinetGeometry.Joins(c.n(), c.s(), c.w(), c.e(), c.ne(), c.nw(), c.se(), c.sw());
    }

    /**
     * The door leaves, shut or open, each with its handle. A leaf wears the
     * casing as it lies across the opening when shut, and takes that texture
     * with it as it swings; its four thin sides wear the casing's frame band.
     * A glazed leaf is a frame of the same around a pane of glass.
     */
    private void doors(Cabinet cabinet, Connections c, TextureAtlasSprite casing) {
        boolean open = cabinet.open();
        // a copied block shows on a door what it shows on the cabinet's front, whichever way the door stands
        skinSide = orientation.rotate(Direction.UP);
        java.util.List<CabinetGeometry.Leaf> leaves = CabinetGeometry.leaves(cabinet.kind(), cabinet.doors(), joins(c));
        for (CabinetGeometry.Leaf leaf : leaves) {
            openLeaf = open ? leaf : null;
            // one lock to a cabinet: on the last leaf, the right one of a pair
            boolean lock = cabinet.lock() && leaf == leaves.get(leaves.size() - 1);
            // texture px from face coordinates, per axis {sign, offset}: across the leaf it is the
            // design x the leaf has when shut, through the leaf it is the frame band
            float[] tx, tl, ty = { 1, 0 };
            if (!open) {
                tx = new float[] { 1, 0 };
                tl = new float[] { -1, leaf.doorLift() + FRAME_BAND_MIN };
            } else if (leaf.hingeLeft()) {
                tx = new float[] { 1, FRAME_BAND_MIN };
                tl = new float[] { 1, leaf.hinge() - leaf.standLift() };
            } else {
                tx = new float[] { -1, 16 + FRAME_BAND_MIN };
                tl = new float[] { -1, leaf.hinge() + leaf.standLift() };
            }
            if (!cabinet.windowed()) {
                faceBox(casing, leaf.box(open), tx, ty, tl, true);
                faceBox(cabinet.trim(), leaf.handleBox(open), tx, ty, tl, true);
                if (lock)
                    faceBox(cabinet.trim(), leaf.lockBox(open, CabinetGeometry.HANDLE_MARGIN), tx, ty, tl, true);
                continue;
            }
            // glazed: a frame of four bars around a thin pane set in the middle of the leaf's thickness
            float f = CabinetGeometry.WINDOW_FRAME, w = leaf.width(), top = leaf.top(), bottom = leaf.bottom();
            float thick = CabinetKind.DOOR_THICKNESS;
            faceBox(casing, leaf.box(0, f, 0, thick, top, bottom, open), tx, ty, tl, true);
            faceBox(casing, leaf.box(w - f, w, 0, thick, top, bottom, open), tx, ty, tl, true);
            faceBox(casing, leaf.box(f, w - f, 0, thick, top, top + f, open), tx, ty, tl, true);
            faceBox(casing, leaf.box(f, w - f, 0, thick, bottom - f, bottom, open), tx, ty, tl, true);
            float pane = (thick - CabinetGeometry.GLASS_THICKNESS) / 2f;
            faceBox(cabinet.glass(), leaf.box(f, w - f, pane, thick - pane, top + f, bottom - f, open), tx, ty, tl, true);
            faceBox(cabinet.trim(), leaf.handleBox(open, 0), tx, ty, tl, true);
            if (lock)
                faceBox(cabinet.trim(), leaf.lockBox(open, 0), tx, ty, tl, true);
        }
        openLeaf = null;
        skinSide = null;
    }

    /**
     * A box in face coordinates ({x0, y0, lift0, x1, y1, lift1}). Each face is
     * textured by its two coordinates in the box, turned into texture px by
     * {@code tx}, {@code ty} and {@code tl} ({sign, offset} each) and kept on
     * the texture.
     *
     * @param underside whether to draw the face towards the plate (a post stands on it)
     */
    private void faceBox(TextureAtlasSprite sprite, float[] b, float[] tx, float[] ty, float[] tl, boolean underside) {
        float x0 = b[0], y0 = b[1], l0 = b[2], x1 = b[3], y1 = b[4], l1 = b[5];
        float ux0 = texel(tx, x0), ux1 = texel(tx, x1), vy0 = texel(ty, y0), vy1 = texel(ty, y1);
        float wl0 = texel(tl, l0), wl1 = texel(tl, l1);
        Vec3 up = face.normal(), right = face.u(), down = face.v();
        faceQuad(sprite, up, at(x0, y0, l1, ux0, vy0), at(x0, y1, l1, ux0, vy1), at(x1, y1, l1, ux1, vy1), at(x1, y0, l1, ux1, vy0));
        if (underside)
            faceQuad(sprite, up.scale(-1), at(x0, y0, l0, ux0, vy0), at(x0, y1, l0, ux0, vy1), at(x1, y1, l0, ux1, vy1), at(x1, y0, l0, ux1, vy0));
        faceQuad(sprite, right.scale(-1), at(x0, y0, l0, wl0, vy0), at(x0, y1, l0, wl0, vy1), at(x0, y1, l1, wl1, vy1), at(x0, y0, l1, wl1, vy0));
        faceQuad(sprite, right, at(x1, y0, l0, wl0, vy0), at(x1, y1, l0, wl0, vy1), at(x1, y1, l1, wl1, vy1), at(x1, y0, l1, wl1, vy0));
        faceQuad(sprite, down.scale(-1), at(x0, y0, l0, ux0, wl0), at(x1, y0, l0, ux1, wl0), at(x1, y0, l1, ux1, wl1), at(x0, y0, l1, ux0, wl1));
        faceQuad(sprite, down, at(x0, y1, l0, ux0, wl0), at(x1, y1, l0, ux1, wl0), at(x1, y1, l1, ux1, wl1), at(x0, y1, l1, ux0, wl1));
    }

    private static float texel(float[] map, float coordinate) {
        return Math.max(0f, Math.min(16f, map[0] * coordinate + map[1]));
    }

    // --- Packing -------------------------------------------------------------

    static Vec3 p(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    /** Emits one quad given its model-space corners in order around the edge, with texture px per corner. */
    void quad(TextureAtlasSprite sprite, Vec3 modelNormal,
                      Vec3 a, float ua, float va, Vec3 b, float ub, float vb,
                      Vec3 c, float uc, float vc, Vec3 d, float ud, float vd) {
        if (ends != null)
            return;
        // a cabinet's glass and its handles are its own whatever block it copies
        boolean glass = cabinet != null && sprite == cabinet.glass();
        if (glass && !cabinet.drawGlass())
            return;
        boolean skinned = !glass && skin != null && sprite != plateSprite && (cabinet == null || sprite != cabinet.trim());
        if (!glass && !skinned && !ownTextures)
            return;
        Vec3[] pos = { orientation.apply(a), orientation.apply(b), orientation.apply(c), orientation.apply(d) };
        // where each corner takes a skin's texture from: its own place, unless told otherwise
        Vec3[] tex = pos.clone();
        if (skinAt != null)
            for (int i = 0; i < 4; i++)
                tex[i] = orientation.apply(skinAt[i]);
        float[] u = { ua, ub, uc, ud };
        float[] v = { va, vb, vc, vd };
        Vec3 normal = orientation.rotate(modelNormal).normalize();

        // counter-clockwise seen from outside; the diagonals' cross product
        // is robust even when two corners coincide (a knife-edged side)
        Vec3 winding = pos[2].subtract(pos[0]).cross(pos[3].subtract(pos[1]));
        if (winding.dot(normal) < 0) {
            swap(pos, u, v, 1, 3);
            Vec3 swapped = tex[1];
            tex[1] = tex[3];
            tex[3] = swapped;
        }
        // start at the corner vanilla starts that face at (see vanillaStart)
        int start = vanillaStart(pos, Direction.getNearest(normal.x, normal.y, normal.z));
        if (start != 0) {
            Vec3[] p0 = pos.clone(), t0 = tex.clone();
            float[] u0 = u.clone(), v0 = v.clone();
            for (int i = 0; i < 4; i++) {
                tex[i] = t0[(i + start) % 4];
                pos[i] = p0[(i + start) % 4];
                u[i] = u0[(i + start) % 4];
                v[i] = v0[(i + start) % 4];
            }
        }
        if (skinned) {
            Direction side = skinSide != null ? skinSide : Direction.getNearest(normal.x, normal.y, normal.z);
            // the copied block's texture goes where it is on that block: each corner takes the
            // texture px its place in the world has on that side, not the casing's layout,
            // so the skin lines up with real blocks and across joined consoles
            float[] du = new float[4], dv = new float[4], px = new float[2];
            for (int i = 0; i < 4; i++) {
                SkinMapping.defaultUv(side, tex[i].x, tex[i].y, tex[i].z, px);
                du[i] = px[0];
                dv[i] = px[1];
            }
            for (Layer layer : skin.layers(side)) {
                float[] lu = new float[4], lv = new float[4];
                for (int i = 0; i < 4; i++) {
                    if (layer.map() != null) {
                        lu[i] = SkinMapping.u(layer.map(), du[i], dv[i]);
                        lv[i] = SkinMapping.v(layer.map(), du[i], dv[i]);
                    } else {
                        lu[i] = ClientCompat.spriteU(layer.sprite(), du[i]);
                        lv[i] = ClientCompat.spriteV(layer.sprite(), dv[i]);
                    }
                }
                target.add(pack(pos, lu, lv, normal, layer.sprite(), layer.tintIndex(), skinLight));
            }
            return;
        }
        // texture px to atlas uv; connected walls are redirected into the casing's CT sheet
        boolean connected = ct != null && ctIndex >= 0 && sprite == ct.getOriginal();
        u = atlasU(sprite, u);
        v = atlasV(sprite, v);
        if (connected) {
            for (int i = 0; i < 4; i++) {
                u[i] = ct.getTargetU(u[i], ctIndex);
                v[i] = ct.getTargetV(v[i], ctIndex);
            }
            sprite = ct.getTarget();
        }
        target.add(pack(pos, u, v, normal, sprite, -1, 0));
    }

    private static float[] atlasU(TextureAtlasSprite sprite, float[] px) {
        float[] u = new float[4];
        for (int i = 0; i < 4; i++)
            u[i] = ClientCompat.spriteU(sprite, px[i]);
        return u;
    }

    private static float[] atlasV(TextureAtlasSprite sprite, float[] px) {
        float[] v = new float[4];
        for (int i = 0; i < 4; i++)
            v[i] = ClientCompat.spriteV(sprite, px[i]);
        return v;
    }

    /**
     * Which of a quad's corners (given counter-clockwise from outside) should
     * come first so they run in the order vanilla bakes that face in.
     *
     * Smooth lighting doesn't look at where a quad's corners are: for a quad
     * that doesn't cover its whole block face it shades the first corner as
     * the face's first corner, the second as its second, and so on, working
     * only from the quad's bounds. A console's corners start wherever its
     * rotation leaves them, so on most facings each corner took the shading
     * meant for its neighbour — a quarter turn out. On the 1 px strips that
     * replace the frame between joined consoles, that put the shadow of a
     * block standing behind the console along the whole length of the strip:
     * dark lines at the seams. Starting at vanilla's corner fixes the shading
     * of every quad, strips and wide ones alike.
     */
    static int vanillaStart(Vec3[] pos, Direction side) {
        // bounds indexed like Direction's 3D data value: down, up, north, south, west, east
        double[] bounds = { Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE,
                Double.MAX_VALUE, -Double.MAX_VALUE };
        for (Vec3 p : pos) {
            bounds[0] = Math.min(bounds[0], p.y);
            bounds[1] = Math.max(bounds[1], p.y);
            bounds[2] = Math.min(bounds[2], p.z);
            bounds[3] = Math.max(bounds[3], p.z);
            bounds[4] = Math.min(bounds[4], p.x);
            bounds[5] = Math.max(bounds[5], p.x);
        }
        FaceInfo face = FaceInfo.fromFacing(side);
        int best = 0;
        double bestCost = Double.MAX_VALUE;
        for (int start = 0; start < 4; start++) {
            double cost = 0;
            for (int i = 0; i < 4; i++) {
                FaceInfo.VertexInfo corner = face.getVertexInfo(i);
                Vec3 p = pos[(i + start) % 4];
                double dx = p.x - bounds[corner.xFace], dy = p.y - bounds[corner.yFace], dz = p.z - bounds[corner.zFace];
                cost += dx * dx + dy * dy + dz * dz;
            }
            if (cost < bestCost - 1e-9) {
                bestCost = cost;
                best = start;
            }
        }
        return best;
    }

    private static void swap(Vec3[] pos, float[] u, float[] v, int i, int j) {
        Vec3 tp = pos[i];
        pos[i] = pos[j];
        pos[j] = tp;
        float tu = u[i];
        u[i] = u[j];
        u[j] = tu;
        float tv = v[i];
        v[i] = v[j];
        v[j] = tv;
    }

    /** BLOCK layout per vertex: position xyz, colour, atlas uv, lightmap, normal — 8 ints. */
    private static BakedQuad pack(Vec3[] pos, float[] u, float[] v, Vec3 n, TextureAtlasSprite sprite, int tintIndex,
                                  int light) {
        int[] data = new int[32];
        int packedNormal = ((int) Math.round(n.x * 127) & 0xFF)
                | (((int) Math.round(n.y * 127) & 0xFF) << 8)
                | (((int) Math.round(n.z * 127) & 0xFF) << 16);
        for (int i = 0; i < 4; i++) {
            int base = i * 8;
            data[base] = Float.floatToRawIntBits((float) pos[i].x);
            data[base + 1] = Float.floatToRawIntBits((float) pos[i].y);
            data[base + 2] = Float.floatToRawIntBits((float) pos[i].z);
            data[base + 3] = -1;
            data[base + 4] = Float.floatToRawIntBits(u[i]);
            data[base + 5] = Float.floatToRawIntBits(v[i]);
            data[base + 6] = light;
            data[base + 7] = packedNormal;
        }
        return new BakedQuad(data, tintIndex, Direction.getNearest(n.x, n.y, n.z), sprite, true);
    }
}
