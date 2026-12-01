package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.client.curse.TitheBearers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drops the round shadow of a player whose shadow the tithe has taken over. */
@Mixin(EntityRenderer.class)
public class MixinEntityRendererTithe
{
    @Inject(method = "finalizeRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)V", at = @At("TAIL"))
    private void voidheart$dropTitheShadow(Entity entity, EntityRenderState state, CallbackInfo callback)
    {
        if (TitheBearers.replacesShadowOf(entity))
            state.shadowPieces.clear();
    }
}
