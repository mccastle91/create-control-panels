package dev.mccastle91.createcontrolling.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.mccastle91.createcontrolling.panel.ConsoleOrientation;
import dev.mccastle91.createcontrolling.panel.ConsolePicker;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CornerGeometry;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelFaceGeometry;
import dev.mccastle91.createcontrolling.util.BlockSpace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix3f;
import org.joml.Matrix4d;
import org.joml.Matrix4dc;
import org.joml.Matrix4f;

import java.util.Optional;

/**
 * The block highlight for consoles. The selection voxel shape is a stack of
 * boxes (so rays reach raised parts), which outlines as a stepped mess; this
 * draws instead the component under the crosshair, tilted with the face (for
 * a part with several click zones, the one aimed at: a guarded switch's lever
 * or its raised lid), or — when none is aimed at — the console's true wedge.
 */
public final class ConsoleOutline {

    // drawn in StyleColor.HIGHLIGHT: vanilla's highlight colour, unless a resource pack changes it

    private ConsoleOutline() {
    }

    /** Draws the highlight for a console hit; false if the target isn't a console (leave it to vanilla). */
    public static boolean render(BlockHitResult hit, Vec3 camera, PoseStack poseStack, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos pos = hit.getBlockPos();
        if (mc.level == null || mc.player == null)
            return false;
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof PanelBlock) || !(mc.level.getBlockEntity(pos) instanceof PanelBlockEntity block))
            return false;

        Vec3 origin = Vec3.atLowerCornerOf(pos);
        Vec3 eye = BlockSpace.eye(mc.level, pos, mc.player).subtract(origin);
        Vec3 point = BlockSpace.point(mc.level, pos, hit.getLocation()).subtract(origin);
        Optional<ConsolePicker.Aimed> aimed = ConsolePicker.pick(block, eye, point.subtract(eye),
                dev.mccastle91.createcontrolling.panel.element.PanelElement::takesClicks);
        Optional<ConsolePicker.Pick> pick = aimed.map(ConsolePicker.Aimed::pick);
        PanelBlockEntity panel = aimed.map(ConsolePicker.Aimed::console).orElseGet(() -> block.consoleAt(point));
        state = panel.getBlockState();

        poseStack.pushPose();
        Matrix4dc toWorld = BlockSpace.toWorld(mc.level, pos);
        if (toWorld == null) {
            poseStack.translate(origin.x - camera.x, origin.y - camera.y, origin.z - camera.z);
        } else {
            // a ship's block is drawn where the ship stands, not at its far-off plot: put together
            // in doubles, since a plot's coordinates are too large for the pose's floats
            Matrix4f placed = new Matrix4f(new Matrix4d().translate(-camera.x, -camera.y, -camera.z)
                    .mul(toWorld).translate(origin.x, origin.y, origin.z));
            poseStack.last().pose().mul(placed);
            poseStack.last().normal().mul(new Matrix3f(placed));
        }
        Lines lines = new Lines(buffers.getBuffer(RenderType.lines()), poseStack.last());
        CornerGeometry corner = panel.cabinet() == null ? PanelBlock.corner(state, panel.shape()) : null;
        if (pick.isPresent())
            box(lines, PanelFaceGeometry.of(state, panel.shape(), pick.get().element().side()), pick.get().box());
        else if (corner != null)
            corner(lines, ConsoleOrientation.of(state), corner);
        else
            // a cabinet is outlined as the box it is with its doors shut
            body(lines, ConsoleOrientation.of(state),
                    panel.cabinet() != null ? panel.cabinet().bodyShape() : panel.shape());
        poseStack.popPose();
        return true;
    }

    /**
     * The highlight of one part of a console that is not a block of the world
     * (it rides a contraption); the pose stands at the corner of its block.
     */
    static void part(PanelBlockEntity panel, ConsolePicker.Pick pick, PoseStack poseStack, MultiBufferSource buffers) {
        Lines lines = new Lines(buffers.getBuffer(RenderType.lines()), poseStack.last());
        box(lines, PanelFaceGeometry.of(panel.getBlockState(), panel.shape(), pick.element().side()), pick.box());
    }

    /** The box the click ray hit ({x0, y0, z0, x1, y1, z1} in face px), standing on the face. */
    private static void box(Lines lines, PanelFaceGeometry face, float[] box) {
        double x0 = box[0], y0 = box[1], z0 = box[2], x1 = box[3], y1 = box[4], z1 = box[5];
        Vec3[] lo = { face.point(x0, y0, z0), face.point(x1, y0, z0), face.point(x1, y1, z0), face.point(x0, y1, z0) };
        Vec3[] hi = { face.point(x0, y0, z1), face.point(x1, y0, z1), face.point(x1, y1, z1), face.point(x0, y1, z1) };
        for (int i = 0; i < 4; i++) {
            lines.line(lo[i], lo[(i + 1) % 4]);
            lines.line(hi[i], hi[(i + 1) % 4]);
            lines.line(lo[i], hi[i]);
        }
    }

    /** The wedge: base, sloped top and its vertical edges (the low ones vanish on a knife edge). */
    private static void body(Lines lines, ConsoleOrientation orientation, ConsoleShape shape) {
        double far = shape.farHeight() / 16.0;
        double near = shape.nearHeight() / 16.0;
        // a half panel's wedge covers only part of the block along z
        double z0 = shape.zStart(), z1 = shape.zEnd();
        Vec3[] lo = { new Vec3(0, 0, z0), new Vec3(1, 0, z0), new Vec3(1, 0, z1), new Vec3(0, 0, z1) };
        Vec3[] hi = { new Vec3(0, far, z0), new Vec3(1, far, z0), new Vec3(1, near, z1), new Vec3(0, near, z1) };
        for (int i = 0; i < 4; i++) {
            lo[i] = orientation.apply(lo[i]);
            hi[i] = orientation.apply(hi[i]);
        }
        for (int i = 0; i < 4; i++) {
            lines.line(lo[i], lo[(i + 1) % 4]);
            lines.line(hi[i], hi[(i + 1) % 4]);
            lines.line(lo[i], hi[i]);
        }
    }

    /**
     * A corner: each side's face as its plan polygon at the height of that
     * side's face (the crease drawn once per side, as the fold it is), and
     * under every other edge of the plan its wall: the base line and the
     * upright at each end.
     */
    private static void corner(Lines lines, ConsoleOrientation orientation, CornerGeometry corner) {
        for (int side = 0; side < CornerGeometry.SIDES; side++) {
            float[][] plan = corner.planPolygon(side);
            for (int i = 0; i < plan.length; i++) {
                float[] a = plan[i], b = plan[(i + 1) % plan.length];
                Vec3 aTop = cornerPoint(orientation, a, corner.sideHeight(side, a[0], a[1]));
                Vec3 bTop = cornerPoint(orientation, b, corner.sideHeight(side, b[0], b[1]));
                lines.line(aTop, bTop);
                if (corner.onCrease(a[0], a[1]) && corner.onCrease(b[0], b[1]))
                    continue;
                Vec3 aBase = cornerPoint(orientation, a, 0), bBase = cornerPoint(orientation, b, 0);
                lines.line(aBase, bBase);
                lines.line(aBase, aTop);
                lines.line(bBase, bTop);
            }
        }
    }

    /** A plan point (px) at a height (px) of a corner's model space, block-local. */
    private static Vec3 cornerPoint(ConsoleOrientation orientation, float[] plan, float height) {
        return orientation.apply(new Vec3(plan[0] / 16.0, height / 16.0, plan[1] / 16.0));
    }

    private record Lines(VertexConsumer consumer, PoseStack.Pose pose) {

        void line(Vec3 a, Vec3 b) {
            Vec3 d = b.subtract(a);
            double length = d.length();
            if (length < 1e-4)
                return;
            d = d.scale(1 / length);
            ClientCompat.lineVertex(consumer, pose, (float) a.x, (float) a.y, (float) a.z, StyleColor.HIGHLIGHT.argb(),
                    (float) d.x, (float) d.y, (float) d.z);
            ClientCompat.lineVertex(consumer, pose, (float) b.x, (float) b.y, (float) b.z, StyleColor.HIGHLIGHT.argb(),
                    (float) d.x, (float) d.y, (float) d.z);
        }
    }
}
