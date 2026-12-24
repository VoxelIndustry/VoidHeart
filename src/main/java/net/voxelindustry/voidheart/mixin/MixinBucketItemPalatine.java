package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.palatine.PalatineLiquids;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A bucket of any liquid, a creature's included, emptied in the palatine halls by hand or by a dispenser is refused and kept full, fizzing where it
 * would have poured ({@link PalatineLiquids}). Both sides refuse alike, so the client never shows the liquid poured.
 */
@Mixin(BucketItem.class)
public abstract class MixinBucketItemPalatine
{
    @Shadow
    @Final
    protected Fluid content;

    @Inject(method = "emptyContents", at = @At("HEAD"), cancellable = true)
    private void voidheart$refuseInHalls(@Nullable LivingEntity user, Level level, BlockPos pos, @Nullable BlockHitResult hitResult,
                                         CallbackInfoReturnable<Boolean> cir)
    {
        if (content != Fluids.EMPTY && PalatineLiquids.refuses(level))
        {
            PalatineLiquids.fizz(user, level, pos);
            cir.setReturnValue(false);
        }
    }
}
