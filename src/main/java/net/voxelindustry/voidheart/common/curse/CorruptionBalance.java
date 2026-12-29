package net.voxelindustry.voidheart.common.curse;

/**
 * The numbers behind corruption and curses. Ceilings line up with the strain the body rites bear (10, 25, 45, 65, 85, and 10 more per Meat Proxy), so
 * each depth is safe once outgrown and bites one step before. The Underway bites until the last proxy, and the atelier bites even the 115 a player bears
 * with every rite and three proxies.
 */
public final class CorruptionBalance
{
    /** Minutes any depth takes to fill from nothing to its ceiling. */
    public static final int FILL_MINUTES = 20;

    /** Void dungeons by difficulty, 1 to 5. */
    public static final VoidDepth[] DUNGEONS = {
            VoidDepth.filling("dungeon_1", 20),
            VoidDepth.filling("dungeon_2", 30),
            VoidDepth.filling("dungeon_3", 40),
            VoidDepth.filling("dungeon_4", 50),
            VoidDepth.filling("dungeon_5", 60)
    };
    public static final VoidDepth DAEDALUS  = VoidDepth.filling("daedalus", 75);
    public static final VoidDepth MAUSOLEUM = VoidDepth.filling("mausoleum", 80);
    public static final VoidDepth SANCTUM   = VoidDepth.filling("sanctum", 90);
    public static final VoidDepth UNDERWAY  = VoidDepth.filling("underway", 110);
    public static final VoidDepth ATELIER   = VoidDepth.filling("kernacian_atelier", Corruption.MAX);
    public static final VoidDepth SEEP      = VoidDepth.holding("seep", 100);
    /** The Shores fill the whole gauge at twice every other depth's pace. */
    public static final int       SHORES_FILL_MINUTES = FILL_MINUTES / 2;
    public static final VoidDepth SHORES    = new VoidDepth("shores", Corruption.MAX, (float) Corruption.MAX / SHORES_FILL_MINUTES);
    /** The palatine halls fill it as fast. */
    public static final VoidDepth PALATINE  = new VoidDepth("palatine", Corruption.MAX, SHORES.perMinute());
    // A breach's flesh, its own or an infestation's, standing in the overworld: a little deeper than the deepest dungeon at first, deepening as the
    // breach calls its sky tear, its tentacle descends and the harvest starts, until it is as deep as a sanctum
    public static final VoidDepth BREACH         = VoidDepth.filling("breach", 64);
    public static final VoidDepth BREACH_CALL    = VoidDepth.filling("breach_call", 75);
    public static final VoidDepth BREACH_DESCENT = VoidDepth.filling("breach_descent", 80);
    public static final VoidDepth BREACH_HARVEST = VoidDepth.filling("breach_harvest", 90);
    // Anywhere under a gathering breach's overcast, flesh or not, as deep as a middling dungeon, and deeper once its sky tear is called
    public static final VoidDepth OVERCAST        = VoidDepth.filling("overcast", 40);
    public static final VoidDepth OVERCAST_CALLED = VoidDepth.filling("overcast_called", 50);
    /** Within a keep's walls, as deep as standing on flesh, and deeper in its top chamber by the tear. */
    public static final VoidDepth KEEP         = VoidDepth.filling("keep", 64);
    public static final VoidDepth KEEP_CHAMBER = VoidDepth.filling("keep_chamber", 85);

    /** Standing in an overgrowth's Verdure, as deep as a breach's flesh, and deeper as it takes more kinds. */
    public static final VoidDepth VERDURE         = VoidDepth.filling("verdure", 64);
    public static final VoidDepth VERDURE_ORCHARD = VoidDepth.filling("verdure_orchard", 75);
    public static final VoidDepth VERDURE_CHOIR   = VoidDepth.filling("verdure_choir", 80);
    public static final VoidDepth VERDURE_EDEN    = VoidDepth.filling("verdure_eden", 90);

    /** How fast corruption falls away out of the void's reach, so a full gauge empties in a little over two hours of play. */
    public static final float FADE_PER_MINUTE = 1;

    public static final int   ROLL_INTERVAL_TICKS = 30 * 20;
    public static final int   COOLDOWN_TICKS      = 5 * 60 * 20;
    /** The chance of a strike at each roll, barely past what the player bears, and once past it by {@link #FULL_EXCESS} or more. */
    public static final float STRIKE_CHANCE_BARELY = 0.03F;
    public static final float STRIKE_CHANCE_FULL   = 0.15F;
    public static final int   FULL_EXCESS          = 30;
    /** Lying down is a single roll for the curse that waits for a bed, so it weighs this many ordinary rolls, up to {@link #BED_CHANCE_CAP}. */
    public static final float BED_ROLLS      = 3;
    public static final float BED_CHANCE_CAP = 0.45F;
    /** How far from its grade a curse can still be picked, fading out linearly. */
    public static final int   GRADE_BAND = 25;

    /** How close under what the player bears corruption must come before the void whispers that it nears. */
    public static final int STRAIN_NEAR_MARGIN = 8;
    /** How far back under a line corruption must fall before crossing it again whispers again. */
    public static final int STRAIN_SLACK       = 2;

    private CorruptionBalance()
    {
    }
}
