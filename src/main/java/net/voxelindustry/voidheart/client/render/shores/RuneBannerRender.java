package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.RuneBannerModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.client.render.state.RuneBannerRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.RuneBanner;

/** A planted rune banner, on its bearer's texture, its rune lit, or gone to ash while a Covenant Banner snuffs it; broken, it topples as any creature falls. */
public class RuneBannerRender extends MobRenderer<RuneBanner, RuneBannerRenderState, RuneBannerModel>
{
    private static final float SHADOW = 0.2F;

    public RuneBannerRender(EntityRendererProvider.Context context)
    {
        super(context, new RuneBannerModel(context.bakeLayer(RuneBannerModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, StandardRender.GLOW, state -> !state.snuffed));
    }

    @Override
    public RuneBannerRenderState createRenderState()
    {
        return new RuneBannerRenderState();
    }

    @Override
    public void extractRenderState(RuneBanner banner, RuneBannerRenderState state, float partialTicks)
    {
        super.extractRenderState(banner, state, partialTicks);
        state.snuffed = banner.snuffed();
    }

    @Override
    public Identifier getTextureLocation(RuneBannerRenderState state)
    {
        return state.snuffed ? StandardRender.SNUFFED : StandardRender.TEXTURE;
    }
}
