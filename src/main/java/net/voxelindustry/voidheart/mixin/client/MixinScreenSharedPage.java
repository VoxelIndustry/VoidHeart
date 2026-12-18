package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.voxelindustry.voidheart.client.screen.SharedPageLinks;
import net.voxelindustry.voidheart.common.content.research.SharedPages;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A click on a research page shared in chat opens it on the reader's own client, which alone knows what they may read, instead of going to the server.
 */
@Mixin(Screen.class)
public class MixinScreenSharedPage
{
    @Inject(method = "defaultHandleGameClickEvent", at = @At("HEAD"), cancellable = true)
    private static void voidheart$readSharedPage(ClickEvent event, Minecraft minecraft, @Nullable Screen activeScreen, CallbackInfo ci)
    {
        if (!(event instanceof ClickEvent.Custom custom) || !custom.id().equals(SharedPages.READ))
            return;
        ci.cancel();
        SharedPages.Link.fromTag(custom.payload()).ifPresent(SharedPageLinks::open);
    }
}
