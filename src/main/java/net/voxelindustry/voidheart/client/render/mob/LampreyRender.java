package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.LampreyModel;
import net.voxelindustry.voidheart.client.render.state.LampreyRenderState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.Lamprey;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Slick grey-red flesh, darker along its back, its round mouth ringed in pale teeth round a dark throat, the sac along its belly pale and veined.
 */
public class LampreyRender extends MobRenderer<Lamprey, LampreyRenderState, LampreyModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/lamprey.png");
    private static final float SHADOW = 0.35F;

    public LampreyRender(EntityRendererProvider.Context context)
    {
        super(context, new LampreyModel(context.bakeLayer(LampreyModel.LAYER)), SHADOW);
    }

    @Override
    public LampreyRenderState createRenderState()
    {
        return new LampreyRenderState();
    }

    @Override
    public void extractRenderState(Lamprey lamprey, LampreyRenderState state, float partialTicks)
    {
        super.extractRenderState(lamprey, state, partialTicks);
        state.fullness = lamprey.fullness();
        int burst = lamprey.burstAge();
        state.burst = burst < 0 ? 0 : Math.min(1, (burst + partialTicks) / InvasionBalance.GORGER_BURST_TICKS);
        state.chewing = lamprey.isChewing();
        state.latched = lamprey.isLatched();
    }

    @Override
    public Identifier getTextureLocation(LampreyRenderState state)
    {
        return TEXTURE;
    }
}
