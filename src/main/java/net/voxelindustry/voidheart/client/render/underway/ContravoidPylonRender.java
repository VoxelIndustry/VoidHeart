package net.voxelindustry.voidheart.client.render.underway;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyAssembly;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidPylonTile;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonRise;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws what moves on a Contravoid Pylon over its foot and sleeve: three steel legs that swing down from folded up round its crystal and plant
 * on the floor as it starts to deploy, and its amethyst crystal rising out of the sleeve over the whole deploy, humming with a faint glow once up.
 * Its field is a clearing, not a wall: amethyst motes drift out from it, slow as they near the field's edge and fade there, so they gather into a
 * haze where it meets the dark. The legs and crystal are some 30 culled quads, the glow and motes some 450 additive
 * triangles, drawn as fans of quads, that write no depth.
 */
public class ContravoidPylonRender implements BlockEntityRenderer<ContravoidPylonTile, ContravoidPylonRender.State>
{
    private static final RenderType CRYSTAL = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/block/amethyst_block.png"));
    private static final RenderType LEG     = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/block/underway/steel_dark.png"));

    // In pixels of the block: where the legs hinge round the sleeve's top, how long they are and how they lie folded and planted
    private static final float HINGE_RADIUS = 3.6F;
    private static final float HINGE_Y      = 9.5F;
    private static final float LEG_LENGTH   = 12;
    private static final float LEG_WIDTH    = 1.2F;
    private static final float PAD_WIDTH    = 2.2F;
    private static final float PAD_HEIGHT   = 0.6F;
    private static final float FOLDED       = Mth.PI;
    /** Planted, each leg's pad rests on the floor past the foot. */
    private static final float PLANTED      = (float) Math.acos((HINGE_Y - PAD_HEIGHT) / LEG_LENGTH);
    /** How much of the deploy the legs take to plant, the rest being the crystal's climb. */
    private static final float LEGS_SHARE   = 0.25F;
    private static final float CRYSTAL_WIDTH  = 3.4F;
    private static final float CRYSTAL_HEIGHT = 14;
    /** Folded, the crystal and its shards stay under the glass of the sleeve's collar, 10 up, with only its tip through it. */
    private static final float CRYSTAL_LOW    = -5.5F;
    /** The crystal is cut off here while it is down, inside the foot, so that it never hangs under the block. */
    private static final float CRYSTAL_FLOOR  = 0.5F;
    private static final float CRYSTAL_HIGH   = 9;
    private static final float SHARD_WIDTH    = 1.6F;
    private static final float SHARD_HEIGHT   = 6;
    private static final float SHARD_TILT     = 0.35F;
    /** The share of the crystal's climb at which its shards clear the collar and start to lean out. */
    private static final float SHARDS_CLEAR   = 0.45F;

    private static final int   HUM_COLOR   = 0xB88BF0;
    private static final int   HUM_ALPHA   = 70;
    private static final float HUM_RATE    = 0.16F;
    /** How far round the crystal its glow reaches, in blocks, and how bright its tip burns. */
    private static final float HUM_SIZE    = 0.55F;
    private static final float TIP_SIZE    = 0.22F;
    private static final int   TIP_ALPHA   = 120;
    private static final int   DISC_SIDES  = 10;

    private static final int   MOTES       = 44;
    private static final int   MOTE_COLOR  = 0xC9A8F5;
    private static final int   MOTE_ALPHA  = 140;
    /** A mote's drift out to the field's edge takes this many ticks and more. */
    private static final float MOTE_PERIOD = 150;
    private static final float MOTE_SPREAD = 90;
    private static final float MOTE_NEAR   = 0.04F;
    private static final float MOTE_FAR    = 0.11F;
    /** How flat the motes' cloud is: the tunnels are long and low. */
    private static final float MOTE_FLAT   = 0.35F;

    public static class State extends BlockEntityRenderState
    {
        float rise;
        float radius;
        float time;
        boolean up;
    }

