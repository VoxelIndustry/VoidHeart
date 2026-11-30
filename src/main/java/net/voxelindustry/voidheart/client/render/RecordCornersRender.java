package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.client.render.energy.LeapingArc;
import net.voxelindustry.voidheart.common.content.recollection.BuildRecording;
import net.voxelindustry.voidheart.common.content.recollection.RecollectionContent;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The box a Boundless Memoriam in hand is set to record: a dashed violet outline from its first corner to its second, or to the block looked at while only
 * the first is set, red once a side runs past {@value BuildRecording#MAX_SIDE} blocks. Blended, so it keeps its hue by day; twelve edges of dashes, a few
 * hundred quads at the largest.
 */
public final class RecordCornersRender
{
    private static final int   BOX_RGB     = 0xB89CFF;
    private static final int   TOO_BIG_RGB = 0xFF4A3D;
    private static final int   ALPHA       = 200;
    private static final float WIDTH       = 0.025F;
    private static final float DASH        = 0.5F;
    private static final float GROW        = 0.01F;
    /** Enough for the largest box a memoriam records */
    private static final int   MAX_DASHES  = 64;

    private RecordCornersRender()
    {
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null)
            return;
        RecollectionContent.Corners corners = null;
        for (var hand : InteractionHand.values())
        {
            corners = player.getItemInHand(hand).get(RecollectionContent.RECORD_CORNERS);
            if (corners != null)
                break;
        }
        if (corners == null || !corners.dimension().equals(minecraft.level.dimension()))
            return;
        var second = corners.second().orElse(lookedAt(minecraft.hitResult));
        if (second == null)
            return;

        var first = corners.first();
        var min = BlockPos.min(first, second);
        var max = BlockPos.max(first, second);
        int color = ARGB.color(ALPHA, BuildRecording.fits(first, second) ? BOX_RGB : TOO_BIG_RGB);
        var camera = context.levelState().cameraRenderState.pos;
        var lo = new Vector3f((float) (min.getX() - camera.x) - GROW, (float) (min.getY() - camera.y) - GROW, (float) (min.getZ() - camera.z) - GROW);
        var hi = new Vector3f((float) (max.getX() + 1 - camera.x) + GROW, (float) (max.getY() + 1 - camera.y) + GROW, (float) (max.getZ() + 1 - camera.z) + GROW);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) -> box(pose, buffer, lo, hi, color));
    }

    private static @Nullable BlockPos lookedAt(@Nullable HitResult hit)
    {
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block.getBlockPos() : null;
    }

    private static void box(PoseStack.Pose pose, VertexConsumer buffer, Vector3f lo, Vector3f hi, int color)
    {
        float[] xs = { lo.x, hi.x }, ys = { lo.y, hi.y }, zs = { lo.z, hi.z };
        var xAxis = new Vector3f(1, 0, 0);
        var yAxis = new Vector3f(0, 1, 0);
        var zAxis = new Vector3f(0, 0, 1);
        for (float a : ys)
            for (float b : zs)
                dashes(pose, buffer, new Vector3f(lo.x, a, b), new Vector3f(hi.x, a, b), yAxis, zAxis, color);
        for (float a : xs)
            for (float b : zs)
                dashes(pose, buffer, new Vector3f(a, lo.y, b), new Vector3f(a, hi.y, b), xAxis, zAxis, color);
        for (float a : xs)
            for (float b : ys)
                dashes(pose, buffer, new Vector3f(a, b, lo.z), new Vector3f(a, b, hi.z), xAxis, yAxis, color);
    }

    /** An edge as dashes half a block long with gaps as long between them, starting and ending on a dash. */
    private static void dashes(PoseStack.Pose pose, VertexConsumer buffer, Vector3f from, Vector3f to, Vector3f side, Vector3f up, int color)
    {
        float length = from.distance(to);
        // An oversized box, its second corner far off, stretches its dashes rather than drawing more of them
        int count = Math.clamp(Math.round(length / (DASH * 2)), 1, MAX_DASHES);
        float step = length / count;
        var axis = new Vector3f(to).sub(from).normalize();
        for (int i = 0; i < count; i++)
        {
            var start = new Vector3f(axis).mul(i * step).add(from);
            var end = new Vector3f(axis).mul(Math.min(length, i * step + step / 2)).add(from);
            LeapingArc.ribbon(pose, buffer, start, end, side, up, WIDTH, color);
        }
        LeapingArc.ribbon(pose, buffer, new Vector3f(axis).mul(Math.max(0, length - step / 4)).add(from), to, side, up, WIDTH, color);
    }
}
