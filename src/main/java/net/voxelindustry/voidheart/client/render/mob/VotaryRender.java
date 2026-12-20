package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.VotaryModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.VotaryRenderState;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Votary;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VotaryUnwinding;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A hooded figure in near-black violet cloth, its halo, the glyphs at its hem, the trim of its hood and sleeves and one glint deep in its hood lit by the
 * glow layer. While it unwinds, a violet thread runs from each sleeve's mouth to the middle of what it unwinds, reaching out over its first ticks, a pale
 * core in a faint wider halo, with light running back along it into the sleeves.
 * <p>
 * The threads are drawn with {@link VoidHeartRenderTypes#GLOW} through {@link GlowThread}: added to what is behind them and never writing depth, so cores,
 * halos and both threads overlap in any order without flicker. Nothing else lies on them. Two threads of {@value #SEGMENTS} quads in two strips each,
 * built each frame while they are out. Where the sleeves' mouths are comes from posing the model in {@link #extractRenderState}.
 */
public class VotaryRender extends MobRenderer<Votary, VotaryRenderState, VotaryModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/votary.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/votary_glow.png");
    private static final float SHADOW = 0.5F;
    /** A living thing's renderer stands its model this far down from its pivot, so its feet meet the ground. */
    private static final float MODEL_DROP = 1.501F;

    private static final int SEGMENTS = 16;
    private static final float UNSPOOL_TICKS = 8;
    private static final int CORE = 0xE8DCFF;
    private static final int HALO = 0x9A5CFF;
    private static final float CORE_ALPHA = 0.85F;
    private static final float HALO_ALPHA = 0.28F;
    private static final float CORE_HALF_WIDTH = 1 / 48F;
    private static final float HALO_HALF_WIDTH = 1 / 12F;
    /** Light runs back along them from what they unwind into the sleeves, so the pulse rate is below 0. */
    private static final GlowThread.Look THREAD = new GlowThread.Look(SEGMENTS, 0.04F, 0.17F, 0.9F, -0.5F, 0.45F, 0.12F, 1.6F, 0.0008F);

    public VotaryRender(EntityRendererProvider.Context context)
    {
        super(context, new VotaryModel(context.bakeLayer(VotaryModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public VotaryRenderState createRenderState()
    {
        return new VotaryRenderState();
    }

    @Override
    public void extractRenderState(Votary votary, VotaryRenderState state, float partialTicks)
    {
        super.extractRenderState(votary, state, partialTicks);
        state.unwindAge = votary.unwindAge < 0 ? -1 : votary.unwindAge + partialTicks;
        state.castAge = votary.castAge < 0 ? -1 : votary.castAge + partialTicks;
        state.veilAge = votary.veilAge < 0 ? -1 : votary.veilAge + partialTicks;
        state.seed = votary.getId();

        state.threadEnd = null;
        int id = votary.unwindingId();
        if (id < 0 || state.unwindAge < 0)
            return;
        var anchor = votary.level().getEntity(id);
        if (anchor == null || !anchor.isAlive())
            return;
        var feet = votary.getPosition(partialTicks);
        var at = anchor.getPosition(partialTicks);
        state.threadEnd = new Vector3f((float) (at.x - feet.x), (float) (at.y - feet.y + anchor.getBbHeight() / 2), (float) (at.z - feet.z));

        getModel().sleeveMouths(state, state.rightMouth, state.leftMouth);
        toFeet(state, state.rightMouth);
        toFeet(state, state.leftMouth);
    }

    /** From the model's own frame to blocks from its feet, as LivingEntityRenderer stands the model: turned to its body, upside down, dropped. */
    private static void toFeet(VotaryRenderState state, Vector3f at)
    {
        at.set(-at.x, MODEL_DROP - at.y, at.z).mul(state.scale).rotateY((180 - state.bodyRot) * Mth.DEG_TO_RAD);
    }

    @Override
    protected AABB getBoundingBoxForCulling(Votary votary, float partialTicks)
    {
        // Its threads reach out to what it unwinds
        var box = super.getBoundingBoxForCulling(votary, partialTicks);
        return votary.unwindingId() >= 0 ? box.inflate(VotaryUnwinding.REACH) : box;
    }

    @Override
    public void submit(VotaryRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.threadEnd == null || state.isInvisible)
            return;
        var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
        float spool = Mth.clamp(state.unwindAge / UNSPOOL_TICKS, 0, 1);
        spool = spool * spool * (3 - 2 * spool);
        var right = new Vector3f(state.rightMouth);
        var left = new Vector3f(state.leftMouth);
        var rightEnd = new Vector3f(right).lerp(state.threadEnd, spool);
        var leftEnd = new Vector3f(left).lerp(state.threadEnd, spool);
        float age = state.ageInTicks;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            GlowThread.strip(pose, buffer, eye, right, rightEnd, age, THREAD, HALO, HALO_ALPHA, HALO_HALF_WIDTH);
            GlowThread.strip(pose, buffer, eye, left, leftEnd, age + 11, THREAD, HALO, HALO_ALPHA, HALO_HALF_WIDTH);
            GlowThread.strip(pose, buffer, eye, right, rightEnd, age, THREAD, CORE, CORE_ALPHA, CORE_HALF_WIDTH);
            GlowThread.strip(pose, buffer, eye, left, leftEnd, age + 11, THREAD, CORE, CORE_ALPHA, CORE_HALF_WIDTH);
        });
    }

    @Override
    public Identifier getTextureLocation(VotaryRenderState state)
    {
        return TEXTURE;
    }
}
