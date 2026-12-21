package dev.mccastle91.createcontrolling.panel;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * The face that meets one world side of a console block, as a run sees it:
 * the facing and attach face an ordinary console with that face would have,
 * and its shape, span included. Two consoles side by side may join only where
 * both report the same (see {@link PanelBlock#edgeFace}). On a corner it is
 * the face of the side whose joined edge is there, so a corner continues an
 * ordinary run by the same test two ordinary consoles join by.
 */
public record EdgeFace(Direction facing, AttachFace face, ConsoleShape shape) {
}
