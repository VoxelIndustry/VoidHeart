package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.client.SingingSway;
import net.voxelindustry.voidheart.common.content.geode.GeodeContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Near a singing crystal every other sound is muffled, while the song itself, music, records and the interface carry on as loud. Sounds are muffled as they start and
 * as long ones are kept up, so a sound begun before the song keeps its volume until it next updates.
 */
@Mixin(SoundEngine.class)
public abstract class MixinSoundEngineSinging
{
    @Unique
    private SoundInstance voidheart$playing;

    @Inject(method = "play", at = @At("HEAD"))
    private void rememberPlaying(SoundInstance instance, CallbackInfoReturnable<?> info)
    {
        voidheart$playing = instance;
    }

    @Inject(method = "play", at = @At("RETURN"))
    private void forgetPlaying(SoundInstance instance, CallbackInfoReturnable<?> info)
    {
        voidheart$playing = null;
    }

    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void muffleUnderTheSong(float volume, SoundSource source, CallbackInfoReturnable<Float> info)
    {
        // Music and records play long and never update, so muffled they would stay so; the interface is not in the room
        if (source == SoundSource.MUSIC || source == SoundSource.RECORDS || source == SoundSource.UI || source == SoundSource.MASTER || !SingingSway.isSwaying())
            return;
        var playing = voidheart$playing;
        if (playing != null && GeodeContent.SINGING_HUM != null && playing.getIdentifier().equals(GeodeContent.SINGING_HUM.location()))
            return;
        info.setReturnValue(info.getReturnValueF() * SingingSway.volume());
    }
}
