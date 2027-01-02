package net.voxelindustry.voidheart.common.content.conquest.factory;

/** When a drum strikes, by the game time so that every line near beats as one. */
public final class Pace
{
    private static final int STRIKES = 3, IN_TICKS = 2 * ScoreDrumTile.BEAT;
    public static final  float QUICK = STRIKES * ScoreDrumTile.BEAT / (float) IN_TICKS;

    private Pace()
    {
    }

    public static boolean strikes(long gameTime, boolean quick)
    {
        return quick ? Math.floorMod(gameTime * STRIKES, IN_TICKS) < STRIKES : Math.floorMod(gameTime, ScoreDrumTile.BEAT) == 0;
    }

    public static int draws(int aTick, boolean quick)
    {
        return quick ? (aTick * STRIKES + 1) / 2 : aTick;
    }

    /** As if each beat were a second long. */
    public static double into(double since, boolean quick)
    {
        return quick ? since * QUICK : since;
    }
}
