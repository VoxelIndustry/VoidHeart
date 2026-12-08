package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.monastery.GustCycle.Phase;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * What a terrace's wind shows and sounds on the client. Its bell rings from the server; here the streamers on the yoke stand out straight once the
 * bell has rung, and while the gust blows clear lines of moving air cross the terrace toward its edge. No snow and nothing carried: a push.
 */
public final class MonasteryEffects
{
    private static final double WATCH_RANGE = 40;
    /** Where along the beam the streamers are tied, from its middle, and how far under it they hang. */
    private static final double[] STREAMER_KNOTS = { -0.35, 0, 0.35 };
    private static final double STREAMER_DROP = 0.3;
    private static final double STREAMER_WARNING_SPEED = 0.1;
    private static final double STREAMER_BLOWING_SPEED = 0.22;
    private static final int STREAKS_PER_TICK = 5;
    private static final double STREAK_SPEED = 0.55;
    private static final double STREAK_SPEED_SPREAD = 0.25;
    private static final float RUSH_VOLUME = 0.9F;
    private static final float RUSH_PITCH = 0.9F;
    private static final int RUSH_INTERVAL = 20;
    private static final float FLAP_VOLUME = 0.5F;

    private MonasteryEffects()
    {
    }

    static void yoke(Level level, BlockPos pos, BlockPos floor, Direction wind, long seed, Phase phase, @Nullable Phase lastPhase)
    {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        if (!isWatched(level, x, y, z))
            return;

        long time = level.getGameTime();
        var random = level.getRandom();
        if (phase != lastPhase && lastPhase != null)
        {
            if (phase == Phase.WARNING)
                sound(level, x, y, z, VoidHeartSounds.YOKE_STREAMERS, FLAP_VOLUME, 1.0F + random.nextFloat() * 0.2F);
            else if (phase == Phase.BLOWING)
                sound(level, x, y, z, VoidHeartSounds.YOKE_GUST, RUSH_VOLUME, RUSH_PITCH + random.nextFloat() * 0.2F);
        }

        switch (phase)
        {
            case CALM ->
            {
            }
            case WARNING -> streamers(level, random, x, y, z, wind, STREAMER_WARNING_SPEED);
            case BLOWING ->
            {
                float strength = GustCycle.strength(seed, time);
                streamers(level, random, x, y, z, wind, STREAMER_BLOWING_SPEED * Math.max(0.4F, strength));
                if (lastPhase == Phase.BLOWING && GustCycle.ticksIntoCycle(seed, time) % RUSH_INTERVAL == 0)
                    sound(level, x, y, z, VoidHeartSounds.YOKE_GUST, RUSH_VOLUME * strength, RUSH_PITCH + random.nextFloat() * 0.2F);
                int streaks = Math.round(STREAKS_PER_TICK * strength);
                for (int i = 0; i < streaks; i++)
                    streak(level, random, floor, wind);
            }
        }
    }

    private static void streamers(Level level, RandomSource random, double x, double y, double z, Direction wind, double speed)
    {
        var across = wind.getClockWise();
        for (double knot : STREAMER_KNOTS)
        {
            double sx = x + across.getStepX() * knot + wind.getStepX() * 0.15;
            double sz = z + across.getStepZ() * knot + wind.getStepZ() * 0.15;
            level.addParticle(MonasteryContent.STREAMER_PARTICLE, sx, y - STREAMER_DROP + random.nextDouble() * 0.1, sz,
                    wind.getStepX() * speed, -0.005, wind.getStepZ() * speed);
        }
    }

    /**
     * A line of air starting somewhere on the upwind half of the terrace, at a walker's height, running downwind.
     */
    private static void streak(Level level, RandomSource random, BlockPos floor, Direction wind)
    {
        var across = wind.getClockWise();
        double radius = GustWind.RADIUS;
        double back = random.nextDouble() * radius;
        double side = (random.nextDouble() * 2 - 1) * radius * 0.85;
        double height = 0.2 + random.nextDouble() * 2.2;
        double speed = STREAK_SPEED * (1 + (random.nextDouble() * 2 - 1) * STREAK_SPEED_SPREAD);
        level.addParticle(MonasteryContent.GUST_STREAK_PARTICLE,
                floor.getX() + 0.5 - wind.getStepX() * back + across.getStepX() * side,
                floor.getY() + height,
                floor.getZ() + 0.5 - wind.getStepZ() * back + across.getStepZ() * side,
                wind.getStepX() * speed, 0, wind.getStepZ() * speed);
    }

    private static boolean isWatched(Level level, double x, double y, double z)
    {
        for (var player : level.players())
        {
            if (player.distanceToSqr(x, y, z) < WATCH_RANGE * WATCH_RANGE)
                return true;
        }
        return false;
    }

    private static void sound(Level level, double x, double y, double z, SoundEvent event, float volume, float pitch)
    {
        level.playLocalSound(x, y, z, event, SoundSource.BLOCKS, volume, pitch, false);
    }
}
