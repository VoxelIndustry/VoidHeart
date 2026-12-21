package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.content.palatine.PalatineLiquids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells {@link PalatineLiquids} of every block changed in the palatine halls, so liquid come in by any way but a bucket is drained. Generation writes
 * its chunks before they are levels' chunks, so it never comes through here.
 */
@Mixin(LevelChunk.class)
public abstract class MixinLevelChunkPalatineLiquids
{
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void voidheart$drainLiquids(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir)
    {
        if (cir.getReturnValue() != null && ((LevelChunk) (Object) this).getLevel() instanceof ServerLevel level)
            PalatineLiquids.changed(level, pos, state);
    }
}
