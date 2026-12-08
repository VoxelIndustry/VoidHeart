package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.client.render.mob.EliteFlameRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Tells the elite flame layer, on whatever mob it is drawn, whether this one is an elite and of which family
@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRendererElite
{
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void voidheart$extractEliteFlame(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo callback)
    {
        state.setData(EliteFlameRender.FLAME, EliteFlameRender.extract(entity));
    }
}
