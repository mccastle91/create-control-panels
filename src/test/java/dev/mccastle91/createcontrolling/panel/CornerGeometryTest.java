package dev.mccastle91.createcontrolling.panel;

import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The corner's two console faces and the crease between them, in model space. */
class CornerGeometryTest {

    private static final float[] ANGLES = { 0f, 15f, 30f, 45f };
    private static final int N = 0, S = 1, W = 2, E = 3;

    private static ConsoleShape shape(AttachFace face, float angle, float front) {
        return ConsoleShape.of(angle, front, face == AttachFace.CEILING);
    }

    private static CornerGeometry corner(CornerKind kind, CornerSize size, float angle, float front) {
        return CornerGeometry.of(kind, size, ConsoleShape.of(angle, front), false);
    }

    /** Height (blocks) of a face plane at a plan point (blocks): independent of CornerGeometry's own code. */
    private static double planeAt(Vec3 origin, Vec3 normal, double x, double z) {
        return origin.y - (normal.x * (x - origin.x) + normal.z * (z - origin.z)) / normal.y;
    }

    @Test
    void eachSideIsItsRunsFace() {
        for (CornerKind kind : CornerKind.values())
            for (CornerSize size : CornerSize.values())
                for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
                    for (float angle : ANGLES) {
                        CornerGeometry corner = CornerGeometry.of(kind, size, shape(face, angle, 2f), face == AttachFace.CEILING);
                        String label = kind + " " + size + " " + face + " " + angle;
                        if (face == AttachFace.CEILING && angle > 0)
                            assertTrue(corner.sideShape(0).reversed(), label);
                        for (int side = 0; side < CornerGeometry.SIDES; side++) {
                            int edge = corner.joinedEdge(side);
                            assertEquals(side, corner.sideTouching(edge), label);
                            // the run beside that edge is a plain console of the side's shape: its face, carried
                            // by the side's quarter turn (written out here, not through the geometry) and shifted a block
                            PanelFaceGeometry run = PanelFaceGeometry.model(corner.sideShape(side));
                            Vec3 origin = side == 0 ? run.origin() : new Vec3(run.origin().z, run.origin().y, 1 - run.origin().x);
                            Vec3 normal = side == 0 ? run.normal() : new Vec3(run.normal().z, run.normal().y, -run.normal().x);
                            double dx = edge == W ? -1 : edge == E ? 1 : 0;
                            double dz = edge == N ? -1 : edge == S ? 1 : 0;
                            Vec3 shifted = origin.add(dx, 0, dz);
                            // the polygon's vertices on the joined edge
                            double lineX = edge == W ? 0 : edge == E ? 16 : Double.NaN;
                            double lineZ = edge == N ? 0 : edge == S ? 16 : Double.NaN;
                            double[] ends = new double[2];
                            int found = 0;
                            for (float[] v : corner.planPolygon(side)) {
                                boolean onEdge = Double.isNaN(lineX) ? Math.abs(v[1] - lineZ) < 1e-4 : Math.abs(v[0] - lineX) < 1e-4;
                                if (onEdge && found < 2)
                                    ends[found++] = Double.isNaN(lineX) ? v[0] : v[1];
                            }
                            assertEquals(2, found, label + " side " + side + " reaches its joined edge");
                            PanelFaceGeometry mine = corner.modelFace(side);
                            for (int i = 0; i <= 4; i++) {
                                double t = ends[0] + (ends[1] - ends[0]) * i / 4.0;
                                double x = Double.isNaN(lineX) ? t / 16 : lineX / 16;
                                double z = Double.isNaN(lineX) ? lineZ / 16 : t / 16;
                                double neighbour = planeAt(shifted, normal, x, z);
                                double here = planeAt(mine.origin(), mine.normal(), x, z);
                                assertEquals(neighbour, here, 1e-4, label + " side " + side + " point " + i);
                                // and the corner's own surface is that height on the edge
                                assertEquals(here * 16, corner.surfaceHeight((float) (x * 16), (float) (z * 16)), 1e-3, label);
                            }
                        }
                    }
    }

