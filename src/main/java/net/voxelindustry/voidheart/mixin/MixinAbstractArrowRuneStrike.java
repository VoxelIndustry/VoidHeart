package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.rune.GearRunes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An arrow from a bow or crossbow with a Strike rune answers where it comes down on a block, as it does on a creature it strikes.
 */
@Mixin(AbstractArrow.class)
public class MixinAbstractArrowRuneStrike
{
    @Inject(method = "onHitBlock", at = @At("HEAD"))
    private void voidheart$runeStrike(BlockHitResult hit, CallbackInfo callbackInfo)
    {
        var arrow = (AbstractArrow) (Object) this;
        if (!arrow.level().isClientSide())
            GearRunes.arrowLanded(arrow, hit.getLocation());
    }
}
