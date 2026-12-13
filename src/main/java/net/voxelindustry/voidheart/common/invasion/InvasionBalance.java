package net.voxelindustry.voidheart.common.invasion;

/**
 * Every number of the first invasion stage. All are guesses until play tunes them.
 */
public final class InvasionBalance
{
    // Breaking: no chance at BREACHED_FROM, rising to this many breaks per minute at full taint
    public static final double BREAK_PER_MINUTE_AT_FULL = 1D / 30;
    // How near a node that may break, and a tear that has just opened, the void tells players of it; a tear's reaches at least the simulation distance
    public static final int STIRRING_WARN_RADIUS = 48;
    public static final int OPENED_WARN_RADIUS   = 96;

    // Mass a breach takes per minute while nothing near loads it, as if its gorgers grazed unseen
    public static final double UNLOADED_MASS_PER_MINUTE = 4;

    // Total mass at which each rib rises
    public static final int[] RIB_MASS = { 40, 120, 240, 400, 600, 840 };
    public static final int   RIBS     = RIB_MASS.length;

    // The harvest's stages past the ribcage, gathering from its last rib on: the total mass at which the breach calls the sky tear, at which its
    // tentacle descends, and at which the harvest starts. Unloaded, at UNLOADED_MASS_PER_MINUTE, a breach reaches the harvest after about a day and a
    // half of game time; loaded, after a few hours
    public static final int CALL_MASS    = 3000;
    public static final int DESCENT_MASS = 6000;
    public static final int HARVEST_MASS = 7300;
    // How far round a gathering breach its overcast hangs, raising the corruption of whoever stands under it
    public static final int OVERCAST_RADIUS = 128;
    // Arteries, from the gathering on: a column laid every so many ticks from each infestation's nexus toward its breach's flesh, and how long one cut
    // waits before growing back, its infestation's mass reaching nothing meanwhile
    public static final int ARTERY_TICKS        = 5;
    public static final int ARTERY_REGROW_TICKS = 60 * 20;
    // Digestion, from the gathering on: a gorger going home makes for the nearest pool instead of the tear, sinks in once this near it, and after this
    // long is digested, giving its breach this share of what it held
    public static final double DIGEST_REACH      = 1.8;
    public static final int    DIGEST_TICKS      = 40;
    public static final double DIGEST_MASS_SHARE = 1.25;
    // The sky tear's height over the world, where the tentacle hangs from
    public static final float  SKY_TEAR_HEIGHT   = 234;
    // A docked tentacle's valves: their health, how much bigger than a cocoon they swell, and how long after it is torn loose a new one starts to lower
    public static final float  VALVE_HEALTH      = 60;
    public static final double VALVE_SCALE       = 4.5;
    public static final int    REDESCENT_TICKS   = 10 * 60 * 20;
    // Ticks of a Contravoid Cannon's beam a sky tear takes to close
    public static final int    TEAR_CLOSE_TICKS  = 60 * 20;
    // Spore rain, from the call on: every so long each breach drops a clump of spores from this high over a spot of untainted land under its overcast,
    // falling for so long before it bursts into a nexus; and how many more infestations it may hold at the call, the descent and the harvest
    public static final int    SPORE_CLUMP_TICKS  = 3 * 60 * 20;
    public static final int    SPORE_FALL_HEIGHT  = 40;
    public static final int    SPORE_FALL_TICKS   = 80;
    public static final int    SPORE_SPOT_TRIES   = 16;
    public static final int[]  SPORE_EXTRA_INFESTATIONS = { 4, 8, 12 };

    // The tear, in blocks: as wide and tall at first, growing with each rib to the last
    public static final float TEAR_WIDTH_FIRST  = 1.6F;
    public static final float TEAR_HEIGHT_FIRST = 3.5F;
    public static final float TEAR_WIDTH_LAST   = 4.5F;
    public static final float TEAR_HEIGHT_LAST  = 9F;
    // How far above the core block the tear's foot hangs
    public static final float TEAR_LIFT         = 0.6F;

