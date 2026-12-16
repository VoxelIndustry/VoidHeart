package net.voxelindustry.voidheart.common.content.glebe;

/** The Glebe's numbers, drafts to tune with {@code GlebePreview}. */
public final class GlebeBalance
{
    /** Ticks between two steps of one planting. */
    public static final int STEP_TICKS = 160;

    /** The most cells a light genome's lineage holds. */
    public static final int    FULL_REACH     = 256;
    /** Genome weight up to which a strain keeps its full reach and pace. */
    public static final int    LIGHT_WEIGHT   = 4;
    /** Weight past {@link #LIGHT_WEIGHT} that halves reach. */
    public static final double HALVING_WEIGHT = 4;
    /** Weight past {@link #LIGHT_WEIGHT} that halves pace, slower than reach so a heavy strain fills its smaller ground in about twice a light one's time. */
    public static final double PACE_HALVING_WEIGHT = 5;
    /** The fewest cells any lineage holds. */
    public static final int    LEAST_REACH    = 16;

    /** Odds per step that a fed cell with every side open spreads, at full vigour. */
    public static final double SPREAD_ODDS = 0.125;
    /** The share of those odds a spore or rhizome cell spreads at, its own sides open or not, since it lands further off. */
    public static final double JUMP_SHARE  = 0.5;
    /** Fed steps a cell takes to grow out of a sprout. */
    public static final int    GROWN_STEPS = 8;
    /** Fed steps a cell takes to ripen. */
    public static final int    RIPE_STEPS  = 22;

    /** Odds per step that a Drifting planting throws a sport. */
    public static final double DRIFT_SPORT_ODDS = 0.01;
    /** Odds per step that a Wild planting throws a sport. */
    public static final double WILD_SPORT_ODDS  = 0.05;
    /** Ripe cells a planting needs before it throws a sport. */
    public static final int    SPORT_RIPE_CELLS = 8;

    /** How much harder a cell holds while a ripe Symbiont of its habit, of another planting, stands beside it. A Symbiont also ripens it unfed. */
    public static final int    SYMBIONT_HOLD   = 1;
    /** Odds per step a ripe Parasitic cell drains a ripe rival beside it back to grown, feeding on it. */
    public static final double PARASITE_ODDS   = 0.15;
    /** The most cells a Sessile planting grows to, all in one clump. */
    public static final int    SESSILE_CELLS   = 9;
    /** How much harder a Sessile cell holds, rooted where it stands. */
    public static final int    SESSILE_HOLD    = 1;
    /** Odds per step a Rhizome planting sends up a cell it lost, where its ground still holds. */
    public static final double RHIZOME_REGROW_ODDS = 0.25;
    /** The most lost cells a Rhizome planting remembers to send up again. */
    public static final int    RHIZOME_ROOTS   = 64;
    /** How young, in ticks, the drops round a creature dying on a Hungry cell are to count as its corpse. */
    public static final int    CORPSE_DROP_AGE = 5;

    /** Odds of taking a contested cell for each point attack beats defence by. */
    public static final double CONTEST_ODDS = 0.5;

    /** Horizontal reach of a spore's jump. */
    public static final int SPORE_RADIUS   = 4;
    /** Horizontal reach of a rhizome's run under the ground. */
    public static final int RHIZOME_RADIUS = 2;

    /** Cell checks all glebes may spend in one server tick. */
    public static final int CHECKS_PER_TICK  = 512;
    /** Block changes all glebes may make in one server tick. */
    public static final int CHANGES_PER_TICK = 16;

    /** How far round a Trellis its setter's glebes may grow over built materials, in blocks each way. */
    public static final int TRELLIS_REACH = 8;

    /** How long a graft takes at the bench, in ticks. */
    public static final int GRAFT_TICKS    = 200;
    /** Offering a graft costs, paid as it begins: fifteen experience points' worth. */
    public static final int GRAFT_OFFERING = 150;
    /** Offering the bench holds ahead, enough for two grafts. */
    public static final int GRAFT_TANK     = 2 * GRAFT_OFFERING;

