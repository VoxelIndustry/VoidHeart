package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.KernacianScorpionModel;
import net.voxelindustry.voidheart.client.render.VoidFireBeamRender;
import net.voxelindustry.voidheart.client.render.state.KernacianScorpionRenderState;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionFold;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionGait;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionPincers;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionTail;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Kernacian Scorpion as its frame lies and its feet stand. Its core and the tip of its sting glow by its charge, the only gauge it has.
 */
public class KernacianScorpionRender extends LivingEntityRenderer<KernacianScorpion, KernacianScorpionRenderState, KernacianScorpionModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_scorpion.png");
    private static final RenderType GLOW    = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_scorpion_glow.png"));

    private static final float  SHADOW = 2;
    /** Far enough past its box to hold its claws and its tail, on a wall too. */
    private static final double REACH  = 5;
    /** Where its feet are drawn up to as it folds, from the middle of them standing. */
    private static final float  TUCKED_ASIDE = 1, TUCKED_UP = 0.65F;
    /** How bright it glows when all but empty, and how much a full core swells and fades. */
    private static final float  EMBER = 0.25F, PULSE = 0.12F, PULSE_RATE = 0.08F;

    public KernacianScorpionRender(EntityRendererProvider.Context context)
    {
        super(context, new KernacianScorpionModel(context.bakeLayer(KernacianScorpionModel.LAYER)), SHADOW);
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, KernacianScorpionRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible || state.charged <= 0)
                    return;
                float alpha = Mth.lerp(state.charged, EMBER, 1 - PULSE + Mth.sin(state.ageInTicks * PULSE_RATE) * PULSE);
                collector.order(1).submitModel(getParentModel(), state, poseStack, GLOW, light, OverlayTexture.NO_OVERLAY, ARGB.white(alpha), null, state.outlineColor);
            }
        });
    }

    @Override
    public KernacianScorpionRenderState createRenderState()
    {
        return new KernacianScorpionRenderState();
    }

    @Override
    public void extractRenderState(KernacianScorpion scorpion, KernacianScorpionRenderState state, float partialTicks)
    {
        super.extractRenderState(scorpion, state, partialTicks);
        state.turn.set(scorpion.frame().turn(partialTicks));
        state.offset = scorpion.frame().offset(partialTicks);
        state.charged = scorpion.charged();
        state.tailSway = scorpion.tailSway(partialTicks);
        state.tail = scorpion.tailPose(partialTicks);
        state.raised = scorpion.raised(partialTicks);
        state.lift = scorpion.lift(partialTicks);
        for (int side = 0; side < 2; side++)
        {
            float struck = scorpion.strike(side, partialTicks);
            state.thrust[side] = ScorpionPincers.thrust(struck);
            state.gape[side] = ScorpionPincers.gape(struck);
        }
        boolean pours = scorpion.tail() == KernacianScorpion.Tail.POUR;
        state.beamFrom = pours ? scorpion.frame().place(ScorpionTail.tip(state.tail), partialTicks) : null;
        state.beamTo = pours ? scorpion.tailAt(partialTicks).subtract(scorpion.getPosition(partialTicks)) : null;
        state.beamTicks = scorpion.tailTicks() + partialTicks;
        float fold = scorpion.fold(partialTicks);
        state.tuck = ScorpionFold.tuck(fold);
        state.size = ScorpionFold.size(fold);
        state.seatsOut = scorpion.frame().seatsOut(partialTicks);
        var minecraft = Minecraft.getInstance();
        state.seenThrough = scorpion.wall() != null && minecraft.options.getCameraType().isFirstPerson() && scorpion.getFirstPassenger() == minecraft.getCameraEntity();

        // The seats stay upright and face as nearly ahead as they can, so only what tilts the back is undone
        var up = new Vector3f(0, 1, 0).rotate(new Quaternionf(state.turn).conjugate());
        // In the model's own ways, which has x and y turned over from the body's
        state.level.rotationTo(new Vector3f(0, -1, 0), new Vector3f(up.x, -up.y, -up.z));

        var middle = scorpion.getPosition(partialTicks).add(state.offset);
        var back = new Quaternionf(state.turn).conjugate();
        for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
        {
            Vec3 foot = scorpion.gait().foot(leg, partialTicks).subtract(middle);
            var own = foot.toVector3f().rotate(back);
            state.along[leg] = Mth.lerp(state.tuck, own.z, (float) ScorpionBalance.HIP_ALONG[ScorpionGait.row(leg)]);
            state.aside[leg] = Mth.lerp(state.tuck, -own.x, ScorpionGait.side(leg) * TUCKED_ASIDE);
            state.up[leg] = Mth.lerp(state.tuck, own.y, TUCKED_UP);
        }
    }

    @Override
    public void submit(KernacianScorpionRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.beamFrom == null || state.beamTo == null)
            return;
        poseStack.pushPose();
        poseStack.translate(state.beamFrom.x, state.beamFrom.y, state.beamFrom.z);
        VoidFireBeamRender.submit(poseStack, collector, state.beamTo.subtract(state.beamFrom), state.beamTicks);
        poseStack.popPose();
    }

    @Override
    protected void setupRotations(KernacianScorpionRenderState state, PoseStack poseStack, float bodyRot, float scale)
    {
        poseStack.scale(state.size, state.size, state.size);
        poseStack.translate(state.offset.x, state.offset.y, state.offset.z);
        poseStack.rotate(state.turn);
        poseStack.rotateDegrees(Axis.YP, 180);
    }

    @Override
    protected float getShadowRadius(KernacianScorpionRenderState state)
    {
        return super.getShadowRadius(state) * state.size;
    }

    @Override
    protected AABB getBoundingBoxForCulling(KernacianScorpion scorpion, float partialTicks)
    {
        return super.getBoundingBoxForCulling(scorpion, partialTicks).inflate(switch (scorpion.tail())
        {
            case POUR -> ScorpionBalance.LANCE_RANGE + REACH;
            case STRIKE -> ScorpionBalance.STING_REACH;
            default -> REACH;
        });
    }

    @Override
    public Identifier getTextureLocation(KernacianScorpionRenderState state)
    {
        return TEXTURE;
    }
}
