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
}
