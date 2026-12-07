package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Lets a placement preview ask a block item what a click would place, through the very checks the click runs.
 */
@Mixin(BlockItem.class)
public interface BlockItemPlacementInvoker
{
    @Invoker("getPlacementState")
    @Nullable BlockState voidheart$getPlacementState(BlockPlaceContext context);

    @Invoker("canPlace")
    boolean voidheart$canPlace(BlockPlaceContext context, BlockState state);
}
