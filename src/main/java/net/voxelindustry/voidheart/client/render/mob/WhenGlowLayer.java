package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

import java.util.function.Predicate;

/**
 * A glow layer drawn only while its condition holds, such as a warden's tell.
 */
public class WhenGlowLayer<S extends LivingEntityRenderState, M extends EntityModel<S>> extends VoidGlowLayer<S, M>
{
    private final Predicate<S> when;

    public WhenGlowLayer(RenderLayerParent<S, M> renderer, Identifier texture, Predicate<S> when)
    {
        super(renderer, texture);
        this.when = when;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, S state, float yRot, float xRot)
    {
        if (when.test(state))
            super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
    }
}
