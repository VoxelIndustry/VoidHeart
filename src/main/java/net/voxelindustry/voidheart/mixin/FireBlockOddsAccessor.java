package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Reads vanilla fire's odds of catching and burning each block, Fabric's flammable registry included, so the reactor's wildfire burns what fire burns.
 */
@Mixin(FireBlock.class)
public interface FireBlockOddsAccessor
{
    @Invoker("getIgniteOdds")
    int voidheart$igniteOdds(BlockState state);

    @Invoker("getBurnOdds")
    int voidheart$burnOdds(BlockState state);
}