    /** Odds a mutagen misses, for each point a child's expressed genes weigh past {@link #LIGHT_WEIGHT}. */
    public static final double MUTAGEN_MISS_PER_WEIGHT = 0.04;
    /** The most a mutagen ever misses, on the heaviest strains. */
    public static final double MUTAGEN_MISS_MOST       = 0.5;

    /** The light a ripe Glow cell gives. */
    public static final int GLOW_LIGHT = 10;

    /** Essence a ripe Essence cell pours into each receiver beside it, once a step: far below a Distilling Pit's band. */
    public static final int ESSENCE_PER_STEP = 1;

    /** Void energy per tick a Void-fed cell draws from the grid while it is still growing or ripening. Ripe cells draw nothing, so a settled glebe costs nothing. */
    public static final long   VOID_DRAW_PER_CELL  = 2;
    /** Void energy per tick a ripe Void-fed Essence cell draws while it pours. */
    public static final long   VOID_DRAW_POURING   = 1;
    /** The share of a step's draw that must be met for the cells asking it to count as fed. */
    public static final double VOID_DRAW_MET_SHARE = 0.9;
    /** In a pocket, which has no grid, ticks of one growing cell's growth that one Void essence from the pocket's reserve pays for. */
    public static final int    POCKET_VOID_TICKS   = 200;
    /** Odds a Void-fed cell whose draw is met ripens one step further on a step, for 1.5 times the pace. */
    public static final double VOID_QUICKENING     = 0.5;

    /** How long a Nourishing strain's fruit steadies whoever eats it, and how much more slowly their corruption climbs meanwhile. Eating again renews it. */
    public static final int   FRUIT_STEADY_TICKS = 6000;
    public static final float FRUIT_STEADY_SLOW  = 0.5F;
    /** Points of corruption a Nourishing strain's fruit grown on seep takes away at once. It never lowers a depth's ceiling. */
    public static final int   FRUIT_DRAWS_OFF    = 5;

    /** How long what befell a lineage waits for a Tilth rune to answer it, and the most kept for one lineage. */
    public static final int TILLAGE_TICKS = 200;
    public static final int TILLAGES_KEPT = 32;

    /** How near a creature must die to feed a Carrion cell, and how long its death feeds it. */
    public static final int CARRION_REACH = 8;
    public static final int CARRION_TICKS = 2400;

    /** How long a temper's touch lasts on a creature, renewed while it stays. */
    public static final int TEMPER_TICKS = 60;
    /** What a Thorned cell does to whoever pushes through it. */
    public static final float THORN_DAMAGE = 1;
    /** How long an item lies on a Hungry cell before it is eaten, so a dropped stack can still be picked up. */
    public static final int HUNGRY_ITEM_AGE = 600;
    /** The odds a ripe Spores cell puffs on a step, and how far its cloud reaches. */
    public static final double SPORE_PUFF_ODDS = 0.15;
    public static final double SPORE_CLOUD     = 2.5;

    /** The odds a head mob slain by a planter leaves a seed. */
    public static final double HEAD_SEED_ODDS = 1D / 3;
    /** How often a far place's growth carries its rare gene hidden when cut. */
    public static final double PLACE_CARRY_ODDS = 1D / 8;

    /** A Flesh creature grazes a Nourishing cell below this share of its health, finding one this far off and mending this share of it per cell. */
    public static final double GRAZE_BELOW      = 0.75;
    public static final int    GRAZE_REACH      = 12;
    public static final float  GRAZE_MEND       = 0.2F;
    /** How far past its own edge a creature reaches a cell to graze it, and how often a wounded one looks for one. */
    public static final double GRAZE_MOUTH      = 1.5;
    public static final int    GRAZE_LOOK_TICKS = 40;

    private GlebeBalance()
    {
    }
}
