package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.body.unfinished.HookedFeet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Any wall is a ladder to hooked feet, on both sides, since the client moves its own player and the server judges the move
@Mixin(Player.class)
public class MixinPlayerHookedFeet
{
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean voidheart$onWalls(boolean climbs)
    {
        return climbs || HookedFeet.holds((Player) (Object) this);
    }
}
