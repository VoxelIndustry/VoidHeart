package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import net.voxelindustry.voidheart.client.body.shedskin.RawSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Whoever stepped out of their skin is raw wherever they are drawn, their own arm in first person included
@Mixin(AbstractClientPlayer.class)
public class MixinAbstractClientPlayerRawSkin
{
    @ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
    private PlayerSkin voidheart$raw(PlayerSkin own)
    {
        return RawSkin.of((AbstractClientPlayer) (Object) this, own);
    }
}
