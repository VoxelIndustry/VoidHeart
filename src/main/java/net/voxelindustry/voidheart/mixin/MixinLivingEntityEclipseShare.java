package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.blight.EclipseLinks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The health a threaded mob actually loses, once armor, enchantments and absorption have had their say and a killing blow included, is what the
 * crossbow blight's link shares out, see {@link EclipseLinks#shareFrom}. What a killing blow did past the health it had is kept too, for the warp link.
 */
@Mixin(LivingEntity.class)
public class MixinLivingEntityEclipseShare
{
    @Unique
    private float voidheart$overkill;

    @WrapMethod(method = "actuallyHurt")
    private void voidheart$share(ServerLevel level, DamageSource source, float damage, Operation<Void> original)
    {
        var self = (LivingEntity) (Object) this;
        float before = self.getHealth();
        voidheart$overkill = 0;
        original.call(level, source, damage);
        float lost = before - self.getHealth();
        if (lost > 0)
            EclipseLinks.shareFrom(level, self, source, lost, voidheart$overkill);
    }

    /** The health a blow would leave, below nothing when it kills with some to spare. */
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void voidheart$overkill(LivingEntity self, float health, Operation<Void> original)
    {
        voidheart$overkill = Math.max(0, -health);
        original.call(self, health);
    }
}