    // How far the flesh reaches: nothing before the first rib, then from the first to the last
    public static final int REACH_FIRST = 12;
    public static final int REACH_LAST  = 48;

    // Gorgers: how many may be out at once, before the first rib and added by each rib
    public static final int GORGERS_FIRST    = 2;
    public static final int GORGERS_PER_RIB  = 1;
    public static final int GORGERS_MAX      = 8;
    public static final int GORGER_SPAWN_TICKS = 40 * 20;
    // How far from the tear they graze
    public static final int GRAZE_RANGE      = 64;
    // How far round the tear a breach over water reckons its share of wet land
    public static final int RAID_RANGE       = 96;
    public static final float GORGER_HEALTH  = 12;
    public static final float GORGER_DAMAGE  = 3;
    public static final float GORGER_SPEED   = 0.24F;
    // What a gorger holds before it goes back, and what it takes from each thing it eats; an animal gives its health
    public static final float GORGER_CAPACITY = 16;
    public static final float MASS_PLANT      = 1;
    public static final float MASS_GRASS      = 1;
    public static final float MASS_CROP       = 2;
    // Full, it grows to twice the size it came out at
    public static final float GORGER_FULL_SCALE = 2;
    // How long it grazes before going back with whatever it holds, and how near the tear it bursts
    public static final int   GORGER_FORAGE_TICKS = 3 * 60 * 20;
    // Gone this long without a bite it roams out past the flesh to find more, and this long it gives up and goes back, empty or not; making no headway
    // home for this long, it bursts where it stands, its mass still carried to the tear
    public static final int   GORGER_ROAM_AFTER   = 10 * 20;
    public static final int   GORGER_GIVE_UP_TICKS = 6 * 60 * 20;
    public static final int   GORGER_STUCK_TICKS  = 10 * 20;
    public static final double GORGER_BURST_RANGE = 3;
    public static final int   GORGER_BURST_TICKS  = 30;
    // The burst hurts whatever stands this close, breaking nothing
    public static final double GORGER_BURST_REACH  = 3;
    public static final float GORGER_BURST_DAMAGE  = 4;

    // Lampreys, the sea's feeders: their health, bite and speed in water; what each drain of a creature they latch onto takes, every so often, and of a
    // player who struck them, who is drawn down a little each tick; how long one struck off waits before latching on again; and what the sea's plants give
    public static final float  LAMPREY_HEALTH        = 10;
    public static final float  LAMPREY_DAMAGE        = 2;
    public static final float  LAMPREY_SPEED         = 1.1F;
    public static final int    LAMPREY_DRAIN_TICKS   = 20;
    public static final float  LAMPREY_DRAIN         = 2;
    public static final float  LAMPREY_PLAYER_DRAIN  = 1;
    public static final double LAMPREY_PULL          = 0.03;
    public static final int    LAMPREY_LATCH_REST    = 40;
    public static final float  MASS_KELP             = 0.5F;
    public static final float  MASS_SEAGRASS         = 1;
    public static final float  MASS_CORAL            = 1;

    // The raft filter-feeding its breach once a rib stands, while loaded: mass a minute per block of it and at most, and how many of the columns its front
    // took are looked at each second and how far each look leans the share it keeps
    public static final double RAFT_MASS_PER_BLOCK   = 0.02;
    public static final double RAFT_MASS_CAP         = 12;
    public static final int    RAFT_SAMPLES          = 16;
    public static final float  RAFT_SAMPLE_WEIGHT    = 0.1F;

