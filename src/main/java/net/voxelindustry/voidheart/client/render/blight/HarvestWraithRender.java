package net.voxelindustry.voidheart.client.render.blight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.blight.Harvest;
import net.voxelindustry.voidheart.common.content.blight.HarvestWraith;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A raised wraith drawn as the mob it was raised from, through that mob's own renderer and a stand-in copy of it kept out of the world, which follows
 * the wraith's place, turns and stride. The living renderer then draws it as a husk of wraith ink, see {@code wraith_husk.fsh}. While it rises or
 * sinks it stands partly under the ground, which hides what is below, and frays more. Called to the Gathering, its rim flares, it leans toward its foe
 * as it hangs and lies along its dive as it falls, trailing the warp blights' black ribbon, which frays from its tail.
 */
public class HarvestWraithRender extends EntityRenderer<HarvestWraith, HarvestWraithRender.State>
{
    /** Set on the stand-in's render state: how much more it frays, and its height, for the husk to fray from the feet up. */
    public static final RenderStateDataKey<Husk> HUSK = RenderStateDataKey.create(() -> "voidheart:wraith_husk");

    /** How much more of it frays while it is all but under the ground. */
    private static final float BURIED_FRAY = 0.25F;

    private static final RenderType RIBBON = VoidHeartRenderTypes.tint(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/seep_ribbon.png"));

    /** Ticks its rim takes to flare once called, and to cool after it has passed through. */
    private static final float FLARE_IN     = 3;
    private static final float FLARE_OUT    = 6;
    /** How much its rim flares hanging and lying over in a dive, so a face turned edge-on to the eye glows lilac rather than white. */
    private static final float FLARE_HANG   = 0.45F;
    private static final float FLARE_DIVE   = 0.3F;
    /** How far it leans toward its foe as it hangs, the most it lies over as it dives, and how quickly it turns between them, a share of the way a tick. */
    private static final float LEAN_HANG    = 25 * Mth.DEG_TO_RAD;
    private static final float LEAN_DIVE    = 75 * Mth.DEG_TO_RAD;
    private static final float LEAN_RATE    = 0.45F;
    /** How fast it must move, in blocks a tick, to be diving rather than lifting to its hang. */
    private static final float DIVE_SPEED   = 0.7F;
    /** Ticks its ribbon takes to fray away, ticks between the points it is laid along, how wide it is in blocks, and how opaque at its darkest. */
    private static final float RIBBON_TICKS = 8;
    private static final float SAMPLE_GAP   = 0.25F;
    private static final float RIBBON_WIDTH = 0.3F;
    private static final float RIBBON_ALPHA = 1.0F;
    /** Share of its age it stays whole ink before it starts to fade, so it reads as ink rather than smoke. */
    private static final float RIBBON_HOLD  = 0.5F;
    /** How wide its ribbon still is at its tail, a share of its width at the wraith, so it trails off rather than ending square. */
    private static final float RIBBON_TAIL  = 0.2F;
    /** Steps its ribbon fades in as it ages. */
    private static final int   RIBBON_STEPS = 4;

    public record Husk(float fray, float height, float flare)
    {
    }

    /** A wraith's part in a Gathering as this client follows it: when it was called and let go, how far it leans and its ribbon's points. */
    private static final class Called
    {
        private final double                    since;
        private       double                    letGo = Double.NaN;
        private       float                     lean;
        private       double                    leanAt;
        private final java.util.ArrayDeque<Point> trail = new java.util.ArrayDeque<>();

        private Called(double since)
        {
            this.since = since;
            this.leanAt = since;
        }
    }

    private record Point(double time, Vec3 at)
    {
    }

    public static class State extends EntityRenderState
    {
        @Nullable EntityRenderState               inner;
        @Nullable EntityRenderer<?, ?>            renderer;
        float                                     sink;
        float                                     lean;
        float                                     yaw;
        float                                     pivot;
        /** Its ribbon's points from the oldest, about its place, and their ages from 0 to 1. */
        List<Vector3f>                            ribbon = List.of();
        float[]                                   ages   = new float[0];
    }

    private static final WeakHashMap<HarvestWraith, Called> CALLED = new WeakHashMap<>();

    /** Each stand-in holds the level it was made in, so they are all let go when the client changes level or leaves, see {@link #register()}. */
    private static final WeakHashMap<HarvestWraith, LivingEntity> STAND_INS = new WeakHashMap<>();

    public static void register()
    {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) ->
        {
            STAND_INS.clear();
            CALLED.clear();
        });
        // Disconnecting may be heard off the client thread, so the clearing waits for it, after the level is let go and no stand-in is being made
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() ->
        {
            STAND_INS.clear();
            CALLED.clear();
        }));
    }

    public HarvestWraithRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(HarvestWraith wraith, State state, float partialTicks)
    {
        super.extractRenderState(wraith, state, partialTicks);
        state.inner = null;
        state.renderer = null;

        var standIn = standIn(wraith);
        if (standIn == null)
            return;
        follow(standIn, wraith);

        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(standIn);
        @SuppressWarnings("unchecked")
        var inner = ((EntityRenderer<LivingEntity, ?>) renderer).createRenderState(standIn, partialTicks);
        float buried = Harvest.buried(wraith.age() + partialTicks, wraith.sinkStart());
        if (inner instanceof LivingEntityRenderState living)
        {
            living.walkAnimationPos = wraith.walkAnimation.position(partialTicks);
            living.walkAnimationSpeed = wraith.walkAnimation.speed(partialTicks);
            living.hasRedOverlay = false;
            living.deathTime = 0;
        }
        state.sink = buried * wraith.getBbHeight();
        inner.y -= state.sink;
        inner.setData(HUSK, new Husk(buried * BURIED_FRAY, wraith.getBbHeight(), gathering(wraith, state, partialTicks)));
        state.inner = inner;
        state.renderer = renderer;
    }

    /** Follows its part in a Gathering into the state: how it leans and its ribbon. @return how much its rim flares */
    private static float gathering(HarvestWraith wraith, State state, float partialTicks)
    {
        state.lean = 0;
        state.ribbon = List.of();
        state.ages = new float[0];
        double now = BlightSeepRender.clock(partialTicks);
        boolean calledNow = wraith.stoopFoeId() >= 0;
        var called = CALLED.get(wraith);
        if (called == null)
        {
            if (!calledNow)
                return 0;
            called = new Called(now);
            CALLED.put(wraith, called);
        }
        if (calledNow)
            called.letGo = Double.NaN;
        else if (Double.isNaN(called.letGo))
            called.letGo = now;

        var place = wraith.getPosition(partialTicks);
        var middle = place.add(0, wraith.getBbHeight() / 2, 0);
        var moved = new Vec3(wraith.getX() - wraith.xo, wraith.getY() - wraith.yo, wraith.getZ() - wraith.zo);
        boolean diving = calledNow && moved.length() > DIVE_SPEED;

        // Hanging it leans toward its foe, diving it lies along its fall, and let go it stands back up
        float wanted = 0;
        if (calledNow)
        {
            wanted = LEAN_HANG;
            if (diving)
                wanted = Mth.clamp((float) Math.acos(Mth.clamp(-moved.y / moved.length(), -1, 1)), LEAN_HANG, LEAN_DIVE);
        }
        float step = (float) Mth.clamp(now - called.leanAt, 0, 4);
        called.leanAt = now;
        called.lean += (wanted - called.lean) * (1 - (float) Math.pow(1 - LEAN_RATE, step));
        state.lean = called.lean;
        state.yaw = wraith.getPreciseBodyRotation(partialTicks);
        state.pivot = wraith.getBbHeight() / 2;

        var trail = called.trail;
        while (!trail.isEmpty() && now - trail.peekFirst().time() > RIBBON_TICKS)
            trail.removeFirst();
        if (diving && (trail.isEmpty() || now - trail.peekLast().time() >= SAMPLE_GAP))
            trail.addLast(new Point(now, middle));
        if (!trail.isEmpty())
        {
            var points = new ArrayList<Vector3f>(trail.size() + 1);
            var ages = new float[trail.size() + 1];
            var index = 0;
            for (var point : trail)
            {
                points.add(new Vector3f((float) (point.at().x - place.x), (float) (point.at().y - place.y), (float) (point.at().z - place.z)));
                ages[index++] = (float) Mth.clamp((now - point.time()) / RIBBON_TICKS, 0, 1);
            }
            if (diving)
            {
                points.add(new Vector3f(0, (float) (middle.y - place.y), 0));
                ages[index++] = 0;
            }
            state.ribbon = points;
            state.ages = java.util.Arrays.copyOf(ages, index);
        }

        // It dims further as it lies over, since a dive turns more of its faces edge-on to the eye
        float lying = Mth.clamp((called.lean - LEAN_HANG) / (LEAN_DIVE - LEAN_HANG), 0, 1);
        float dim = Mth.lerp(lying, FLARE_HANG, FLARE_DIVE);
        if (calledNow)
            return Mth.clamp((float) ((now - called.since) / FLARE_IN), 0, 1) * dim;
        float cooled = (float) ((now - called.letGo) / FLARE_OUT);
        if (cooled >= 1 && trail.isEmpty())
            CALLED.remove(wraith);
        return Mth.clamp(1 - cooled, 0, 1) * dim;
    }

    private @Nullable LivingEntity standIn(HarvestWraith wraith)
    {
        var existing = STAND_INS.get(wraith);
        if (existing != null)
            return existing;
        var type = wraith.source().orElse(null);
        if (type == null || !(type.create(wraith.level(), EntitySpawnReason.LOAD) instanceof LivingEntity created))
            return null;
        // Its render state reads an id, which only joining a world would give it
        created.setId(-wraith.getId() - 1);
        STAND_INS.put(wraith, created);
        return created;
    }

    private static void follow(LivingEntity standIn, HarvestWraith wraith)
    {
        standIn.setPos(wraith.getX(), wraith.getY(), wraith.getZ());
        standIn.xo = wraith.xo;
        standIn.yo = wraith.yo;
        standIn.zo = wraith.zo;
        standIn.xOld = wraith.xOld;
        standIn.yOld = wraith.yOld;
        standIn.zOld = wraith.zOld;
        standIn.setYRot(wraith.getYRot());
        standIn.yRotO = wraith.yRotO;
        standIn.setXRot(wraith.getXRot());
        standIn.xRotO = wraith.xRotO;
        standIn.yBodyRot = wraith.yBodyRot;
        standIn.yBodyRotO = wraith.yBodyRotO;
        standIn.yHeadRot = wraith.yHeadRot;
        standIn.yHeadRotO = wraith.yHeadRotO;
        standIn.tickCount = wraith.tickCount;
    }

    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.inner == null || state.renderer == null)
            return;
        if (state.ribbon.size() >= 2)
        {
            var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
            collector.submitCustomGeometry(poseStack, RIBBON, (pose, buffer) -> ribbon(pose, buffer, state.ribbon, state.ages, eye));
        }
        poseStack.pushPose();
        poseStack.translate(0, -state.sink, 0);
        if (state.lean > 1.0E-3F)
        {
            // Tips its top toward where it faces, about its middle
            float yaw = state.yaw * Mth.DEG_TO_RAD;
            float forwardX = -Mth.sin(yaw), forwardZ = Mth.cos(yaw);
            poseStack.rotateAround(new Quaternionf().rotationAxis(state.lean, forwardZ, 0, -forwardX), 0, state.pivot, 0);
        }
        ((EntityRenderer) state.renderer).submit(state.inner, poseStack, collector, camera);
        poseStack.popPose();
    }

    /**
     * The ribbon through its points facing the eye, each point's edges shared by the stretches either side of it, whole ink for the first part of
     * its age, then fading in steps and fraying so its tail comes apart first.
     */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, List<Vector3f> points, float[] ages, Vector3f eye)
    {
        var count = points.size();
        var left = new Vector3f[count];
        var right = new Vector3f[count];
        for (var i = 0; i < count; i++)
        {
            var along = new Vector3f(points.get(Math.min(i + 1, count - 1))).sub(points.get(Math.max(i - 1, 0)));
            var toEye = new Vector3f(eye).sub(points.get(i));
            var side = along.cross(toEye);
            if (side.lengthSquared() < 1.0E-8F)
                side.set(0, 1, 0);
            side.normalize().mul(RIBBON_WIDTH / 2 * Mth.lerp(ages[i], 1, RIBBON_TAIL));
            left[i] = new Vector3f(points.get(i)).add(side);
            right[i] = new Vector3f(points.get(i)).sub(side);
        }
        for (var i = 1; i < count; i++)
        {
            float older = ages[i - 1], newer = ages[i];
            int color = ARGB.color((int) (RIBBON_ALPHA * stepped((1 - newer) / (1 - RIBBON_HOLD))), 0xFFFFFF);
            vertex(pose, buffer, left[i - 1], older, 0, color);
            vertex(pose, buffer, right[i - 1], older, 1, color);
            vertex(pose, buffer, right[i], newer, 1, color);
            vertex(pose, buffer, left[i], newer, 0, color);
        }
    }

    private static int stepped(float share)
    {
        return (int) (255 * Mth.ceil(Mth.clamp(share, 0, 1) * RIBBON_STEPS) / (float) RIBBON_STEPS);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int color)
    {
        buffer.addVertex(pose, at.x(), at.y(), at.z())
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }
}
