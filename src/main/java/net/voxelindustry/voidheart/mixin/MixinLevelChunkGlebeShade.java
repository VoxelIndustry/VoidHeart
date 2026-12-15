package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.content.glebe.GlebeShade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tells {@link GlebeShade} of every block changed in a loaded chunk on either side, so a Shade cell's dark comes and goes with its ripening. */
@Mixin(LevelChunk.class)
public abstract class MixinLevelChunkGlebeShade
{
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void voidheart$glebeShade(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir)
    {
        var old = cir.getReturnValue();
        if (old != null)
            GlebeShade.changed(((LevelChunk) (Object) this).getLevel(), pos, old, state);
    }
}