    // Skates, out of roe: their health ripe, bite and speed in water; how far from the water's edge they leap at someone out of it, how hard they land
    // and how long before the next leap; how hard a stranded one slaps with its tail and how often
    public static final float  SKATE_HEALTH          = 24;
    public static final float  SKATE_DAMAGE          = 4;
    public static final float  SKATE_SPEED           = 1.3F;
    public static final double SKATE_LEAP_RANGE      = 6;
    public static final float  SKATE_LEAP_DAMAGE     = 5;
    public static final int    SKATE_LEAP_REST       = 60;
    public static final float  SKATE_SLAP_DAMAGE     = 3;
    public static final int    SKATE_SLAP_TICKS      = 20;
    // Tether tentacles once every rib stands: how deep under the raft each roots beside its rib's tether
    public static final int    TETHER_TENTACLE_DEPTH = 3;

    // Tentacles: how far from its rib's foot one looks for a hollow, and where it starts, outside the ribcage
    public static final int   TENTACLE_REACH   = 20;
    public static final float TENTACLE_FROM    = 9;
    // A pool holds at least and at most this many blocks of acid
    public static final int   POOL_MIN_VOLUME  = 4;
    public static final int   POOL_MAX_VOLUME  = 48;
    // Dug where the ground holds no hollow: this far out past the tentacle's start, this wide and this deep
    public static final int   DIG_DISTANCE     = 9;
    public static final float DIG_RADIUS       = 2.6F;
    public static final int   DIG_DEPTH        = 2;
    // Raised where it reaches only water: a cyst this wide round its middle
    public static final float CYST_RADIUS      = 2.2F;
    // Ticks between each block a tentacle grows, digs or fills
    public static final int   TENTACLE_TICKS   = 4;
    public static final int   DIG_TICKS        = 3;
    public static final int   FILL_TICKS       = 5;

    // Acid: what it does to whatever stands in it, every this many ticks
    public static final int   ACID_TICKS       = 10;
    public static final float ACID_DAMAGE      = 2;
    // How long an item lasts in it before it dissolves
    public static final int   ACID_DISSOLVE_TICKS = 40;

    // Veins: the chance a column the front first takes, or takes again, sprouts one on its top
    public static final float VEIN_SEED_CHANCE   = 1 / 20F;
    public static final float VEIN_RESEED_CHANCE = 1 / 40F;
    // The chance a vein creeps on to a neighbouring face each time it is randomly ticked, about once a minute at the default tick speed. It creeps until
    // the flesh in reach is grown over, the network's own gaps leaving it showing through
    public static final float VEIN_CREEP_CHANCE  = 0.5F;

    // Pus clusters: the chance a vein in reach buds one each time it is randomly ticked, where fewer than so many stand within so far, so they grow in
    // bunches but never carpet the flesh
    public static final float  PUSTULE_BUD_CHANCE    = 1 / 40F;
    public static final int    PUSTULE_BUNCH         = 3;
    public static final int    PUSTULE_BUNCH_RADIUS  = 2;
    public static final int    PUSTULE_SPREAD        = 7;
    public static final int    PUSTULE_SPREAD_RADIUS = 6;
    // The chance a cluster swells a stage each random tick; at the last it is ripe, about three minutes after budding at the default tick speed
    public static final float  PUSTULE_SWELL_CHANCE  = 1 / 3F;
    public static final int    PUSTULE_RIPE          = 3;
    // A ripe cluster feels for the living every this many ticks, this far from its middle, and bursts this long after it does
    public static final int    PUSTULE_FEEL_TICKS    = 10;
    public static final double PUSTULE_TRIGGER       = 2;
    public static final int    PUSTULE_FUSE_TICKS    = 14;
    // Its burst reaches this far, this hard at its heart down to this at its edge, and poisons this long; it breaks no blocks
    public static final double PUSTULE_BURST_RADIUS  = 3;
    public static final float  PUSTULE_DAMAGE_NEAR   = 6;
    public static final float  PUSTULE_DAMAGE_FAR    = 2;
    public static final int    PUSTULE_POISON_TICKS  = 60;
    public static final double PUSTULE_PUSH          = 0.45;
    // Ripe clusters this near a burst catch it within a few ticks
    public static final double PUSTULE_CHAIN         = 2.5;

