package dev.mccastle91.createcontrolling.client.model;

import dev.mccastle91.createcontrolling.panel.ConsoleOrientation;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CornerGeometry;
import dev.mccastle91.createcontrolling.panel.CornerKind;
import dev.mccastle91.createcontrolling.panel.CornerSize;
import dev.mccastle91.createcontrolling.panel.FacePaint;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The corner body builds for every corner, and its two faces (plate and
 * frame, cut at the crease) cover the plan once: no gap, no overlap.
 */
class CornerMeshTest {

    private static final float[] ANGLES = { 0f, 15f, 30f, 45f };

    private static TextureAtlasSprite sprite(String name) {
        ResourceLocation id = McCompat.id("create_controlling", name);
        //? if >=1.21 {
        SpriteContents contents = new SpriteContents(id, new FrameSize(16, 16),
                new com.mojang.blaze3d.platform.NativeImage(16, 16, false),
                net.minecraft.server.packs.resources.ResourceMetadata.EMPTY);
        //?} else {
        /*SpriteContents contents = new SpriteContents(id, new FrameSize(16, 16),
                new com.mojang.blaze3d.platform.NativeImage(16, 16, false),
                net.minecraft.client.resources.metadata.animation.AnimationMetadataSection.EMPTY);
        *///?}
        return new TextureAtlasSprite(id, contents, 256, 256, 0, 0) {
        };
    }

    private static Vec3 vertex(BakedQuad quad, int i) {
        int[] data = quad.getVertices();
        return new Vec3(Float.intBitsToFloat(data[i * 8]), Float.intBitsToFloat(data[i * 8 + 1]),
                Float.intBitsToFloat(data[i * 8 + 2]));
    }

    /** Twice the quad's area as a vector, pointing out of its front (its corners run counter-clockwise from outside). */
    private static Vec3 areaVector(BakedQuad quad) {
        Vec3 a = vertex(quad, 0), b = vertex(quad, 1), c = vertex(quad, 2), d = vertex(quad, 3);
        return c.subtract(a).cross(d.subtract(b));
    }

    private static ConsoleMesh.Connections joinedAt(CornerGeometry g) {
        boolean[] j = new boolean[4];
        for (int side = 0; side < CornerGeometry.SIDES; side++)
            j[g.joinedEdge(side)] = true;
        return new ConsoleMesh.Connections(j[0], j[1], j[2], j[3], false, false, false, false);
    }

    @Test
    void everyCornerBuildsAndItsFacesCoverThePlanOnce() {
        TextureAtlasSprite casing = sprite("casing"), plate = sprite("plate");
        for (CornerKind kind : CornerKind.values())
            for (CornerSize size : CornerSize.values())
                for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
                    for (float angle : ANGLES) {
                        // what the corner shows joined to nothing: joined, it has less frame and fewer walls
                        double looseFrame = 0;
                        int looseWalls = 0;
                        for (boolean joined : new boolean[] { false, true }) {
                            boolean turned = face == AttachFace.CEILING;
                            ConsoleShape shape = ConsoleShape.of(angle, 2f, turned);
                            CornerGeometry g = CornerGeometry.of(kind, size, shape, turned);
                            // joined: each side's own edge that meets its run is plate
                            FacePaint.Edges[] edges = new FacePaint.Edges[2];
                            for (int side = 0; side < 2; side++)
                                edges[side] = joined ? ownJoinedEdge(g, side) : FacePaint.Edges.NONE;
                            CornerMesh.Corner corner = new CornerMesh.Corner(kind, size, turned, edges[0], edges[1]);
                            ConsoleMesh.Connections c = joined ? joinedAt(g) : ConsoleMesh.Connections.NONE;
                            ConsoleOrientation orientation = ConsoleOrientation.of(face, Direction.NORTH);
                            String label = kind + " " + size + " " + face + " " + angle + (joined ? " joined" : "");
                            ConsoleMesh.Mesh mesh = ConsoleMesh.build(orientation, shape, c, casing, null, plate,
                                    null, true, false, null, corner);
                            assertFalse(mesh.quads().isEmpty(), label);
                            Vec3 up = orientation.normal();
                            double faceArea = 0, bottomArea = 0, frameArea = 0;
                            List<BakedQuad> all = new ArrayList<>(mesh.quads());
                            all.addAll(mesh.bottom());
                            int walls = 0;
                            for (BakedQuad quad : all) {
                                Vec3 area = areaVector(quad);
                                if (area.length() < 1e-9)
                                    continue;
                                // (not Vec3.normalize, which gives zero for a vector this short)
                                double dot = area.dot(up) / area.length();
                                if (dot > 0.5) {
                                    faceArea += area.dot(up) / 2;
                                    if (quad.getSprite() == casing)
                                        frameArea += area.dot(up) / 2;
                                }
                                else if (dot < -0.5)
                                    bottomArea -= area.dot(up) / 2;
                                else
                                    walls++;
                            }
                            double plan = planArea(g);
                            assertEquals(plan, faceArea, 1e-3, label + ": the faces cover the plan once");
                            assertEquals(plan, bottomArea, 1e-3, label + ": the bottom covers the plan");
                            assertTrue(walls > 0 || angle == 45f, label + ": walls stand under the free edges");
                            assertTrue(frameArea > 0, label + ": framed where free");
                            if (!joined) {
                                looseFrame = frameArea;
                                looseWalls = walls;
                            } else {
                                assertTrue(frameArea < looseFrame - 1e-4, label + ": plate over the joined edges' frame");
                                assertTrue(walls < looseWalls, label + ": no wall where it is joined");
                            }
                        }
                    }
    }

