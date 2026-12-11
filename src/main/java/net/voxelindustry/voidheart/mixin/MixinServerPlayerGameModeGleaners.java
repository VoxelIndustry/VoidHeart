package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.shores.natives.Gleaner;
import org.spongepowered.asm.mixin.Mixin;

/** A container used in the Shores wakes the Gleaners near it only once its menu has opened, see {@link Gleaner#opened}. */
@Mixin(ServerPlayerGameMode.class)
public class MixinServerPlayerGameModeGleaners
{
    @WrapMethod(method = "useItemOn")
    private InteractionResult voidheart$wakeGleaners(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hit,
                                                     Operation<InteractionResult> original)
    {
        var before = player.containerMenu;
        var result = original.call(player, level, stack, hand, hit);
        if (player.containerMenu != before && player.containerMenu != player.inventoryMenu && level instanceof ServerLevel server)
            Gleaner.opened(server, player, hit.getBlockPos());
        return result;
    }
}
