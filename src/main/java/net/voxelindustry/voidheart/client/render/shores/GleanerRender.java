package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.GleanerModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.client.render.state.GleanerRenderState;
import net.voxelindustry.voidheart.common.content.shores.natives.Gleaner;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A Gleaner, two dim points lit behind its mask. */
public class GleanerRender extends MobRenderer<Gleaner, GleanerRenderState, GleanerModel>
{
    private static final float      SHADOW  = 0.45F;
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/gleaner.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/gleaner_glow.png");

    public GleanerRender(EntityRendererProvider.Context context)
    {
        super(context, new GleanerModel(context.bakeLayer(GleanerModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public GleanerRenderState createRenderState()
    {
        return new GleanerRenderState();
    }

    @Override
    public void extractRenderState(Gleaner gleaner, GleanerRenderState state, float partialTicks)
    {
        super.extractRenderState(gleaner, state, partialTicks);
        state.rummaging = gleaner.isRummaging();
        state.attack = gleaner.getSwingAnimation(partialTicks);
    }

    @Override
    public Identifier getTextureLocation(GleanerRenderState state)
    {
        return TEXTURE;
    }
}
