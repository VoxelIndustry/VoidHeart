package net.voxelindustry.voidheart.common.content.trawler.visitation;

/**
 * The visitations' numbers, guesses to tune in play.
 */
public final class VisitationBalance
{
    /** Followers that come with a head for one defender, and how many more for each past the first. */
    public static final int FOLLOWERS              = 3;
    public static final int FOLLOWERS_PER_DEFENDER = 2;
    /** The head's health and blows grow by these shares for each depth past the first. */
    public static final double HEAD_HEALTH_PER_DEPTH = 0.3;
    public static final double HEAD_DAMAGE_PER_DEPTH = 0.2;
    /** A head slain swells its haul's harvest by this share of its knowledge and insights. */
    public static final double HARVEST_SHARE = 0.25;
    /** Epiphanies given to each player who fought a head that was slain. */
    public static final int EPIPHANIES = 1;

    private VisitationBalance()
    {
    }
}
