package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.SkateModel;
import net.voxelindustry.voidheart.client.render.state.SkateRenderState;
import net.voxelindustry.voidheart.common.invasion.Skate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Mottled dark flesh on its back fading to a pale belly, its mouth a ring of teeth underneath, its barb bone-pale.
 */
public class SkateRender extends MobRenderer<Skate, SkateRenderState, SkateModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/skate.png");
    private static final float SHADOW = 0.6F;

    public SkateRender(EntityRendererProvider.Context context)
    {
        super(context, new SkateModel(context.bakeLayer(SkateModel.LAYER)), SHADOW);
    }

    @Override
    public SkateRenderState createRenderState()
    {
        return new SkateRenderState();
    }

    @Override
    public void extractRenderState(Skate skate, SkateRenderState state, float partialTicks)
    {
        super.extractRenderState(skate, state, partialTicks);
        state.leaping = skate.isLeaping();
        state.attackTime = skate.getSwingAnimation(partialTicks);
    }

    @Override
    public Identifier getTextureLocation(SkateRenderState state)
    {
        return TEXTURE;
    }
}
