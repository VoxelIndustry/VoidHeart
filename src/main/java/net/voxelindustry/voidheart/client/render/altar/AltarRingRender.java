package net.voxelindustry.voidheart.client.render.altar;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.ForgePreviewRender;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintDraw;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintKind;
import net.voxelindustry.voidheart.client.render.state.VoidAltarRenderState;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.altar.AltarStreams;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.altar.ring.AccretionRingBlock;
import net.voxelindustry.voidheart.common.content.altar.ring.RingContent;
import net.voxelindustry.voidheart.common.content.altar.ring.RingLayout;
import net.voxelindustry.voidheart.common.content.altar.ring.RingTrack;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What turns inside an Accretion Ring, whose body is chunk models: three square bars of metal sliding round its stepped inside,
 * idling dark, which light up in the rite's hue as a rite runs and
 * shed motes that wind down and inward, in the same steps, into the altar's rift, a disc when the ring hangs level with it and a funnel when it hangs high.
 * <p>
 * Render types. The bars are {@link RenderTypes#entitySolid} and each mote's heart {@link RenderTypes#entityCutout}, both writing depth; the light on
 * the bars is {@link VoidHeartRenderTypes#radiant} and the halo round each mote {@link VoidHeartRenderTypes#tint}, neither
 * of which writes any. The bars' light stands off their metal by {@value #LIGHT_GROWTH} so the two never tie.
 * <p>
 * Per frame, worked out while submitting: {@value #BARS} bars of about a dozen boxes, twice, and at most about 170 motes of two quads at the
 * ring's full height, none of either while it rests.
 */
public final class AltarRingRender
{
    private static final RenderType METAL = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(MODID, "textures/block/accretion_ring_metal.png"));
    private static final RenderType HEART = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/accretion_ring_light.png"));
    private static final RenderType LIGHT = VoidHeartRenderTypes.radiant(Identifier.fromNamespaceAndPath(MODID, "textures/entity/accretion_ring_light.png"));
    // Blended rather than added, or by day the sky behind washes it to white
    private static final RenderType HALO  = VoidHeartRenderTypes.tint(Identifier.fromNamespaceAndPath(MODID, "textures/entity/accretion_ring_light.png"));

    private static final float PIXEL = 1 / 16F;

    // The bars, in pixels
    private static final int   BARS         = 3;
    private static final float BAR_LENGTH   = 48;
    private static final float BAR_HALF     = 1.5F;
    private static final float LIGHT_GROWTH = 0.08F;
    private static final int   BAR_ALPHA    = 210;
    // The longest stretch the texture covers without repeating
    private static final float TILE         = 16;

    // The motes: how many each bar sheds, more for each block the ring stands over the rift, what share of the way round they wind and how fast they fall
    private static final int   MOTES_LEVEL    = 24;
    private static final int   MOTES_PER_RISE = 6;
    private static final float WIND           = 0.8F;
    private static final float FALL_TICKS     = 50;
    private static final float MOTE_SCATTER   = 0.12F;
    // Where they end, inside the rift's light, as a share of the track, and the shares of the way over which they appear and go
    private static final float END_SHRINK     = 0.1F;
    private static final float APPEAR         = 0.08F;
    private static final float GO             = 0.94F;
    private static final int   MOTE_ALPHA     = 90;

    /** How far from the altar a player holding a ring block is shown where the rest go. */
    private static final double HINT_DISTANCE = 16;

    private AltarRingRender()
    {
    }

    public static void extract(VoidAltarTile altar, VoidAltarRenderState state, float partialTicks)
    {
        state.ringHints.clear();
        state.ringHeight = altar.getRingHeight();
        if (state.ringHeight == 0)
        {
            hints(altar, state.ringHints);
            return;
        }
        state.ringTurn = altar.ringTurn(partialTicks);
        state.ringWake = altar.ringWake(partialTicks);
        var aspect = altar.getRiteAspect();
        state.ringColor = aspect == null ? AltarRiftRender.RIFT_COLOR : VoidBeamRender.aspectColor(aspect);
        state.ringFall = GameClock.looping(altar.getLevel().getGameTime(), partialTicks, (long) FALL_TICKS) / FALL_TICKS;
    }

    /**
     * The blocks a ring over this altar still lacks, shown to a player holding one near it, at the height they have begun one.
     */
    private static void hints(VoidAltarTile altar, List<HintDraw> hints)
    {
        var player = Minecraft.getInstance().player;
        var ring = RingContent.ACCRETION_RING;
        if (player == null || !player.isHolding(ring.asItem()) || player.distanceToSqr(Vec3.atCenterOf(altar.getBlockPos())) > HINT_DISTANCE * HINT_DISTANCE)
            return;
        var level = altar.getLevel();
        var pos = altar.getBlockPos();
        int height = RingLayout.begun(offset ->
        {
            var state = level.getBlockState(pos.offset(offset));
            return state.is(ring) && AccretionRingBlock.holder(level, pos.offset(offset), state) == null;
        });
        for (int up = 1; up < height; up++)
        {
            // The altar standing there would take the ring for itself
            if (level.getBlockState(pos.above(up)).is(VoidHeartBlocks.VOID_ALTAR))
                return;
        }
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
        {
            BlockPos offset = RingLayout.offset(piece).above(height);
            var present = level.getBlockState(pos.offset(offset));
            if (present.is(ring))
            {
                // Another altar's ring holds it, so none can close here
                if (AccretionRingBlock.holder(level, pos.offset(offset), present) != null)
                    hints.add(new HintDraw(offset, present, HintKind.BLOCKED, false, null, 0));
            }
            else
                hints.add(new HintDraw(offset, ring.defaultBlockState(), present.canBeReplaced() ? HintKind.MISSING : HintKind.CONFLICT, true, null, 0));
        }
    }

    public static void submit(VoidAltarRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                              net.minecraft.client.renderer.state.level.CameraRenderState camera)
    {
        ForgePreviewRender.submitHints(state.ringHints, poseStack, collector, camera);
        if (state.ringHeight > 0)
            submitLight(poseStack, collector, camera.orientation, state.ringHeight, state.ringTurn, state.ringWake, state.ringFall, state.ringColor, state.lightCoords);
    }

    /**
     * Draws what turns in a ring, from the altar's own corner.
     *
     * @param wake from 0 at rest to 1 at work
     * @param fall how far the motes have fallen toward the next one's place, from 0 to 1
     */
    public static void submitLight(PoseStack poseStack, SubmitNodeCollector collector, Quaternionfc facing, int height, float turn, float wake, float fall,
                                   int color, int light)
    {
        poseStack.pushPose();
        poseStack.translate(0.5F, height + 0.5F, 0.5F);
        collector.submitCustomGeometry(poseStack, METAL, (pose, buffer) -> bars(pose, buffer, turn, 0, 0xFFFFFFFF, light));
        if (wake > 0)
        {
            int glow = ARGB.color(Math.round(BAR_ALPHA * wake), color);
            collector.submitCustomGeometry(poseStack, LIGHT, (pose, buffer) -> bars(pose, buffer, turn, LIGHT_GROWTH, glow, LightCoordsUtil.FULL_BRIGHT));

            var right = new Vector3f(1, 0, 0).rotate(facing);
            var up = new Vector3f(0, 1, 0).rotate(facing);
            float drop = height + 0.5F - AltarStreams.RIFT_HEIGHT;
            int heart = ARGB.color(255, ARGB.srgbLerp(0.35F, color, 0xFFFFFF));
            int halo = ARGB.color(Math.round(MOTE_ALPHA * wake), color);
            collector.submitCustomGeometry(poseStack, HEART, (pose, buffer) -> motes(pose, buffer, right, up, turn, wake, fall, drop, PIXEL / 2, heart));
            collector.submitCustomGeometry(poseStack, HALO, (pose, buffer) -> motes(pose, buffer, right, up, turn, wake, fall, drop, PIXEL * 1.5F, halo));
        }
        poseStack.popPose();
    }

    private static float barStart(float turn, int bar)
    {
        return (turn / Mth.TWO_PI + bar / (float) BARS) * RingTrack.LENGTH;
    }

    private static void bars(PoseStack.Pose pose, VertexConsumer buffer, float turn, float growth, int color, int light)
    {
        for (int bar = 0; bar < BARS; bar++)
        {
            // Grown through its width, so the light's boxes meet at the corners rather than overlap, which would add up to bright seams
            for (var run : RingTrack.runs(barStart(turn, bar) - 2 * growth, BAR_LENGTH + 2 * growth, BAR_HALF + growth))
            {
                // Longer than the texture, a run is laid in lengths of it
                for (float x = run.x0(); x < run.x1(); x += TILE)
                {
                    for (float z = run.z0(); z < run.z1(); z += TILE)
                        box(pose, buffer, x * PIXEL, z * PIXEL, Math.min(x + TILE, run.x1()) * PIXEL, Math.min(z + TILE, run.z1()) * PIXEL,
                                (BAR_HALF + growth) * PIXEL, color, light);
                }
            }
        }
    }

    /**
     * A box lying level about the ring's own height, its texture at one texel a pixel.
     */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float z0, float x1, float z1, float half, int color, int light)
    {
        float dx = x1 - x0, dy = 2 * half, dz = z1 - z0;
        face(pose, buffer, color, light, x0, half, z0, 0, 0, dz, dx, 0, 0);
        face(pose, buffer, color, light, x0, -half, z0, dx, 0, 0, 0, 0, dz);
        face(pose, buffer, color, light, x1, -half, z0, 0, dy, 0, 0, 0, dz);
        face(pose, buffer, color, light, x0, -half, z0, 0, 0, dz, 0, dy, 0);
        face(pose, buffer, color, light, x0, -half, z1, dx, 0, 0, 0, dy, 0);
        face(pose, buffer, color, light, x0, -half, z0, 0, dy, 0, dx, 0, 0);
    }

    /**
     * A face from one corner along two edges, whose cross product points out of it.
     */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, int color, int light, float x, float y, float z,
                             float ax, float ay, float az, float bx, float by, float bz)
    {
        float u = ax + ay + az, v = bx + by + bz;
        float nx = (ay * bz - az * by) / (u * v), ny = (az * bx - ax * bz) / (u * v), nz = (ax * by - ay * bx) / (u * v);
        vertex(pose, buffer, x, y, z, 0, 0, color, light, nx, ny, nz);
        vertex(pose, buffer, x + ax, y + ay, z + az, u, 0, color, light, nx, ny, nz);
        vertex(pose, buffer, x + ax + bx, y + ay + by, z + az + bz, u, v, color, light, nx, ny, nz);
        vertex(pose, buffer, x + bx, y + by, z + bz, 0, v, color, light, nx, ny, nz);
    }

    /**
     * Motes shed by each bar, winding down and inward to the rift. Each one's place comes from its number and the time alone.
     */
    private static void motes(PoseStack.Pose pose, VertexConsumer buffer, Vector3f right, Vector3f up, float turn, float wake, float fall, float drop, float half, int color)
    {
        int count = MOTES_LEVEL + Math.round(MOTES_PER_RISE * drop);
        for (int bar = 0; bar < BARS; bar++)
        {
            float start = barStart(turn, bar);
            for (int mote = 0; mote < count; mote++)
            {
                // Numbered from the ring down, each number's scatter staying with it all the way as it falls
                float along = (mote + scatter(bar, mote, 0)) / count + fall;
                along -= Mth.floor(along);
                // As the ring wakes they reach further down
                if (along > wake * GO)
                    continue;
                float inward = along * along;
                // The track drawn smaller and smaller, so they turn its corners all the way in
                float shrink = PIXEL * Mth.lerp(inward, 1, END_SHRINK) * (1 + (scatter(bar, mote, 1) - 0.5F) * MOTE_SCATTER * (1 - along));
                float at = start + along * WIND * RingTrack.LENGTH;
                float y = -drop * along + (scatter(bar, mote, 2) - 0.5F) * MOTE_SCATTER * (1 - along);
                float size = half * Math.min(1, along / APPEAR) * (scatter(bar, mote, 3) < 0.25F ? 1.6F : 1);
                billboard(pose, buffer, RingTrack.x(at) * shrink, y, RingTrack.z(at) * shrink, right, up, size, color);
            }
        }
    }

    private static float scatter(int bar, int mote, int what)
    {
        int hash = (bar * 73 + mote) * 0x9E3779B1 + what * 0x85EBCA77;
        hash = (hash ^ hash >>> 15) * 0x2C1B3C6D;
        return ((hash ^ hash >>> 13) & 0xFFFF) / 65536F;
    }

    private static void billboard(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, Vector3f right, Vector3f up, float half, int color)
    {
        float rx = right.x * half, ry = right.y * half, rz = right.z * half;
        float ux = up.x * half, uy = up.y * half, uz = up.z * half;
        quad(pose, buffer, color, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0,
                x - rx - ux, y - ry - uy, z - rz - uz, x + rx - ux, y + ry - uy, z + rz - uz,
                x + rx + ux, y + ry + uy, z + rz + uz, x - rx + ux, y - ry + uy, z - rz + uz);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, int light, float nx, float ny, float nz,
                             float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3)
    {
        vertex(pose, buffer, x0, y0, z0, 0, 0, color, light, nx, ny, nz);
        vertex(pose, buffer, x1, y1, z1, PIXEL, 0, color, light, nx, ny, nz);
        vertex(pose, buffer, x2, y2, z2, PIXEL, PIXEL, color, light, nx, ny, nz);
        vertex(pose, buffer, x3, y3, z3, 0, PIXEL, color, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
