package net.voxelindustry.voidheart.client.render.energy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.energy.distil.DistilKinds;
import net.voxelindustry.voidheart.common.energy.distil.DistillBalance;
import net.voxelindustry.voidheart.common.energy.distil.DistillCatalyst;
import net.voxelindustry.voidheart.common.energy.distil.DistillRung;
import net.voxelindustry.voidheart.common.energy.distil.PitHeadTile;
import net.voxelindustry.voidheart.common.energy.distil.PitLayout;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Distilling Pit's haze: a settled stratum of vapour in each working band of the shaft, tinted by the band's essence, so a pit reads its ladder
 * from the rim. Each stratum is two sheets of soft puffs facing the eye, one per cell of the 3x3 shaft, drifting slowly; it gathers over a few seconds
 * as its band starts drawing and thins as it stops, and a faster pace thickens it and quickens its drift. The working catalyst leaves its mark on every
 * stratum: salt flecks settling through it, a quicksilver glint sliding across its upper puffs, black blood darkening it toward the walls, or a seed's embers
 * rising through it.
 * <p>
 * Entity translucent like the Thurifer's incense, taking the shaft's light, embers full bright. At most six strata of eighteen puffs and a few marks
 * each, about 160 quads a frame; the shaft's light is read once a frame per band.
 */
public class PitHazeRender implements BlockEntityRenderer<PitHeadTile, PitHazeRender.State>
{
    private static final Identifier PUFF   = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/incense_puff.png");
    private static final Identifier MARKS  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/distil/pit_haze_marks.png");
    private static final RenderType PUFFS  = RenderTypes.entityTranslucent(PUFF);
    private static final RenderType SPECKS = RenderTypes.entityTranslucent(MARKS);

    /** How far apart the shaft's cells are, how far each puff strays from its cell and how wide it is, in blocks. */
    private static final float   HALF       = 0.8F;
    private static final double  STRAY      = 0.25;
    /** The two sheets of a stratum, above and below the line between its band's two layers. */
    private static final float[] SHEETS     = { 0.45F, -0.35F };
    /** How far and how fast each puff sways, at Steady; a pace multiplies the speed by {@link #DRIFT_BY_PACE}. */
    private static final double  SWAY       = 0.15;
    private static final double  SWAY_SPEED = 0.015;
    /** How thick a stratum is at each pace, Steady to Frantic, and how much faster it drifts. */
    private static final float[] ALPHA_BY_PACE = { 0.35F, 0.45F, 0.58F, 0.75F };
    private static final float[] DRIFT_BY_PACE = { 1F, 1.4F, 1.9F, 2.6F };
    /** How fast a stratum gathers and thins, a share a tick. */
    private static final float   GATHERS    = 1 / 60F;
    private static final float   THINS      = 1 / 100F;
    /** How close to the eye a puff fades away, so one climbing down sees through it, and over how far. */
    private static final double  NEAR       = 1;
    private static final double  NEAR_FADE  = 1.5;

    /** A mark's half size: its eight-texel cell then lays a texel to a sixteenth of a block for embers, larger for salt so a fleck reads from the rim. */
    private static final float   MARK_HALF  = 0.25F;
    private static final float   FLECK_HALF = 0.32F;
    /** Salt: how many flecks settle through each stratum, and in how many ticks each falls through it. */
    private static final int     FLECKS     = 10;
    private static final double  FLECK_FALL = 120;
    /** Embers: how many rise through each stratum, and in how many ticks. */
    private static final int     EMBERS     = 4;
    private static final double  EMBER_RISE = 70;
    /** Quicksilver: a silver glint sliding across each stratum's upper puffs, its colour, how far it tints them, how wide it is across the shaft, and in how many ticks it crosses. */
    private static final int     SHEEN       = 0xE6ECF2;
    private static final float   SHEEN_TINT  = 0.75F;
    private static final double  SHEEN_WIDTH = 0.9;
    private static final double  SHEEN_CROSS = 80;
    /** How much thicker the glint makes the puffs it passes over. */
    private static final float   SHEEN_LIFT  = 0.8F;
    /** Black blood: how far it darkens the puffs against the walls; the middle cell keeps its colour. */
    private static final int     BLOOD       = 0x1C0B12;
    private static final float   BLOOD_EDGE  = 0.5F;

    private static final int VIEW_DISTANCE = 64;

