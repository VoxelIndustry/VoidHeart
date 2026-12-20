package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.backportal.BackPortals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Emergency Back Portals carried at death are set aside before anything drops, one spent and bound to the death, to be given back once their player
 * stands again. Only a death that went through reaches here, so a second heart, a totem or a reincarnation never spends one.
 */
@Mixin(Player.class)
public abstract class MixinPlayerBackPortal
{
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void stowBackPortals(ServerLevel level, CallbackInfo info)
    {
        BackPortals.stow((Player) (Object) this);
    }
}
