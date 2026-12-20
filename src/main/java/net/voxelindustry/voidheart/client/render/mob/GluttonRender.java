package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.GluttonModel;
import net.voxelindustry.voidheart.client.render.state.GluttonRenderState;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Glutton;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Wine-dark flesh, the research map's, its gullet near black behind wet lips and bone teeth, its small eyes lit a sickly yellow. How far it has swollen
 * on the anchor's ribs comes from its scale, which the game draws already.
 */
public class GluttonRender extends MobRenderer<Glutton, GluttonRenderState, GluttonModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/glutton.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/glutton_glow.png");
    private static final float SHADOW = 1.0F;

    public GluttonRender(EntityRendererProvider.Context context)
    {
        super(context, new GluttonModel(context.bakeLayer(GluttonModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public GluttonRenderState createRenderState()
    {
        return new GluttonRenderState();
    }

    @Override
    public void extractRenderState(Glutton glutton, GluttonRenderState state, float partialTicks)
    {
        super.extractRenderState(glutton, state, partialTicks);
        state.bite = glutton.biteAge < 0 ? -1 : glutton.biteAge + partialTicks;
        state.chew = glutton.chewAge < 0 ? -1 : glutton.chewAge + partialTicks;
        state.gorged = glutton.gorged();
        state.seed = glutton.getId();
    }

    @Override
    public Identifier getTextureLocation(GluttonRenderState state)
    {
        return TEXTURE;
    }
}
