package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.Hud;
import net.voxelindustry.voidheart.client.render.conquest.LastDescent;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaning over a war's table puts away the hand, the crosshair and the rest of the HUD, as hiding it by key does. */
@Mixin(Hud.class)
public class MixinHudWarLean
{
    @ModifyExpressionValue(method = { "extractRenderState", "isHidden" }, at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Hud;isHidden:Z",
            opcode = Opcodes.GETFIELD))
    private boolean voidheart$hideWhileLeaning(boolean hidden)
    {
        return hidden || WarLean.leaning() || LastDescent.leaning();
    }
}
