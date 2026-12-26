package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldingApparatus;
import net.voxelindustry.voidheart.common.content.armor.AblativePlating;
import net.voxelindustry.voidheart.common.content.armor.FrameGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.level.ServerLevel;

// A Void Armor takes its share of what armor and enchantments leave of a hit, then the apparatus shield what it can, then the ablative plating what the wearer
// would lose past its threshold, before absorption hearts and health, and the shield's break core answers once the hit has landed
@Mixin(Player.class)
public abstract class MixinPlayerShieldingApparatus
{
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float voidheart$shield(Player player, DamageSource source, float damage, Operation<Float> original)
    {
        float guarded = FrameGuard.absorb(player, source, original.call(player, source, damage));
        return AblativePlating.absorb(player, source, ShieldingApparatus.absorb(player, source, guarded));
    }

    // A break core waits for the rest of the hit to land, so a Mending heal counts
    @Inject(method = "actuallyHurt", at = @At("TAIL"))
    private void voidheart$afterShieldedHit(ServerLevel level, DamageSource source, float damage, CallbackInfo info)
    {
        ShieldingApparatus.afterHurt((Player) (Object) this);
    }
}
