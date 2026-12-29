package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.SecurityBeams;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.atelier.mess.AtelierGun;
import net.voxelindustry.voidheart.common.content.atelier.mess.GunStrafe;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * Draws a gun of the hall as it comes out of the drum's wall, and what it is about to rake: a faint amber band on the floor as wide as its rounds
 * strike, with a bright line running down its middle the way they will walk as it winds up, brightening once it holds still, then taken up behind
 * them. The band and the rounds come from {@link GunStrafe}, so they are where the server has them. A model, a few quads and at most two beams.
 */
public class AtelierGunRender extends EntityRenderer<AtelierGun, AtelierGunRender.State>
{
    private static final RenderType BODY = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_mess.png"));
    private static final int BAND = 0xFFB43C, LINE = 0xFFC45A, LOCKED = 0xFFE6B0;
    private static final int BAND_ALPHA = 46, BAND_LOCKED_ALPHA = 78, LINE_ALPHA = 150, LOCKED_ALPHA = 230;
    private static final float LINE_HALF_WIDTH = 0.11F, LIFT = 0.05F, LINE_LIFT = 0.06F;
    private static final int TRACER_TICKS = 3;
    /** How fast its barrels turn at full speed, in radians a tick, and how far a round kicks it back, in pixels. */
    private static final float SPIN = 0.9F, KICK = 1.2F;
    private static final float AIM_FADES_IN = 4;

    private final AtelierGunModel model;

    /** Positions are from its foot, on the wall's face. */
    public static class State extends EntityRenderState
    {
        float age, out, wallYaw, yaw, pitch, spin, kick;
        Vec3 from = Vec3.ZERO, to = Vec3.ZERO, muzzle = Vec3.ZERO;
        final Vec3[] stops = new Vec3[TRACER_TICKS];
        final Vec3[] muzzles = new Vec3[TRACER_TICKS];
        final float[] fades = new float[TRACER_TICKS];
    }

    public AtelierGunRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new AtelierGunModel(context.bakeLayer(AtelierGunModel.LAYER));
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public boolean shouldRender(AtelierGun gun, Frustum culler, double camX, double camY, double camZ, float partialTicks)
    {
        return gun.shouldRender(camX, camY, camZ) && gun.age(partialTicks) >= 0
               && (culler.isVisible(new AABB(gun.position(), gun.position()).inflate(3)) || culler.isVisible(new AABB(gun.lineFrom(), gun.lineTo()).inflate(1))
                   || culler.isVisible(new AABB(gun.position(), gun.lineFrom())) || culler.isVisible(new AABB(gun.position(), gun.lineTo())));
    }

    @Override
    public void extractRenderState(AtelierGun gun, State state, float partialTicks)
    {
        super.extractRenderState(gun, state, partialTicks);
        var origin = gun.getPosition(partialTicks);
        float age = gun.age(partialTicks);
        state.age = age;
        state.out = (float) GunStrafe.out(age);
        state.wallYaw = gun.getYRot();
        state.from = gun.lineFrom().subtract(origin);
        state.to = gun.lineTo().subtract(origin);
        state.muzzle = gun.muzzle(age).subtract(origin);
        // Level in its port, then onto its line as it comes out, and level again as it goes back
        var way = gun.aim(age).subtract(gun.pivot(1));
        float aimed = Mth.clamp((state.out - 0.75F) / 0.25F, 0, 1);
        state.yaw = Mth.wrapDegrees((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 - state.wallYaw) * Mth.DEG_TO_RAD * aimed;
        state.pitch = (float) -Mth.atan2(way.y, way.horizontalDistance()) * aimed;
        float worked = gun.workedTo(age), winding = Mth.clamp(worked - GUN_DEPLOY, 0, GUN_WARNING);
        state.spin = SPIN * (winding * winding / (2 * GUN_WARNING) + Mth.clamp(worked - GunStrafe.FIRES, 0, GunStrafe.RAKES + GUN_FOLD / 2F));
        state.kick = 0;
        for (int back = 0; back < TRACER_TICKS; back++)
        {
            int fired = Mth.floor(age) - back;
            boolean flew = gun.fired(fired);
            state.fades[back] = flew ? Math.max(0, 1 - (age - fired) / TRACER_TICKS) : 0;
            if (!flew)
                continue;
            var muzzle = gun.muzzle(fired);
            state.muzzles[back] = muzzle.subtract(origin);
            state.stops[back] = gun.stops(muzzle, gun.aim(fired)).subtract(origin);
            state.kick = Math.max(state.kick, KICK * state.fades[back]);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.age < 0)
            return;
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.wallYaw));
        poseStack.scale(-(float) AtelierGun.SCALE, -(float) AtelierGun.SCALE, (float) AtelierGun.SCALE);
        collector.submitModel(model, state, poseStack, BODY, state.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
        poseStack.popPose();
        if (GunStrafe.shows(state.age))
        {
            boolean locked = state.age >= GunStrafe.LOCKS;
            float in = Mth.clamp((state.age - GUN_DEPLOY) / AIM_FADES_IN, 0, 1);
            float gone = (float) GunStrafe.along(state.age), run = Mth.clamp((state.age - GUN_DEPLOY) / GUN_WARNING, 0, 1);
            var way = state.to.subtract(state.from);
            strip(poseStack, collector, state.from.add(way.scale(gone)), state.to, (float) GUN_HIT_RADIUS, LIFT,
                    ARGB.color(Math.round(in * (locked ? BAND_LOCKED_ALPHA : BAND_ALPHA)), BAND));
            strip(poseStack, collector, state.from.add(way.scale(gone)), state.from.add(way.scale(run)), LINE_HALF_WIDTH, LINE_LIFT,
                    locked ? ARGB.color(LOCKED_ALPHA, LOCKED) : ARGB.color(Math.round(in * LINE_ALPHA), LINE));
            if (state.age < GunStrafe.FIRES)
                SecurityBeams.submitAim(poseStack, collector, state.muzzle, state.from, locked, state.ageInTicks);
        }
        for (int round = 0; round < TRACER_TICKS; round++)
            if (state.fades[round] > 0)
                SecurityBeams.submitTracer(poseStack, collector, state.muzzles[round], state.stops[round], state.fades[round]);
        super.submit(state, poseStack, collector, camera);
    }

    /** A flat strip along the floor between two places. */
    private static void strip(PoseStack poseStack, SubmitNodeCollector collector, Vec3 from, Vec3 to, float half, float lift, int color)
    {
        var way = to.subtract(from);
        double length = way.horizontalDistance();
        if (length < 0.05 || ARGB.alpha(color) == 0)
            return;
        float sideX = (float) (-way.z / length * half), sideZ = (float) (way.x / length * half);
        poseStack.pushPose();
        poseStack.translate(from.x, from.y + lift, from.z);
        float x = (float) way.x, y = (float) way.y, z = (float) way.z;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            vertex(pose, buffer, -sideX, 0, -sideZ, color);
            vertex(pose, buffer, sideX, 0, sideZ, color);
            vertex(pose, buffer, x + sideX, y, z + sideZ, color);
            vertex(pose, buffer, x - sideX, y, z - sideZ, color);
        });
        poseStack.popPose();
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int color)
    {
        buffer.addVertex(pose, x, y, z).setColor(color);
    }
}
