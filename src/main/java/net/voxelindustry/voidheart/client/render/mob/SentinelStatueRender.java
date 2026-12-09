package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.SentinelStatueModel;
import net.voxelindustry.voidheart.common.content.palace.SentinelStatue;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class SentinelStatueRender extends MobRenderer<SentinelStatue, LivingEntityRenderState, SentinelStatueModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/sentinel_statue.png");

    public SentinelStatueRender(EntityRendererProvider.Context context)
    {
        super(context, new SentinelStatueModel(context.bakeLayer(SentinelStatueModel.LAYER)), 0.45F);
    }

    @Override
    public LivingEntityRenderState createRenderState()
    {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state)
    {
        return TEXTURE;
    }
}
