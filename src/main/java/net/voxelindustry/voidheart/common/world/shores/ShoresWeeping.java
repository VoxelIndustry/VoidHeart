package net.voxelindustry.voidheart.common.world.shores;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * The Weeping, each dominion's black rain, on a clock of its own read from the seed and the game time. Time is cut into twenty-minute spells, and in each
 * the rain begins within its first five minutes and falls two to four, so one rain starts fifteen to twenty-five minutes after the last and never runs into
 * the next. Pure, so the server and every client agree on where it rains.
 */
public final class ShoresWeeping
{
    public static final int MINUTE = ShoresTide.MINUTE;

    /** One rain falls in each spell. */
    public static final int SPELL        = 20 * MINUTE;
    /** How late in its spell a rain may begin. */
    public static final int START_SPREAD = 5 * MINUTE;
    public static final int LEAST        = 2 * MINUTE;
    public static final int MOST         = 4 * MINUTE;

    /** How long the rain takes to set in and to clear, for what the eye and ear take of it. */
    public static final int EASE = 10 * 20;

    private static final byte[] DOMAIN = "voidheart:shores_weeping".getBytes(StandardCharsets.UTF_8);

    private ShoresWeeping()
    {
    }

    /** The key the rain's clock runs from, worked out from the world's seed one way, so clients can be given it without the seed. */
    public static long key(long seed)
    {
        try
        {
            var digest = MessageDigest.getInstance("SHA-256");
            digest.update(DOMAIN);
            digest.update(ByteBuffer.allocate(Long.BYTES).putLong(seed).array());
            return ByteBuffer.wrap(digest.digest()).getLong();
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("Every Java platform has SHA-256", e);
        }
    }

    /** When the rain of a spell begins and ends, as game times, end exclusive. */
    public static long[] rain(long key, int dominion, long spell)
    {
        long hash = mix(key ^ (dominion * 0x9E3779B97F4A7C15L) ^ (spell * 0xC2B2AE3D27D4EB4FL));
        long start = spell * SPELL + Math.floorMod(hash, (long) START_SPREAD);
        long length = LEAST + Math.floorMod(hash >>> 32, (long) (MOST - LEAST + 1));
        return new long[] { start, start + length };
    }

    /** The rain falling over a dominion at a time, or the next one to fall there. */
    public static long[] around(long key, int dominion, long time)
    {
        long spell = Math.floorDiv(time, SPELL);
        var rain = rain(key, dominion, spell);
        return time < rain[1] ? rain : rain(key, dominion, spell + 1);
    }

    public static boolean weeping(long key, int dominion, long time)
    {
        var rain = around(key, dominion, time);
        return time >= rain[0] && time < rain[1];
    }

    /** How hard it rains, 0 when dry to 1 once set in, easing over {@link #EASE} at either end. */
    public static float strength(long key, int dominion, double time)
    {
        var rain = around(key, dominion, (long) Math.floor(time));
        double in = (time - rain[0]) / EASE;
        double out = (rain[1] - time) / EASE;
        return (float) Math.clamp(Math.min(in, out), 0, 1);
    }

    /**
     * How hard it rains when review has called a rain from {@code from} to {@code until}, or ended one there. Within that window, easing included, the
     * review's rain falls in place of the clock's; a rain of the clock's that would overlap the window does not fall at all, so a stopped rain stays
     * stopped. With {@code until} at or before {@code from}, the clock alone decides.
     */
    public static float strength(long key, int dominion, double time, long from, long until)
    {
        return strength(key, dominion, time, from, until, Long.MIN_VALUE);
    }

    /** {@link #strength(long, int, double, long, long)}, with the clock's rain held off until {@code calmUntil}; review's still falls. */
    public static float strength(long key, int dominion, double time, long from, long until, long calmUntil)
    {
        boolean called = until > from;
        if (called && time >= from - EASE && time < until + EASE)
            return (float) Math.clamp(Math.min((time - from) / EASE, (until - time) / EASE), 0, 1);
        if (time < calmUntil)
            return 0;
        if (!called)
            return strength(key, dominion, time);
        var rain = around(key, dominion, (long) Math.floor(time));
        if (rain[0] < until + EASE && rain[1] > from - EASE)
            return 0;
        return strength(key, dominion, time);
    }

    /**
     * The window that ends a rain falling at {@code strength} now, easing it out from where it stands, and holding off any rain of the clock's it
     * overlaps.
     */
    public static long[] stop(long now, float strength)
    {
        long until = now + Math.round(strength * EASE);
        return new long[] { now - EASE, until };
    }

    private static long mix(long value)
    {
        value = (value ^ (value >>> 33)) * 0xFF51AFD7ED558CCDL;
        value = (value ^ (value >>> 33)) * 0xC4CEB9FE1A85EC53L;
        return value ^ (value >>> 33);
    }
}