    public ContravoidPylonRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(ContravoidPylonTile pylon, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(pylon, state, partialTicks, camera, breakProgress);
        var rise = pylon.rise();
        state.rise = (float) rise.rise() / PylonBalance.DEPLOY;
        state.radius = (float) rise.radius();
        state.up = rise.stage() == PylonRise.Stage.UP;
        state.time = pylon.ticks() + partialTicks;
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return 96;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        int light = state.lightCoords;
        float planted = ease(Math.clamp(state.rise / LEGS_SHARE, 0, 1));
        float angle = Mth.lerp(planted, FOLDED, PLANTED);
        for (int leg = 0; leg < 3; leg++)
        {
            float around = Mth.HALF_PI + leg * Mth.TWO_PI / 3;
            poseStack.pushPose();
            poseStack.translate((8 + HINGE_RADIUS * Mth.cos(around)) / 16, HINGE_Y / 16, (8 + HINGE_RADIUS * Mth.sin(around)) / 16);
            poseStack.rotate(Axis.YP.rotation(-around));
            poseStack.rotate(Axis.ZP.rotation(angle));
            collector.submitCustomGeometry(poseStack, LEG, (pose, buffer) ->
            {
                float w = LEG_WIDTH / 32;
                // Ends inside its pad, so the two never share a face
                box(pose, buffer, light, -w, -(LEG_LENGTH - PAD_HEIGHT / 2) / 16, -w, w, 0, w);
                float pad = PAD_WIDTH / 32;
                box(pose, buffer, light, -pad, -LEG_LENGTH / 16, -pad, pad, -(LEG_LENGTH - PAD_HEIGHT) / 16, pad);
            });
            poseStack.popPose();
        }

        float climb = ease(state.rise);
        float base = Mth.lerp(climb, CRYSTAL_LOW, CRYSTAL_HIGH) / 16;
        float bottom = Math.max(base, CRYSTAL_FLOOR / 16);
        float tilt = SHARD_TILT * smooth(SHARDS_CLEAR, 1, climb);
        float half = CRYSTAL_WIDTH / 32;
        float top = base + CRYSTAL_HEIGHT / 16;
        collector.submitCustomGeometry(poseStack, CRYSTAL, (pose, buffer) ->
        {
            box(pose, buffer, light, 0.5F - half, bottom, 0.5F - half, 0.5F + half, top, 0.5F + half);
            box(pose, buffer, light, 0.5F - half / 2, top - 0.01F, 0.5F - half / 2, 0.5F + half / 2, top + 2.5F / 16, 0.5F + half / 2);
        });
        for (int shard = 0; shard < 2; shard++)
        {
            poseStack.pushPose();
            poseStack.translate(0.5F, top - 5F / 16, 0.5F);
            poseStack.rotate(Axis.YP.rotation(shard * Mth.PI + 0.6F));
            poseStack.rotate(Axis.ZP.rotation(-tilt));
            collector.submitCustomGeometry(poseStack, CRYSTAL, (pose, buffer) ->
            {
                float s = SHARD_WIDTH / 32;
                box(pose, buffer, light, half - s, 0, -s, half + s, SHARD_HEIGHT / 16, s);
            });
            poseStack.popPose();
        }

        float field = state.radius / (float) PylonBalance.RADIUS;
        if (field <= 0)
            return;
        var eye = new Vector3f((float) (camera.pos.x - state.blockPos.getX()), (float) (camera.pos.y - state.blockPos.getY()),
                (float) (camera.pos.z - state.blockPos.getZ()));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            if (state.up)
            {
                float hum = field * (0.65F + 0.35F * Mth.sin(state.time * HUM_RATE));
                disc(pose, buffer, eye, new Vector3f(0.5F, (base + top) / 2, 0.5F), HUM_SIZE, ARGB.color((int) (HUM_ALPHA * hum), HUM_COLOR));
                disc(pose, buffer, eye, new Vector3f(0.5F, top + 1F / 16, 0.5F), TIP_SIZE, ARGB.color((int) (TIP_ALPHA * hum), MOTE_COLOR));
            }
            for (int mote = 0; mote < MOTES; mote++)
                mote(pose, buffer, eye, mote, state, field);
        });
    }

    /** One mote drifting out from the crystal, slowing as it nears the field's edge and fading there. */
    private static void mote(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, int mote, State state, float field)
    {
        float period = MOTE_PERIOD + ConvoyAssembly.hash(mote, 0, 11) * MOTE_SPREAD;
        float drift = state.time / period + ConvoyAssembly.hash(mote, 0, 12);
        float along = drift - Mth.floor(drift);
        float out = 1 - (1 - along) * (1 - along);
        float bearing = ConvoyAssembly.hash(mote, (int) Mth.floor(drift), 13) * Mth.TWO_PI;
        float lift = (ConvoyAssembly.hash(mote, (int) Mth.floor(drift), 14) - 0.5F) * 2 * MOTE_FLAT;
        var at = new Vector3f(Mth.cos(bearing), lift, Mth.sin(bearing)).normalize().mul(out * state.radius).add(0.5F, 1.1F, 0.5F);
        float fade = Math.min(1, along * 8) * (1 - smooth(0.7F, 1, along));
        int alpha = (int) (MOTE_ALPHA * fade * field);
        if (alpha <= 0)
            return;
        disc(pose, buffer, eye, at, Mth.lerp(along, MOTE_NEAR, MOTE_FAR), ARGB.color(alpha, MOTE_COLOR));
    }

    /** A soft round glow facing the eye, bright in its middle and fading to nothing at its rim. */
    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f at, float radius, int color)
    {
        var toEye = new Vector3f(eye).sub(at);
        if (toEye.lengthSquared() < 1e-4F || ARGB.alpha(color) <= 0)
            return;
        toEye.normalize();
        var right = new Vector3f(toEye).cross(0, 1, 0);
        if (right.lengthSquared() < 1e-4F)
            right.set(1, 0, 0);
        right.normalize();
        var up = new Vector3f(right).cross(toEye).normalize();
        int rim = color & 0xFFFFFF;
        for (int i = 0; i < DISC_SIDES; i++)
        {
            float a = Mth.TWO_PI * i / DISC_SIDES, b = Mth.TWO_PI * (i + 1) / DISC_SIDES;
            buffer.addVertex(pose, at.x, at.y, at.z).setColor(color);
            buffer.addVertex(pose, at.x + (right.x * Mth.cos(a) + up.x * Mth.sin(a)) * radius, at.y + (right.y * Mth.cos(a) + up.y * Mth.sin(a)) * radius,
                    at.z + (right.z * Mth.cos(a) + up.z * Mth.sin(a)) * radius).setColor(rim);
            buffer.addVertex(pose, at.x + (right.x * Mth.cos(b) + up.x * Mth.sin(b)) * radius, at.y + (right.y * Mth.cos(b) + up.y * Mth.sin(b)) * radius,
                    at.z + (right.z * Mth.cos(b) + up.z * Mth.sin(b)) * radius).setColor(rim);
            buffer.addVertex(pose, at.x, at.y, at.z).setColor(color);
        }
    }

    private static float ease(float t)
    {
        return t * t * (3 - 2 * t);
    }

    private static float smooth(float from, float to, float t)
    {
        return ease(Math.clamp((t - from) / (to - from), 0, 1));
    }

    /** A textured box in blocks, each face wound counter-clockwise from outside and given as much of its texture as it is wide and tall in pixels. */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, int light, float x0, float y0, float z0, float x1, float y1, float z1)
    {
        float w = x1 - x0, h = y1 - y0, d = z1 - z0;
        quad(pose, buffer, light, 0, 1, 0, w, d, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(pose, buffer, light, 0, -1, 0, w, d, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(pose, buffer, light, 0, 0, 1, w, h, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(pose, buffer, light, 0, 0, -1, w, h, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        quad(pose, buffer, light, 1, 0, 0, d, h, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        quad(pose, buffer, light, -1, 0, 0, d, h, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, float nx, float ny, float nz, float width, float height, float... corners)
    {
        float u = Math.min(1, width), v = Math.min(1, height);
        float[] us = { 0, u, u, 0 };
        float[] vs = { v, v, 0, 0 };
        for (int corner = 0; corner < 4; corner++)
            buffer.addVertex(pose, corners[corner * 3], corners[corner * 3 + 1], corners[corner * 3 + 2])
                    .setColor(0xFFFFFFFF)
                    .setUv(us[corner], vs[corner])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
    }
}