    public static class State extends BlockEntityRenderState
    {
        float   centreX, centreZ;
        float[] shown = new float[DistillBalance.MAX_BANDS];
        int[]   light = new int[DistillBalance.MAX_BANDS];
        int     pace;
        @Nullable
        DistillCatalyst catalyst;
        double  time;
        Vec3    camera = Vec3.ZERO;
        long    seed;
    }

    public PitHazeRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(PitHeadTile head, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(head, state, partialTicks, cameraPosition, breakProgress);
        var level = head.getLevel();
        var pos = head.getBlockPos();
        double now = GameClock.exact(level.getGameTime(), partialTicks);
        double ticks = head.hazeSeenAt < 0 ? 0 : Math.clamp(now - head.hazeSeenAt, 0, 40);
        head.hazeSeenAt = now;

        state.centreX = head.centreDx() + 0.5F;
        state.centreZ = head.centreDz() + 0.5F;
        state.pace = head.pace().ordinal();
        state.catalyst = head.catalyst();
        state.time = now;
        state.camera = cameraPosition.subtract(pos.getX(), pos.getY(), pos.getZ());
        state.seed = pos.asLong();
        for (int band = 0; band < DistillBalance.MAX_BANDS; band++)
        {
            float goal = head.working(band) ? 1 : 0;
            var shown = head.hazeShown[band];
            head.hazeShown[band] = goal > shown ? Math.min(goal, shown + (float) ticks * GATHERS) : Math.max(goal, shown - (float) ticks * THINS);
            state.shown[band] = head.hazeShown[band];
            if (state.shown[band] > 0)
                state.light[band] = LightCoordsUtil.getLightCoords(level, pos.offset(head.centreDx(), PitLayout.topLayer(band), head.centreDz()));
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var any = false;
        for (var shown : state.shown)
            any |= shown > 0;
        if (!any)
            return;

        var right = camera.orientation.transform(new Vector3f(HALF, 0, 0));
        var up = camera.orientation.transform(new Vector3f(0, HALF, 0));
        var markHalf = state.catalyst == DistillCatalyst.SALT ? FLECK_HALF : MARK_HALF;
        var markRight = camera.orientation.transform(new Vector3f(markHalf, 0, 0));
        var markUp = camera.orientation.transform(new Vector3f(0, markHalf, 0));
        collector.submitCustomGeometry(poseStack, PUFFS, (pose, buffer) -> drawStrata(state, pose, buffer, right, up));
        if (state.catalyst == DistillCatalyst.SALT || state.catalyst == DistillCatalyst.FRACTAL_SEED)
            collector.submitCustomGeometry(poseStack, SPECKS, (pose, buffer) -> drawMarks(state, pose, buffer, markRight, markUp));
    }

    private static void drawStrata(State state, PoseStack.Pose pose, VertexConsumer buffer, Vector3fc right, Vector3fc up)
    {
        var pace = Math.clamp(state.pace, 0, ALPHA_BY_PACE.length - 1);
        var sway = state.time * SWAY_SPEED * DRIFT_BY_PACE[pace];
        for (int band = 0; band < DistillBalance.MAX_BANDS; band++)
        {
            var shown = state.shown[band];
            if (shown <= 0)
                continue;
            var rung = DistillRung.ofBand(band);
            if (rung == null)
                continue;
            var tint = VoidBeamRender.aspectColor(DistilKinds.essence(rung)) & 0xFFFFFF;
            var top = PitLayout.topLayer(band);
            for (int sheet = 0; sheet < SHEETS.length; sheet++)
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                    {
                        int hash = Mth.murmurHash3Mixer((int) state.seed + band * 7919 + sheet * 131 + dx * 31 + dz * 17);
                        double px = state.centreX + dx + STRAY * ((hash & 0xFF) / 127.5 - 1) + SWAY * Math.sin(sway + (hash >>> 8 & 0xFF) * 0.1);
                        double pz = state.centreZ + dz + STRAY * ((hash >>> 16 & 0xFF) / 127.5 - 1) + SWAY * Math.cos(sway * 0.8 + (hash >>> 24 & 0xFF) * 0.1);
                        double py = top + SHEETS[sheet] + 0.08 * Math.sin(sway * 0.6 + hash * 0.01);
                        double near = Math.sqrt((px - state.camera.x) * (px - state.camera.x) + (py - state.camera.y) * (py - state.camera.y)
                                                + (pz - state.camera.z) * (pz - state.camera.z));
                        float glint = 0;
                        if (state.catalyst == DistillCatalyst.QUICKSILVER && sheet == 0)
                        {
                            // The glint runs across the shaft from its west wall to its east, a little past each so it slides in and out
                            double across = (state.time / SHEEN_CROSS) % 1 * (3 + 2 * SHEEN_WIDTH) - SHEEN_WIDTH;
                            double off = Math.abs(px - (state.centreX - 1.5) - across) / SHEEN_WIDTH;
                            glint = off < 1 ? (float) (1 - off * off) : 0;
                        }
                        float alpha = Math.min(1, shown * ALPHA_BY_PACE[pace] * (1 + SHEEN_LIFT * glint) * (float) Math.clamp((near - NEAR) / NEAR_FADE, 0, 1));
                        if (alpha <= 0)
                            continue;
                        var color = tint;
                        if (state.catalyst == DistillCatalyst.BLACK_BLOOD && (dx != 0 || dz != 0))
                            color = ARGB.srgbLerp(BLOOD_EDGE, color | 0xFF000000, BLOOD | 0xFF000000) & 0xFFFFFF;
                        if (glint > 0)
                            color = ARGB.srgbLerp(SHEEN_TINT * glint, color | 0xFF000000, SHEEN | 0xFF000000) & 0xFFFFFF;
                        quad(pose, buffer, (float) px, (float) py, (float) pz, right, up, hash & 3, (hash >>> 2 & 1) == 0, 0.5F,
                                ARGB.color((int) (alpha * 255), color), state.light[band]);
                    }
        }
    }

    private static void drawMarks(State state, PoseStack.Pose pose, VertexConsumer buffer, Vector3fc right, Vector3fc up)
    {
        for (int band = 0; band < DistillBalance.MAX_BANDS; band++)
        {
            var shown = state.shown[band];
            if (shown <= 0)
                continue;
            var top = PitLayout.topLayer(band);
            switch (state.catalyst)
            {
                case SALT -> drift(state, pose, buffer, right, up, band, top, FLECKS, FLECK_FALL, false, 0, 0xF4F1EA, state.light[band], shown);
                case FRACTAL_SEED -> drift(state, pose, buffer, right, up, band, top, EMBERS, EMBER_RISE, true, 1, 0xFFFFFF, LightCoordsUtil.FULL_BRIGHT, shown);
                case null, default ->
                {
                }
            }
        }
    }

    /**
     * Specks falling or rising through a stratum, each on its own path and phase, fading in and out at its ends.
     */
    private static void drift(State state, PoseStack.Pose pose, VertexConsumer buffer, Vector3fc right, Vector3fc up, int band, int top, int count,
                              double period, boolean rising, int cell, int rgb, int light, float shown)
    {
        for (int i = 0; i < count; i++)
        {
            int hash = Mth.murmurHash3Mixer((int) state.seed + band * 5003 + i * 977);
            double phase = ((state.time / period) + (hash & 0xFFFF) / 65535D) % 1;
            double px = state.centreX + 1.3 * ((hash >>> 16 & 0xFF) / 127.5 - 1);
            double pz = state.centreZ + 1.3 * ((hash >>> 24 & 0xFF) / 127.5 - 1);
            double py = rising ? top - 0.9 + phase * 1.8 : top + 0.9 - phase * 1.8;
            float fade = (float) Math.min(1, Math.min(phase, 1 - phase) * 5);
            quad(pose, buffer, (float) px, (float) py, (float) pz, right, up, cell, false, 0.5F, ARGB.color((int) (fade * shown * 255), rgb), light);
        }
    }



    /** One sprite facing the eye, cell {@code cell} of a 2x2 sheet, mirrored or not. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, Vector3fc right, Vector3fc up, int cell, boolean flip,
                             float size, int color, int light)
    {
        float u0 = (cell & 1) * size, v0 = (cell >> 1) * size, u1 = u0 + size, v1 = v0 + size;
        if (flip)
        {
            float swap = u0;
            u0 = u1;
            u1 = swap;
        }
        vertex(pose, buffer, x - right.x() - up.x(), y - right.y() - up.y(), z - right.z() - up.z(), u0, v1, color, light);
        vertex(pose, buffer, x + right.x() - up.x(), y + right.y() - up.y(), z + right.z() - up.z(), u1, v1, color, light);
        vertex(pose, buffer, x + right.x() + up.x(), y + right.y() + up.y(), z + right.z() + up.z(), u1, v0, color, light);
        vertex(pose, buffer, x - right.x() + up.x(), y - right.y() + up.y(), z - right.z() + up.z(), u0, v0, color, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }

    /** The haze lies down the shaft, away from the Head, so it draws whether or not the Head is in view. */
    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
