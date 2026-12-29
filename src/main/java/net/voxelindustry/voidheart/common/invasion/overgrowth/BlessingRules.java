package net.voxelindustry.voidheart.common.invasion.overgrowth;

/** What a creature under a {@link Blessing} gives whoever laid it on it. Pure. */
public final class BlessingRules
{
    /** How long a blessing lies on a creature, and how long those that get up out of it last, in ticks. */
    public static final int BLESSED = 200, LASTS = 400;
    /** The harm of a twin's blow, as a share of its kind's, and at least and at most. */
    private static final double SHARE = 0.5;
    private static final float  LEAST = 3, MOST = 8;
    /** For how long whoever its lender struck, or was struck by, is a foe whatever they are, in ticks. */
    static final int    GRUDGE = 100;
    /** How far a twin looks for a foe, and how far from its lender it stands with none, in blocks. */
    static final double SEES = 20, KEEPS_BY = 3.5;

    private BlessingRules()
    {
    }

    /** @param kinds what a blow of its kind's deals, 0 for one that never strikes */
    public static float blow(double kinds)
    {
        return Math.clamp((float) (kinds * SHARE), LEAST, MOST);
    }

    /**
     * Whether something is a foe of whoever a twin is lent to. Whoever they fight always is; a creature that is slow to anger only once it hunts them or
     * theirs.
     *
     * @param fought  whether its lender struck them lately, or was struck by them
     * @param hunting whether it is after its lender or theirs
     * @param hostile whether its kind is
     * @param slow    whether its kind leaves be whoever leaves it be
     */
    static boolean foe(boolean fought, boolean hunting, boolean hostile, boolean slow)
    {
        return fought || hunting || hostile && !slow;
    }
}
