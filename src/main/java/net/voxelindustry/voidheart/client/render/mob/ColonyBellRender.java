package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.ColonyBellModel;
import net.voxelindustry.voidheart.client.model.mob.ColonyBellSacModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.ColonyBellRenderState;
import net.voxelindustry.voidheart.common.content.depths.BuddedBell;
import net.voxelindustry.voidheart.common.content.depths.ColonyBell;
import net.voxelindustry.voidheart.common.content.depths.ColonyChain;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws one bell of the Colony: its nucleus solid and glowing, the bell itself see-through and lit from within over it, and in its own light the stem to the
 * bell before it, the curtain of threads hanging under it and a faint halo round it. That light carries through the Still Depths' fog much further than the
 * bell's body, so a colony is first seen as a drifting string of glows.
 * <p>
 * The stem, threads and halo are drawn with {@link VoidHeartRenderTypes#FOG_PIERCING_GLOW}: added to what is behind, never writing depth, so they cross each
 * other and the bells in any order without flicker, and thinned by the place's fog a third as fast. A bell builds {@value #STRANDS} threads of
 * {@value #SEGMENTS} quads, a stem of {@value #STEM_SEGMENTS} and {@value #HALO_RINGS} halo quads each frame, under a hundred quads, and a colony has at
 * most {@value ColonyChain#MOST_BELLS} bells.
 */
public class ColonyBellRender extends MobRenderer<ColonyBell, ColonyBellRenderState, ColonyBellModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/colony_bell.png");
    private static final RenderType NUCLEUS_GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/colony_bell_glow.png"));
    private static final Identifier SAC = Identifier.fromNamespaceAndPath(MODID, "textures/entity/colony_bell_sac.png");
    private static final RenderType SAC_GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/colony_bell_sac_glow.png"));

    private static final float SHADOW = 0.3F;
    /** Lit from within, the bell never darkens with the trench round it. */
    private static final int BELL_LIGHT = LightCoordsUtil.pack(12, 12);

    /** One beat of a bell, how far behind the bell before it each beats, and how much of the beat is the quick draw before the slow release. */
    private static final float BEAT_TICKS = 40;
    private static final float BEAT_LAG = 6;
    private static final float DRAW_SHARE = 0.25F;
    private static final float GLOW_REST = 0.6F;
    private static final float GLOW_BEAT = 0.4F;
    /** How far it leans into its drift, per block a tick, and at most. */
    private static final float LEAN_PER_SPEED = 6;
    private static final float MOST_LEAN = 0.35F;

    private static final int STEM_COLOR = 0x7FE0FF;
    private static final float STEM_ALPHA = 0.55F;
    private static final float STEM_HALF_WIDTH = 1 / 32F;
    private static final int STEM_SEGMENTS = 8;
    private static final float STEM_SAG = 0.15F;
    /** Where the stem leaves a bell: its knob, over its feet. */
    private static final float KNOB = 0.76F;

    private static final int THREAD_COLOR = 0x9FEAFF;
    private static final float THREAD_ALPHA = 0.5F;
    private static final float THREAD_TIP_ALPHA = 0.08F;
    private static final float THREAD_HALF_WIDTH = 1 / 40F;
    /** Widened with distance so a far thread stays about a pixel wide rather than breaking up. */
    private static final float HALF_WIDTH_PER_BLOCK = 0.0009F;
    private static final int STRANDS = 6;
    private static final int SEGMENTS = 7;
    private static final float STRAND_RING = 0.3F;
    private static final float SWAY = 0.12F;
    private static final float SWAY_RATE = 0.07F;
    /** How far its tips trail behind its drift, per block a tick. */
    private static final float TRAIL = 9;
    /** Brighter specks running down each thread, as if its light poured down them. */
    private static final float SPECK_SPACING = 1.1F;
    private static final float SPECK_RATE = 0.08F;
    private static final float SPECK_GAIN = 0.6F;

    private static final int HALO_COLOR = 0x4FB8FF;
    private static final int HALO_RINGS = 3;
    private static final float[] HALO_SIZE = { 0.75F, 1.15F, 1.7F };
    private static final float[] HALO_ALPHA = { 0.12F, 0.07F, 0.04F };
    private static final float HALO_HEIGHT = 0.4F;

    /** A litany's budded bell: two thirds the size, its body and light tinted toward Suffering. */
    private static final float BUDDED_SCALE        = 0.67F;
    private static final int   BUDDED_TINT         = 0xFFFF9AA4;
    private static final int   BUDDED_THREAD_COLOR = 0xFF9AAA;
    private static final int   BUDDED_HALO_COLOR   = 0xE0303F;
    public ColonyBellRender(EntityRendererProvider.Context context)
    {
        super(context, new ColonyBellModel(context.bakeLayer(ColonyBellModel.LAYER)), SHADOW);
        var sac = new ColonyBellSacModel(context.bakeLayer(ColonyBellSacModel.LAYER));
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, ColonyBellRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible)
                    return;
                float glow = glow(state);
                collector.order(1).submitModel(getParentModel(), state, poseStack, NUCLEUS_GLOW, lightCoords, OverlayTexture.NO_OVERLAY,
                        ARGB.color(Math.round(glow * 255), 0xFFFFFF), null, state.outlineColor);
                int sacTint = state.budded ? ARGB.color(Math.round((1 - state.lone * 0.6F) * 255), BUDDED_TINT) : ARGB.white(1 - state.lone * 0.6F);
                collector.order(2).submitModel(sac, state, poseStack, RenderTypes.entityTranslucent(SAC), BELL_LIGHT,
                        LivingEntityRenderer.getOverlayCoords(state, 0), sacTint, null, state.outlineColor);
                collector.order(3).submitModel(sac, state, poseStack, SAC_GLOW, lightCoords, OverlayTexture.NO_OVERLAY,
                        ARGB.color(Math.round(glow * 0.8F * 255), 0xFFFFFF), null, state.outlineColor);
            }
        });
    }

    private static float glow(ColonyBellRenderState state)
    {
        return (GLOW_REST + GLOW_BEAT * state.pulse) * (1 - state.lone);
    }

    @Override
    public ColonyBellRenderState createRenderState()
    {
        return new ColonyBellRenderState();
    }

    @Override
    public void extractRenderState(ColonyBell bell, ColonyBellRenderState state, float partialTicks)
    {
        super.extractRenderState(bell, state, partialTicks);
        state.budded = bell instanceof BuddedBell;
        state.phase = (bell.getId() * 0x9E3779B9 >>> 16 & 0xFF) / 40F;

        // A wave of beats runs from the head down the chain
        int index = 0;
        var leader = bell.leaderSeen();
        for (var ahead = leader; ahead != null && index < ColonyChain.MOST_BELLS * 2; ahead = ahead.leaderSeen())
            index++;
        float beat = Mth.positiveModulo(state.ageInTicks - index * BEAT_LAG, BEAT_TICKS) / BEAT_TICKS;
        state.pulse = beat < DRAW_SHARE ? Mth.sin(beat / DRAW_SHARE * Mth.HALF_PI) : 1 - smooth((beat - DRAW_SHARE) / (1 - DRAW_SHARE));

        long lone = bell.loneTicks();
        state.lone = lone < 0 ? 0 : Math.min(1, (lone + partialTicks) / ColonyChain.LONE_TICKS);
        state.threads = bell.threadLength() * (1 - state.lone);

        double dx = bell.getX() - bell.xo;
        double dz = bell.getZ() - bell.zo;
        state.drift.set((float) dx, 0, (float) dz);
        float yaw = state.bodyRot * Mth.DEG_TO_RAD;
        float forward = (float) (-dx * Mth.sin(yaw) + dz * Mth.cos(yaw));
        float side = (float) (dx * Mth.cos(yaw) + dz * Mth.sin(yaw));
        state.leanForward = Mth.clamp(forward * LEAN_PER_SPEED, -MOST_LEAN, MOST_LEAN);
        state.leanSide = Mth.clamp(-side * LEAN_PER_SPEED, -MOST_LEAN, MOST_LEAN);

        if (leader != null)
        {
            var at = bell.getPosition(partialTicks);
            var to = leader.getPosition(partialTicks);
            state.stem = new Vector3f((float) (to.x - at.x), (float) (to.y - at.y) + KNOB, (float) (to.z - at.z));
        }
        else
            state.stem = null;
    }

    @Override
    protected int getModelTint(ColonyBellRenderState state)
    {
        return state.budded ? BUDDED_TINT : super.getModelTint(state);
    }

    @Override
    protected void scale(ColonyBellRenderState state, PoseStack poseStack)
    {
        super.scale(state, poseStack);
        if (state.budded)
            poseStack.scale(BUDDED_SCALE, BUDDED_SCALE, BUDDED_SCALE);
    }

    private static float smooth(float t)
    {
        return t * t * (3 - 2 * t);
    }

    @Override
    protected AABB getBoundingBoxForCulling(ColonyBell bell, float partialTicks)
    {
        // Its threads hang below it and its stem reaches to the bell before it
        var box = super.getBoundingBoxForCulling(bell, partialTicks);
        return box.expandTowards(0, -ColonyChain.THREAD_LENGTH, 0).inflate(ColonyChain.SPACING);
    }

    @Override
    public void submit(ColonyBellRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.isInvisible)
            return;
        var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
        float light = 1 - state.lone;
        collector.order(4).submitCustomGeometry(poseStack, VoidHeartRenderTypes.FOG_PIERCING_GLOW, (pose, buffer) ->
        {
            if (state.stem != null)
                stem(pose, buffer, eye, state.stem, light);
            for (int strand = 0; strand < STRANDS; strand++)
                thread(pose, buffer, eye, state, strand, light);
            halo(pose, buffer, eye, light * (0.7F + 0.3F * state.pulse), state.budded ? BUDDED_HALO_COLOR : HALO_COLOR);
        });
    }

    private static void stem(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f to, float light)
    {
        var from = new Vector3f(0, KNOB, 0);
        var previous = new Vector3f(from);
        var next = new Vector3f();
        int color = ARGB.color(Math.round(STEM_ALPHA * light * 255), STEM_COLOR);
        for (int s = 1; s <= STEM_SEGMENTS; s++)
        {
            float along = s / (float) STEM_SEGMENTS;
            next.set(from).lerp(to, along);
            next.y -= Mth.sin(along * Mth.PI) * STEM_SAG;
            segment(pose, buffer, eye, previous, color, next, color, STEM_HALF_WIDTH);
            previous.set(next);
        }
    }

    private static void thread(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, ColonyBellRenderState state, int strand, float light)
    {
        if (state.threads <= 0)
            return;
        float angle = strand * Mth.TWO_PI / STRANDS + state.phase;
        float ring = STRAND_RING * (1 - ColonyBellSacModel.DRAW_IN * state.pulse);
        var root = new Vector3f(Mth.cos(angle) * ring, 0, Mth.sin(angle) * ring);
        // Each strand a little shorter or longer than the next, so the curtain's hem is ragged
        float length = state.threads * (0.8F + 0.2F * Mth.sin(strand * 2.3F + state.phase));
        var previous = new Vector3f(root);
        var next = new Vector3f();
        int threadColor = state.budded ? BUDDED_THREAD_COLOR : THREAD_COLOR;
        int previousColor = ARGB.color(Math.round(THREAD_ALPHA * light * 255), threadColor);
        float age = state.ageInTicks;
        for (int s = 1; s <= SEGMENTS; s++)
        {
            float along = s / (float) SEGMENTS;
            float depth = along * length;
            float swing = along * along;
            next.set(root.x + Mth.sin(age * SWAY_RATE + strand * 1.3F + along * 2.4F + state.phase) * SWAY * swing - state.drift.x * TRAIL * swing,
                    -depth,
                    root.z + Mth.cos(age * SWAY_RATE * 0.8F + strand * 0.9F + along * 2.1F + state.phase) * SWAY * swing - state.drift.z * TRAIL * swing);
            float speck = Math.max(0, Mth.sin(depth / SPECK_SPACING * Mth.TWO_PI - age * SPECK_RATE * Mth.TWO_PI + strand));
            float alpha = Mth.lerp(along, THREAD_ALPHA, THREAD_TIP_ALPHA) * (1 + SPECK_GAIN * speck * speck * speck) * light;
            int color = ARGB.color(Math.round(Math.min(1, alpha) * 255), threadColor);
            segment(pose, buffer, eye, previous, previousColor, next, color, THREAD_HALF_WIDTH);
            previous.set(next);
            previousColor = color;
        }
    }

    /** Nested squares turned to the eye and stood on a corner, each fainter than the one inside it: a stepped glow round the bell, not a smooth one. */
    private static void halo(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, float light, int haloColor)
    {
        var centre = new Vector3f(0, HALO_HEIGHT, 0);
        var toEye = new Vector3f(eye).sub(centre).normalize();
        var right = new Vector3f(0, 1, 0).cross(toEye);
        if (right.lengthSquared() < 1.0E-6F)
            right.set(1, 0, 0);
        right.normalize();
        var up = new Vector3f(toEye).cross(right).normalize();
        for (int ring = 0; ring < HALO_RINGS; ring++)
        {
            float size = HALO_SIZE[ring];
            int color = ARGB.color(Math.round(HALO_ALPHA[ring] * light * 255), haloColor);
            vertex(pose, buffer, centre, right, up, 0, size, color);
            vertex(pose, buffer, centre, right, up, -size, 0, color);
            vertex(pose, buffer, centre, right, up, 0, -size, color);
            vertex(pose, buffer, centre, right, up, size, 0, color);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f centre, Vector3f right, Vector3f up, float x, float y, int color)
    {
        buffer.addVertex(pose, centre.x + right.x * x + up.x * y, centre.y + right.y * x + up.y * y, centre.z + right.z * x + up.z * y).setColor(color);
    }

    /** A flat quad along the line, turned about its own length to face the eye. */
    private static void segment(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f a, int colorA, Vector3f b, int colorB, float halfWidth)
    {
        var along = new Vector3f(b).sub(a);
        var middle = new Vector3f(a).add(b).mul(0.5F);
        var toEye = new Vector3f(eye).sub(middle);
        float half = halfWidth + toEye.length() * HALF_WIDTH_PER_BLOCK;
        var side = along.cross(toEye, new Vector3f());
        if (side.lengthSquared() < 1.0E-10F)
            return;
        side.normalize(half);
        buffer.addVertex(pose, a.x - side.x, a.y - side.y, a.z - side.z).setColor(colorA);
        buffer.addVertex(pose, a.x + side.x, a.y + side.y, a.z + side.z).setColor(colorA);
        buffer.addVertex(pose, b.x + side.x, b.y + side.y, b.z + side.z).setColor(colorB);
        buffer.addVertex(pose, b.x - side.x, b.y - side.y, b.z - side.z).setColor(colorB);
    }

    @Override
    protected boolean shouldShowName(ColonyBell bell, double distanceSqr)
    {
        return bell.hasCustomName() && super.shouldShowName(bell, distanceSqr);
    }

    @Override
    public Identifier getTextureLocation(ColonyBellRenderState state)
    {
        return TEXTURE;
    }
}
