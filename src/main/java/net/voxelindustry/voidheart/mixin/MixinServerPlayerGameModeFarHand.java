package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.body.farhand.FarHand;
import net.voxelindustry.voidheart.common.content.body.farhand.FarWork;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// What a player's hands do to blocks, told to FarHand, which minds only what is far
@Mixin(ServerPlayerGameMode.class)
public class MixinServerPlayerGameModeFarHand
{
    @Shadow
    @Final
    protected ServerPlayer player;
    @Shadow
    protected ServerLevel  level;
    @Shadow
    private boolean        isDestroyingBlock;
    @Shadow
    private BlockPos       destroyPos;
    @Shadow
    private Direction      destroyDirection;

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"))
    private void voidheart$struck(BlockPos pos, ServerboundPlayerActionPacket.Action action, Direction direction, int maxY, int sequence, CallbackInfo callback)
    {
        if (action == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK && player.isWithinBlockInteractionRange(pos, 1))
            FarHand.worked(player, new FarWork(pos.immutable(), direction, false, level.getGameTime()));
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void voidheart$mining(CallbackInfo callback)
    {
        if (isDestroyingBlock)
            FarHand.worked(player, new FarWork(destroyPos, destroyDirection, false, level.getGameTime()));
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void voidheart$used(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> callback)
    {
        if (callback.getReturnValue().consumesAction())
            FarHand.worked(user, FarHand.used(level, hit.getBlockPos(), hit.getDirection(), hand));
    }

    @WrapMethod(method = "useItem")
    private InteractionResult voidheart$usedAtLook(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, Operation<InteractionResult> original)
    {
        var hit = FarHand.reaches(user) && FarHand.worksAtLook(stack) ? user.pick(user.blockInteractionRange(), 1, false) : null;
        var result = original.call(user, level, stack, hand);
        if (result.consumesAction() && hit instanceof BlockHitResult on && on.getType() == HitResult.Type.BLOCK)
            FarHand.worked(user, FarHand.used(level, on.getBlockPos(), on.getDirection(), hand));
        return result;
    }
}
