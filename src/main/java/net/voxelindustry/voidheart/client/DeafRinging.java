package net.voxelindustry.voidheart.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * The ringing in a deafened player's ears, heard everywhere at once, fading out as their hearing comes back.
 */
final class DeafRinging extends AbstractTickableSoundInstance
{
    private static final float LOUDNESS = 0.55F;

    DeafRinging(RandomSource random)
    {
        super(VoidHeartSounds.DEAFENED_RINGING, SoundSource.PLAYERS, random);
        volume = LOUDNESS;
        looping = true;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
    }

    @Override
    public void tick()
    {
        int left = DeafHearing.ticksLeft();
        if (left <= 0)
        {
            stop();
            return;
        }
        volume = LOUDNESS * Math.min(left, DeafHearing.RETURN_TICKS) / DeafHearing.RETURN_TICKS;
    }

    @Override
    public boolean canStartSilent()
    {
        return true;
    }
}
