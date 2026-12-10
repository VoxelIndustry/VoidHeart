package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.NoviceModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.client.render.state.NoviceRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.Novice;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A Novice, its chest runes lit, and its hood lit green inside while it mends or casts. */
public class NoviceRender extends MobRenderer<Novice, NoviceRenderState, NoviceModel>
{
    private static final float      SHADOW  = 0.3F;
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/novice.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/novice_glow.png");
    private static final Identifier ACTING  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/novice_acting.png");

    public NoviceRender(EntityRendererProvider.Context context)
    {
        super(context, new NoviceModel(context.bakeLayer(NoviceModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
        addLayer(new VoidGlowLayer<>(this, ACTING)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, NoviceRenderState state, float yRot, float xRot)
            {
                if (state.act != Novice.IDLE)
                    super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
            }
        });
    }

    @Override
    public NoviceRenderState createRenderState()
    {
        return new NoviceRenderState();
    }

    @Override
    public void extractRenderState(Novice novice, NoviceRenderState state, float partialTicks)
    {
        super.extractRenderState(novice, state, partialTicks);
        state.act = novice.act();
    }

    @Override
    public Identifier getTextureLocation(NoviceRenderState state)
    {
        return TEXTURE;
    }
}
