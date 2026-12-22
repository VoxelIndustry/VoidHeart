package net.voxelindustry.voidheart.common.invasion.keep;

/**
 * The keep invasion's numbers. The stage times are drafts for a pace run to tune.
 */
public final class KeepBalance
{
    /**
     * The part of a breaking node's taint that players who have entered the Underway must hold between them for it to break as a keep.
     */
    public static final double UNDERWAY_SHARE = 0.25;
    /**
     * How often a node that qualifies breaks as a keep rather than flesh.
     */
    public static final double KEEP_CHANCE = 0.5;

    /**
     * Minutes of loaded time from the break at which each stage stands, in {@link KeepStage} order after the keep itself.
     */
    public static final double CURTAIN_MINUTES  = 40;
    public static final double ARMAMENT_MINUTES = 80;
    public static final double CITY_MINUTES     = 120;
    public static final double HANGAR_MINUTES   = 225;

    /**
     * How fast a keep's clock runs with its ground unloaded, against loaded.
     */
    public static final double UNLOADED_PACE = 0.125;
    /**
     * How much faster each standing outpost runs its keep's clock.
     */
    public static final double OUTPOST_QUICKENING = 0.1;
    /**
     * Minutes of its clock between a keep's outposts, from its hangar on, and how many stand at most. Paced so the four stand about an hour and a half
     * after the hangar, loaded, rather than within its first forty minutes.
     */
    public static final double OUTPOST_EVERY = 30;
    public static final int    OUTPOST_MOST  = 4;
    /** How far from the tear an outpost rises, and how far round from another it must stand, in degrees. */
    public static final int    OUTPOST_NEAR  = 112;
    public static final int    OUTPOST_FAR   = 144;
    public static final double OUTPOST_APART = 60;

    /**
     * How long after a post's troop falls the keep mans it again, and how long it waits between manning one fallen post and the next.
     */
    public static final int REMAN_TICKS     = 20 * 60 * 3;
    public static final int REMAN_GAP_TICKS = 20 * 20;
    /**
     * How near a player must stand, seeing a post, for the keep to hold off manning it again.
     */
    public static final double REMAN_UNSEEN = 32;

    /** How far a ballista on its tower sees, and how steeply it can lay down or up, in degrees. */
    public static final double BALLISTA_RANGE   = 48;
    public static final double BALLISTA_DOWN    = 70;
    public static final double BALLISTA_UP      = 50;
    /** From laying on someone to loosing: the line follows them, then holds still for the last of it. */
    public static final int    BALLISTA_LAY     = 30;
    public static final int    BALLISTA_LOCK    = 8;
    /** Between one bolt and its next lay, winding the arms back. */
    public static final int    BALLISTA_WIND    = 60;
    /** How far it turns on its pivot a tick, in degrees. */
    public static final float  BALLISTA_TURN    = 9;
    public static final double BOLT_SPEED       = 3.2;
    public static final float  BOLT_DAMAGE      = 16;
    public static final double BOLT_THROW       = 1.4;
    /** How long a bolt stands in what it struck. */
    public static final int    BOLT_STUCK_TICKS = 60;

    /** How far the keep's void-fire turret reaches from its height, and how steeply down or up it turns, in degrees. */
    public static final double TURRET_RANGE = 56;
    public static final double TURRET_DOWN  = 80;
    public static final double TURRET_UP    = 40;
    /** Between the end of one beam and the next charge. */
    public static final int    TURRET_REST  = 120;

    /** How near a glebe's head must stand for a sortie's troop it struck to hew it, how long it keeps at them, and its time between blows and their reach. */
    public static final double HEW_RANGE = 4;
    public static final int    HEW_TICKS = 100;
    public static final int    HEW_BLOW  = 20;
    public static final double HEW_REACH = 2.5;
    /** How often a siege ram crushes the glebe it rolls over. */
    public static final int    RAM_CRUSH_EVERY = 4;

    /** How far from its tear a keep's sorties go, by stage: none before its armaments. */
    public static final int[] REACH_BY_STAGE = { 32, 64, 96, 128, 192 };
    /** Between one sortie's setting out and the next's, and how long someone must stay in reach before the first. */
    public static final int SORTIE_EVERY  = 20 * 60 * 4;
    public static final int SORTIE_NOTICE = 20 * 20;
    /** How long after it set out a sortie's troops still out are taken back wherever they are, so a keep whose count of them went astray sends again. */
    public static final int SORTIE_LASTS  = 20 * 60 * 6;
    /** How long a sortie marches before it fights where it is, how long it fights, and when anyone still out goes home regardless. */
    public static final int SORTIE_MARCH  = 20 * 60 * 2;
    public static final int SORTIE_FIGHT  = 20 * 90;
    /** How far apart the points of a sortie's way are, and how near one counts as reached. */
    public static final int SORTIE_STEP   = 12;
    public static final double SORTIE_NEAR = 4;
    /** How near its target a sortie looks for whom it came for, without needing to see them. */
    public static final double SORTIE_HUNT = 24;

    /** A siege ram's swing: drawing back, then striking; and how hard it may batter at most. */
    public static final int   RAM_SWING      = 30;
    public static final int   RAM_STRIKE_AT  = 22;
    public static final float RAM_HARDEST    = 10;
    public static final int   RAM_MOST_HITS  = 8;
    public static final float RAM_BLOW       = 10;

    /** A sapper's charge: its fuse, the hole it blows, and its blast on whoever stands near. */
    public static final int    CHARGE_FUSE    = 60;
    public static final int    HOLE_HALF      = 1;
    public static final int    HOLE_HEIGHT    = 3;
    public static final int    HOLE_DEPTH     = 2;
    public static final float  CHARGE_RESISTS = 1200;
    public static final double CHARGE_BLAST   = 3.5;
    public static final float  CHARGE_DAMAGE  = 12;

    /**
     * Holding the top: the Contravoid its suture takes and how fast it takes it at most, so a full feed pours for three minutes; how much a relay's
     * round may bring at once; and how long after someone was last seen in the chamber it still counts as held.
     */
    public static final int    SUTURE_COST   = 9000;
    public static final double SUTURE_INTAKE = 2.5;
    public static final int    SUTURE_BURST  = 50;
    public static final int    HELD_FRESH    = 20;
    /** With the chamber empty this long, the suture unwinds, all of it in so long again. */
    public static final int    EMPTY_GRACE   = 20 * 20;
    public static final int    UNWIND_TICKS  = 20 * 10;
    /** While it pours, a wave climbs the tower this often, the first so long after the first Contravoid, and at most so many of them stand at once. */
    public static final int    WAVE_EVERY    = 20 * 30;
    public static final int    WAVE_LEAD     = 20 * 10;
    public static final int    WAVE_MOST     = 10;
    public static final int    WAVE_FIRST    = 3;
    public static final int    WAVE_LARGEST  = 6;
    /** Its closing, from the suture paid: the bands slow to a stop, the slit draws shut, the bands fall and clang on the floor, the chamber cracks. */
    public static final int    BANDS_STOP    = 40;
    public static final int    SLIT_SHUT     = 70;
    public static final int    BANDS_LAND    = 82;
    public static final int    CLOSE_TICKS   = 100;

    private KeepBalance()
    {
    }
}
