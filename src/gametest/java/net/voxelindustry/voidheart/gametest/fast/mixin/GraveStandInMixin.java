package net.voxelindustry.voidheart.gametest.fast.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.gametest.GraveStandIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same point Universal Graves takes a player's things at. */
@Mixin(LivingEntity.class)
public abstract class GraveStandInMixin
{
    @Inject(method = "dropAllDeathLoot",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;dropEquipment(Lnet/minecraft/server/level/ServerLevel;)V"))
    private void voidheart$bury(ServerLevel level, DamageSource source, CallbackInfo info)
    {
        if ((Object) this instanceof Player player)
            GraveStandIn.bury(player);
    }
}
