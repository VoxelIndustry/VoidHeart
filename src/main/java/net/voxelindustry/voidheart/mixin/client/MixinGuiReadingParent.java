package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.voxelindustry.voidheart.client.screen.AppetiteScreen;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A research page read over a screen, or a Ravenous tool's appetite, leaves that screen open beneath it, so it is not told it closed: an inventory would clear its crafting result and
 * the armillary its view. The reading screen tells it if it closes onto anything but that screen.
 */
@Mixin(Gui.class)
public class MixinGuiReadingParent
{
    @WrapWithCondition(method = "setScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;removed()V"))
    private boolean voidheart$keepReadingParent(Screen shown, @Local(argsOnly = true) Screen next)
    {
        return !(next instanceof ResearchScreen reading && reading.readsOver(shown)) && !(next instanceof AppetiteScreen appetite && appetite.over(shown));
    }
}
