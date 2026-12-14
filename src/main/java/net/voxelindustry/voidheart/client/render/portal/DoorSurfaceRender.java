package net.voxelindustry.voidheart.client.render.portal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Look;
import net.voxelindustry.voidheart.common.content.door.DoorSights;
import net.voxelindustry.voidheart.common.content.portalframe.PortalSight;

/**
 * Draws the surface in each open linked door's doorway with {@code portal_surface.fsh}, as a portal's: opaque and writing depth, so whoever crosses it is
 * cut at the threshold.
 * <p>
 * The doorway is the door's block, two high, the surface standing where the shut panel stands, so the open panel swings clear of it from its hinge
 * rather than cutting through it. Each side is its own quad
 * showing the far side that way, culled from behind ({@link PortalSurfaceRender#doorSurfaceType}), so the two share their plane without fighting. Both
 * stop where the open panel stands aside, which would otherwise cut through them; their plane coordinates still run over the whole block, so the far
 * side lines up with the blocks it stands for. The rim and the void start from the middle of the threshold.
 * <p>
 * Per frame: two quads per door drawn, opening, open or closing. Under a shader pack nothing is drawn, and doors look as they always have.
 */
public final class DoorSurfaceRender
{
    /** Its sizes go to the shader in 64ths of a block, the threshold's place in quarters from two blocks before the doorway, each in a short. */
    private static final int SIZE_UNITS = 64;
    private static final int CORE_UNITS = 4;
    /** Where the rim and the void start from on the doorway, from its left edge and its foot, in blocks. */
    private static final float START_ACROSS = DoorSights.OPEN_WIDTH / 2F;
    private static final float START_UP     = 0;

    private DoorSurfaceRender()
    {
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        if (!PortalSurfaceRender.drawsSurfaces() || DoorSurfaces.SURFACES.isEmpty())
            return;
        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();

        for (var surface : DoorSurfaces.SURFACES.values())
        {
            if (!surface.drawn())
                continue;
            var look = surface.look(partialTicks);
            for (var side : new Direction[] { surface.facing, surface.facing.getOpposite() })
            {
                var sight = side == surface.facing ? surface.fromFront : surface.fromBack;
                var type = sight.ready() ? sight.renderType() : PortalSurfaceRender.DOOR_BLIND;
                collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> side(pose, buffer, surface, side, sight.ready(), look, camera));
            }
        }
    }

    /**
     * The quad seen from this side, wound counter-clockwise as that side sees it.
     */
    private static void side(PoseStack.Pose pose, VertexConsumer buffer, DoorSurfaces.Surface surface, Direction side, boolean seen, Look look, Vec3 camera)
    {
        var middle = surface.middle();
        var right = PortalSight.rightLookingIn(side);
        float width = DoorSights.OPEN_WIDTH, height = DoorSights.OPEN_HEIGHT;

        // The open part of the doorway, as seen from this side: rightward from its left edge
        boolean alongAxis = right.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        float from = (float) (alongAxis ? surface.openFrom : 1 - surface.openTo);
        float to = (float) (alongAxis ? surface.openTo : 1 - surface.openFrom);

        int coreU = Math.round((START_ACROSS + 2) * CORE_UNITS);
        int coreV = Math.round((START_UP + 2) * CORE_UNITS);
        int size = Math.round(width * SIZE_UNITS) | Math.round(height * SIZE_UNITS) << 16;
        float sightShown = seen ? look.sight() : 0;

        for (int corner = 0; corner < 4; corner++)
        {
            float u = corner == 1 || corner == 2 ? to : from;
            float v = corner >= 2 ? height : 0;
            double across = u - width / 2D, upward = v - height / 2D;
            double x = middle.x + right.getStepX() * across - camera.x;
            double y = middle.y + upward - camera.y;
            double z = middle.z + right.getStepZ() * across - camera.z;
            buffer.addVertex(pose, (float) x, (float) y, (float) z)
                    .setColor(look.rim(), look.spread(), sightShown, look.tear())
                    .setUv(u, v)
                    .setUv1(coreU, coreV)
                    .setLight(size)
                    .setNormal(pose, side.getStepX(), side.getStepY(), side.getStepZ());
        }
    }
}
