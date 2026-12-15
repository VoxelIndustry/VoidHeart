package net.voxelindustry.voidheart.common.invasion.keep.apostle;

/**
 * What the Apostle does as its health falls, and how its court's doubles show their faces. Pure.
 * <p>
 * Its fight goes by thirds, each part kept once begun: the false court from the start, the hall's unmaking from two thirds of its health, and fervour from
 * one third.
 */
public final class ApostleFight
{
    public static final int COURT    = 1;
    public static final int UNMAKING = 2;
    public static final int FERVOUR  = 4;

    private ApostleFight()
    {
    }

    /**
     * The parts of its fight under way at a share of its health, given those already begun, which never stop.
     *
     * @param health its health over its most, from 0 to 1
     */
    public static int parts(double health, int begun)
    {
        int parts = begun | COURT;
        if (health <= 2 / 3D)
            parts |= UNMAKING;
        if (health <= 1 / 3D)
            parts |= FERVOUR;
        return parts;
    }

    /**
     * The face one of its doubles turns forward while the real one turns another: each a different face from the real one's and from each other's, so
     * the face is the only tell.
     *
     * @param which which of a player's doubles, from 0
     */
    public static int doubleFace(int real, int which)
    {
        return Math.floorMod(real + 1 + which, ApostleBalance.FACES);
    }

    /** How long until its next face turns forward, from a roll. */
    public static int faceTurnIn(long roll)
    {
        return ApostleBalance.FACE_TURN_MIN + (int) Math.floorMod(roll, (long) (ApostleBalance.FACE_TURN_MAX - ApostleBalance.FACE_TURN_MIN + 1));
    }

    /**
     * Where the real one stands after casting its court, among the hall's spots, and where each of a player's doubles stands: never on the real one's,
     * nor two on one.
     *
     * @return the spot of the real one first, then each double's
     */
    public static int[] courtSpots(int spots, int doubles, long roll)
    {
        int real = (int) Math.floorMod(roll, (long) spots);
        int[] placed = new int[Math.min(doubles, spots - 1) + 1];
        placed[0] = real;
        for (int at = 1; at < placed.length; at++)
            placed[at] = (real + at) % spots;
        return placed;
    }
}
