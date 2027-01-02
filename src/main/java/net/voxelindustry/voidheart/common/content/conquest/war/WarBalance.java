package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;

/**
 * Every number of a war, all guesses tuned on {@code ConquestSweep} alone. Times are in seconds unless named otherwise.
 */
public final class WarBalance
{
    public static final int    SQUAD_MOST         = 12;
    public static final int    ORDERS_EVERY       = 5;

    /** Share of its real pace a fight runs at, so that one lasts minutes on the table. */
    public static final double PACE               = 0.1;
    public static final double ARMOUR_WORTH       = 0.04;
    /** What a squad's judgement makes of blows no armour turns, and of a healer. */
    public static final double MAGIC_WORTH        = 2;
    public static final double HEALER_WORTH       = 12;
    public static final double NATIVE_MEND        = 0.004;
    public static final double PHASED_BLOWS       = 0.45;
    public static final double DRAWS_BLOWS        = 2;
    /** What a shield lets through of a blow it is held up to. */
    public static final double SHIELDED           = 0.75;
    /** An arrow's own weight, and how much of its archer's strength it carries. */
    public static final double ARROW              = 3.2;
    public static final double ARROW_STRENGTH     = 0.4;
    public static final double UNREACHED_FLIER    = 0.65;
    public static final double CORRODED_ARMOUR    = 0.6;
    public static final double CLEAVE             = 2;
    public static final double LEECH              = 0.5;
    public static final double FIGHT_MEND         = 0.05;
    public static final double REST_MEND          = 0.2;
    public static final double LANDING_MEND       = 0.004;
    public static final double MENDING_TIRES_IN   = 240;
    public static final double HEALER_MEND        = 0.6;
    public static final int    CHARGE_FOR         = 10;
    public static final double CHARGE             = 2;
    public static final int    AMBUSH_FOR         = 25;
    public static final double AMBUSH             = 2.5;
    public static final double AMBUSHED           = 0.3;
    public static final double UNWALLED_BLOWS     = 0.2;
    public static final double UNWALLED_SHOTS     = 0.45;
    public static final double RAMMING            = 3;
    public static final double BUILDERS_AT_WALLS  = 2;
    public static final double SIEGE_AT_WALLS     = 1.6;
    public static final double WARDED             = 1.8;
    public static final double WADING             = 0.45;
    public static final double SINKING            = 0.25;
    public static final double UPHILL             = 0.5;
    public static final double HARSH_LAND         = 0.6;
    public static final double STEEPED_LAND       = 0.8;
    public static final double WORKS              = 0.5;
    public static final double WORKS_RAISED_IN    = 180;
    public static final double RANKS_DEEPER       = 1.5;
    public static final double BRIARS             = 0.25;

    public static final double SHOT_AT_FLIERS     = 1.8;

    public static final double HEAVY_ARMOUR       = 8;
    public static final double LESSON_WORTH       = 1.5;
    /** Share of a body's armour that picks learned to the full go through. */
    public static final double PICKED_ARMOUR      = 0.6;
    public static final double PAVISES_STOP       = 0.6;
    public static final double LEARNS_IN          = 480;
    /** How well a lesson is learned as the table first tells of it. */
    public static final double LEARNED            = 0.4;

    public static final double CROSSING           = 45;
    public static final double USUAL_SPEED        = 0.28;
    public static final double HELD_ROADS         = 0.6;
    public static final double DEEP_ROADS         = 0.5;
    /** How many borders from its mark a host with deep roads may set out. */
    public static final int    DEEP_ROADS_REACH   = 4;
    public static final double HARRYING           = 6;
    public static final int    TAKING             = 20;
    public static final int    RETAKING           = 30;
    public static final int    LANDING_FALLS_IN   = 90;
    public static final int    LANDING_CALLS_FROM = 4;
    public static final int    MOST_REST          = 240;
    public static final double RESTED             = 0.9;
    public static final int    MOST_WAIT          = 240;
    public static final double REMNANT            = 0.4;
    public static final int    RAZED_FOR          = 1200;
    public static final double HARRIED_ROADS      = 2;
    public static final double ESCORTED_BREAKS    = 0.8;
    public static final double ESCORTED_REST      = 1.5;
    public static final double WATCHED            = 1.1;
    public static final double WATCHED_GROUND     = 0.5;
    public static final int    HEARD_FROM         = 2;
    public static final int    WARNED_FROM        = 4;

    public static final int    MOST_HOSTS         = 12;
    public static final double HOST_BREAKS        = 0.35;
    public static final double GARRISON_GROWS     = 1 / 45D;
    public static final int    GARRISON_FED_FROM  = 3;
    public static final double CHAMPION_AT        = 0.5;
    /** How many hosts a champion rides out with, or how long it waits for them. */
    public static final int    RIDES_WITH         = 4;
    public static final int    RIDES_AFTER        = 120;
    /** How fast land its champion stands on is washed clean, beside how fast it drinks: open land in half a minute. */
    public static final double DAYLIGHT           = 6;
    public static final double STAGE_BY_TIME      = 50 * 60;
    public static final double WRATH              = 1.2;

    /** By how much whoever comes for the landing must outweigh what stands there to be warned of, and what they are down to once they are thrown back. */
    public static final double OUTWEIGHS          = 1.2;
    public static final double THROWN_BACK        = 0.4;
    public static final int    WARNS_EVERY        = 300;

    public static final double THIRST             = 100_000;
    public static final double DRINKS             = 500;
    public static final double DEEP               = 2;
    public static final double HEALS_BACK         = 0.25;
    public static final double ARID_CHAIN         = 0.08;
    public static final double SHRINE_HOLDS_BACK  = 0.5;

    public static final double BURNS_WALLS        = 1800;
    public static final int    BURNT_FOR          = 600;
    /** Share of its defenders' health a fire takes each second, twice in the dens of the wilds. */
    public static final double BURNS              = 0.005;
    public static final double DREAD              = 0.55;
    public static final double DREAD_BREAKS       = 0.7;
    public static final double OFFERED            = 0.5;
    public static final double RENDS              = 0.6;
    public static final double RENDS_CHAMPIONS    = 0.25;

    private WarBalance()
    {
    }

    static double musterTime(Site site)
    {
        return switch (site)
        {
            case NONE -> Double.POSITIVE_INFINITY;
            case SETTLEMENT -> 50 * 60;
            case CITY -> 25 * 60;
            case CAPITAL -> 18 * 60;
        };
    }

    /** What its landing and roads can take of an army, in the width of a Small body, so that no number of lines sends more. */
    public static int room(WorldSize size)
    {
        return switch (size)
        {
            case SMALL -> 160;
            case MIDDLING -> 240;
            case GRAND -> 360;
        };
    }

    static double force(WorldSize size)
    {
        return switch (size)
        {
            case SMALL -> 0.8;
            case MIDDLING -> 1.2;
            case GRAND -> 1.3;
        };
    }

    static double walls(Site site)
    {
        return switch (site)
        {
            case NONE -> 0;
            case SETTLEMENT -> 700;
            case CITY -> 1600;
            case CAPITAL -> 2600;
        };
    }
}
