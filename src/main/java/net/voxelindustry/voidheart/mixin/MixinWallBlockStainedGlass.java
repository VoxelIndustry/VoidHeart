package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Any wall joins a stained glass window's left and right edges, as it does a pane's. The walls tag would have it join the front and back too.
 */
@Mixin(WallBlock.class)
public abstract class MixinWallBlockStainedGlass
{
    @ModifyReturnValue(method = "connectsTo", at = @At("RETURN"))
    private boolean joinWindow(boolean connects, BlockState state, boolean faceSolid, Direction side)
    {
        return connects || state.getBlock() instanceof StainedGlassBlock && StainedGlassBlock.joinsWall(state, side);
    }
}
