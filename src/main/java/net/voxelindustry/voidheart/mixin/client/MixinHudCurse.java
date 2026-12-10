package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets a curse change what the HUD shows of the player's own state.
 */
@Mixin(Hud.class)
public class MixinHudCurse
{
    @ModifyExpressionValue(method = "extractSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component curseSelectedItemName(Component name)
    {
        var replaced = CurseHooks.selectedItemName();
        return replaced == null ? name : replaced;
    }

    @ModifyExpressionValue(method = "extractPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getHealth()F"))
    private float curseShownHealth(float health)
    {
        return CurseHooks.shownHealth(health);
    }

    @ModifyExpressionValue(method = "extractPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAbsorptionAmount()F"))
    private float curseShownAbsorption(float absorption)
    {
        return CurseHooks.shownAbsorption(absorption);
    }

    @ModifyExpressionValue(method = "extractPlayerHealth", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;damageCooldownTime:I"))
    private int curseHurtCooldown(int cooldown)
    {
        return CurseHooks.hurtCooldown(cooldown);
    }

    @ModifyExpressionValue(method = "extractSleepOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getSleepTimer()I"))
    private int curseSleepTimer(int timer)
    {
        return CurseHooks.shownSleepTimer(timer);
    }
}
