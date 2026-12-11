package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.sin.AppetiteSparks;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sparks over a Ravenous tool with an upgrade to take, wherever a slot draws it.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class MixinGuiGraphicsAppetiteSparks
{
    @Inject(method = "itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V", at = @At("TAIL"))
    private void appetiteSparks(Font font, ItemStack stack, int x, int y, @Nullable String countText, CallbackInfo callbackInfo)
    {
        AppetiteSparks.slot((GuiGraphicsExtractor) (Object) this, stack, x, y);
    }
}
