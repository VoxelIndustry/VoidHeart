package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRules;
import net.voxelindustry.voidheart.common.content.chthonian.Firmament;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Firmament armour worn at death is set aside before anything drops, to be put back on once its wearer stands again. */
@Mixin(Player.class)
public abstract class MixinPlayerFirmament
{
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void stowFirmament(ServerLevel level, CallbackInfo info)
    {
        if (!level.getGameRules().get(GameRules.KEEP_INVENTORY))
            Firmament.stow((Player) (Object) this);
    }
}
