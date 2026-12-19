package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.anvil.SinAnvilBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla only knows its own three anvils' stages, both when a use wears one and when a fall does; a sin metal anvil answers for its own.
 */
@Mixin(AnvilBlock.class)
public class MixinAnvilBlockSinWear
{
    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private static void voidheart$sinWear(BlockState state, CallbackInfoReturnable<BlockState> cir)
    {
        if (state.getBlock() instanceof SinAnvilBlock anvil)
            cir.setReturnValue(anvil.wear(state));
    }
}