    /** The plan's area, blocks² (an L for a long corner, a quarter for a short one). */
    private static double planArea(CornerGeometry g) {
        double sum = 0;
        for (int side = 0; side < CornerGeometry.SIDES; side++) {
            float[][] p = g.planPolygon(side);
            double twice = 0;
            for (int i = 0; i < p.length; i++) {
                float[] a = p[i], b = p[(i + 1) % p.length];
                twice += a[0] * b[1] - b[0] * a[1];
            }
            sum += Math.abs(twice) / 2 / 256;
        }
        return sum;
    }

    /** Edges.forSide's answer for a side joined to its run, worked out from the geometry alone. */
    private static FacePaint.Edges ownJoinedEdge(CornerGeometry g, int side) {
        int[][] steps = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
        int joined = g.joinedEdge(side);
        boolean[] mine = new boolean[4];
        for (int edge = 0; edge < 4; edge++) {
            Vec3 d = g.sideDirToModel(side, new Vec3(steps[edge][0], 0, steps[edge][1]));
            mine[edge] = Math.round(d.x) == steps[joined][0] && Math.round(d.z) == steps[joined][1];
        }
        return new FacePaint.Edges(mine[0], mine[1], mine[2], mine[3], false, false, false, false);
    }

    @Test
    void theCreaseCutsAQuadToWhatIsOnItsSide() {
        // the half-plane x - y >= 0 leaves a triangle of the unit square, its texture laid as on the square
        List<float[]> cut = ConsoleMesh.clipped(new float[][] { { 0, 0, 0, 0 }, { 0, 1, 0, 1 }, { 1, 1, 1, 1 }, { 1, 0, 1, 0 } },
                new float[] { 1, -1, 0 });
        assertEquals(3, cut.size());
        for (float[] p : cut) {
            assertTrue(p[0] - p[1] >= -1e-6, "on its side");
            assertEquals(p[0], p[2], 1e-6, "u follows x");
            assertEquals(p[1], p[3], 1e-6, "v follows y");
        }
    }

    /** The texture u of a quad's corner, in the casing's own px (the test sprite sits at the atlas origin). */
    private static double localU(BakedQuad quad, int i) {
        return Float.intBitsToFloat(quad.getVertices()[i * 8 + 4]) * 256;
    }

    /**
     * Every wall of a half body, however short, shows the casing's border at
     * both ends, as a whole block's side does: walls in one plane together run
     * from the texture's first column to its last. Found in the dev client: a
     * half body's wall took the casing by its place in the block, so its cut
     * end showed bare middle texture; then, laid half and half, a short wall's
     * texture looked bunched up (the user's word): only the end 3 px move.
     */
    private static void assertWallsFramedAtBothEnds(ConsoleMesh.Mesh mesh, TextureAtlasSprite casing, Vec3 up, String label) {
        java.util.Map<String, double[]> planes = new java.util.HashMap<>();
        for (BakedQuad quad : mesh.quads()) {
            if (quad.getSprite() != casing)
                continue;
            Vec3 area = areaVector(quad);
            if (area.length() < 1e-9 || Math.abs(area.dot(up) / area.length()) > 0.5)
                continue;
            Vec3 n = area.scale(1 / area.length());
            String key = Math.round(n.x * 100) + "," + Math.round(n.z * 100) + "," + Math.round(n.dot(vertex(quad, 0)) * 1000);
            double[] range = planes.computeIfAbsent(key, k -> new double[] { Double.MAX_VALUE, -Double.MAX_VALUE });
            // never squeezed: a wall piece shows as many casing columns as it is px long
            double uMin = Double.MAX_VALUE, uMax = -Double.MAX_VALUE, along = 0;
            for (int i = 0; i < 4; i++) {
                uMin = Math.min(uMin, localU(quad, i));
                uMax = Math.max(uMax, localU(quad, i));
                for (int j = 0; j < 4; j++) {
                    Vec3 d = vertex(quad, i).subtract(vertex(quad, j));
                    along = Math.max(along, Math.sqrt(d.x * d.x + d.z * d.z) * 16);
                }
            }
            assertEquals(along, uMax - uMin, 1e-3, label + ": a wall's texture is laid one texel to the px");
            for (int i = 0; i < 4; i++) {
                range[0] = Math.min(range[0], localU(quad, i));
                range[1] = Math.max(range[1], localU(quad, i));
            }
        }
        assertFalse(planes.isEmpty(), label + ": has walls");
        for (var entry : planes.entrySet()) {
            assertEquals(0, entry.getValue()[0], 1e-3, label + ": wall " + entry.getKey() + " starts at the border");
            assertEquals(16, entry.getValue()[1], 1e-3, label + ": wall " + entry.getKey() + " ends at the border");
        }
    }

