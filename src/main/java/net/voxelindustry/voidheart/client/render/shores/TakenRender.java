package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.TakenModel;
import net.voxelindustry.voidheart.client.render.state.TakenRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One model for every Taken, its origin's texture over it and its weapon picked in the model.
 */
public class TakenRender extends MobRenderer<Taken, TakenRenderState, TakenModel>
{
    private static final float SHADOW = 0.4F;
    // How slow a walk still counts as standing, so one shuffling into place keeps its weapon up
    private static final float STANDING = 0.08F;

    private static final Identifier[] TEXTURES = new Identifier[TakenOrigin.values().length];

    static
    {
        for (var origin : TakenOrigin.values())
            TEXTURES[origin.ordinal()] = Identifier.fromNamespaceAndPath(MODID, "textures/entity/taken/" + origin.id() + ".png");
    }

    private final TakenModel[] models = new TakenModel[TakenOrigin.Weapon.values().length];

    public TakenRender(EntityRendererProvider.Context context)
    {
        super(context, new TakenModel(context.bakeLayer(TakenModel.LAYERS[0]), TakenOrigin.Weapon.values()[0]), SHADOW);
        for (var weapon : TakenOrigin.Weapon.values())
            models[weapon.ordinal()] = new TakenModel(context.bakeLayer(TakenModel.LAYERS[weapon.ordinal()]), weapon);
    }

    /** Each weapon is a model of its own, taken up for the Taken carrying it. */
    @Override
    public void submit(TakenRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        model = models[state.weapon.ordinal()];
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public TakenRenderState createRenderState()
    {
        return new TakenRenderState();
    }

    @Override
    public void extractRenderState(Taken taken, TakenRenderState state, float partialTicks)
    {
        super.extractRenderState(taken, state, partialTicks);
        state.origin = taken.origin();
        state.weapon = taken.weapon();
        state.aggressive = taken.isAggressive();
        state.attack = taken.getSwingAnimation(partialTicks);
        state.atAttention = !state.aggressive && state.walkAnimationSpeed < STANDING;
        state.bearing = taken.bearing();
        state.burden = taken.burden();
        state.sunk = taken.sunk(partialTicks) * taken.getBbHeight();
    }

    /** Rising out of black blood or sinking back into it, it stands that far under the floor. */
    @Override
    protected void setupRotations(TakenRenderState state, PoseStack poseStack, float bodyRot, float scale)
    {
        poseStack.translate(0, -state.sunk, 0);
        super.setupRotations(state, poseStack, bodyRot, scale);
    }

    @Override
    public Identifier getTextureLocation(TakenRenderState state)
    {
        return texture(state.origin);
    }

    /** An origin's texture, which its captives wear too. */
    static Identifier texture(TakenOrigin origin)
    {
        return TEXTURES[origin.ordinal()];
    }
}
