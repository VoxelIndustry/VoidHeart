package net.voxelindustry.voidheart.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import org.jspecify.annotations.Nullable;

/**
 * What a player deafened by the Crier still hears: the world comes through muffled under a ringing, and every creature's sounds, and their subtitles, are
 * gone. Music, records and the interface carry on as loud, as does the ringing itself. Hearing comes back over the effect's last second. Sounds are muffled
 * as they start and as long ones are kept up, as the singing crystals muffle them.
 */
public final class DeafHearing
{
    /** How loud what isn't a creature still comes through. */
    public static final float WORLD_THROUGH = 0.2F;
    /** Ticks over which hearing comes back as the effect ends. */
    public static final int RETURN_TICKS = 20;

    private static @Nullable DeafRinging ringing;
    /** Whether the sound engine has taken up the ringing started last, so one it drops later, on a reload, is known for gone. */
    private static boolean ringingHeard;

    private DeafHearing()
    {
    }

    /**
     * How loud a sound of the given source comes through to a player with the given ticks of deafness left: creatures' not at all, the rest faintly, and
     * everything coming back over the last {@link #RETURN_TICKS}. Music, records, the interface and the master volume are never touched.
     */
    public static float volume(SoundSource source, int ticksLeft)
    {
        if (ticksLeft <= 0 || source == SoundSource.MUSIC || source == SoundSource.RECORDS || source == SoundSource.UI || source == SoundSource.MASTER)
            return 1;
        float deaf = source == SoundSource.HOSTILE || source == SoundSource.NEUTRAL ? 0 : WORLD_THROUGH;
        float back = 1 - Math.min(ticksLeft, RETURN_TICKS) / (float) RETURN_TICKS;
        return deaf + (1 - deaf) * back;
    }

    /** Whether a subtitle for a sound of the given source is shown to a player with the given ticks of deafness left. */
    public static boolean subtitled(SoundSource source, int ticksLeft)
    {
        return ticksLeft <= RETURN_TICKS / 2 || (source != SoundSource.HOSTILE && source != SoundSource.NEUTRAL);
    }

    /** Ticks of deafness the local player has left, or 0. */
    public static int ticksLeft()
    {
        var player = Minecraft.getInstance().player;
        if (player == null)
            return 0;
        var effect = player.getEffect(VoidHeartEffects.DEAFENED);
        return effect == null ? 0 : Math.max(1, effect.getDuration());
    }

    /** The volume a sound comes through at now, the ringing always whole. */
    public static float volumeNow(@Nullable SoundInstance playing, SoundSource source)
    {
        if (playing instanceof DeafRinging)
            return 1;
        return volume(source, ticksLeft());
    }

    /** Starts the ringing while the player is deaf; it stops itself as hearing comes back. */
    public static void tick(Minecraft client)
    {
        if (client.level == null || client.player == null)
        {
            ringing = null;
            return;
        }
        if (ringing != null && client.getSoundManager().isActive(ringing))
            ringingHeard = true;
        // Stopped, or dropped by the engine as sounds reload, though it never stopped itself; one not yet taken up is left to start
        boolean gone = ringing == null || ringing.isStopped() || ringingHeard && !client.getSoundManager().isActive(ringing);
        if (ticksLeft() > 0 && gone)
        {
            ringing = new DeafRinging(client.player.getRandom());
            ringingHeard = false;
            client.getSoundManager().play(ringing);
        }
    }

    /** Whether the ringing plays now: for review. */
    public static boolean ringing()
    {
        return ringing != null && !ringing.isStopped() && Minecraft.getInstance().getSoundManager().isActive(ringing);
    }
}