    @Test
    void halfWallsShowTheFrameAtBothEnds() {
        TextureAtlasSprite casing = sprite("casing"), plate = sprite("plate");
        for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
            for (float angle : new float[] { 0f, 15f }) {
                boolean turned = face == AttachFace.CEILING;
                ConsoleOrientation orientation = ConsoleOrientation.of(face, Direction.NORTH);
                // a half console in either half of its block
                for (float offset : new float[] { 0f, 8f }) {
                    ConsoleShape shape = ConsoleShape.of(angle, 2f, turned, ConsoleShape.HALF_DEPTH, offset);
                    ConsoleMesh.Mesh mesh = ConsoleMesh.build(orientation, shape, ConsoleMesh.Connections.NONE, casing, null, plate,
                            null, true, false, null);
                    assertWallsFramedAtBothEnds(mesh, casing, orientation.normal(), "half console " + face + " " + angle + " at " + offset);
                }
                // and every half corner
                for (CornerKind kind : CornerKind.values())
                    for (CornerSize size : CornerSize.values()) {
                        if (size == CornerSize.FULL)
                            continue;
                        ConsoleShape shape = ConsoleShape.of(angle, 2f, turned, ConsoleShape.HALF_DEPTH, 0f);
                        CornerMesh.Corner corner = new CornerMesh.Corner(kind, size, turned, FacePaint.Edges.NONE, FacePaint.Edges.NONE);
                        ConsoleMesh.Mesh mesh = ConsoleMesh.build(orientation, shape, ConsoleMesh.Connections.NONE, casing, null, plate,
                                null, true, false, null, corner);
                        assertWallsFramedAtBothEnds(mesh, casing, orientation.normal(), kind + " " + size + " " + face + " " + angle);
                    }
            }
    }


    /**
     * Smooth lighting shades a quad's corner i as the i-th corner of the
     * quad's bounds on its face (see ConsoleMesh.vanillaStart), wherever the
     * corner really is. On a corner every face quad's corners must therefore
     * sit near those bounds corners, or the light of somewhere else is drawn
     * there. Found in the dev client (2026-12-21): pieces cut by the crease
     * were whole triangles, and a dark wedge ran along the crease under a
     * ceiling and by walls. Measured across the face, not along its normal,
     * since a slope's corners are at different heights by design.
     */
    @Test
    void cornerFaceQuadsAreShadedWhereTheyAre() {
        TextureAtlasSprite casing = sprite("casing"), plate = sprite("plate");
        for (CornerKind kind : CornerKind.values())
            for (CornerSize size : CornerSize.values())
                for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
                    for (float angle : ANGLES) {
                        boolean turned = face == AttachFace.CEILING;
                        ConsoleShape shape = ConsoleShape.of(angle, 2f, turned);
                        CornerMesh.Corner corner = new CornerMesh.Corner(kind, size, turned, FacePaint.Edges.NONE, FacePaint.Edges.NONE);
                        ConsoleOrientation orientation = ConsoleOrientation.of(face, Direction.NORTH);
                        ConsoleMesh.Mesh mesh = ConsoleMesh.build(orientation, shape, ConsoleMesh.Connections.NONE, casing, null, plate,
                                null, true, false, null, corner);
                        Vec3 up = orientation.normal();
                        double worst = 0;
                        for (BakedQuad quad : mesh.quads()) {
                            Vec3 area = areaVector(quad);
                            if (area.length() < 1e-9 || area.dot(up) / area.length() < 0.5)
                                continue;
                            // the side the game shades it as: the one baked into the quad
                            Direction side = quad.getDirection();
                            double[] bounds = { 9, -9, 9, -9, 9, -9 };
                            for (int k = 0; k < 4; k++) {
                                Vec3 p = vertex(quad, k);
                                bounds[0] = Math.min(bounds[0], p.y);
                                bounds[1] = Math.max(bounds[1], p.y);
                                bounds[2] = Math.min(bounds[2], p.z);
                                bounds[3] = Math.max(bounds[3], p.z);
                                bounds[4] = Math.min(bounds[4], p.x);
                                bounds[5] = Math.max(bounds[5], p.x);
                            }
                            net.minecraft.client.renderer.FaceInfo info = net.minecraft.client.renderer.FaceInfo.fromFacing(side);
                            for (int k = 0; k < 4; k++) {
                                net.minecraft.client.renderer.FaceInfo.VertexInfo at = info.getVertexInfo(k);
                                Vec3 p = vertex(quad, k);
                                Vec3 d = new Vec3(p.x - bounds[at.xFace], p.y - bounds[at.yFace], p.z - bounds[at.zFace]);
                                Vec3 axis = new Vec3(side.getStepX(), side.getStepY(), side.getStepZ());
                                double off = d.subtract(axis.scale(d.dot(axis))).length() * 16;
                                worst = Math.max(worst, off);
                            }
                        }
                        assertTrue(worst <= 1.5, kind + " " + size + " " + face + " " + angle
                                + ": a face corner is shaded as a place " + worst + " px away");
                    }
    }
}
