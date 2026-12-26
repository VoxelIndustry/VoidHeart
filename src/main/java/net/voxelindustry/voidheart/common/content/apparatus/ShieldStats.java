package net.voxelindustry.voidheart.common.content.apparatus;

import java.util.Optional;
import java.util.Set;

/**
 * What an apparatus gives with its components in place.
 *
 * @param regenPerTick points refilled each tick once the wait is over
 * @param grudge       whether a Grudge Ward is set, warding the kind of hit that last broke the shield
 * @param underFire    the share of its refill it keeps while it waits after a hit, unless the hit broke it
 */
public record ShieldStats(float capacity, float regenPerTick, int delayTicks, Set<WardKind> wards, Optional<BreakEffect> breakEffect, boolean grudge, float underFire)
{
    public ShieldStats(float capacity, float regenPerTick, int delayTicks, Set<WardKind> wards, Optional<BreakEffect> breakEffect)
    {
        this(capacity, regenPerTick, delayTicks, wards, breakEffect, false);
    }

    public ShieldStats(float capacity, float regenPerTick, int delayTicks, Set<WardKind> wards, Optional<BreakEffect> breakEffect, boolean grudge)
    {
        this(capacity, regenPerTick, delayTicks, wards, breakEffect, grudge, 0);
    }

    public static final int   MIN_DELAY_TICKS = 20;
    /** What a warded hit costs the shield, against what it would cost unwarded. */
    public static final float WARD_COST       = 0.5F;
    /** A broken shield waits this much longer than the usual delay before it comes back. */
    public static final float BROKEN_DELAY_SCALE = 1.5F;

    public int brokenDelayTicks()
    {
        return Math.round(delayTicks * BROKEN_DELAY_SCALE);
    }

    public ShieldStats withRegen(float regen)
    {
        return new ShieldStats(capacity, regen, delayTicks, wards, breakEffect, grudge, underFire);
    }

    public ShieldStats refillingUnderFire(float share)
    {
        return new ShieldStats(capacity, regenPerTick, delayTicks, wards, breakEffect, grudge, share);
    }
}
