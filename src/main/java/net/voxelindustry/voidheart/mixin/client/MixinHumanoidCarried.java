package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.monastery.Lammergeier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whoever a Lammergeier carries hangs from its talons with their legs down, not sitting as on a mount.
 */
@Mixin(HumanoidMobRenderer.class)
public class MixinHumanoidCarried
{
    @Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
    private static void voidheart$hangInTalons(LivingEntity entity, HumanoidRenderState state, float partialTicks, ItemModelResolver itemModelResolver,
                                               CallbackInfo callback)
    {
        if (entity.getVehicle() instanceof Lammergeier)
            state.isPassenger = false;
    }
}