    // Cocoons, once every rib stands: the share of full gorgers that spin one where they finished feeding instead of going back to burst, how long it
    // takes them, and how many cocoons and the shoggoths out of them a breach keeps round it before its gorgers go back to bursting
    public static final float  COCOON_SHARE        = 1 / 3F;
    public static final int    COCOON_SPIN_TICKS   = 60;
    public static final int    COCOON_NEST         = 6;
    // How long one takes to ripen, and how grown it must be to hold a shoggoth
    public static final int    COCOON_GROW_TICKS   = 6000;
    public static final float  COCOON_HATCHABLE    = 0.2F;
    // Its health young and ripe, and its size young and ripe against its base size, ripe as big as the shoggoth it holds
    public static final float  COCOON_HEALTH_YOUNG = 8;
    public static final float  COCOON_HEALTH_RIPE  = 28;
    public static final float  COCOON_SCALE_YOUNG  = 0.6F;
    public static final float  COCOON_SCALE_RIPE   = 1.5F;
    // How far it hears, the noise that wakes it, how fast noise fades from it a tick, what each vibration adds, by its frequency from 1 to 15, and a blow
    public static final int    COCOON_HEARING      = 12;
    public static final float  COCOON_WAKE         = 24;
    public static final float  COCOON_CALM         = 0.1F;
    public static final float  COCOON_NOISE_BASE   = 3;
    public static final float  COCOON_NOISE_PER    = 0.7F;
    public static final float  COCOON_BLOW_NOISE   = 8;
    // How hard the shoggoth is flung at whoever woke it
    public static final double COCOON_LAUNCH       = 1.1;
    public static final double COCOON_LAUNCH_LIFT  = 0.45;

    // Bile tentacles in the pools, once every rib stands: one to so many blocks of acid, at most so many a pool, never two side by side; checked every
    // so often, and one cut down grows back after a while
    public static final int    BILE_TENTACLE_PER_VOLUME = 12;
    public static final int    BILE_TENTACLE_MAX        = 3;
    public static final int    BILE_TENTACLE_CHECK      = 40;
    public static final int    BILE_TENTACLE_REGROW     = 600;
    // What it reaches for: this far from its root across, this far down and up; how long it rears and reaches; how long it holds one under before
    // letting go, how hard it drags, and how long it rests after
    public static final double BILE_TENTACLE_REACH      = 4.5;
    public static final double BILE_TENTACLE_BELOW      = 1.5;
    public static final double BILE_TENTACLE_ABOVE      = 3;
    public static final int    BILE_TENTACLE_REAR       = 8;
    public static final int    BILE_TENTACLE_LASH       = 6;
    public static final int    BILE_TENTACLE_HOLD       = 200;
    public static final double BILE_TENTACLE_PULL       = 0.35;
    public static final int    BILE_TENTACLE_REST       = 40;
    public static final float  BILE_TENTACLE_HEALTH     = 16;
    // What the pools pass to the breach: a creature that dies in them its health, an item they dissolve this much a piece
    public static final float  ACID_LIFE_MASS           = 1;
    public static final float  ACID_ITEM_MASS           = 0.25F;

