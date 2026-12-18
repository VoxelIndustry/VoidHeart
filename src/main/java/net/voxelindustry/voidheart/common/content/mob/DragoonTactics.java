package net.voxelindustry.voidheart.common.content.mob;

/**
 * How a Kernacian Dragoon keeps a party's fight moving rather than kicking whoever crowds it forever. It kicks a few times in a row at most, then is
 * winded: its kick rests while it vents steam to throw back whoever crowds it and turns its beam on someone standing off, a quarry other than its
 * target if need be. Nor does it chase one player for long, turning to whoever it has chased least lately. A party of one finds it as it always was.
 * Pure, so it can be tested without a world.
 */
public final class DragoonTactics
{
    /** Kicks it throws in a row, with no beam or vent between, before it is winded. */
    public static final int KICK_STREAK = 3;
    /** How long its kick rests once it is winded, so its beam and vent come round. */
    public static final int WINDED_TICKS = 90;
    /** How far its vent reaches, and how many foes that close make a crowd worth venting at. */
    public static final double VENT_REACH = 4.5;
    public static final int VENT_CROWD = 2;
    public static final int VENT_WINDUP_TICKS = 12;
    public static final int VENT_COOLDOWN_TICKS = 240;
    public static final float VENT_DAMAGE = 8;
    public static final double VENT_POWER = 2.5;
    /** How soon its beam may come after a vent, opening on the foes it has thrown back. */
    public static final int BEAM_AFTER_VENT = 10;
    /** The longest it chases one player of a party before turning to another. */
    public static final int QUARRY_HOLD_TICKS = 20 * 10;
    /** How long it keeps after the player it turned to before whoever hurts it most may draw it back. */
    public static final int QUARRY_FOCUS_TICKS = 20 * 6;

    private DragoonTactics()
    {
    }

    /** Whether the kick it just threw winds it. */
    public static boolean winds(int streak, int party)
    {
        return DragoonPace.fightsParty(party) && streak >= KICK_STREAK;
    }

    /**
     * Whether it vents at the foes round it: against a party, once a crowd stands in reach while its kick rests, or its target hugs it too close for
     * its beam while its kick rests.
     */
    public static boolean vents(int party, int crowded, boolean kickResting, boolean targetTooCloseToBeam)
    {
        return DragoonPace.fightsParty(party) && kickResting && (crowded >= VENT_CROWD || targetTooCloseToBeam && crowded >= 1);
    }

    /** Whether it has chased its target long enough to turn to another of a party. */
    public static boolean tiresOfQuarry(long chasedFor, int party, int others)
    {
        return DragoonPace.fightsParty(party) && others > 0 && chasedFor >= QUARRY_HOLD_TICKS;
    }

    /**
     * Picks whom it turns to: whoever it has chased least lately, the nearest among those alike.
     *
     * @param lastChased the tick it last chased each candidate, {@link Long#MIN_VALUE} for never
     * @param distances  how far each candidate stands
     * @return the index of the candidate it turns to, or -1 for none
     */
    public static int nextQuarry(long[] lastChased, double[] distances)
    {
        int best = -1;
        for (int index = 0; index < lastChased.length; index++)
        {
            if (best < 0 || lastChased[index] < lastChased[best] || lastChased[index] == lastChased[best] && distances[index] < distances[best])
                best = index;
        }
        return best;
    }

    /**
     * Picks whom its beam opens on: its target when it stands in the beam's band, else whoever in the band it has beamed least lately, the furthest
     * among those alike, so a player hanging back is no safer than one at its feet.
     *
     * @param targetInBand whether its target stands in the beam's band and sight
     * @param lastBeamed   the tick it last beamed each other foe in the band, {@link Long#MIN_VALUE} for never
     * @param distances    how far each of them stands
     * @return -1 for its target, the index of another foe, or -2 for none
     */
    public static int beamMark(boolean targetInBand, long[] lastBeamed, double[] distances)
    {
        if (targetInBand)
            return -1;
        int best = -2;
        for (int index = 0; index < lastBeamed.length; index++)
        {
            if (best < 0 || lastBeamed[index] < lastBeamed[best] || lastBeamed[index] == lastBeamed[best] && distances[index] > distances[best])
                best = index;
        }
        return best;
    }
}
