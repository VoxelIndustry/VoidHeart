package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells {@link KnittingWalls} of every block changed in the Daedalus once it has changed, whatever changed it: a pick, a bite, a blast or a machine.
 * Generation writes its chunks before they are levels' chunks, so it never comes through here.
 */
@Mixin(LevelChunk.class)
public abstract class MixinLevelChunkKnittingWalls
{
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void voidheart$knitWalls(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir)
    {
        var old = cir.getReturnValue();
        if (old != null && ((LevelChunk) (Object) this).getLevel() instanceof ServerLevel level && level.dimension() == VoidDaedalus.WORLD_KEY)
            KnittingWalls.changed(level, pos, old, state);
    }
}
