package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// An elite's blows land harder, whether they come from its attack, a shot or a spell of its own, and it drops more when it dies
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityElites
{
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float voidheart$eliteDamage(float amount, ServerLevel level, DamageSource source)
    {
        return EliteMobs.modifyOutgoing(source, amount);
    }

    // Before a mob forgets its loot table, and only where the game drops loot at all
    @Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V", at = @At("TAIL"))
    private void voidheart$eliteLoot(ServerLevel level, DamageSource source, boolean playerKilled, CallbackInfo callback)
    {
        EliteMobs.dropExtraLoot((LivingEntity) (Object) this, level, source, playerKilled);
    }
}
