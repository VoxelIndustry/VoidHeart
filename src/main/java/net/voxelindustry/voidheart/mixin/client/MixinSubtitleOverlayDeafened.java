package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.voxelindustry.voidheart.client.DeafHearing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A deafened player gets no subtitle for a creature's sound, since they can't hear it. */
@Mixin(SubtitleOverlay.class)
public abstract class MixinSubtitleOverlayDeafened
{
    @Inject(method = "onPlaySound", at = @At("HEAD"), cancellable = true)
    private void unheardWhileDeaf(SoundInstance sound, WeighedSoundEvents soundEvent, float range, CallbackInfo info)
    {
        if (!DeafHearing.subtitled(sound.getSource(), DeafHearing.ticksLeft()))
            info.cancel();
    }
}
