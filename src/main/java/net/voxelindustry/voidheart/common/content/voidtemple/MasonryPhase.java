package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Phasing masonry's clock, as a pure function of its patch and the game time: solid a while, then fading and flickering for {@link #FADING_TICKS}, then
 * gone for {@link #GONE_TICKS}, then back. Unlike the other themes' floors, it always returns.
 */
public final class MasonryPhase
{
    public enum Phase implements StringRepresentable
    {
        SOLID,
        FADING,
        GONE;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final int MIN_SOLID_TICKS = 160;
    public static final int SOLID_SPREAD_TICKS = 121;
    public static final int FADING_TICKS = 40;
    public static final int GONE_TICKS = 80;

    private static final long SALT = 0x5ADE_0FF5L;

    private MasonryPhase()
    {
    }

    public static long seed(BlockPos pos)
    {
        return TempleClock.patchSeed(pos, SALT);
    }

    private static int solidTicks(long seed)
    {
        return TempleClock.spread(seed, MIN_SOLID_TICKS, SOLID_SPREAD_TICKS);
    }

    public static int period(long seed)
    {
        return solidTicks(seed) + FADING_TICKS + GONE_TICKS;
    }

    public static Phase phase(long seed, long gameTime)
    {
        int ticks = TempleClock.ticksInto(seed, gameTime, period(seed)) - solidTicks(seed);
        if (ticks < 0)
            return Phase.SOLID;
        return ticks < FADING_TICKS ? Phase.FADING : Phase.GONE;
    }

    /**
     * How many ticks until the masonry next goes, zero on the tick it does.
     */
    public static int ticksUntilGone(long seed, long gameTime)
    {
        int period = period(seed);
        int into = TempleClock.ticksInto(seed, gameTime, period);
        return Math.floorMod(solidTicks(seed) + FADING_TICKS - into, period);
    }
}
