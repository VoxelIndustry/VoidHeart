package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.blight.BlessedRay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A blessed contraption lying loose has a ray of light fall on it, seen from much further than an item is and while the item itself is out of view
@Mixin(ItemEntityRenderer.class)
public abstract class MixinItemEntityRendererBlessedRay extends EntityRenderer<ItemEntity, ItemEntityRenderState>
{
    @Unique
    private static final double voidheart$RAY_DISTANCE = 96;
    @Unique
    private static final float  voidheart$POOL         = 0.8F;
    @Unique
    private static final float  voidheart$FALL_TICKS   = 30;

    protected MixinItemEntityRendererBlessedRay(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public boolean shouldRender(ItemEntity entity, Frustum frustum, double cameraX, double cameraY, double cameraZ, float partialTicks)
    {
        if (!BlessedRay.fallsOn(entity.getItem()))
            return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ, partialTicks);
        return entity.distanceToSqr(cameraX, cameraY, cameraZ) < voidheart$RAY_DISTANCE * voidheart$RAY_DISTANCE && frustum.isVisible(BlessedRay.bounds(entity.position()));
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void voidheart$extractRay(ItemEntity entity, ItemEntityRenderState state, float partialTicks, CallbackInfo info)
    {
        BlessedRay.Look ray = null;
        if (BlessedRay.fallsOn(entity.getItem()))
        {
            ray = BlessedRay.onGround(entity.level(), new Vec3(state.x, state.y, state.z), partialTicks, entity.getId(), voidheart$POOL,
                    (entity.tickCount + partialTicks) / voidheart$FALL_TICKS);
            state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        }
        state.setData(BlessedRay.KEY, ray);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"))
    private void voidheart$submitRay(ItemEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo info)
    {
        var ray = state.getData(BlessedRay.KEY);
        if (ray != null)
            BlessedRay.submit(ray, poseStack, collector, camera);
    }
}
