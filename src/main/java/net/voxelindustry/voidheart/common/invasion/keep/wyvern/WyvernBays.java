package net.voxelindustry.voidheart.common.invasion.keep.wyvern;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;

/**
 * The bays of a keep's hangar, each building a Wyvern and sending it out. A keep remembers each bay as one number: {@link #NEVER} until its first build
 * begins, {@link #FLYING} while its Wyvern is out, or the game time its build began plus {@link #BUILDING}, a bias large enough that a build set to have begun before the world's first tick
 * still reads as one. A downed Wyvern's bay begins building it again at
 * once. Pure, so it is unit tested; {@link KeepWyverns} runs it.
 */
public final class WyvernBays
{
    public static final long NEVER    = 0;
    public static final long FLYING   = 1;
    public static final long BUILDING = 1L << 40;

    private WyvernBays()
    {
    }

    /** How many bays build and fly at a stage with so many outposts standing: none before the hangar, two, and one more for each two outposts. */
    public static int due(KeepStage stage, int outposts)
    {
        if (stage.compareTo(KeepStage.HANGAR) < 0)
            return 0;
        return Math.min(WyvernBalance.MOST, WyvernBalance.FIRST + Math.max(0, outposts) / 2);
    }

    /** The number to remember for a bay whose build begins at a time. */
    public static long building(long now)
    {
        return now + BUILDING;
    }

    public static boolean isBuilding(long state)
    {
        return state > FLYING;
    }

    /** How far its build has come, from 0 as it begins to 1 once whole; a flying bay is whole, one never begun empty. */
    public static float built(long state, long now)
    {
        if (state == FLYING)
            return 1;
        if (!isBuilding(state))
            return 0;
        return Mth.clamp((now - (state - BUILDING)) / (float) WyvernBalance.BUILD_TICKS, 0, 1);
    }

    /** Whether a bay's Wyvern is whole and may fly out. */
    public static boolean ready(long state, long now)
    {
        return isBuilding(state) && now - (state - BUILDING) >= WyvernBalance.BUILD_TICKS;
    }

    /**
     * What a bay is to remember now: a bay among those due, never begun, begins building once the hangar has risen. Others are left as they are, so a bay
     * past those due, as outposts fall, finishes what it began but is not built again once downed.
     */
    public static long settle(long state, int bay, int due, boolean hangarRisen, long now)
    {
        if (state == NEVER && hangarRisen && bay < due)
            return building(now);
        return state;
    }

    /** What a bay remembers once its Wyvern is downed: building it again from now, if it is still due, or nothing more. */
    public static long downed(int bay, int due, long now)
    {
        return bay < due ? building(now) : NEVER;
    }
}
