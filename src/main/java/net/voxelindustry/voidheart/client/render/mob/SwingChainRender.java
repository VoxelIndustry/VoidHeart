package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.SwingChain;
import org.jspecify.annotations.Nullable;

/**
 * Pendulum's Swing's chain: the Pendulum's own chain from where it binds down to its holder's hand, lit by the world where it binds.
 */
public class SwingChainRender extends EntityRenderer<SwingChain, SwingChainRender.State>
{
    public static class State extends EntityRenderState
    {
        public @Nullable Vec3 hand;
    }

    public SwingChainRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public boolean shouldRender(SwingChain chain, Frustum frustum, double x, double y, double z, float partialTicks)
    {
        var holder = chain.level().getEntity(chain.holderId());
        var box = new AABB(chain.position(), chain.position()).inflate(0.5);
        return frustum.isVisible(holder == null ? box : box.minmax(holder.getBoundingBox()));
    }

    @Override
    public void extractRenderState(SwingChain chain, State state, float partialTicks)
    {
        super.extractRenderState(chain, state, partialTicks);
        var holder = chain.level().getEntity(chain.holderId());
        state.hand = holder == null || chain.letGo ? null
                     : holder.getPosition(partialTicks).add(0, SwingChain.HAND, 0).subtract(chain.getPosition(partialTicks));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.hand != null)
            PendulumRender.submitChain(poseStack, collector, Vec3.ZERO, state.hand, state.lightCoords);
        super.submit(state, poseStack, collector, camera);
    }
}
