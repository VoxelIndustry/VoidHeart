package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.GorgerModel;
import net.voxelindustry.voidheart.client.render.state.GorgerRenderState;
import net.voxelindustry.voidheart.common.invasion.Gorger;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Raw muscle with a pale, veined sac of skin on its back. It grows with what it eats through its scale, the sac growing faster than the rest.
 */
public class GorgerRender extends MobRenderer<Gorger, GorgerRenderState, GorgerModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/gorger.png");
    private static final float SHADOW = 0.45F;

    public GorgerRender(EntityRendererProvider.Context context)
    {
        super(context, new GorgerModel(context.bakeLayer(GorgerModel.LAYER)), SHADOW);
    }

    @Override
    public GorgerRenderState createRenderState()
    {
        return new GorgerRenderState();
    }

    @Override
    public void extractRenderState(Gorger gorger, GorgerRenderState state, float partialTicks)
    {
        super.extractRenderState(gorger, state, partialTicks);
        state.fullness = gorger.fullness();
        int burst = gorger.burstAge();
        state.burst = burst < 0 ? 0 : Math.min(1, (burst + partialTicks) / InvasionBalance.GORGER_BURST_TICKS);
        state.chewing = gorger.isChewing();
        state.attackTime = gorger.getSwingAnimation(partialTicks);
    }

    @Override
    public Identifier getTextureLocation(GorgerRenderState state)
    {
        return TEXTURE;
    }
}
