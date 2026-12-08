package net.voxelindustry.voidheart.client.render.theatre;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.theatre.TheatrePhrase;
import net.voxelindustry.voidheart.common.content.theatre.TheatreSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Now and then, somewhere off in a Grand Theatre, a few faint notes as if someone in the pit were trying to remember the score. Each phrase sounds from
 * one spot some way off, and only this player hears it.
 */
public final class TheatreMusic
{
    private static final int MIN_INTERVAL_TICKS = 500;
    private static final int INTERVAL_SPREAD_TICKS = 900;
    private static final int FIRST_PHRASE_TICKS = 200;
    private static final int RETRY_TICKS = 40;
    private static final double MIN_DISTANCE = 10;
    private static final double DISTANCE_SPREAD = 12;
    private static final double HEIGHT_SPREAD = 4;
    private static final float VOLUME = 0.32F;

    private static final Deque<TheatrePhrase.Note> playing = new ArrayDeque<>();
    private static int cooldown = FIRST_PHRASE_TICKS;
    private static int wait;
    private static Vec3 from = Vec3.ZERO;

    private TheatreMusic()
    {
    }

    public static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        var player = minecraft.player;
        if (level == null || player == null || minecraft.isPaused())
            return;
        if (level.dimension() != VoidDungeons.WORLD_KEY)
        {
            playing.clear();
            cooldown = FIRST_PHRASE_TICKS;
            return;
        }

        if (!playing.isEmpty())
        {
            if (--wait > 0)
                return;
            // Notes struck together go out on the same tick
            do
            {
                var note = playing.poll();
                minecraft.getSoundManager().play(new SimpleSoundInstance(event(note.instrument()), SoundSource.AMBIENT, VOLUME, note.pitch(), level.getRandom(),
                        from.x, from.y, from.z));
            }
            while (!playing.isEmpty() && playing.peek().delay() == 0);
            wait = playing.isEmpty() ? 0 : playing.peek().delay();
            return;
        }

        if (--cooldown > 0)
            return;
        var address = DungeonAddress.at(player.getBlockX(), player.getBlockZ());
        if (address == null || address.theme() != DungeonTheme.THEATRE)
        {
            cooldown = RETRY_TICKS;
            return;
        }

        var random = level.getRandom();
        float bearing = random.nextFloat() * Mth.TWO_PI;
        double distance = MIN_DISTANCE + random.nextDouble() * DISTANCE_SPREAD;
        from = player.position().add(Math.cos(bearing) * distance, (random.nextDouble() - 0.5) * HEIGHT_SPREAD, Math.sin(bearing) * distance);
        playing.addAll(TheatrePhrase.compose(new java.util.Random(random.nextLong())));
        wait = 0;
        cooldown = MIN_INTERVAL_TICKS + random.nextInt(INTERVAL_SPREAD_TICKS);
    }

    private static SoundEvent event(TheatrePhrase.Instrument instrument)
    {
        return switch (instrument)
        {
            case HARP -> TheatreSounds.NOTE_HARP;
            case FLUTE -> TheatreSounds.NOTE_FLUTE;
            case BELL -> TheatreSounds.NOTE_BELL;
            case BASS -> TheatreSounds.NOTE_BASS;
        };
    }
}
