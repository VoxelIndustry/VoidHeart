package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.RuneBannerModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.common.content.shores.army.RuneBanner;

/** A planted rune banner, on its bearer's texture, its rune lit; broken, it topples as any creature falls. */
public class RuneBannerRender extends MobRenderer<RuneBanner, LivingEntityRenderState, RuneBannerModel>
{
    private static final float SHADOW = 0.2F;

    public RuneBannerRender(EntityRendererProvider.Context context)
    {
        super(context, new RuneBannerModel(context.bakeLayer(RuneBannerModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, StandardRender.GLOW));
    }

    @Override
    public LivingEntityRenderState createRenderState()
    {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state)
    {
        return StandardRender.TEXTURE;
    }
}
