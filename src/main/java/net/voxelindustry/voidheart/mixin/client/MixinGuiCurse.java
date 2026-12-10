package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.Gui;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A curse played out in bed keeps the screen shown there, with its button to leave the bed, closed: the game opens it for a sleeper who has none, and
 * closes it for one it takes for awake.
 */
@Mixin(Gui.class)
public class MixinGuiCurse
{
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSleeping()Z"))
    private boolean voidheart$bedScreenKeptClosed(boolean sleeping)
    {
        return sleeping && !CurseHooks.hidesBedScreen();
    }
}