    @Test
    void heightsAtTheCorners() {
        CornerGeometry outer = corner(CornerKind.OUTER, CornerSize.FULL, 45f, 0f);
        assertEquals(16f, outer.surfaceHeight(0, 0), 1e-3);
        assertEquals(0f, outer.surfaceHeight(16, 16), 1e-3);
        assertEquals(0f, outer.surfaceHeight(16, 0), 1e-3);
        assertEquals(0f, outer.surfaceHeight(0, 16), 1e-3);
        CornerGeometry inner = corner(CornerKind.INNER, CornerSize.FULL, 45f, 0f);
        assertEquals(16f, inner.surfaceHeight(0, 0), 1e-3);
        assertEquals(0f, inner.surfaceHeight(16, 16), 1e-3);
        assertEquals(16f, inner.surfaceHeight(16, 0), 1e-3);
        assertEquals(16f, inner.surfaceHeight(0, 16), 1e-3);
    }

    @Test
    void theFrontPointIsTheLowOneNearestThePlayer() {
        for (CornerKind kind : CornerKind.values()) {
            CornerGeometry floor = corner(kind, CornerSize.FULL, 30f, 2f);
            assertEquals(2f, floor.surfaceHeight(16, 16), 1e-3, "floor " + kind);
            CornerGeometry ceiling = CornerGeometry.of(kind, CornerSize.FULL, shape(AttachFace.CEILING, 30f, 2f), true);
            assertEquals(2f, ceiling.surfaceHeight(0, 0), 1e-3, "ceiling " + kind);
        }
    }

    @Test
    void aFlatCeilingCornerTurnsLikeItsAngledOnes() {
        ConsoleShape flat = shape(AttachFace.CEILING, 0f, 2f);
        CornerGeometry plain = CornerGeometry.of(CornerKind.OUTER, CornerSize.FULL, flat, false);
        CornerGeometry turned = CornerGeometry.of(CornerKind.OUTER, CornerSize.FULL, flat, true);
        CornerGeometry angled = CornerGeometry.of(CornerKind.OUTER, CornerSize.FULL, shape(AttachFace.CEILING, 15f, 2f), true);
        assertEquals(W, plain.joinedEdge(0));
        assertEquals(angled.joinedEdge(0), turned.joinedEdge(0));
        assertEquals(angled.joinedEdge(1), turned.joinedEdge(1));
        assertEquals(E, turned.joinedEdge(0));
        assertTrue(turned.turned());
        assertFalse(plain.turned());
        assertEquals(S, turned.joinedEdge(1));
    }

    @Test
    void theCreaseMovesWithTheSlope() {
        CornerGeometry flat = corner(CornerKind.OUTER, CornerSize.FULL, 0f, 2f);
        float[] c = flat.creaseLine(0);
        assertEquals(0f, c[0] * 8 + c[1] * 8 + c[2], 1e-3, "flat: the crease passes design (8, 8)");

        CornerGeometry steep = corner(CornerKind.OUTER, CornerSize.FULL, 45f, 0f);
        c = steep.creaseLine(0);
        assertTrue(Math.abs(c[2]) > 1e-2, "not through design (0, 0)");
        assertTrue(Math.abs(c[0] * 16 + c[1] * 16 + c[2]) > 1e-2, "not through design (16, 16)");
        // the design point that sits over plan (8, 8)
        PanelFaceGeometry face = steep.modelFace(0);
        Vec3 onFace = face.toFace(new Vec3(0.5, steep.surfaceHeight(8, 8) / 16.0, 0.5));
        assertEquals(0f, (float) (c[0] * onFace.x + c[1] * onFace.y + c[2]), 1e-3);
        assertEquals(0.0, onFace.z, 1e-3, "that point is on the face");
    }

    @Test
    void aPartAcrossTheCreaseIsRefused() {
        CornerGeometry corner = corner(CornerKind.OUTER, CornerSize.FULL, 15f, 2f);
        assertFalse(corner.footprintClear(0, 7, 7, 3, 3));
        assertTrue(corner.footprintClear(0, 2, 12, 3, 3));
    }

