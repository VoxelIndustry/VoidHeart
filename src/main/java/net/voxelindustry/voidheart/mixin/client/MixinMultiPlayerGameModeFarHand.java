package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.client.body.farhand.FarHands;
import net.voxelindustry.voidheart.common.content.body.farhand.FarHand;
import net.voxelindustry.voidheart.common.content.body.farhand.FarWork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A player's own far hand comes out as they work, without waiting on the server
@Mixin(MultiPlayerGameMode.class)
public class MixinMultiPlayerGameModeFarHand
{
    @Inject(method = {"startDestroyBlock", "continueDestroyBlock"}, at = @At("RETURN"))
    private void voidheart$mined(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> callback)
    {
        var level = Minecraft.getInstance().level;
        if (callback.getReturnValueZ() && level != null)
            FarHands.worked(new FarWork(pos.immutable(), direction, false, level.getGameTime()));
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void voidheart$used(LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> callback)
    {
        if (callback.getReturnValue().consumesAction())
            FarHands.worked(FarHand.used(player.level(), hit.getBlockPos(), hit.getDirection(), hand));
    }

    @WrapMethod(method = "useItem")
    private InteractionResult voidheart$usedAtLook(Player player, InteractionHand hand, Operation<InteractionResult> original)
    {
        boolean works = FarHand.worksAtLook(player.getItemInHand(hand));
        var result = original.call(player, hand);
        if (works && result.consumesAction())
            FarHands.usedAtLook(Minecraft.getInstance(), hand);
        return result;
    }
}
