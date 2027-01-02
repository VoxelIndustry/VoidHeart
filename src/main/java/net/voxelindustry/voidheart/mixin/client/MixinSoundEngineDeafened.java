package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.client.DeafHearing;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import net.voxelindustry.voidheart.client.sound.last.LastSounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A player deafened by the Crier hears no creature and the rest of the world faintly, under a ringing heard whole ({@link DeafHearing}). Sounds are
 * muffled as they start and as long ones are kept up, which is when the sound being worked out is known. A curse or the last scene may hush them the same way.
 */
@Mixin(SoundEngine.class)
public abstract class MixinSoundEngineDeafened
{
    @Unique
    private SoundInstance voidheart$heard;

    @Inject(method = "play", at = @At("HEAD"))
    private void rememberStarting(SoundInstance instance, CallbackInfoReturnable<?> info)
    {
        voidheart$heard = instance;
    }

    @Inject(method = "play", at = @At("RETURN"))
    private void forgetStarting(SoundInstance instance, CallbackInfoReturnable<?> info)
    {
        voidheart$heard = null;
    }

    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("HEAD"))
    private void rememberKeptUp(SoundInstance instance, CallbackInfoReturnable<Float> info)
    {
        voidheart$heard = instance;
    }

    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"))
    private void forgetKeptUp(SoundInstance instance, CallbackInfoReturnable<Float> info)
    {
        voidheart$heard = null;
    }

    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void muffleWhileDeaf(float volume, SoundSource source, CallbackInfoReturnable<Float> info)
    {
        float through = DeafHearing.volumeNow(voidheart$heard, source) * CurseHooks.heard(voidheart$heard, source) * LastSounds.heard(voidheart$heard, source);
        if (through < 1)
            info.setReturnValue(info.getReturnValueF() * through);
    }
}
