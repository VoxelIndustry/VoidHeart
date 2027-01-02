package net.voxelindustry.voidheart.client.body.farhand;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.PlayerModelType;

/** The dark at a Far Hand's {@link Wrists}. */
public class WristLayer extends RenderLayer<AvatarRenderState, PlayerModel>
{
    public WristLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer)
    {
        super(renderer);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot)
    {
        var look = state.getDataOrDefault(Wrists.KEY, Wrists.Look.WHOLE);
        if (!look.severed() || state.isInvisible)
            return;
        boolean slim = state.skin.model() == PlayerModelType.SLIM;
        for (boolean right : new boolean[]{true, false})
        {
            pose.pushPose();
            getParentModel().root().translateAndRotate(pose);
            (right ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(pose);
            Wrists.dark(pose, collector, right, slim, look.arm(right).gone(), state.ageInTicks);
            pose.popPose();
        }
    }
}
