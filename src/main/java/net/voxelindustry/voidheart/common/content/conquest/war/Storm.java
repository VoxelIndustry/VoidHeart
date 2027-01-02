package net.voxelindustry.voidheart.common.content.conquest.war;

/** Whether something that could take the landing is on its way there, or on it already. */
public enum Storm
{
    NONE,
    COMES,
    BREAKS;

    static final class Watch
    {
        private static final int LONG_AGO = -WarBalance.WARNS_EVERY;

        Storm storm    = NONE;
        int   warnedAt = LONG_AGO;
        int   warnings;

        /** @return whether a storm that had broken on it was thrown back just now, by how strong those on it and those come or coming for it are */
        boolean look(int second, double ours, double theirs, boolean here)
        {
            var before = storm;
            boolean dire = theirs > ours * (before == NONE ? WarBalance.OUTWEIGHS : WarBalance.THROWN_BACK);
            storm = theirs <= 0 || !dire ? NONE : here ? BREAKS : COMES;
            if (storm != NONE && second - warnedAt >= WarBalance.WARNS_EVERY)
            {
                warnedAt = second;
                warnings++;
            }
            return before == BREAKS && storm == NONE;
        }
    }
}
