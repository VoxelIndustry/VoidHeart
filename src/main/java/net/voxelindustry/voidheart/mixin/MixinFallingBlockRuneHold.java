package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.rune.face.HeldFalls;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A falling block a Stillness rune holds stays where it is, looking again once the hold runs out.
 */
@Mixin(FallingBlock.class)
public class MixinFallingBlockRuneHold
{
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void voidheart$held(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callbackInfo)
    {
        long left = HeldFalls.left(level, pos);
        if (left <= 0)
            return;
        level.scheduleTick(pos, state.getBlock(), (int) Math.min(Integer.MAX_VALUE, left));
        callbackInfo.cancel();
    }
}
