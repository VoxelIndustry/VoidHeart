package net.voxelindustry.voidheart.client.sound.last;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.client.render.conquest.last.LastWay;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** What the last scene sounds like, and how far the world is hushed under it. */
public final class LastSounds
{
    private static final float  WORLD_THROUGH = 0.07F;
    private static final double HUSHES_OVER   = 45;
    private static final float  RETURNS_BY    = 1 / 30F;
    private static final int    CHORD_FROM    = -LastWay.FALLS;

    /** How much of the world is hushed, 1 for all that ever is. */
    private static float   hush;
    private static boolean plays;

    private final List<ToneSound> playing = new ArrayList<>();

    /** Plays whatever begins at a tick of the scene. */
    public void at(double ticks)
    {
        plays = true;
        hush = (float) Math.clamp((ticks - LastWay.FROM) / HUSHES_OVER, 0, 1);
        if (ticks == CHORD_FROM)
            play(new ToneSound(VoidHeartSounds.CONQUEST_LAST_CHORD, new HallChord(ticks)));
        if (ticks == LastWay.SAYS)
            play(new ToneSound(VoidHeartSounds.CONQUEST_LAST_BELL, new HallBell()));
    }

    private void play(ToneSound sound)
    {
        playing.add(sound);
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    /** @param over whether it is over by itself, and may ring out */
    public void end(boolean over)
    {
        plays = false;
        if (!over)
            playing.forEach(ToneSound::hush);
    }

    /** Brings the world back once it is over, and has whatever plays on follow. */
    public static void tick(Minecraft client)
    {
        if (hush <= 0)
            return;
        if (!plays)
            hush = Math.max(0, hush - RETURNS_BY);
        for (var source : SoundSource.values())
            if (source != SoundSource.MASTER && source != SoundSource.UI)
                client.getSoundManager().refreshCategoryVolume(source);
    }

    public static void clear()
    {
        hush = 0;
        plays = false;
    }

    /** How loud a sound comes through, the scene's own and the interface's whole and music not at all. */
    public static float heard(@Nullable SoundInstance sound, SoundSource source)
    {
        if (hush <= 0 || source == SoundSource.MASTER || source == SoundSource.UI || sound instanceof ToneSound)
            return 1;
        float through = source == SoundSource.MUSIC || source == SoundSource.RECORDS ? 0 : WORLD_THROUGH;
        return 1 - hush * (1 - through);
    }
}
