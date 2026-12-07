package net.voxelindustry.voidheart.gametest.fast.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.impl.client.gametest.context.ClientGameTestContextImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Consumer;

/**
 * Fabric never closes the image a test screenshot is read into, so each one kept its pixels in native memory to the end of the
 * run, over 5 GB for the whole suite. Its consumer saves or compares the image before returning, so it can be closed right after.
 */
@Mixin(value = ClientGameTestContextImpl.class, remap = false)
public class ScreenshotCloseMixin
{
    @ModifyArg(method = "/^lambda\\$doTakeScreenshot\\$/", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Screenshot;takeScreenshot(Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V"), index = 1)
    private static Consumer<NativeImage> voidheart$closeAfter(Consumer<NativeImage> consumer)
    {
        return image ->
        {
            try (image)
            {
                consumer.accept(image);
            }
        };
    }
}
