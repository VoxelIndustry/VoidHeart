package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.SecurityBeams;
import net.voxelindustry.voidheart.client.render.VoidFireBeamRender;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarSettings;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessCatch;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessFloor;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import org.joml.Quaternionf;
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
    /** The eye lights this far into waking. */
    private static final int EYE_LIGHTS = 20;
    private static final float MARK_LIFT = 0.04F;
    private static final int RING_SEGMENTS = 48;
    private static final int HAMMER_MARK = ARGB.color(150, 0xFFB43C);
    /** How much a held anvil is shrunk, as one in flight is, and how far wide of where a throw will strike its mark starts. */
    private static final float ANVIL_SIZE = 0.85F, THROW_MARK_WIDE = 0.8F;
    private static final int SHOCKWAVE = ARGB.color(170, 0xE6D2A0);
    private static final int SHADOW = ARGB.color(170, 0x0A0612);
    private static final float RING_WIDTH = 0.25F;

    private static final RenderType STEAM = VoidHeartRenderTypes.tint(Identifier.fromNamespaceAndPath(MODID, "textures/entity/atelier_steam.png"));
    private static final RenderType VENT_GLOW = VoidHeartRenderTypes.radiant(Identifier.fromNamespaceAndPath(MODID, "textures/entity/atelier_vent_glow.png"));
    /** A vent's jet: how wide, how much its width wobbles, how fast its steam climbs, and how many ticks it takes to rise and to fall. */
    private static final float JET_WIDTH = 0.8F, JET_WOBBLE = 0.12F, JET_SCROLL = 0.15F, JET_RISE = 3, JET_FALL = 4;
    private static final int JET_PLANES = 4;
    private static final int STEAM_COLOR = 0xF0F2F6, VENT_GLOW_COLOR = 0xFF7A2A;
    private static final float JET_ALPHA_BOTTOM = 0.85F, JET_ALPHA_TOP = 0.15F, HISS_GLOW_FROM = 0.3F, GLOW_LIFT = 0.03F;
    /** Waking: the moments its eye flickers on before it holds lit, and the pulse it sends out over the star chart. */
    private static final int[][] EYE_FLICKERS = { { 3, 5 }, { 8, 10 } };
    private static final int EYE_HOLDS = 14;
    private static final float PULSE_TICKS = 14, PULSE_WIDTH = 1.2F, PULSE_ALPHA = 0.6F;
    private static final int PULSE_COLOR = 0xC8B0FF;
    private static final float EYE_FADE_TICKS = 10;
    /** What still glows of the core past the edges of its shut iris. */
    private static final float SHUT_GLOW = 0.2F;
    /** Falling: where each arm's weapon starts from, ahead being -z and its right +x, and where it lies once down, with how it lies turned. */
    /** Which of its drops each arm's weapon is, sword, sword, arbalest, hammer, by arm: upper right, upper left, lower right, lower left. */
    private static final int[] DROP_RANK = { 0, 1, 3, 2 };
    private static final float[][] DROP_FROM = { { 0.85F, 2.0F, -0.4F }, { -0.85F, 2.0F, -0.4F }, { 0.75F, 1.5F, -0.3F }, { -0.75F, 1.5F, -0.3F } };
    private static final float[][] DROP_TO = { { 1.25F, 0.07F, -1.1F, 25 }, { -1.25F, 0.07F, -1.0F, -20 }, { 1.6F, 0.12F, 0.1F, 75 }, { -1.6F, 0.12F, 0.2F, -80 } };

    /** A model of its own to pose at moments past for the swish, apart from the one drawn. */
    private final KernacianMessModel sampler;
    /** A model whose weapons are drawn on their own as they fall from its hands and lie on the floor. */
    private final KernacianMessModel dropped;
    private final KernacianMessRenderState past = new KernacianMessRenderState();

    public KernacianMessRender(EntityRendererProvider.Context context)
    {
        super(context, new KernacianMessModel(context.bakeLayer(KernacianMessModel.LAYER)), 1.5F);
        sampler = new KernacianMessModel(context.bakeLayer(KernacianMessModel.LAYER));
        dropped = new KernacianMessModel(context.bakeLayer(KernacianMessModel.LAYER));
        for (int arm = 0; arm < 4; arm++)
        {
            var weapon = dropped.weapon(arm);
            weapon.x = weapon.y = weapon.z = 0;
            weapon.xRot = weapon.yRot = weapon.zRot = 0;
        }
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
        var eye = RenderTypes.eyes(GLOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, KernacianMessRenderState state, float yRot, float xRot)
            {
                if (!state.isInvisible && state.eyeGlow > 0)
                    collector.order(1).submitModel(getParentModel(), state, poseStack, eye, lightCoords, OverlayTexture.NO_OVERLAY,
                            ARGB.colorFromFloat(1, state.eyeGlow, state.eyeGlow, state.eyeGlow), null, state.outlineColor);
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
        state.link = mess.link();
        state.linkedFrom = mess.linkedFrom;
        state.reloadTicks = mess.reloadTicks();
        var origin = mess.getPosition(partialTicks);
        state.spot = mess.spot().subtract(origin);
        state.muzzle = KernacianMess.muzzleOffset(state.bodyRot);
        // Before its first shot there is no tracer to fade
        float sinceLoose = mess.loosedSeenAt == Integer.MIN_VALUE ? TRACER_TICKS : mess.tickCount - mess.loosedSeenAt + partialTicks;
        state.tracer = sinceLoose < TRACER_TICKS ? 1 - sinceLoose / TRACER_TICKS : 0;
        state.tracerAside = mess.loosedAside;
        // Felled as it aims, it never looses, so its line goes with it
        state.asideTicks = mess.aimsAside() && state.deathTime == 0 ? mess.tickCount - mess.asideSeenAt + partialTicks : -1;
        if (state.asideTicks >= 0 || state.tracer > 0 && state.tracerAside)
        {
            state.asideSpot = mess.asideSpot().subtract(origin);
            state.asideMuzzle = KernacianMess.asideMuzzleOffset(state.bodyRot, state.asideSpot);
            var way = state.asideSpot.subtract(state.asideMuzzle);
            state.asideYaw = Mth.wrapDegrees((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 - state.bodyRot);
            state.asidePitch = (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
        }
        catching(mess, state, origin, partialTicks);
        state.eyeLit = !asleep(state.action) && (state.action != Action.WAKING || state.actionTicks >= EYE_LIGHTS) && state.deathTime < DEATH_KNEELS;
        // Falling it doesn't flash red as the hurt do
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
        state.coreOpen = mess.coreOpen();
        state.iris = mess.iris(partialTicks);
        state.venting = mess.venting() / (float) VENTING_TICKS;
        state.cutWindup = MessTactics.windup(Action.TWIN_CUT, state.coreOpen, state.link > 0);
        state.hammerWindup = MessTactics.windup(Action.HAMMER, state.coreOpen, state.link > 0);
        state.spinWindup = MessTactics.windup(Action.SPIN_CUT, state.coreOpen, state.link > 0);
        state.crouchTicks = MessTactics.windup(Action.CROUCH, state.coreOpen);
        state.heat = heat(state, mess.tickCount - mess.cooledSeenAt + partialTicks);
        // Posed as everything else has it, for where its hand really is
        if (state.catching > 0)
        {
            var hand = new Vector3f();
            sampler.hand(state, hand);
            state.hand = new Vec3(-hand.x, 1.501 - hand.y, hand.z).yRot((180 - state.bodyRot) * Mth.DEG_TO_RAD);
            mess.handDrawn = origin.add(state.hand);
            mess.handDrawnAt = mess.tickCount;
        }
        state.swish = state.action == Action.TWIN_CUT || state.action == Action.SPIN_CUT ? swish(state) : new float[0][][];
        float open = state.action == Action.OPENING ? eased((state.actionTicks - FIRST_LEAF) / (CORE_FULL - FIRST_LEAF)) : state.coreOpen ? Mth.lerp(eased(state.iris), SHUT_GLOW, 1) : 0;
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
        state.eyeGlow = eyeGlow(state);
        state.pulse = state.action == Action.WAKING && state.actionTicks >= WAKE_PULSE ? (state.actionTicks - WAKE_PULSE) / PULSE_TICKS : -1;
        state.vents = vents(mess, origin);
        for (int arm = 0; arm < state.drops.length; arm++)
        {
            int drop = DEATH_DROPS[DROP_RANK[arm]];
            state.drops[arm] = state.deathTime >= drop ? Math.min(1, (state.deathTime - drop) / KernacianMess.DROP_FALL_TICKS) : -1;
        }
    }

    private static void catching(KernacianMess mess, KernacianMessRenderState state, Vec3 origin, float partialTicks)
    {
        var phase = mess.catching();
        float ticks = mess.tickCount - mess.catchPhaseSeenAt + partialTicks;
        state.catching = state.deathTime > 0 ? 0 : (float) MessCatch.out(phase, mess.tickCount - mess.catchSeenAt + partialTicks, ticks);
        boolean holds = phase == MessCatch.Phase.HOLDING && state.deathTime == 0;
        var anvil = holds ? mess.heldAnvil() : null;
        state.anvil = null;
        state.thrownRadius = 0;
        if (state.catching <= 0)
            return;
        state.catchArm = mess.catchArm().ordinal();
        state.catchWay = mess.catchWay(origin, state.bodyRot, ticks);
        if (!holds)
            return;
        // On the star chart it is drawn on its floor, however high whoever it is thrown at is over it
        var to = mess.catchTo();
        var chart = mess.chart();
        boolean onChart = chart != null && to.subtract(chart).horizontalDistance() <= AtelierPlan.ARENA_RADIUS;
        state.thrownTo = to.with(Direction.Axis.Y, onChart ? chart.y : to.y).subtract(origin);
        state.thrownRadius = anvil != null ? (float) ANVIL_HIT_RADIUS : KleinStarSettings.radius(mess.level());
        state.thrownThrough = Mth.clamp(ticks / MessCatch.HOLD, 0, 1);
        if (anvil == null)
            return;
        var pos = BlockPos.containing(mess.getX(), mess.getBoundingBox().maxY + 1, mess.getZ());
        state.anvil = new MovingBlockRenderState();
        state.anvil.randomSeedPos = pos;
        state.anvil.blockPos = pos;
        state.anvil.blockState = anvil;
        if (mess.level() instanceof ClientLevel level)
        {
            state.anvil.biome = level.getBiome(pos);
            state.anvil.cardinalLighting = level.cardinalLighting();
            state.anvil.lightEngine = level.getLightEngine();
        }
    }

    private static boolean asleep(Action action)
    {
        return action == Action.DORMANT || action == Action.STIRRING;
    }

    /** Dark at rest; waking it flickers twice before it holds lit, and falling it fades out as it kneels. */
    private static float eyeGlow(KernacianMessRenderState state)
    {
        if (asleep(state.action))
            return 0;
        if (state.deathTime > 0)
            return Mth.clamp(1 - (state.deathTime - DEATH_KNEELS) / EYE_FADE_TICKS, 0, 1);
        if (state.action != Action.WAKING || state.actionTicks >= EYE_HOLDS)
            return 1;
        for (int[] flicker : EYE_FLICKERS)
            if (state.actionTicks >= flicker[0] && state.actionTicks < flicker[1])
                return 1;
        return 0;
    }

    /** Each vent of its star chart that hisses or jets, from where it stands. */
    private static float[][] vents(KernacianMess mess, Vec3 origin)
    {
        var chart = mess.chart();
        if (chart == null || mess.ventsSeen.isEmpty())
            return new float[0][];
        long time = mess.level().getGameTime();
        double floor = Math.floor(chart.y) - 1;
        var vents = new java.util.ArrayList<float[]>();
        for (long tile : mess.ventsSeen)
        {
            int x = MessFloor.unpackX(tile), z = MessFloor.unpackZ(tile);
            var phase = MessFloor.vent(x, z, time, time - mess.burstSeenAt);
            if (phase == MessFloor.Vent.IDLE)
                continue;
            vents.add(new float[] { (float) (x + 0.5 - origin.x), (float) (floor - origin.y), (float) (z + 0.5 - origin.z), phase.ordinal(),
                    MessFloor.phaseProgress(x, z, time, time - mess.burstSeenAt), (x * 31 + z * 17) % 100 });
        }
        return vents.toArray(float[][]::new);
    }

    @Override
    public boolean shouldRender(KernacianMess mess, Frustum culler, double camX, double camY, double camZ, float partialTicks)
    {
        if (super.shouldRender(mess, culler, camX, camY, camZ, partialTicks))
            return true;
        if (mess.action() == Action.BEAM && culler.isVisible(new AABB(mess.position(), mess.spot()).inflate(0.5)))
            return true;
        if (mess.catching() == MessCatch.Phase.HOLDING && culler.isVisible(new AABB(mess.position(), mess.catchTo()).inflate(MessCatch.REACH + 2)))
            return true;
        var chart = mess.chart();
        return chart != null && !mess.ventsSeen.isEmpty() && culler.isVisible(new AABB(chart, chart).inflate(AtelierPlan.ARENA_RADIUS, VENT_HEIGHT + 1, AtelierPlan.ARENA_RADIUS));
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
        past.link = state.link;
        past.linkedFrom = state.linkedFrom;
        past.cutWindup = state.cutWindup;
        past.spinWindup = state.spinWindup;
        past.coreOpen = state.coreOpen;
        past.reloadTicks = state.reloadTicks;
        past.ageInTicks = state.ageInTicks;
        past.yRot = state.yRot;
        past.xRot = state.xRot;
        past.bodyRot = state.bodyRot;
        past.catching = state.catching;
        past.catchArm = state.catchArm;
        past.catchWay = state.catchWay;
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
        if (state.action == Action.ARBALEST && t < ARBALEST_AIM && state.deathTime == 0)
            SecurityBeams.submitAim(poseStack, collector, state.muzzle, state.spot, t > ARBALEST_AIM - 6, state.ageInTicks);
        if (state.asideTicks >= 0 && state.asideTicks < ARBALEST_AIM)
            SecurityBeams.submitAim(poseStack, collector, state.asideMuzzle, state.asideSpot, state.asideTicks > ARBALEST_AIM - ASIDE_LOCK, state.ageInTicks);
        if (state.tracer > 0)
            SecurityBeams.submitTracer(poseStack, collector, state.tracerAside ? state.asideMuzzle : state.muzzle, state.tracerAside ? state.asideSpot : state.spot, state.tracer);
        // How far its blades will reach all round it, drawn in to that as it winds up
        if (state.action == Action.SPIN_CUT && t < state.spinWindup)
            ring(poseStack, collector, Vec3.ZERO, Mth.lerp(t / state.spinWindup, (float) TWIN_CUT_REACH + 0.8F, (float) TWIN_CUT_REACH), HAMMER_MARK);
        if (state.action == Action.HAMMER)
        {
            float windup = state.hammerWindup;
            if (t < windup)
                ring(poseStack, collector, state.spot, Mth.lerp(t / windup, (float) HAMMER_HIT_RADIUS + 0.6F, (float) HAMMER_HIT_RADIUS), HAMMER_MARK);
            else if (MessTactics.ringShows((int) (t - windup)))
                ring(poseStack, collector, state.spot, (float) MessTactics.ringRadius((int) (t - windup)) + 0.3F, SHOCKWAVE);
        }
        if (state.thrownRadius > 0)
            ring(poseStack, collector, state.thrownTo, Mth.lerp(state.thrownThrough, state.thrownRadius + THROW_MARK_WIDE, state.thrownRadius), HAMMER_MARK);
        if (state.anvil != null)
        {
            // Stood on its palm, whichever way the arm points
            poseStack.pushPose();
            poseStack.translate(state.hand.x, state.hand.y, state.hand.z);
            poseStack.rotate(new Quaternionf().rotationTo(0, 1, 0, (float) state.catchWay.x, (float) state.catchWay.y, (float) state.catchWay.z));
            poseStack.rotateDegrees(Axis.YP, -state.bodyRot);
            poseStack.scale(ANVIL_SIZE, ANVIL_SIZE, ANVIL_SIZE);
            poseStack.translate(-0.5, -0.5, -0.5);
            collector.submitMovingBlock(poseStack, state.anvil, state.outlineColor);
            poseStack.popPose();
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
            float through = Mth.clamp(state.action == Action.CROUCH ? t / (crouch + LEAP_FLIGHT) : (crouch + t) / (crouch + LEAP_FLIGHT), 0, 1);
            // Darkening as well as widening while it gathers itself and falls
            int shadow = ARGB.color(Math.round(ARGB.alpha(SHADOW) * (0.45F + 0.55F * through)), SHADOW);
            ring(poseStack, collector, state.spot, Mth.lerp(through, 0.5F, (float) LEAP_HIT_RADIUS), shadow, RING_WIDTH, VoidHeartRenderTypes.MARKER);
        }
        if (state.pulse >= 0 && state.pulse <= 1)
            ring(poseStack, collector, new Vec3(0, 0, 0), (float) AtelierPlan.ARENA_RADIUS * eased(state.pulse),
                    ARGB.color(Math.round(255 * PULSE_ALPHA * (1 - state.pulse)), PULSE_COLOR), PULSE_WIDTH, VoidHeartRenderTypes.GLOW);
        if (state.swish.length > 0)
            swish(state, poseStack, collector);
        if (state.vents.length > 0)
            vents(state, poseStack, collector);
        for (int arm = 0; arm < state.drops.length; arm++)
            if (state.drops[arm] >= 0)
                dropped(state, arm, poseStack, collector);
    }

    /**
     * A weapon let go as it falls: from where its hand held it, down to the floor beside it, tipping over to lie flat and a little turned. It is
     * drawn in the frame of its body, its right to +x.
     */
    private void dropped(KernacianMessRenderState state, int arm, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float f = state.drops[arm];
        if (f < 0)
            return;
        float[] from = DROP_FROM[arm], to = DROP_TO[arm];
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180 - state.bodyRot);
        poseStack.translate(Mth.lerp(f, from[0], to[0]), Mth.lerp(f * f, from[1], to[1]), Mth.lerp(f, from[2], to[2]));
        poseStack.rotateDegrees(Axis.YP, to[3] * f);
        poseStack.rotateDegrees(Axis.XP, -90 * eased(f));
        poseStack.scale(-1, -1, 1);
        collector.submitModelPart(dropped.weapon(arm), poseStack, dropped.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
    }

    /**
     * Each vent: an orange glow from the steam line in its hole as it hisses and jets, and while it jets a column of steam climbing out of it,
     * its width wobbling, rising fast as it starts and dropping back into the hole as it stops.
     */
    private static void vents(KernacianMessRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        collector.submitCustomGeometry(poseStack, VENT_GLOW, (pose, buffer) ->
        {
            for (float[] vent : state.vents)
            {
                boolean jet = vent[3] == MessFloor.Vent.JET.ordinal();
                float glow = jet ? 1 - Math.max(0, vent[4] - 0.8F) / 0.2F : Mth.lerp(vent[4], HISS_GLOW_FROM, 1);
                int color = ARGB.color(Math.round(255 * glow), VENT_GLOW_COLOR);
                float y = vent[1] + GLOW_LIFT;
                flat(pose, buffer, vent[0] - 0.5F, y, vent[2] - 0.5F, vent[0] + 0.5F, vent[2] + 0.5F, color);
            }
        });
        collector.submitCustomGeometry(poseStack, STEAM, (pose, buffer) ->
        {
            for (float[] vent : state.vents)
            {
                if (vent[3] != MessFloor.Vent.JET.ordinal())
                    continue;
                float ticks = vent[4] * VENT_JET;
                float up = Math.min(1, ticks / JET_RISE) * Math.min(1, (VENT_JET - ticks) / JET_FALL);
                float height = (VENT_HEIGHT + 1) * up;
                float half = JET_WIDTH * (1 + JET_WOBBLE * Mth.sin(state.ageInTicks * 0.9F + vent[5])) / 2;
                float scroll = -state.ageInTicks * JET_SCROLL;
                int bottom = ARGB.color(Math.round(255 * JET_ALPHA_BOTTOM), STEAM_COLOR), top = ARGB.color(Math.round(255 * JET_ALPHA_TOP), STEAM_COLOR);
                for (int plane = 0; plane < JET_PLANES; plane++)
                {
                    float angle = Mth.PI * plane / JET_PLANES;
                    float dx = Mth.cos(angle) * half, dz = Mth.sin(angle) * half;
                    float x = vent[0], y = vent[1], z = vent[2];
                    steam(pose, buffer, x - dx, y, z - dz, 0, scroll, bottom);
                    steam(pose, buffer, x + dx, y, z + dz, 1, scroll, bottom);
                    steam(pose, buffer, x + dx, y + height, z + dz, 1, scroll + height / 2, top);
                    steam(pose, buffer, x - dx, y + height, z - dz, 0, scroll + height / 2, top);
                }
            }
        });
    }

    private static void steam(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y, float z0, float x1, float z1, int color)
    {
        steam(pose, buffer, x0, y, z0, 0, 0, color);
        steam(pose, buffer, x0, y, z1, 0, 1, color);
        steam(pose, buffer, x1, y, z1, 1, 1, color);
        steam(pose, buffer, x1, y, z0, 1, 0, color);
    }

    private static float eased(float f)
    {
        f = Mth.clamp(f, 0, 1);
        return f * f * (3 - 2 * f);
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
        ring(poseStack, collector, at, radius, color, RING_WIDTH, VoidHeartRenderTypes.MARKER);
    }

    private static void ring(PoseStack poseStack, SubmitNodeCollector collector, Vec3 at, float radius, int color, float width, RenderType type)
    {
        poseStack.pushPose();
        poseStack.translate(at.x, at.y + MARK_LIFT, at.z);
        collector.submitCustomGeometry(poseStack, type, (pose, buffer) ->
        {
            for (int segment = 0; segment < RING_SEGMENTS; segment++)
                segment(pose, buffer, radius, width, segment, color);
        });
        poseStack.popPose();
    }

    private static void segment(PoseStack.Pose pose, VertexConsumer buffer, float radius, float width, int segment, int color)
    {
        float from = Mth.TWO_PI * segment / RING_SEGMENTS, to = Mth.TWO_PI * (segment + 1) / RING_SEGMENTS;
        float inner = Math.max(0, radius - width);
        buffer.addVertex(pose, Mth.sin(from) * inner, 0, Mth.cos(from) * inner).setColor(color);
        buffer.addVertex(pose, Mth.sin(from) * radius, 0, Mth.cos(from) * radius).setColor(color);
        buffer.addVertex(pose, Mth.sin(to) * radius, 0, Mth.cos(to) * radius).setColor(color);
        buffer.addVertex(pose, Mth.sin(to) * inner, 0, Mth.cos(to) * inner).setColor(color);
    }
}
