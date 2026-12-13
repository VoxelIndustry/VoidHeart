package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.JormungandrHeartModel;
import net.voxelindustry.voidheart.common.invasion.worm.JormungandrHeart;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A worm's heart: dark red muscle streaked with fat, beating on its island, faster as it weakens.
 */
public class JormungandrHeartRender extends MobRenderer<JormungandrHeart, JormungandrHeartRender.State, JormungandrHeartModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/jormungandr_heart.png");
    private static final float SHADOW = 1.4F;
    // Beats a tick, at full health and near death
    private static final float BEAT_HEALTHY = 1 / 24F;
    private static final float BEAT_FAILING = 1 / 11F;

    public static class State extends LivingEntityRenderState
    {
        public float beatRate = BEAT_HEALTHY;
    }

    public JormungandrHeartRender(EntityRendererProvider.Context context)
    {
        super(context, new JormungandrHeartModel(context.bakeLayer(JormungandrHeartModel.LAYER)), SHADOW);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(JormungandrHeart heart, State state, float partialTicks)
    {
        super.extractRenderState(heart, state, partialTicks);
        float health = heart.getMaxHealth() > 0 ? heart.getHealth() / heart.getMaxHealth() : 1;
        state.beatRate = BEAT_FAILING + (BEAT_HEALTHY - BEAT_FAILING) * health;
    }

    @Override
    protected void scale(State state, PoseStack poseStack)
    {
        poseStack.scale(JormungandrHeartModel.SCALE, JormungandrHeartModel.SCALE, JormungandrHeartModel.SCALE);
    }

    @Override
    public Identifier getTextureLocation(State state)
    {
        return TEXTURE;
    }
}
