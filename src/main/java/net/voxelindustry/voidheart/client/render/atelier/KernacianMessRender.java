package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.SecurityBeams;
import net.voxelindustry.voidheart.client.render.VoidFireBeamRender;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * Draws the Kernacian Mess, its eye slit lit once it is awake, its core lit once its chest opens and dim while it vents, its beam drawn as the
 * Dragoon's, its hammer's head glowing red-hot through a slam or a leap and cooling after,
 * the pale swish each sword leaves along the arc it cuts, and what it shows before it strikes: the arbalest's amber line and the bolt's
 * streak, the spot its hammer will fall on and the ring that rolls out from it, and a shadow on the floor widening where it will land. The
 * swish follows the blades exactly, from the model posed again at moments just past. A few hundred quads at most.
 */
public class KernacianMessRender extends MobRenderer<KernacianMess, KernacianMessRenderState, KernacianMessModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_mess.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_mess_glow.png");
    private static final RenderType HEAT = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_mess_heat.png"));
    private static final RenderType CORE = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_mess_core.png"));
    /** How bright the core glows while it vents after a beam, and how its light comes up as the iris draws apart. */
    private static final float VENTING_GLOW = 0.3F;
    private static final float FLICKER_RATE = 1.7F;
    private static final RenderType SWISH = VoidHeartRenderTypes.radiant(Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_mess_swish.png"));

    /** The heat its hammer has gathered by the end of a crouch, and how long it takes to cool once the blow is over. */
    private static final float HEAT_CROUCHED = 0.6F;
    private static final float HEAT_COOL_TICKS = 50;
    /** How many moments of each blade the swish is drawn through, and how far back they reach, in ticks. */
    private static final int SWISH_SAMPLES = 9;
    private static final float SWISH_SPAN = 3;
    /** A blade's tip moving slower than this, in blocks a tick, leaves no swish; at the faster one the swish is at its fullest. */
    private static final float SWISH_SLOW = 0.6F, SWISH_FAST = 1.8F;
    private static final int SWISH_COLOR = 0xDCE6F0;
    private static final float SWISH_ALPHA = 0.85F;

    private static final int TRACER_TICKS = 6;
    /** Where the arbalest's bolt leaves, in blocks from its feet: ahead, out to the side of its lower left arm, and up. */
    private static final double MUZZLE_AHEAD = 2.6, MUZZLE_SIDE = 0.7, MUZZLE_HEIGHT = 3.0;
    /** The eye lights this far into waking. */
    private static final int EYE_LIGHTS = 20;
    private static final float MARK_LIFT = 0.04F;
    private static final int RING_SEGMENTS = 48;
    private static final int HAMMER_MARK = ARGB.color(150, 0xFFB43C);
    private static final int SHOCKWAVE = ARGB.color(170, 0xE6D2A0);
    private static final int SHADOW = ARGB.color(170, 0x0A0612);
    private static final float RING_WIDTH = 0.25F;

    /** A model of its own to pose at moments past for the swish, apart from the one drawn. */
    private final KernacianMessModel sampler;
    private final KernacianMessRenderState past = new KernacianMessRenderState();

    public KernacianMessRender(EntityRendererProvider.Context context)
    {
        super(context, new KernacianMessModel(context.bakeLayer(KernacianMessModel.LAYER)), 1.5F);
        sampler = new KernacianMessModel(context.bakeLayer(KernacianMessModel.LAYER));
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, KernacianMessRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                if (state.heat > 0)
                    collector.order(1).submitModel(getParentModel(), state, poseStack, HEAT, lightCoords, OverlayTexture.NO_OVERLAY,
                            ARGB.colorFromFloat(1, state.heat, state.heat, state.heat), null, state.outlineColor);
                if (state.coreGlow > 0)
                    collector.order(1).submitModel(getParentModel(), state, poseStack, CORE, lightCoords, OverlayTexture.NO_OVERLAY,
                            ARGB.colorFromFloat(1, state.coreGlow, state.coreGlow, state.coreGlow), null, state.outlineColor);
            }
        });
        addLayer(new VoidGlowLayer<>(this, GLOW)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, KernacianMessRenderState state, float yRot, float xRot)
            {
                if (state.eyeLit)
                    super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
            }
        });
    }

    @Override
    public KernacianMessRenderState createRenderState()
    {
        return new KernacianMessRenderState();
    }

    @Override
    public Identifier getTextureLocation(KernacianMessRenderState state)
    {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(KernacianMess mess, KernacianMessRenderState state, float partialTicks)
    {
        super.extractRenderState(mess, state, partialTicks);
        state.action = mess.action();
        state.actionTicks = mess.tickCount - mess.actionSeenAt + partialTicks;
        state.reloadTicks = mess.reloadTicks();
        var origin = mess.getPosition(partialTicks);
        state.spot = mess.spot().subtract(origin);
        double yaw = Math.toRadians(state.bodyRot);
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        state.muzzle = new Vec3(forwardX * MUZZLE_AHEAD - forwardZ * MUZZLE_SIDE, MUZZLE_HEIGHT, forwardZ * MUZZLE_AHEAD + forwardX * MUZZLE_SIDE);
        float sinceLoose = mess.tickCount - mess.loosedSeenAt + partialTicks;
        state.tracer = sinceLoose < TRACER_TICKS ? 1 - sinceLoose / TRACER_TICKS : 0;
        state.eyeLit = state.action != Action.DORMANT && (state.action != Action.WAKING || state.actionTicks >= EYE_LIGHTS) && state.deathTime < DEATH_KNEELS;
        // Falling it doesn't flash red as the hurt do
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
        state.coreOpen = mess.coreOpen();
        state.venting = mess.venting() / (float) VENTING_TICKS;
        state.cutWindup = MessTactics.windup(Action.TWIN_CUT, state.coreOpen);
        state.hammerWindup = MessTactics.windup(Action.HAMMER, state.coreOpen);
        state.crouchTicks = MessTactics.windup(Action.CROUCH, state.coreOpen);
        state.heat = heat(state, mess.tickCount - mess.cooledSeenAt + partialTicks);
        state.swish = state.action == Action.TWIN_CUT ? swish(state) : new float[0][][];
        float open = state.action == Action.OPENING ? MessTactics.chestOpen(state.actionTicks) : state.coreOpen ? 1 : 0;
        state.coreGlow = open * (state.venting > 0 ? Mth.lerp(state.venting, 1, VENTING_GLOW) : 1);
        if (state.deathTime > 0)
            state.coreGlow *= flicker(state.deathTime);
        if (state.action == Action.BEAM && VoidFireBeam.isFiring((int) state.actionTicks))
        {
            var core = mess.core(partialTicks);
            state.beamFrom = core.subtract(origin);
            state.beamTo = mess.spot().subtract(origin);
            state.beamTicks = state.actionTicks - VoidFireBeam.CHARGE_TICKS;
        }
        else
            state.beamFrom = state.beamTo = null;
    }

    @Override
    public boolean shouldRender(KernacianMess mess, Frustum culler, double camX, double camY, double camZ, float partialTicks)
    {
        if (super.shouldRender(mess, culler, camX, camY, camZ, partialTicks))
            return true;
        return mess.action() == Action.BEAM && culler.isVisible(new AABB(mess.position(), mess.spot()).inflate(0.5));
    }

    /** As it falls its core flickers, fainter and fainter, and goes dark by the time it kneels. */
    private static float flicker(float deathTicks)
    {
        float fading = Math.max(0, 1 - deathTicks / DEATH_KNEELS);
        return (Mth.sin(deathTicks * FLICKER_RATE) * Mth.sin(deathTicks * FLICKER_RATE * 2.3F) > -0.2F ? 1 : 0.15F) * fading;
    }

    /** It sinks to its knees as it falls rather than toppling over as most mobs do. */
    @Override
    protected float getFlipDegrees()
    {
        return 0;
    }

    /** Red-hot from the hammer's rise to its blow, from a leap's crouch to the end of its landing, then cooling. */
    private static float heat(KernacianMessRenderState state, float sinceCooled)
    {
        float t = state.actionTicks;
        return switch (state.action)
        {
            case HAMMER -> Mth.clamp(t / state.hammerWindup, 0, 1);
            case CROUCH -> HEAT_CROUCHED * Mth.clamp(t / state.crouchTicks, 0, 1);
            case LEAP -> Mth.lerp(Mth.clamp(t / LEAP_FLIGHT, 0, 1), HEAT_CROUCHED, 1);
            case WEDGED -> 1;
            default -> Mth.clamp(1 - sinceCooled / HEAT_COOL_TICKS, 0, 1);
        };
    }

    /** Poses the model at moments just past to find where each blade was. */
    private float[][][] swish(KernacianMessRenderState state)
    {
        past.action = state.action;
        past.cutWindup = state.cutWindup;
        past.coreOpen = state.coreOpen;
        past.reloadTicks = state.reloadTicks;
        past.ageInTicks = state.ageInTicks;
        past.yRot = state.yRot;
        past.xRot = state.xRot;
        var swish = new float[2][SWISH_SAMPLES][6];
        var base = new Vector3f();
        var tip = new Vector3f();
        for (int sample = 0; sample < SWISH_SAMPLES; sample++)
        {
            past.actionTicks = Math.max(0, state.actionTicks - SWISH_SPAN * sample / (SWISH_SAMPLES - 1));
            for (int blade = 0; blade < 2; blade++)
            {
                sampler.blade(past, blade == 0, base, tip);
                swish[blade][sample] = new float[] { base.x, base.y, base.z, tip.x, tip.y, tip.z };
            }
        }
        return swish;
    }

    @Override
    public void submit(KernacianMessRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        float t = state.actionTicks;
        if (state.action == Action.ARBALEST && t < ARBALEST_AIM)
            SecurityBeams.submitAim(poseStack, collector, state.muzzle, state.spot, t > ARBALEST_AIM - 6, state.ageInTicks);
        if (state.tracer > 0)
            SecurityBeams.submitTracer(poseStack, collector, state.muzzle, state.spot, state.tracer);
        if (state.action == Action.HAMMER)
        {
            float windup = state.hammerWindup;
            if (t < windup)
                ring(poseStack, collector, state.spot, Mth.lerp(t / windup, (float) HAMMER_HIT_RADIUS + 0.6F, (float) HAMMER_HIT_RADIUS), HAMMER_MARK);
            else if (MessTactics.ringRadius((int) (t - windup)) < SHOCKWAVE_RADIUS)
                ring(poseStack, collector, state.spot, (float) MessTactics.ringRadius((int) (t - windup)) + 0.3F, SHOCKWAVE);
        }
        if (state.beamFrom != null && state.beamTo != null)
        {
            poseStack.pushPose();
            poseStack.translate(state.beamFrom.x, state.beamFrom.y, state.beamFrom.z);
            VoidFireBeamRender.submit(poseStack, collector, state.beamTo.subtract(state.beamFrom), state.beamTicks);
            poseStack.popPose();
        }
        if (state.action == Action.CROUCH || state.action == Action.LEAP)
        {
            float crouch = state.crouchTicks;
            float through = state.action == Action.CROUCH ? t / (crouch + LEAP_FLIGHT) : (crouch + t) / (crouch + LEAP_FLIGHT);
            ring(poseStack, collector, state.spot, Mth.lerp(Mth.clamp(through, 0, 1), 0.5F, (float) LEAP_HIT_RADIUS), SHADOW);
        }
        if (state.swish.length > 0)
            swish(state, poseStack, collector);
    }

    /**
     * Each blade's swish as a ribbon between where it was at one moment and the next, fading back along its arc, and only where the blade
     * moved fast. It is drawn in the model's frame, placed as the body is.
     */
    private static void swish(KernacianMessRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180 - state.bodyRot);
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.501F, 0);
        collector.submitCustomGeometry(poseStack, SWISH, (pose, buffer) ->
        {
            float step = SWISH_SPAN / (SWISH_SAMPLES - 1);
            for (float[][] blade : state.swish)
            {
                for (int sample = 0; sample < SWISH_SAMPLES - 1; sample++)
                {
                    float[] near = blade[sample], far = blade[sample + 1];
                    float speed = (float) Math.sqrt(square(near[3] - far[3]) + square(near[4] - far[4]) + square(near[5] - far[5])) / step;
                    float fast = Mth.clamp((speed - SWISH_SLOW) / (SWISH_FAST - SWISH_SLOW), 0, 1);
                    if (fast <= 0)
                        continue;
                    float u0 = (float) sample / (SWISH_SAMPLES - 1), u1 = (float) (sample + 1) / (SWISH_SAMPLES - 1);
                    int nearColor = ARGB.color(Math.round(255 * SWISH_ALPHA * fast * (1 - u0)), SWISH_COLOR);
                    int farColor = ARGB.color(Math.round(255 * SWISH_ALPHA * fast * (1 - u1)), SWISH_COLOR);
                    vertex(pose, buffer, near, 0, u0, 0, nearColor);
                    vertex(pose, buffer, near, 3, u0, 1, nearColor);
                    vertex(pose, buffer, far, 3, u1, 1, farColor);
                    vertex(pose, buffer, far, 0, u1, 0, farColor);
                }
            }
        });
        poseStack.popPose();
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float[] at, int from, float u, float v, int color)
    {
        buffer.addVertex(pose, at[from], at[from + 1], at[from + 2]).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private static float square(float value)
    {
        return value * value;
    }

    /** A thin flat ring on the floor round a spot. */
    private static void ring(PoseStack poseStack, SubmitNodeCollector collector, Vec3 at, float radius, int color)
    {
        poseStack.pushPose();
        poseStack.translate(at.x, at.y + MARK_LIFT, at.z);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (int segment = 0; segment < RING_SEGMENTS; segment++)
                segment(pose, buffer, radius, segment, color);
        });
        poseStack.popPose();
    }

    private static void segment(PoseStack.Pose pose, VertexConsumer buffer, float radius, int segment, int color)
    {
        float from = Mth.TWO_PI * segment / RING_SEGMENTS, to = Mth.TWO_PI * (segment + 1) / RING_SEGMENTS;
        float inner = Math.max(0, radius - RING_WIDTH);
        buffer.addVertex(pose, Mth.sin(from) * inner, 0, Mth.cos(from) * inner).setColor(color);
        buffer.addVertex(pose, Mth.sin(from) * radius, 0, Mth.cos(from) * radius).setColor(color);
        buffer.addVertex(pose, Mth.sin(to) * radius, 0, Mth.cos(to) * radius).setColor(color);
        buffer.addVertex(pose, Mth.sin(to) * inner, 0, Mth.cos(to) * inner).setColor(color);
    }
}
