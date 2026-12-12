package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.HeraldModel;
import net.voxelindustry.voidheart.client.render.state.HeraldRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.Herald;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A herald in its own colours, its horn slung or raised. */
public class HeraldRender extends MobRenderer<Herald, HeraldRenderState, HeraldModel>
{
    private static final float      SHADOW   = 0.4F;
    private static final float      STANDING = 0.08F;
    private static final Identifier TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/herald.png");

    public HeraldRender(EntityRendererProvider.Context context)
    {
        super(context, new HeraldModel(context.bakeLayer(HeraldModel.LAYER)), SHADOW);
    }

    @Override
    public HeraldRenderState createRenderState()
    {
        return new HeraldRenderState();
    }

    @Override
    public void extractRenderState(Herald herald, HeraldRenderState state, float partialTicks)
    {
        super.extractRenderState(herald, state, partialTicks);
        state.calling = herald.isCalling();
        state.atAttention = !state.calling && state.walkAnimationSpeed < STANDING;
    }

    @Override
    public Identifier getTextureLocation(HeraldRenderState state)
    {
        return TEXTURE;
    }
}
