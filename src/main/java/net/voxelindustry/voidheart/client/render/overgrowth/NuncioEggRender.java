package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioEgg;
import org.jspecify.annotations.Nullable;

/** Draws an egg off a Nuncio's halo: tumbling as it falls, rocking harder and harder where it lies until it hatches. */
public class NuncioEggRender extends EntityRenderer<NuncioEgg, NuncioEggRender.State>
{
    /** What one that has dried is tinted. */
    private static final int   DRY = 0xFF8A7460;
    /** How fast it tumbles, in radians a tick, how fast it rocks and how far at first and at the last, in radians. */
    private static final float TUMBLES = 0.21F, ROCKS = 1.5F, ROCKS_LEAST = 0.1F, ROCKS_MOST = 0.42F;

    public static class State extends EntityRenderState
    {
        @Nullable RenderType shell;
        int                  size, slot;
        float                age, lain;
        boolean              dry;
    }

    public NuncioEggRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.2F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(NuncioEgg egg, State state, float partialTicks)
    {
        super.extractRenderState(egg, state, partialTicks);
        state.shell = egg.kind().isEmpty() ? null : PetalTextures.shell(egg.level(), egg.kind());
        state.slot = egg.slot();
        state.size = NuncioShape.size(egg.slot());
        state.age = egg.tickCount + partialTicks;
        state.lain = egg.lain() > 0 ? egg.lain() + partialTicks : 0;
        state.dry = egg.dry();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.shell == null)
            return;
        float tall = NuncioShape.tall(state.size) * LumpRender.PX, share = Math.min(1, state.lain / NuncioEgg.HATCHES);
        poseStack.pushPose();
        // Rocking on its end, tumbling about its middle
        poseStack.translate(0, state.lain > 0 ? 0 : tall, 0);
        poseStack.rotate(Axis.YP.rotation(state.slot * 2.4F));
        if (state.lain > 0)
            poseStack.rotate(Axis.ZP.rotation(Mth.sin(state.lain * ROCKS) * Mth.lerp(share * share, ROCKS_LEAST, ROCKS_MOST)));
        else
            poseStack.rotate(Axis.XP.rotation(state.age * TUMBLES));
        if (state.lain > 0)
            poseStack.translate(0, tall, 0);
        NuncioRender.egg(poseStack, collector, state.shell, state.size, !state.dry, state.dry ? DRY : -1, state.lightCoords, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