    // Spreaders: the share of cocoons holding one, and how far round a spinning gorger looks for a wall to hang it on
    public static final float  SPREADER_SHARE       = 1 / 3F;
    public static final int    SPREADER_WALL_REACH  = 4;
    // The spreader: its health, its speed in blocks a tick, how high it hovers, how far past its breach's reach it seeks land, how much farther out
    // for each nexus its breach has planted, so the ring widens as it fills, and how long before it looks somewhere else
    public static final float  SPREADER_HEALTH      = 20;
    public static final double SPREADER_SPEED       = 0.14;
    public static final int    SPREADER_HOVER_MIN   = 5;
    public static final int    SPREADER_HOVER_MAX   = 7;
    public static final int    SPREADER_SEEK_MIN    = 24;
    public static final int    SPREADER_SEEK_MAX    = 72;
    public static final int    SPREADER_SEEK_WIDEN  = 12;
    public static final int    SPREADER_GIVE_UP     = 2400;
    // The most infestations a breach keeps; once it holds that many, counting the spreaders and spreader cocoons on their way, no more are born
    public static final int    INFESTATIONS_MAX     = 10;
    // A nexus: how far its infestation reaches, a column every so many ticks, the mass each block turned gives the breach; the health up to which
    // a creature counts as small and dissolves, how hard and how often; how long a bigger one stands in it before it turns
    public static final int    NEXUS_RADIUS         = 24;
    public static final int    NEXUS_COLUMN_TICKS   = 4;
    public static final float  NEXUS_BLOCK_MASS     = 0.05F;
    public static final float  NEXUS_SMALL_HEALTH   = 12;
    public static final float  NEXUS_DISSOLVE       = 2;
    public static final int    NEXUS_DISSOLVE_TICKS = 20;
    public static final int    NEXUS_TURN_TICKS     = 200;
    // The swarm over infested ground: how often it bites a flier and how hard, how much it slows one, how long one must hang in the air off the
    // ground to count as flying, and how far it looks down for infested ground
    public static final int    SWARM_TICKS          = 20;
    public static final float  SWARM_DAMAGE         = 1;
    public static final double SWARM_DRAG           = 0.65;
    public static final int    SWARM_HOVER_TICKS    = 40;
    public static final int    SWARM_HOVER_HEIGHT   = 3;
    public static final int    SWARM_LOOK_DOWN      = 32;

    // Closing: a rib takes this much harm from blows before it breaks, and the bone it was drops a bone a block by this chance. A breach left alone this
    // long since a rib last broke, a blow last landed or Contravoid last came in mends its ribs' harm and starts regrowing the broken ones
    public static final float  RIB_HEALTH          = 120;
    public static final float  RIB_BONE_DROP       = 0.15F;
    public static final int    RIB_REGROW_TICKS    = 60 * 20;
    // A blow wakes the breach round it: its gorgers this far off turn on the striker, its cocoons this far off hear the blow, and its pus clusters
    // this near the blow swell a stage by this chance
    public static final int    BLOW_GORGER_RANGE   = 48;
    public static final int    BLOW_COCOON_RANGE   = 24;
    public static final int    BLOW_PUSTULE_RANGE  = 6;
    public static final float  BLOW_PUSTULE_SWELL  = 0.35F;
    // Contravoid to suture the tear, by the ribs it grew, at least one rib's worth; and how long it draws shut once paid with every rib down
    public static final int    SUTURE_PER_RIB      = 2000;
    public static final int    SUTURE_CLOSE_TICKS  = 60;
    // While left alone and before any Contravoid goes into its suture, each rib standing breathes this much Contravoid a second out of the tear into
    // Contravoid collectors this far from its core. About an hour of it pays the suture of the ribs it had
    public static final float  LEAK_PER_RIB        = 0.5F;
    public static final int    LEAK_RANGE          = 12;
    // Once sutured, the flesh dies back from the core outward this many columns a tick, this far past the breach's reach or a nexus's radius
    public static final int    WITHER_COLUMNS_PER_TICK = 2;
    public static final int    WITHER_MARGIN       = 8;
    // How far its tentacles dig their pools, past which nothing of a breach with ribs is found
    public static final int    POOL_REACH          = Math.round(TENTACLE_FROM) + TENTACLE_REACH + DIG_DISTANCE;
    // A closed node's scar: its taint never heals under the floor, it keeps this share of its flow, and broken again it starts with this share of the
    // last breach's mass and grows one rib fewer than it did, never fewer than one
    public static final float  SCAR_TAINT_FLOOR    = 40;
    public static final double SCAR_FLOW           = 0.75;
    public static final double REBREAK_MASS_SHARE  = 0.5;

    private InvasionBalance()
    {
    }
}
