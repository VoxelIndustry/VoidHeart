package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.UnraisedHuskModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.client.render.state.UnraisedHuskRenderState;
import net.voxelindustry.voidheart.common.content.shores.tomb.UnraisedHusk;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws one of the Unraised in its gear, its staff in its hand and two dim points of light in the hollow of its hood, rising out of its sarcophagus
 * from where it lay.
 */
public class UnraisedHuskRender extends HumanoidMobRenderer<UnraisedHusk, UnraisedHuskRenderState, UnraisedHuskModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/unraised_husk.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/unraised_husk_glow.png");

    /** How far under its sarcophagus's rim it starts, in blocks, so it climbs up out of the box. */
    private static final float SUNK = 1.7F;

    public UnraisedHuskRender(EntityRendererProvider.Context context)
    {
        super(context, new UnraisedHuskModel(context.bakeLayer(UnraisedHuskModel.LAYER)), 0.5F);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public UnraisedHuskRenderState createRenderState()
    {
        return new UnraisedHuskRenderState();
    }

    @Override
    public void extractRenderState(UnraisedHusk husk, UnraisedHuskRenderState state, float partialTicks)
    {
        super.extractRenderState(husk, state, partialTicks);
        state.rising = husk.rising(partialTicks);
        state.act = husk.act();
        state.shielded = husk.shielded();
    }

    @Override
    protected void setupRotations(UnraisedHuskRenderState state, PoseStack poseStack, float bodyRot, float entityScale)
    {
        super.setupRotations(state, poseStack, bodyRot, entityScale);
        if (state.rising > 0)
        {
            // Eased, so it heaves itself up quickly and straightens slowly at the top
            float left = state.rising * state.rising;
            poseStack.translate(0, -SUNK * left, 0);
        }
    }

    @Override
    public Identifier getTextureLocation(UnraisedHuskRenderState state)
    {
        return TEXTURE;
    }
}