    /**
     * The plan expected a 4 px tall part touching the valley to be refused. It is
     * not, and cannot be: a face's normal leans towards its low side, away from
     * the other plane's rise, and the two faces of a corner meet at 120 degrees or
     * wider (their normals are at most 60 degrees apart at 45 degrees), so a box
     * standing on one never reaches the other. Pinned as a sweep, so a later
     * change of geometry that makes boxClear bite shows up.
     */
    @Test
    void aTallPartTouchingTheValleyStillClearsTheOtherSide() {
        int touching = 0;
        for (float angle : ANGLES) {
            CornerGeometry corner = corner(CornerKind.INNER, CornerSize.FULL, angle, 0f);
            for (int side = 0; side < 2; side++)
                for (float y = 0f; y <= 12f; y += 2f)
                    for (float x = -4f; x <= 20f; x += 0.05f) {
                        if (!corner.footprintClear(side, x, y, 2, 2))
                            continue;
                        for (float height : new float[] { 0.5f, 4f, 16f })
                            assertTrue(corner.boxClear(side, x, y, 2, 2, height), angle + " " + side + " " + x + "," + y);
                        if (!corner.footprintClear(side, x - 0.05f, y, 2, 2) || !corner.footprintClear(side, x + 0.05f, y, 2, 2))
                            touching++;
                    }
        }
        assertTrue(touching > 0, "the sweep reached the crease");
    }

    @Test
    void outerCornersNeverCutIn() {
        CornerGeometry corner = corner(CornerKind.OUTER, CornerSize.FULL, 45f, 0f);
        for (float x = 0; x <= 14; x += 1f)
            for (float y = 0; y <= 14; y += 1f)
                if (corner.footprintClear(0, x, y, 2, 2))
                    assertTrue(corner.boxClear(0, x, y, 2, 2, 4f), x + "," + y);
    }

    @Test
    void halfSizesHaveTheirFootprint() {
        CornerGeometry shortOuter = corner(CornerKind.OUTER, CornerSize.SHORT, 15f, 2f);
        assertTrue(Float.isNaN(shortOuter.surfaceHeight(12, 12)));
        assertFalse(Float.isNaN(shortOuter.surfaceHeight(4, 4)));
        CornerGeometry longOuter = corner(CornerKind.OUTER, CornerSize.LONG, 15f, 2f);
        assertTrue(Float.isNaN(longOuter.surfaceHeight(4, 4)));
        assertFalse(Float.isNaN(longOuter.surfaceHeight(4, 12)));
    }

    @Test
    void polygonsAreCounterClockwiseFromAbove() {
        for (CornerKind kind : CornerKind.values())
            for (CornerSize size : CornerSize.values())
                for (boolean turned : new boolean[] { false, true }) {
                    double total = 0;
                    for (int side = 0; side < 2; side++) {
                        float[][] p = CornerGeometry.of(kind, size, ConsoleShape.of(15f, 2f, turned), turned).planPolygon(side);
                        double area = 0;
                        for (int i = 0; i < p.length; i++) {
                            float[] a = p[i], b = p[(i + 1) % p.length];
                            area += a[0] * -b[1] - b[0] * -a[1]; // x right, north (-z) up
                        }
                        assertTrue(area > 0, kind + " " + size + " " + side);
                        total += area / 2;
                    }
                    // the whole block, three quarters (an L), a quarter, or half (an offset corner)
                    double wanted = size == CornerSize.FULL ? 256 : size == CornerSize.LONG ? 192 : size == CornerSize.SHORT ? 64 : 128;
                    assertEquals(wanted, total, 1e-3, kind + " " + size + (turned ? " turned" : ""));
                }
    }

    /*
     * An offset half corner joins one run on its front half and the other on
     * its back half: one arm runs the length of the block, half a block wide,
     * and the other turns off in the quarter at one end. Worked out by hand
     * for a floor corner facing north (front point (16, 16)): an outer corner
     * joins runs west and north of it, an inner one runs east and south.
     */
    @Test
    void offsetCornersHaveTheirFootprint() {
        // {size, kind}: points inside, then points outside
        assertFootprint(CornerKind.OUTER, CornerSize.OFFSET, new float[][] { { 4, 12 }, { 4, 4 } }, new float[][] { { 12, 12 }, { 12, 4 } });
        assertFootprint(CornerKind.OUTER, CornerSize.OFFSET_MIRRORED, new float[][] { { 12, 4 }, { 4, 4 } }, new float[][] { { 12, 12 }, { 4, 12 } });
        assertFootprint(CornerKind.INNER, CornerSize.OFFSET, new float[][] { { 12, 4 }, { 12, 12 } }, new float[][] { { 4, 4 }, { 4, 12 } });
        assertFootprint(CornerKind.INNER, CornerSize.OFFSET_MIRRORED, new float[][] { { 4, 12 }, { 12, 12 } }, new float[][] { { 4, 4 }, { 12, 4 } });
    }

