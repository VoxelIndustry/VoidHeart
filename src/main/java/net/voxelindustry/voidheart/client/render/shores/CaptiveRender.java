package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.CaptiveModel;
import net.voxelindustry.voidheart.client.render.state.CaptiveRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.Captive;

/**
 * A captive in its origin's texture, the Taken's, which holds its bare head and its cord too.
 */
public class CaptiveRender extends MobRenderer<Captive, CaptiveRenderState, CaptiveModel>
{
    private static final float SHADOW = 0.4F;

    public CaptiveRender(EntityRendererProvider.Context context)
    {
        super(context, new CaptiveModel(context.bakeLayer(CaptiveModel.LAYER)), SHADOW);
    }

    @Override
    public CaptiveRenderState createRenderState()
    {
        return new CaptiveRenderState();
    }

    @Override
    public void extractRenderState(Captive captive, CaptiveRenderState state, float partialTicks)
    {
        super.extractRenderState(captive, state, partialTicks);
        state.origin = captive.origin();
    }

    @Override
    public Identifier getTextureLocation(CaptiveRenderState state)
    {
        return TakenRender.texture(state.origin);
    }
}
