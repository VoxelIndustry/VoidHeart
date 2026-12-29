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
    public static final double PACE_HALVING_WEIGHT = 4.5;
    /** The fewest cells any lineage holds. */
    public static final int    LEAST_REACH    = 16;

    /** Odds per step that a fed cell past sprouting with every side open spreads, at full vigour. */
    public static final double SPREAD_ODDS = 0.055;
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
    /** How many of its ripe cells a planting throwing a sport looks at for one its place asks something of. */
    public static final int    SPORT_LOOKS      = 6;
    /**
     * The sports a lineage bears at once that took no ground to speak of. With as many standing it throws none by chance until one is cut or taken over, so a
     * glebe left alone for hours keeps its strains apart rather than turn into as many as it has cells.
     */
    public static final int    LONE_SPORTS      = 8;
    /** The share of the sports thrown where the place asks for something that give it; the rest are chance's. */
    public static final double PRESSED_SHARE    = 0.75;
    /**
     * How deep feet wear a cell, one for each tick a creature walks in it: from how deep that presses, how deep it gets and the ticks one takes to fade. A
     * creature crossing takes some six ticks over a cell, so one crossed twice a minute stays trodden.
     */
    public static final double TREAD_ENOUGH = 20;
    public static final double TREAD_MOST   = 60;
    public static final double TREAD_FADES  = 100;
    /** The same for what falls on a cell: a death on it or beside it is worth three, and so in moments is anything left lying ten seconds. */
    public static final double LITTER_ENOUGH = 1;
    public static final double LITTER_MOST   = 3;
    public static final double LITTER_FADES  = 2400;
    public static final double LITTER_DEATH  = 3;
    public static final int    LITTER_AGE    = 200;
    /** The same for ripe cells cut away, one for each cut: a cell cut twice within some twenty minutes is one the blade shapes. */
    public static final double BLADE_ENOUGH = 1.25;
    public static final double BLADE_MOST   = 3;
    public static final double BLADE_FADES  = 36000;

    /** Odds per step that two bordering strains of one planter raise a hedge cross, about once in an hour. */
    public static final double HEDGE_ODDS  = 1D / 400;
    /** The same for a border a Trellis stands on, about once in five minutes, for each planting however many Trellises it meets others at. */
    public static final double HEDGE_TRAINED_ODDS = 1D / 40;
    /** The most neighbours of one planting whose odds count in full. */
    public static final int    HEDGE_PAIRS = 8;

    /** How many strains of one side, telling them apart by what they show, have to stand ripe this near a new sport or hedge cross for it to carry Teeming, and its odds. */
    public static final int    GARDEN_STRAINS = 5;
    public static final double GARDEN_RADIUS  = 24;
    public static final double TEEMING_ODDS   = 1D / 20;
    /** How many times over a strain showing Teeming ripens and yields on a step. */
    public static final int    TEEMING_TURNS  = 2;
    /** How often, in ticks, each garden is looked over for how many of its lineages show Teeming. */
    public static final int    GARDEN_LOOKS   = 40;

    /** How much harder a cell holds while a ripe Symbiont of another planting stands beside, over or under it. A Symbiont also ripens it unfed. */
    public static final int    SYMBIONT_HOLD   = 1;
    /** How much harder a cell holds, against rivals and flesh alike, while a grown creeper of its side stands beside it. */
    public static final int    CREEPER_HOLD    = 1;
    /** How many blocks along itself a root carries its feed from where the place gives it, and how far over it that reaches what grows there. */
    public static final int    ROOT_CARRY      = 16;
    public static final int    ROOT_LENDS      = 6;
    /** How far under a canopy its shade reaches: from the ground it hangs over to itself. */
    public static final int    SHADE_DEPTH     = 3;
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

    /** The fewest blocks an Armed planter's heads stand apart, less one: no other cell this near one ripens. */
    public static final int    ARMED_SPACING   = 2;
    /** Grown cells a Sessile Armed clump needs for its head to be a great plant's. */
    public static final int    GREAT_CELLS     = 5;
    /** The age an offering or bone meal brings a grown Armed cell to, half of the way to ripe, and never past. */
    public static final int    ARMED_QUICKENED = GROWN_STEPS + (RIPE_STEPS - GROWN_STEPS) / 2;

    /** How often a planting's heads look for something to strike, in ticks, which is also how long a creature just struck is left to other heads. */
    public static final int    STRIKE_LOOK_TICKS   = 10;
    /** The most heads that strike in one tick of a level. */
    public static final int    STRIKES_PER_TICK    = 8;
    /** How far past its own cell a carpet's head snaps, and how far a stalk's shoots and a creeper's lashes. */
    public static final double CARPET_STRIKE_REACH  = 1;
    public static final double STALK_STRIKE_REACH   = 12;
    public static final double CREEPER_STRIKE_REACH = 4;
    /** How far round its head a canopy's pod bursts, and how far under it. */
    public static final double CANOPY_STRIKE_REACH  = 2;
    public static final int    CANOPY_DROP          = 4;
    /** How near a foe comes before a root's head throws its thicket up, how long that stands, and how many columns to each side and blocks high. */
    public static final double ROOT_STRIKE_REACH    = 2;
    public static final int    THICKET_TICKS        = 120;
    public static final int    THICKET_SIDE         = 1;
    public static final int    THICKET_HEIGHT       = 2;
    public static final int    GREAT_THICKET_SIDE   = 2;
    public static final int    GREAT_THICKET_HEIGHT = 3;
    /** How long after its head lets go a strike lands, in ticks, a stalk's thorn taking the longer the further it flies. */
    public static final int    CARPET_STRIKE_TICKS = 2;
    public static final int    STALK_STRIKE_TICKS  = 3;
    public static final int    CREEPER_STRIKE_TICKS = 3;
    public static final int    CANOPY_STRIKE_TICKS = 5;
    /** How much further and harder a great plant's head strikes. */
    public static final double GREAT_REACH         = 1.5;
    public static final float  GREAT_STRENGTH      = 2.5F;
    /** What a strike does by its temper: harm, health given back, ticks rooted or lulled, and how hard it throws back. */
    public static final float  STRIKE_THORNED      = 6;
    public static final float  STRIKE_HUNGRY       = 3;
    public static final float  STRIKE_MEND         = 4;
    public static final int    STRIKE_ROOT_TICKS   = 40;
    public static final int    STRIKE_LULL_TICKS   = 100;
    public static final double STRIKE_PUSH         = 0.9;
    /** The share of its health under which a Hungry strike devours its foe whole. */
    public static final float  DEVOUR_BELOW        = 0.1F;
    /** The share of a strike's harm a boss takes. */
    public static final float  STRIKE_BOSS_SHARE   = 0.15F;

    /** The strikes a pot holds, all of which a great plant's head gives, and those any other head gives. */
    public static final int    POT_STRIKES          = 12;
    public static final int    POT_STRIKES_PER_HEAD = 4;
    /** How long a pot takes to root where it is set, and to raise its head again after a strike, in ticks, and how much faster where it is fed. */
    public static final int    POT_ROOT_TICKS       = 60;
    public static final int    POT_STRIKE_TICKS     = 100;
    public static final int    POT_FED_PACE         = 2;
    /** The most pots of one player that stand at once, and what each can take before it breaks. */
    public static final int    POTS_STANDING        = 3;
    public static final double POT_HEALTH           = 20;
    /** How long a creature with nobody else to fight hunts the pot that struck it, in ticks. */
    public static final int    POT_HUNT_TICKS       = 200;

    /** Odds of taking a contested cell for each point attack beats defence by. */
    public static final double CONTEST_ODDS = 0.5;

    /** Odds per step a ripe, fed Overgrows cell living on seep looks to one side of it for a column of flesh to turn back to soil. */
    public static final double RECLAIM_ODDS = 0.1;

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
    /** How many times over what its cells ask a field must be able to give in a tick to take them back from a root that feeds them well. */
    public static final long   VOID_PLENTY         = 160;
    /** Void energy per tick a ripe Void-fed Essence cell draws while it pours. */
    public static final long   VOID_DRAW_POURING   = 1;
    /** The share of a step's draw that must be met for the cells asking it to count as fed. */
    public static final double VOID_DRAW_MET_SHARE = 0.9;
    /** In a pocket, which has no grid, ticks of one growing cell's growth that one Void essence from the pocket's reserve pays for. */
    public static final int    POCKET_VOID_TICKS   = 200;
    /** Odds a Void-fed cell whose draw is met ripens one step further on a step, for 1.5 times the pace. */
    public static final double VOID_QUICKENING     = 0.5;
    /** Those odds for a Ley-fed cell by a Ley Grower at full supply, less in step with a smaller one. */
    public static final double GROWER_QUICKENING   = 0.5;

    /** How long a Nourishing strain's fruit steadies whoever eats it, and how much more slowly their corruption climbs meanwhile. Eating again renews it. */
    public static final int   FRUIT_STEADY_TICKS = 6000;
    public static final float FRUIT_STEADY_SLOW  = 0.5F;
    /** Points of corruption a Nourishing strain's fruit grown on seep takes away at once. It never lowers a depth's ceiling. */
    public static final int   FRUIT_DRAWS_OFF    = 5;

    /** How many harsh fruit stack, and the ticks between two throws of those that burst, and of bait, which outlasts one lying out. */
    public static final int FRUIT_STACK      = 16;
    public static final int FRUIT_REST_TICKS = 40;
    public static final int BAIT_REST_TICKS  = 300;
    /** What a Thorned strain's fruit takes from each foe within its burst, which armour turns, and how far that reaches. */
    public static final float  FRUIT_THORNS       = 4;
    public static final double FRUIT_THORNS_REACH = 2;
    /** How far a Snaring strain's runners spread and how far down they fall to the ground, and how far a Soporific strain's spores hang. */
    public static final double FRUIT_RUNNERS_REACH = 2;
    public static final double FRUIT_RUNNERS_FALL  = 8;
    public static final double FRUIT_SPORES_REACH  = 2.5;
    /** How long either stays, and how often it touches whoever is in it. */
    public static final int FRUIT_STAYS_TICKS = 100;
    public static final int FRUIT_TOUCH_EVERY = 10;
    /** A Hungry strain's fruit as bait: its health, how long it lies out, how far off it draws monsters and how often. */
    public static final double BAIT_HEALTH = 10;
    public static final int    BAIT_TICKS  = 160;
    public static final double BAIT_REACH  = 12;
    public static final int    BAIT_EVERY  = 10;

    /** How long what befell a lineage waits for a Tilth rune to answer it, and the most kept for one lineage. */
    public static final int TILLAGE_TICKS = 200;
    public static final int TILLAGES_KEPT = 32;

    /** How near a creature must die to feed a Carrion cell, and how long its death feeds it. */
    public static final int CARRION_REACH = 8;
    public static final int CARRION_TICKS = 2400;

    /** How near a pool of black blood feeds a Blood cell, and how near and how long a bottle poured on its glebe does. */
    public static final int BLOOD_POOL_REACH = 4;
    /** How near a standing breach's flesh feeds a Seep strain. */
    public static final int FLESH_REACH      = 4;
    public static final int BLOOD_REACH      = 8;
    public static final int BLOOD_TICKS      = 6000;
    /** Odds a fed Blood cell ripens one step further on a step: always, for twice the pace, since what feeds it is brought by hand or soon dries. */
    public static final double BLOOD_QUICKENING = 1;

    /** How long a temper's touch lasts on a creature, renewed while it stays. */
    public static final int TEMPER_TICKS = 60;
    /** What a Thorned cell takes, through armour, from whoever moves through it, grown and ripe, and the ticks between two pricks. */
    public static final float THORN_PRICK      = 1;
    public static final float THORN_PRICK_RIPE = 2;
    public static final int   PRICK_EVERY      = 10;
    /** What a ripe Hungry cell takes, through armour, from whoever stands in it, the ticks between, and how much of one creature feeds it as a death does. */
    public static final float GNAW             = 1;
    public static final int   GNAW_EVERY       = 40;
    public static final float GNAW_FEEDS       = 10;
    /**
     * How far off a drowsy mob still sees anyone, how often it looks whether it lost whom it hunts, and how many ticks it minds whoever struck it, however
     * far off.
     */
    public static final double DROWSY_SIGHT      = 8;
    public static final int    DROWSY_LOOK_EVERY = 10;
    public static final int    DROWSY_MINDS_BLOW = 100;
    /** How long an item lies on a Hungry cell before it is eaten, so a dropped stack can still be picked up. */
    public static final int HUNGRY_ITEM_AGE = 600;
    /** The odds a ripe Spores cell puffs on a step, and how far its cloud reaches. */
    public static final double SPORE_PUFF_ODDS = 0.15;
    public static final double SPORE_CLOUD     = 2.5;

    /** How often a strain whose genes work together on what is round it looks, in ticks, and how many creatures one look draws or touches at most. */
    public static final int HARMONY_LOOK_TICKS = 20;
    public static final int HARMONY_MOST       = 16;
    /** How far off an idle monster sees a Glow and Hungry strain's light, how fast it walks to it, and how near it has come once it stands there. */
    public static final double LURE_REACH   = 20;
    public static final double LURE_SPEED   = 1;
    public static final double LURE_ARRIVES = 2;
    /** How many of the ripe cells nearest it a monster looks for. */
    public static final int    LURE_SIGHTS  = 3;
    /** How far past a ripe cell of a Windborne strain its temper drifts. */
    public static final double WIND_REACH = 4;
    /** What a canopy's trunk holds of its fruit or sap, the empty bottles it keeps for sap, and the odds a ripe cell adds to it on a step. */
    public static final int    LARDER_HOLDS   = 64;
    public static final int    LARDER_BOTTLES = 16;
    public static final double LARDER_ODDS    = 1D / 64;

    /** The roofed carpet cells, stalk cells and creeper cells on those stalks a bower takes, ripe to form and past sprouting to hold. */
    public static final int    BOWER_FLOOR        = 9;
    public static final int    BOWER_STALKS       = 4;
    public static final int    BOWER_CREEPERS     = 4;
    /** How much faster a bower on a Carrion-fed carpet goes, as one on Blood does. */
    public static final double BOWER_CARRION_PACE = 2;
    /** Void energy per tick one on a Void-fed carpet draws while someone rests in it or it gathers dew. */
    public static final long   BOWER_VOID_DRAW    = 4;
    /** How long after a blow given or taken someone in a bower rests, in ticks. */
    public static final int    REST_AFTER_BLOW    = 200;
    /** How many times faster corruption fades in Lent, how much each point that goes tires whoever loses it, and the least food it leaves them. */
    public static final float  LENT_FADE          = 4;
    public static final float  LENT_TIRES         = 2;
    public static final int    LENT_LEAVES_FOOD   = 6;
    /** How long resting in Harvest Home takes to give a heart, in ticks, and the most it gives. */
    public static final int    HARVEST_HOME_TICKS  = 1200;
    public static final int    HARVEST_HOME_HEARTS = 4;
    /** How long a drop of dew takes to gather, in ticks, and how many hang at once. */
    public static final int    DEW_TICKS          = 6000;
    public static final int    DEW_HOLDS          = 4;
    /** How near its floor an athanor's base brews with a bower's dew: two blocks from the crucibles beside it. */
    public static final int    DEW_REACH          = 3;

    /** The odds a head mob slain by a planter leaves a seed. */
    public static final double HEAD_SEED_ODDS = 1D / 3;
    /** How often a far place's growth carries its rare gene hidden when cut. */
    public static final double PLACE_CARRY_ODDS = 1D / 8;

    /** A Flesh creature grazes a Nourishing cell below this share of its health, finding one this far off and mending this share of it per cell. */
    public static final double GRAZE_BELOW      = 0.75;
    public static final int    GRAZE_REACH      = 12;
    public static final float  GRAZE_MEND       = 0.2F;
    /** The share of a creature's health a bottle of Nourishing sap mends, on it or in its jar. */
    public static final float  SAP_MEND         = 0.25F;
    /** How far past its own edge a creature reaches a cell to graze it, and how often a wounded one looks for one. */
    public static final double GRAZE_MOUTH      = 1.5;
    public static final int    GRAZE_LOOK_TICKS = 40;

    private GlebeBalance()
    {
    }
}