    private static void assertFootprint(CornerKind kind, CornerSize size, float[][] in, float[][] out) {
        for (float angle : ANGLES) {
            CornerGeometry floor = corner(kind, size, angle, 2f);
            CornerGeometry ceiling = CornerGeometry.of(kind, size, shape(AttachFace.CEILING, angle, 2f), true);
            for (float[] p : in) {
                assertFalse(Float.isNaN(floor.surfaceHeight(p[0], p[1])), kind + " " + size + " " + angle + " has " + p[0] + "," + p[1]);
                // a ceiling's plan is the floor's turned 180 degrees
                assertFalse(Float.isNaN(ceiling.surfaceHeight(16 - p[0], 16 - p[1])), kind + " " + size + " ceiling " + angle);
            }
            for (float[] p : out) {
                assertTrue(Float.isNaN(floor.surfaceHeight(p[0], p[1])), kind + " " + size + " " + angle + " lacks " + p[0] + "," + p[1]);
                assertTrue(Float.isNaN(ceiling.surfaceHeight(16 - p[0], 16 - p[1])), kind + " " + size + " ceiling " + angle);
            }
        }
    }

    /** The two sides meet without a step: wherever their plans touch, both planes stand at the same height. */
    @Test
    void theSidesMeetAtTheCrease() {
        for (CornerKind kind : CornerKind.values())
            for (CornerSize size : CornerSize.values())
                for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING })
                    for (float angle : ANGLES) {
                        CornerGeometry corner = CornerGeometry.of(kind, size, shape(face, angle, 2f), face == AttachFace.CEILING);
                        int shared = 0;
                        for (float[] a : corner.planPolygon(0))
                            for (float[] b : corner.planPolygon(1))
                                if (Math.abs(a[0] - b[0]) < 1e-3 && Math.abs(a[1] - b[1]) < 1e-3) {
                                    shared++;
                                    assertEquals(corner.sideHeight(0, a[0], a[1]), corner.sideHeight(1, a[0], a[1]), 1e-3,
                                            kind + " " + size + " " + face + " " + angle + " at " + a[0] + "," + a[1]);
                                    assertTrue(corner.onCrease(a[0], a[1]), kind + " " + size + " " + face + " crease at " + a[0] + "," + a[1]);
                                }
                        assertEquals(2, shared, kind + " " + size + " " + face + " " + angle + ": the sides share the crease's two ends");
                    }
    }

    @Test
    void kindsSwap() {
        assertEquals(CornerKind.INNER, CornerKind.OUTER.other());
        assertEquals(CornerKind.OUTER, CornerKind.INNER.other());
    }

    @Test
    void theLeftSideIsOnThePlayersLeft() {
        // worked out by hand from the plans, standing at the front point facing the block:
        // a floor outer corner's side 0 is the south-west half (facing north-west, that is the left),
        // an inner corner's side 0 the north-east half; a ceiling's plan is turned and seen mirrored
        for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            for (AttachFace face : new AttachFace[] { AttachFace.FLOOR, AttachFace.CEILING }) {
                boolean ceiling = face == AttachFace.CEILING;
                ConsoleOrientation orientation = ConsoleOrientation.of(face, facing);
                for (CornerSize size : CornerSize.values()) {
                    String label = face + " " + facing + " " + size;
                    CornerGeometry outer = CornerGeometry.of(CornerKind.OUTER, size, shape(face, 15f, 2f), ceiling);
                    CornerGeometry inner = CornerGeometry.of(CornerKind.INNER, size, shape(face, 15f, 2f), ceiling);
                    assertEquals(ceiling ? 1 : 0, outer.leftSide(orientation), "outer " + label);
                    assertEquals(ceiling ? 0 : 1, inner.leftSide(orientation), "inner " + label);
                }
            }
        }
    }
}
