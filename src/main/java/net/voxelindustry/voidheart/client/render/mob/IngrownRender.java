package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.IngrownModel;
import net.voxelindustry.voidheart.client.render.state.IngrownRenderState;
import net.voxelindustry.voidheart.common.content.mob.Ingrown;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class IngrownRender extends MobRenderer<Ingrown, IngrownRenderState, IngrownModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/ingrown.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/ingrown_glow.png");
    private static final float SHADOW = 1.1F;

    public IngrownRender(EntityRendererProvider.Context context)
    {
        super(context, new IngrownModel(context.bakeLayer(IngrownModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public IngrownRenderState createRenderState()
    {
        return new IngrownRenderState();
    }

    @Override
    public Identifier getTextureLocation(IngrownRenderState state)
    {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(Ingrown ingrown, IngrownRenderState state, float partialTicks)
    {
        super.extractRenderState(ingrown, state, partialTicks);
        int slam = ingrown.slamTicks();
        state.slam = slam > 0 ? slam + partialTicks : 0;
        state.attackTime = ingrown.getSwingAnimation(partialTicks);
    }
}
