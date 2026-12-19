package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.RuneBannerModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.client.render.state.RuneBannerRenderState;
import net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanner;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A player's Covenant Banner: the army's planted banner in their own cloth, its violet rune lit. */
public class CovenantBannerRender extends MobRenderer<CovenantBanner, RuneBannerRenderState, RuneBannerModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/covenant_banner.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/covenant_banner_glow.png");
    private static final float      SHADOW  = 0.2F;

    public CovenantBannerRender(EntityRendererProvider.Context context)
    {
        super(context, new RuneBannerModel(context.bakeLayer(RuneBannerModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public RuneBannerRenderState createRenderState()
    {
        return new RuneBannerRenderState();
    }

    @Override
    public Identifier getTextureLocation(RuneBannerRenderState state)
    {
        return TEXTURE;
    }
}
