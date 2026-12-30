package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// Only those tracking an entity are told who rides it, and a player doesn't track themselves: a Void Armor wearer is told who is on their shoulder too
@Mixin(ServerEntity.class)
public abstract class MixinServerEntityVoidArmor
{
    @Shadow
    @Final
    private Entity entity;

    @WrapOperation(method = "sendChanges", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/server/level/ServerEntity$Synchronizer;sendToTrackingPlayers(Lnet/minecraft/network/protocol/Packet;)V"))
    private void voidheart$tellCarrier(ServerEntity.Synchronizer synchronizer, Packet<?> packet, Operation<Void> original)
    {
        original.call(synchronizer, packet);
        if (entity instanceof ServerPlayer carrier)
            carrier.connection.send(packet);
    }
}
