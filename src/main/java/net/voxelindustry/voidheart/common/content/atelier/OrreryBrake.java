package net.voxelindustry.voidheart.common.content.atelier;

import net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance;

/** How the Great Orrery slows to a stand as the hall's alarm runs and picks its pace up again after: pure, so it can be tested without a world. */
final class OrreryBrake
{
    /** How long it takes to come to a stand while the alarm runs, and to be back at its pace once let go. */
    static final int BRAKE_TICKS = AtelierBalance.ALARM_TICKS, RELEASE_TICKS = 40;

    private OrreryBrake()
    {
    }

    /** @return how far the brake bites, from 0 to 1, so many ticks after it was put on or let go from a bite */
    static float bite(float from, boolean on, float ticks)
    {
        return Math.clamp(from + Math.max(0, ticks) / (on ? BRAKE_TICKS : -RELEASE_TICKS), 0, 1);
    }

    /** @return the ticks of turning lost in that time: the bite, changing evenly until it is full or gone, added up */
    static float lost(float from, boolean on, float ticks)
    {
        float over = Math.max(0, ticks);
        float changing = Math.min(over, on ? (1 - from) * BRAKE_TICKS : from * RELEASE_TICKS);
        return (from + bite(from, on, changing)) / 2 * changing + (on ? over - changing : 0);
    }
}
