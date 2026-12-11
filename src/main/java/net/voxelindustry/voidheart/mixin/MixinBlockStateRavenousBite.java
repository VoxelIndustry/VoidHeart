package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A Ravenous tool's swing breaks the struck block no faster than the slowest block its bite would take, on the client that mines and the server that checks.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class MixinBlockStateRavenousBite
{
    @ModifyReturnValue(method = "getDestroyProgress", at = @At("RETURN"))
    private float slowestBitten(float progress, Player player, BlockGetter level, BlockPos pos)
    {
        return RavenousBite.slowedProgress(player, level, pos, (BlockState) (Object) this, progress);
    }
}
