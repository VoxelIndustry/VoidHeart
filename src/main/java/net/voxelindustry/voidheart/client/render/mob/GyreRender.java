package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.GyreModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.GyreRenderState;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Gyre;
import net.voxelindustry.voidheart.common.content.trawler.visitation.GyreBrood;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Pale gold rings with eyes about a great eye, the eyes and the gilt's glints lit by the glow layer. While it blesses, a gold thread runs from the great
 * eye to the blessed's middle, unspooling from the Gyre over its first ticks, a bright core in a faint wider halo, with light running along it toward the
 * blessed.
 * <p>
 * The thread is drawn with {@link VoidHeartRenderTypes#GLOW}: added to what is behind it and never writing depth, so its core and halo overlap in any
 * order without flicker, and it reads as light in the dark naves it comes to. Nothing else lies on it. One thread of {@value #SEGMENTS} quads in two
 * strips, built each frame while it is out.
 */
public class GyreRender extends MobRenderer<Gyre, GyreRenderState, GyreModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/gyre.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/gyre_glow.png");
    private static final float SHADOW = 0.5F;

    /** The great eye's middle over its feet, in blocks, and the model's bob, as {@link GyreModel} sets them. */
    private static final float EYE_UP = 0.8F;
    private static final float BOB_RATE = 0.08F;
    private static final float BOB = 0.8F / 16;
    /** How far before the great eye the thread leaves it, toward its end. */
    private static final float START_FORWARD = 0.22F;

    private static final int SEGMENTS = 16;
    private static final float UNSPOOL_TICKS = 8;
    private static final int CORE = 0xFFF0B8;
    private static final int HALO = 0xE8A840;
    private static final float CORE_ALPHA = 0.9F;
    private static final float HALO_ALPHA = 0.22F;
    private static final float CORE_HALF_WIDTH = 1 / 48F;
    private static final float HALO_HALF_WIDTH = 1 / 12F;
    /** Widened with distance so a far thread stays about a pixel wide rather than breaking up. */
    private static final float HALF_WIDTH_PER_BLOCK = 0.0008F;
    /** Light running along it, from the Gyre to the blessed: how far apart its pulses are, how fast they run and how deep they dim between. */
    private static final float PULSE_SPACING = 1.1F;
    private static final float PULSE_RATE = 0.55F;
    private static final float PULSE_DEPTH = 0.35F;
    private static final float WAVER = 0.035F;
    private static final float WAVER_RATE = 0.2F;
    /** The thread's last stretch, at its unspooling tip, burns brighter. */
    private static final float TIP_LENGTH = 0.12F;
    private static final float TIP_BOOST = 1.6F;
    private static final GlowThread.Look THREAD = new GlowThread.Look(SEGMENTS, WAVER, WAVER_RATE, PULSE_SPACING, PULSE_RATE, PULSE_DEPTH, TIP_LENGTH, TIP_BOOST,
            HALF_WIDTH_PER_BLOCK);

    public GyreRender(EntityRendererProvider.Context context)
    {
        super(context, new GyreModel(context.bakeLayer(GyreModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public GyreRenderState createRenderState()
    {
        return new GyreRenderState();
    }

    @Override
    public void extractRenderState(Gyre gyre, GyreRenderState state, float partialTicks)
    {
        super.extractRenderState(gyre, state, partialTicks);
        state.threadAge = gyre.threadAge < 0 ? -1 : gyre.threadAge + partialTicks;
        state.flareAge = gyre.flareAge < 0 ? -1 : gyre.flareAge + partialTicks;
        state.budAge = gyre.budAge < 0 ? -1 : gyre.budAge + partialTicks;
        state.seed = gyre.getId();

        state.threadEnd = null;
        int id = gyre.threadId();
        if (id < 0 || state.threadAge < 0)
            return;
        var blessed = gyre.level().getEntity(id);
        if (blessed == null || !blessed.isAlive())
            return;
        var feet = gyre.getPosition(partialTicks);
        var at = blessed.getPosition(partialTicks);
        var end = new Vector3f((float) (at.x - feet.x), (float) (at.y - feet.y + blessed.getBbHeight() / 2), (float) (at.z - feet.z));
        float age = state.ageInTicks + state.seed * 13;
        state.threadStart.set(0, EYE_UP - Mth.sin(age * BOB_RATE) * BOB, 0);
        var toward = new Vector3f(end).sub(state.threadStart);
        if (toward.lengthSquared() > 1.0E-4F)
            state.threadStart.add(toward.normalize(START_FORWARD));
        state.threadEnd = end;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Gyre gyre, float partialTicks)
    {
        // Its thread reaches out to the follower it blesses
        var box = super.getBoundingBoxForCulling(gyre, partialTicks);
        return gyre.threadId() >= 0 ? box.inflate(GyreBrood.SNAP_REACH) : box;
    }

    @Override
    public void submit(GyreRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.threadEnd == null || state.isInvisible)
            return;
        var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
        float spool = Mth.clamp(state.threadAge / UNSPOOL_TICKS, 0, 1);
        spool = spool * spool * (3 - 2 * spool);
        var start = new Vector3f(state.threadStart);
        var end = new Vector3f(state.threadStart).lerp(state.threadEnd, spool);
        float age = state.ageInTicks;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            GlowThread.strip(pose, buffer, eye, start, end, age, THREAD, HALO, HALO_ALPHA, HALO_HALF_WIDTH);
            GlowThread.strip(pose, buffer, eye, start, end, age, THREAD, CORE, CORE_ALPHA, CORE_HALF_WIDTH);
        });
    }

    @Override
    public Identifier getTextureLocation(GyreRenderState state)
    {
        return TEXTURE;
    }
}
