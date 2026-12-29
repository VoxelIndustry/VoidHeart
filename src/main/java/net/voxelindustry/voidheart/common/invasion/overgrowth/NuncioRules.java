package net.voxelindustry.voidheart.common.invasion.overgrowth;

/**
 * How a Nuncio fights: its halo fills by itself and by what dies near it, and what it does next is picked by who it sees, how near they are and whether it
 * can walk to them. Pure.
 */
public final class NuncioRules
{
    /** What it is about: from which tick a move tells and by which it is over. */
    public enum Move
    {
        STANDS(0, 0), COMES(0, 50), GIVES(60, 84), LAYS(40, 56), BLESSES(30, 42), CLAPS(16, 32), LOBS(14, 28), FALLS(0, 96);

        public final int tells, ends;

        Move(int tells, int ends)
        {
            this.tells = tells;
            this.ends = ends;
        }
    }

    static final float  HEALTH = 360;
    static final double HEALTH_PER_MATE = 0.5;

    /** How many eggs its halo holds and starts with, how long until the next, how long that takes to swell and to ripen, in ticks. */
    public static final int EGGS = 12, STARTS = 3, LAYS_EVERY = 240, SWELLS = 40, RIPENS = 900;
    /** What an egg struck off it costs it. */
    static final float EGG_COSTS = 15;

    /** How near something has to die to get up again, in blocks, how long after, in ticks, as how many and how large. */
    static final double DOUBLES_WITHIN = 12;
    static final int    GETS_UP = 16, TWINS = 2;
    static final double HALF = 0.5;
    /** The most of its brood there are at once, how long one lasts, in ticks, and how it fares. */
    static final int    BROOD = 16, LASTS = 1200;
    static final float  HATCHLING_HEALTH = 6, BITES = 3;
    private static final float TWIN_SHARE = 1 / 3F, TWIN_MOST = 20;

    /** How long after the Choir the first one comes, in ticks. */
    public static final int FIRST = 1200;

    /** How far it sees, in blocks, and how far to either side of where its palms face, in degrees. */
    static final double SIGHT = 28;
    static final float  ASIDE = 65;
    /** How far it follows whoever struck it before it lets them be. */
    static final double LOSES = 44;

    /** How near its foe has to be for it to clap, bless and lay its hands on a creature near it, in blocks. */
    static final double CLAPS_AT = 2.8, BLESSES_AT = 18, LAYS_AT = 10, BOWS_AT = 2.4;
    /** How far before it a clap tells, how far to either side, and how hard. */
    static final double CLAP_FAR = 3.4, CLAP_WIDE = 1.9;
    static final float  CLAP = 14;
    /** How long each rests, in ticks. */
    static final int    CLAP_RESTS = 45, BLESS_RESTS = 360, LAY_RESTS = 200, LOB_RESTS = 50;
    /** How long a blessing stays on whoever it was given, in ticks, and how many hatchlings their blows shed for it. */
    public static final int BLESSED = 120;
    static final int    SHEDS = 3;
    /** How long it has to have been kept from its foe to lob eggs at them or, not seeing them, to mend, and how often and how much, in ticks. */
    static final int    KEPT = 200, MENDS_EVERY = 20;
    static final float  MENDS = 2;
    /** How long it goes on looking for somebody it can't see any more, in ticks. */
    static final int    FORGETS = 600;
    /** How long with nobody to go for until it mends too. */
    static final int    CALM = 400;

    /** How long after it fell the next comes, in ticks: 20 minutes. */
    static final int BACK = 24000;

    private NuncioRules()
    {
    }

    /**
     * What stands before it as it picks what to do.
     *
     * @param beside   how far off its foe is, in blocks
     * @param room     how many more of its brood there may be
     * @param creature whether there is one near it could lay its hands on
     */
    record Sight(boolean foe, boolean seen, boolean blessable, double beside, int kept, int eggs, int room, boolean creature)
    {
    }

    /** How long each still rests. */
    static final class Rests
    {
        int claps, blesses = 100, lays = 60, lobs;

        void tick()
        {
            claps = Math.max(0, claps - 1);
            blesses = Math.max(0, blesses - 1);
            lays = Math.max(0, lays - 1);
            lobs = Math.max(0, lobs - 1);
        }

        void after(Move move)
        {
            switch (move)
            {
                case CLAPS -> claps = CLAP_RESTS;
                case BLESSES -> blesses = BLESS_RESTS;
                case LAYS -> lays = LAY_RESTS;
                case LOBS -> lobs = LOB_RESTS;
                default ->
                {
                }
            }
        }
    }

    static Move next(Sight sight, Rests rests)
    {
        // It keeps a full halo for somebody to give it to
        if (sight.foe && sight.eggs >= EGGS && sight.room > 0)
            return Move.GIVES;
        if (sight.foe && sight.seen && sight.beside <= CLAPS_AT && rests.claps == 0)
            return Move.CLAPS;
        if (sight.foe && sight.seen && sight.kept >= KEPT && sight.eggs > 0 && rests.lobs == 0)
            return Move.LOBS;
        if (sight.foe && sight.seen && sight.blessable && sight.beside <= BLESSES_AT && rests.blesses == 0)
            return Move.BLESSES;
        if (sight.creature && rests.lays == 0)
            return Move.LAYS;
        return Move.STANDS;
    }

    /** Whether it mends: kept from a foe it can't see either, or long left alone. */
    static boolean mends(boolean foe, boolean seen, int kept, int calm)
    {
        return foe ? !seen && kept >= KEPT : calm >= CALM;
    }

    /** Whether a clap tells on somebody so far to its side, over it and ahead of it, in blocks. */
    static boolean claps(double aside, double over, double ahead, double wide)
    {
        return Math.abs(aside) <= CLAP_WIDE + wide && ahead > -wide && ahead <= CLAP_FAR + wide && level(over);
    }

    /** Whether its hands come to somebody so high over its foot, in blocks. */
    static boolean level(double over)
    {
        return over > -2 && over < 2.6;
    }

    /** Whether something so many degrees round from where its palms face is before them. */
    static boolean faces(float round)
    {
        return Math.abs(round) <= ASIDE;
    }

    /** The health of each of the two that get up. */
    static float twin(float most)
    {
        return Math.clamp(most * TWIN_SHARE, HATCHLING_HEALTH, TWIN_MOST);
    }

    /** How many more of its brood there may be. */
    static int room(int brood)
    {
        return Math.max(0, BROOD - brood);
    }

    /** Whether an egg as old as that shows its seams lit: those old enough, and every one once its halo is nearly full. */
    public static boolean ripe(float age, int eggs)
    {
        return age >= RIPENS || eggs >= EGGS - 2 && age >= SWELLS;
    }
}
