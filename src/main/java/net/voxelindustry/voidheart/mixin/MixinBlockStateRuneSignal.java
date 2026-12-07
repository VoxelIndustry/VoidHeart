package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.voxelindustry.voidheart.common.content.rune.face.RuneOutputs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A block with an output rune graved on one of its faces gives a full signal out of that face while the rune's pulse lasts.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public class MixinBlockStateRuneSignal
{
    @Inject(method = "getSignal", at = @At("HEAD"), cancellable = true)
    private void runeSignal(BlockGetter level, BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> callbackInfoReturnable)
    {
        if (RuneOutputs.emits(level, pos, direction))
            callbackInfoReturnable.setReturnValue(RuneOutputs.SIGNAL);
    }
}
