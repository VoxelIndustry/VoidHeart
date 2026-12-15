package net.voxelindustry.voidheart.api.abomination;

import net.minecraft.sounds.SoundEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * The sounds a form's bodies make. Register them as the addon's own sound events, or name vanilla's; VoidHeart's forms remix vanilla's in
 * {@code sounds.json}.
 */
@ApiStatus.Experimental
public record FormVoice(SoundEvent ambient, SoundEvent hurt, SoundEvent death, SoundEvent step)
{
}
