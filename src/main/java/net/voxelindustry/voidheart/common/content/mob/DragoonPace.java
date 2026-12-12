package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.util.Mth;

/**
 * How a Kernacian Dragoon stands up to a party beyond its health: it walks faster, beams and kicks more often, and once two or more fight it, its beam
 * drags across from its target to another of them, and its kick sweeps everyone in reach. A party of one finds it as it always was. Pure, so it can be
 * tested without a world.
 */
public final class DragoonPace
{
    /** Share of its health it gains for each player past the first who fights it. */
    public static final double HEALTH_PER_MATE = 0.75;
    /** Share of its walking speed it gains for each player past the first, up to {@link #MAX_SPEED}. */
    public static final double SPEED_PER_MATE = 0.1;
    public static final double MAX_SPEED = 1.3;
    /** Share faster its beam and kick come round for each player past the first, never quicker than their floors. */
    public static final double TEMPO_PER_MATE = 0.3;
    public static final int MIN_BEAM_COOLDOWN = 70;
    public static final int MIN_KICK_COOLDOWN = 20;
    /** How far into its firing a sweeping beam leaves its target for another. */
    public static final int SWEEP_AFTER_TICKS = VoidFireBeam.FIRE_TICKS / 3;
    /** How fast a sweeping beam turns, quicker than it follows one target, so it crosses the party rather than chases. */
    public static final double SWEEP_TURN = Math.toRadians(4.5);
    /** The widest a sweep turns from its target to another, so it never swings round behind itself. */
    public static final double MAX_SWEEP_ANGLE = Math.toRadians(110);

    private DragoonPace()
    {
    }

    /** What its walking speed is multiplied by against a party of this size. */
    public static double speedMultiplier(int party)
    {
        return Math.min(MAX_SPEED, 1 + SPEED_PER_MATE * mates(party));
    }

    /** The ticks between its beams against a party of this size. */
    public static int beamCooldown(int base, int party)
    {
        return Math.max(Math.min(base, MIN_BEAM_COOLDOWN), Mth.ceil(base / tempo(party)));
    }

    /** The ticks between its kicks against a party of this size. */
    public static int kickCooldown(int base, int party)
    {
        return Math.max(Math.min(base, MIN_KICK_COOLDOWN), Mth.ceil(base / tempo(party)));
    }

    /** Whether it turns its beam across the party and kicks everyone in reach. */
    public static boolean fightsParty(int party)
    {
        return party >= 2;
    }

    /** Whether a sweeping beam turns to its second mark at this tick of its run, counted as {@link VoidFireBeam} counts. */
    public static boolean sweepsAt(int ticks)
    {
        return ticks > VoidFireBeam.CHARGE_TICKS + SWEEP_AFTER_TICKS;
    }

    /**
     * Picks whom a sweep turns to: the mark furthest round from its target within {@link #MAX_SWEEP_ANGLE}, so the beam crosses whoever stands between.
     *
     * @param angles the angle from its target to each other mark, in radians
     * @return the index of the mark it turns to, or -1 for none
     */
    public static int sweepMark(double[] angles)
    {
        int best = -1;
        for (int index = 0; index < angles.length; index++)
        {
            if (angles[index] <= MAX_SWEEP_ANGLE && (best < 0 || angles[index] > angles[best]))
                best = index;
        }
        return best;
    }

    private static double tempo(int party)
    {
        return 1 + TEMPO_PER_MATE * mates(party);
    }

    private static int mates(int party)
    {
        return Math.max(1, party) - 1;
    }
}
