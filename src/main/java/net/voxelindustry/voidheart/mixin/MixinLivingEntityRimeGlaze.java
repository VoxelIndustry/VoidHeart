package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.rune.RimeGlaze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A creature on the floor under Rime Glaze slides as on ice, whatever the floor is. Worked out on both sides, since the client moves its own player.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityRimeGlaze
{
    @ModifyExpressionValue(method = "travelInAir", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float voidheart$glazed(float friction)
    {
        var self = (LivingEntity) (Object) this;
        return RimeGlaze.glazed(self.level(), self.getBlockPosBelowThatAffectsMyMovement()) ? Math.max(friction, RimeGlaze.FRICTION) : friction;
    }
}
