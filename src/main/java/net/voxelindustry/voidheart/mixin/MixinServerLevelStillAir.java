package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorAftermaths;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// In a failed reactor's still air, random ticks run at a quarter, so crops nearly stop growing
@Mixin(ServerLevel.class)
public class MixinServerLevelStillAir
{
    @WrapWithCondition(method = "tickChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private boolean voidheart$stillAir(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        return ReactorAftermaths.allowsRandomTick(level, pos, random);
    }
}
