package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * A knitted wall of the Daedalus drops nothing, however it is taken: by hand, a bite, a blast or a machine all ask the block's state for its drops
 * here.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class MixinBlockStateKnittedDrops
{
    @Inject(method = "getDrops", at = @At("HEAD"), cancellable = true)
    private void voidheart$knittedDropsNothing(LootParams.Builder builder, CallbackInfoReturnable<List<ItemStack>> cir)
    {
        var origin = builder.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin != null && KnittingWalls.dropsNothing(builder.getLevel(), BlockPos.containing(origin), (BlockState) (Object) this))
            cir.setReturnValue(List.of());
    }
}
