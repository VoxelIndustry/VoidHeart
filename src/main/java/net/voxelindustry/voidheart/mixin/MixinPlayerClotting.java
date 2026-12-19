package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.oil.Clots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Under Clotting a share of the health a blow took clots, so it is measured from before the blow to after armour, shield and absorption
@Mixin(Player.class)
public abstract class MixinPlayerClotting
{
    @Unique
    private float voidheart$healthBeforeBlow;

    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    private void voidheart$beforeBlow(ServerLevel level, DamageSource source, float damage, CallbackInfo info)
    {
        voidheart$healthBeforeBlow = ((Player) (Object) this).getHealth();
    }

    @Inject(method = "actuallyHurt", at = @At("TAIL"))
    private void voidheart$clot(ServerLevel level, DamageSource source, float damage, CallbackInfo info)
    {
        if ((Object) this instanceof ServerPlayer player)
            Clots.struck(player, voidheart$healthBeforeBlow - player.getHealth());
    }
}
