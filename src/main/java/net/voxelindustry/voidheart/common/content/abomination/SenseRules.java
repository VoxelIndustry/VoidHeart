package net.voxelindustry.voidheart.common.content.abomination;

/** What a creature's eyes and ears take in, pure so each sense's reach is tested without a level. A range of 0 is a sense it lacks. */
public final class SenseRules
{
    public static final int NO_FIGHT = -1;

    private SenseRules()
    {
    }

    public static boolean senses(double distance, double sightRange, boolean inSight, double hearingRange, boolean noisy)
    {
        return sightRange > 0 && inSight && distance <= sightRange || hearingRange > 0 && noisy && distance <= hearingRange;
    }

    public static boolean noisy(boolean sprinting, double blocksPerTick, int ticksSinceFight)
    {
        return sprinting || blocksPerTick > AbominationBalance.HEARD_SPEED
               || ticksSinceFight != NO_FIGHT && ticksSinceFight <= AbominationBalance.HEARD_FIGHT_TICKS;
    }
}
