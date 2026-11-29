package net.voxelindustry.voidheart.common.content.atelier.mess;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * How the star chart breaks under the Kernacian Mess and how its broken tiles vent: pure, so both can be tested without a world. Tiles are
 * whole, cracked or broken, and only ever worsen in a fight.
 */
public final class MessFloor
{
    public static final int WHOLE = 0;
    public static final int CRACKED = 1;
    public static final int BROKEN = 2;

    public enum Vent
    {
        IDLE,
        HISS,
        JET
    }

    private MessFloor()
    {
    }

    /** @return by how many states each tile round a landing worsens, keyed by {@link #pack}: one out to three blocks, two right under it */
    public static Map<Long, Integer> landing(double x, double z)
    {
        var cracks = new LinkedHashMap<Long, Integer>();
        int reach = (int) Math.ceil(LEAP_CRACK_RADIUS);
        int tileX = (int) Math.floor(x), tileZ = (int) Math.floor(z);
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                double distance = Math.hypot(tileX + dx + 0.5 - x, tileZ + dz + 0.5 - z);
                if (distance <= LEAP_SHATTER_RADIUS)
                    cracks.put(pack(tileX + dx, tileZ + dz), 2);
                else if (distance <= LEAP_CRACK_RADIUS)
                    cracks.put(pack(tileX + dx, tileZ + dz), 1);
            }
        }
        return cracks;
    }

    public static int worsen(int state, int by)
    {
        return Math.min(BROKEN, state + by);
    }

    public static long pack(int x, int z)
    {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    public static int unpackX(long packed)
    {
        return (int) (packed >> 32);
    }

    public static int unpackZ(long packed)
    {
        return (int) packed;
    }

    /** @return where a broken tile is in its venting at a time, each tile on its own beat so the floor never jets all at once */
    public static Vent vent(int x, int z, long time)
    {
        int local = (int) Math.floorMod(time + offset(x, z), (long) VENT_PERIOD);
        if (local < VENT_HISS)
            return Vent.HISS;
        if (local < VENT_HISS + VENT_JET)
            return Vent.JET;
        return Vent.IDLE;
    }

    /** @return whether a jet scalds at a time, once every {@value AtelierBalance#VENT_DAMAGE_EVERY} ticks of it */
    public static boolean scalds(int x, int z, long time)
    {
        int local = (int) Math.floorMod(time + offset(x, z), (long) VENT_PERIOD);
        return local >= VENT_HISS && local < VENT_HISS + VENT_JET && (local - VENT_HISS) % VENT_DAMAGE_EVERY == 0;
    }

    /** @return where every broken tile is in the venting a landing forces on them all at once, so many ticks after it, or null once it's over */
    public static @Nullable Vent burst(long sinceLanding)
    {
        if (sinceLanding < 0 || sinceLanding >= VENT_HISS + VENT_JET)
            return null;
        return sinceLanding < VENT_HISS ? Vent.HISS : Vent.JET;
    }

    /** @return whether the forced jets scald so many ticks after the landing */
    public static boolean burstScalds(long sinceLanding)
    {
        return burst(sinceLanding) == Vent.JET && (sinceLanding - VENT_HISS) % VENT_DAMAGE_EVERY == 0;
    }

    /** @return whether a tile starts its hiss at a time, when it puffs and sounds its warning */
    public static boolean startsHiss(int x, int z, long time)
    {
        return Math.floorMod(time + offset(x, z), (long) VENT_PERIOD) == 0;
    }

    private static int offset(int x, int z)
    {
        int hash = x * 73856093 ^ z * 19349663;
        return Math.floorMod(hash ^ hash >>> 13, VENT_PERIOD);
    }
}
