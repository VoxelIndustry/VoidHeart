package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.CantorModel;
import net.voxelindustry.voidheart.client.render.state.CantorRenderState;
import net.voxelindustry.voidheart.common.content.cathedral.Cantor;
import net.voxelindustry.voidheart.common.content.cathedral.CantorChant;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class CantorRender extends MobRenderer<Cantor, CantorRenderState, CantorModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/cantor.png");
    /** Where on an answerer its thread is tied, as a share of its height. */
    private static final float THREAD_ON_ANSWERER = 0.72F;

    public CantorRender(EntityRendererProvider.Context context)
    {
        super(context, new CantorModel(context.bakeLayer(CantorModel.LAYER)), 0.55F);
    }

    @Override
    public CantorRenderState createRenderState()
    {
        return new CantorRenderState();
    }

    @Override
    public void extractRenderState(Cantor cantor, CantorRenderState state, float partialTicks)
    {
        super.extractRenderState(cantor, state, partialTicks);
        int phrase = cantor.phrase();
        state.stage = CantorChant.stageAt(phrase);
        state.progress = CantorChant.progress(phrase);
        int broken = cantor.broken();
        state.brokenAge = broken > 0 ? CantorChant.BROKEN_TICKS - broken + partialTicks : -1;
        state.flash = Math.max(0, (cantor.sharedFlash() - partialTicks) / Cantor.SHARE_FLASH_TICKS);
        state.attack = cantor.getSwingAnimation(partialTicks);
        state.bodyYaw = Mth.rotLerp(partialTicks, cantor.yBodyRotO, cantor.yBodyRot);

        state.threads.clear();
        var feet = cantor.getPosition(partialTicks);
        for (int id : cantor.threadIds())
        {
            if (!(cantor.level().getEntity(id) instanceof LivingEntity answerer) || !answerer.isAlive())
                continue;
            var at = answerer.getPosition(partialTicks);
            state.threads.add(new Vector3f((float) (at.x - feet.x), (float) (at.y - feet.y + answerer.getBbHeight() * THREAD_ON_ANSWERER), (float) (at.z - feet.z)));
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(Cantor cantor, float partialTicks)
    {
        // Its threads reach out to every answerer within earshot
        double reach = CantorChant.EARSHOT_LIT * CantorChant.THREAD_SLACK;
        return cantor.threadIds().isEmpty() ? super.getBoundingBoxForCulling(cantor, partialTicks) : super.getBoundingBoxForCulling(cantor, partialTicks).inflate(reach);
    }

    @Override
    public void submit(CantorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (!state.threads.isEmpty() && !state.isInvisible)
            CantorThreads.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(CantorRenderState state)
    {
        return TEXTURE;
    }
}
