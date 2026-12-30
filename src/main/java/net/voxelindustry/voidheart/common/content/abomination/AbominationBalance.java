package net.voxelindustry.voidheart.common.content.abomination;

/**
 * Every number of the Abominations, all guesses to tune in play.
 */
public final class AbominationBalance
{
    // Frames ----------------------------------------------------------------------------------------------------------

    /** Health, attack damage, movement speed and armour of a frame filled with the maker's own blood, before form, parts and stops. */
    public static double health(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 18;
            case MEDIUM -> 45;
            case LARGE -> 70;
        };
    }

    public static double damage(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 3;
            case MEDIUM -> 8;
            case LARGE -> 10;
        };
    }

    public static double speed(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 0.30;
            case MEDIUM -> 0.28;
            case LARGE -> 0.26;
        };
    }

    public static double armor(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 0;
            case MEDIUM -> 2;
            case LARGE -> 4;
        };
    }

    /** How high a step it takes in its stride: a Medium or Large body walks up a block as a horse does, ridden or not. */
    public static float stepHeight(FrameSize size)
    {
        return size == FrameSize.SMALL ? 0.6F : 1;
    }

    public static float stepVolume(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 0.25F;
            case MEDIUM -> 0.4F;
            case LARGE -> 0.6F;
        };
    }

    /** Ticks the hymn plays while a body of this size knits. */
    public static int hymnTicks(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 30 * 20;
            case MEDIUM -> 60 * 20;
            case LARGE -> 90 * 20;
        };
    }

    /** Essence of the form drawn over a making. */
    public static int essence(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 400;
            case MEDIUM -> 900;
            case LARGE -> 1600;
        };
    }

    /** Draughts of blood a frame takes before parts and stops. */
    public static int baseBlood(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 4;
            case MEDIUM -> 8;
            case LARGE -> 12;
        };
    }

    /** Corruption a making of this size gives its maker, before the blood's share. */
    public static int corruption(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 4;
            case MEDIUM -> 8;
            case LARGE -> 12;
        };
    }

    // Blood -----------------------------------------------------------------------------------------------------------

    /** The part weight a blood holds. */
    public static int budget(BloodTier blood)
    {
        return switch (blood)
        {
            case MAKER -> 3;
            case QUICKENED -> 6;
            case ICHOR -> 10;
        };
    }

    /** How much more health and damage a richer blood gives the same design. */
    public static double vigour(BloodTier blood)
    {
        return switch (blood)
        {
            case MAKER -> 1;
            case QUICKENED -> 1.35;
            case ICHOR -> 1.75;
        };
    }

    /** How much more corruption a making with a richer blood gives. */
    public static double corruptionShare(BloodTier blood)
    {
        return switch (blood)
        {
            case MAKER -> 1;
            case QUICKENED -> 1.5;
            case ICHOR -> 2;
        };
    }

    /** Health a draught of the maker's own blood costs them. */
    public static final float  MAKER_DRAUGHT_HEALTH = 1;
    /** The font never bleeds its maker below this; the hymn holds its note while it can't, and spoils once it has held too long. */
    public static final float  MAKER_FLOOR_HEALTH   = 3;
    public static final int    HOLD_TICKS           = 10 * 20;
    /** How near the font its maker must stand for it to draw their blood. */
    public static final double FONT_REACH           = 2.5;
    /** Draughts in a bottle of Quickened Blood or Ichor. */
    public static final int    BOTTLE_DRAUGHTS      = 4;
    /** Draughts of bottled blood a font holds, enough for the costliest Large making. */
    public static final int    FONT_DRAUGHTS        = 28;
    public static final int    ORGAN_PREVIEW_TICKS  = 30 * 20;

    /** The share of kills by a player who knows Quickened Blood that leave a Void Clot, where clots form. */
    public static final double VOID_CLOT_CHANCE     = 0.08;
    /** The shallowest dungeon whose mobs carry Void Clots. */
    public static final int    VOID_CLOT_DEPTH      = 4;
    /** Gilded Clots a boss gives each player who fought it and knows Ichor. */
    public static final int    GILDED_CLOTS         = 1;

    /** The first small making, the Shoulder Eye: a short hymn, a little blood and Suffering, and a little corruption. */
    public static final int    LESSON_TICKS         = 15 * 20;
    public static final int    LESSON_DRAUGHTS      = 4;
    public static final int    LESSON_ESSENCE       = 300;
    public static final int    LESSON_CORRUPTION    = 2;

    // Forms -----------------------------------------------------------------------------------------------------------

    /** Health mended each second, as a share of the most it has. Earth mends twice as fast on stone or soil, and half as fast elsewhere. */
    public static final double FLESH_REGEN          = 0.015;
    public static final double EARTH_REGEN          = 0.006;
    public static final double EARTH_GROUND_FACTOR  = 2;
    public static final double EARTH_UNGROUNDED     = 0.5;
    /** Share of the most health a Flesh body mends from each kill it makes. */
    public static final double FLESH_KILL_MEND      = 0.15;
    /** Share of the most health a Listless Lead Nugget patches back into a Metal body. */
    public static final double METAL_PATCH          = 0.1;
    public static final float[] WOUND_STAGES        = { 0.75F, 0.5F, 0.25F };
    /** What a warden or boss that shrugs off creatures takes of their blows. */
    public static final double WARDEN_TAKEN         = 0.15;
    public static final int    AMBIENT_INTERVAL     = 240;
    public static final int    SIGHTING_INTERVAL    = 100;

    public static final double FLESH_FIRE_TAKEN     = 1.6;
    public static final double EARTH_MAGIC_TAKEN    = 1.5;
    public static final double EARTH_DAMAGE         = 1.3;
    public static final double EARTH_PHYSICAL_TAKEN = 0.7;
    public static final double EARTH_SPEED          = 0.85;
    public static final double METAL_PHYSICAL_TAKEN = 0.6;
    public static final double METAL_SPEED          = 0.8;
    public static final double METAL_ARMOR          = 4;
    public static final double METAL_HEALTH         = 1.2;
    /** A Wraith body mends slowest of all that mend, and strikes seldom but harder. What it does out of phase is in {@code WraithRules}. */
    public static final double WRAITH_REGEN         = 0.004;
    public static final double WRAITH_DAMAGE        = 1.25;
    /** What the ticks between its blows and its shots are multiplied by. */
    public static final double WRAITH_INTERVAL      = 1.75;

    // Parts -----------------------------------------------------------------------------------------------------------

    public static final double LEGS_SPEED           = 1.2;
    public static final double CLAWS_DAMAGE         = 1.35;
    public static final double MAW_DAMAGE           = 1.15;
    /** Share of the harm a Maw does that it mends into a Flesh body. */
    public static final double MAW_MEND             = 0.3;
    /** Share of the harm a Feeding Mouth does that it mends into any body, by frame size from Small to Large. */
    public static final double[] FEEDING_MEND       = { 0.2, 0.3, 0.4 };
    /** A ridden winged body's flying speed, and a finned one's swimming speed, as shares of its walking speed. */
    public static final double WINGS_FLY_SHARE      = 0.16;
    public static final double FINS_SWIM_SHARE      = 0.15;
    /** How fast a winged body falls at most while it glides, in blocks a tick. */
    public static final double GLIDE_FALL           = 0.12;
    /** How well a finned body swims unridden, as the water movement efficiency depth strider gives. */
    public static final double FINS_WATER_EFFICIENCY = 1;
    /** How high a ridden mount leaps. */
    public static final double MOUNT_JUMP           = 0.6;

    /** A ram is run at a foe between these distances in a clear line, and not again for the cooldown, in ticks. */
    public static final double RAM_MIN              = 4;
    public static final double RAM_MAX              = 12;
    public static final int    RAM_COOLDOWN         = 120;
    /** Ticks it stands with its head lowered before it runs, and the most it runs before giving up. */
    public static final int    RAM_WINDUP           = 10;
    public static final int    RAM_RUN              = 30;
    /** Blocks a tick it runs at, and what its blow is multiplied by. */
    public static final double RAM_SPEED            = 0.55;
    public static final double RAM_DAMAGE           = 1.5;
    /** How far a ram throws what it strikes, by the rammer's size, and how high. */
    public static double ramThrow(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 1.4;
            case MEDIUM -> 2.2;
            case LARGE -> 3.0;
        };
    }

    public static final double RAM_LIFT             = 0.35;
    /** A ridden ram strikes a foe this far in front of the mount's face. */
    public static final double RAM_REACH            = 0.8;

    public static final double SPINES_SHARE         = 0.35;

    /** A gob is spat at a foe between these distances, every so many ticks, hurting by this share of its blow. */
    public static final double SPIT_MIN             = 4;
    public static final double SPIT_MAX             = 16;
    public static final int    SPIT_INTERVAL        = 60;
    public static final double SPIT_DAMAGE          = 0.6;
    public static final float  SPIT_SPEED           = 1.3F;
    /** Ticks a gob's corrosion lasts, and the share of armour each grade of it eats: a Small body's is the first grade, a Large one's the third. */
    public static final int    CORRODE_TICKS        = 120;
    public static final double CORRODE_SHARE        = 0.2;

    /** How much farther eyes see, and how far ears hear through walls, and a Vigilant body's ears. */
    public static final double EYES_SIGHT           = 8;
    public static final double EARS_RANGE           = 16;
    public static final double VIGIL_EARS_RANGE     = 24;
    /** What moves faster than this, in blocks a tick, or struck or was struck this many ticks ago, can be heard. */
    public static final double HEARD_SPEED          = 0.18;
    public static final int    HEARD_FIGHT_TICKS    = 60;
    public static final int    SENSE_INTERVAL       = 10;
    public static final double SENSE_SHOWN_RANGE    = 64;

    /** Armour a carapace adds by size, how well it holds against knockback, and what it costs of speed. */
    public static double carapaceArmor(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 4;
            case MEDIUM -> 6;
            case LARGE -> 8;
        };
    }

    /** How far a bellow carries by size: the monsters it draws stand within it. */
    public static double bellowsReach(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 8;
            case MEDIUM -> 12;
            case LARGE -> 16;
        };
    }

    /** Ticks between bellows while a foe is in reach, how often the monsters drawn are turned back onto it, and how far past its reach they get free. */
    public static final int    BELLOWS_INTERVAL   = 40;
    public static final int    BELLOWS_HOLD_EVERY = 5;
    public static final double BELLOWS_LETS_GO    = 4;
    /** Ticks a bellow's ring takes to run out to its reach, and the sac's swell. */
    public static final int    BELLOWS_RING_TICKS = 10;

    public static final double CARAPACE_KNOCKBACK   = 0.5;
    public static final double CARAPACE_SPEED       = 0.92;

    // Stops -----------------------------------------------------------------------------------------------------------

    public static final double BULK_HEALTH          = 1.3;
    public static final double BULK_SCALE           = 1.15;
    public static final double BULK_SPEED           = 0.9;
    public static final int    BULK_BLOOD           = 3;
    public static final double HASTE_SPEED          = 1.25;
    public static final double HASTE_HEALTH         = 0.85;
    public static final double FEROCITY_DAMAGE      = 1.3;
    /** How far from its maker a companion chases a foe, and how far a Ferocious one strays. */
    public static final double CHASE_RANGE          = 20;
    public static final double FEROCITY_CHASE_RANGE = 28;
    /** How far it notices foes, and how far a Vigilant one does. */
    public static final double FOLLOW_RANGE         = 16;
    public static final double VIGIL_FOLLOW_RANGE   = 24;

    // Upright bodies --------------------------------------------------------------------------------------------------

    /** What standing upright leaves of a body's health, the price of its hands. */
    public static final double BIPED_HEALTH         = 0.65;
    /** Ticks between a beast's bites, as vanilla spaces a mob's blows. */
    public static final int    BEAST_BLOW           = 20;
    /** Ticks between an upright body's blows: its weapon's own pace, kept within these. */
    public static final int    BIPED_BLOW_MIN       = 10;
    public static final int    BIPED_BLOW_MAX       = 34;
    /** Share of its own blow an upright body puts behind each arrow. */
    public static final double BIPED_ARROW_SHARE    = 0.25;
    /** How near a foe comes before a body with a bow strikes it rather than shoots, and how far it must be before it shoots again. */
    public static final double BIPED_CLOSE          = 3;
    public static final double BIPED_OPEN           = 5;
    public static final double BIPED_BOW_RANGE      = 15;
    public static final int    BIPED_BOW_DRAW       = 20;
    public static final int    BIPED_BOW_REST       = 20;
    /** How near a foe must be for it to raise its shield, and how many ticks before its next blow it lowers it. */
    public static final double BIPED_SHIELD_RANGE   = 8;
    public static final int    BIPED_SHIELD_DROP    = 4;

    // Companions ------------------------------------------------------------------------------------------------------

    /** A companion walks back to its maker past the first distance and is drawn to their side past the second. */
    public static final double FOLLOW_START         = 6;
    public static final double FOLLOW_STOP          = 2.5;
    public static final double TELEPORT_DISTANCE    = 20;

    // Guardians -------------------------------------------------------------------------------------------------------

    /** How far from where it is let out a guardian or labourer keeps to the chime it was bound to; farther, it holds its ground there instead. */
    public static final double CHIME_REACH          = 16;
    /** How far from a chime's ring a creature may stand to be bound to it by a Tending Bell. */
    public static final double BELL_REACH           = 48;
    /** How far a creature may stand from whoever tends it on the Tending Bell's ring, which closes past it. */
    public static final double TEND_REACH           = 16;
    /** How far around its chime a guardian fights or a labourer works, and how far a Vigilant one does. */
    public static final double RING                 = 10;
    public static final double VIGIL_RING           = 14;
    /** How far past its ring it chases before turning back. */
    public static final double GUARD_LEASH_MARGIN   = 4;
    /** A guardian keeps within this of its chime while nothing comes, and strolls about it now and then. */
    public static final double GUARD_HOME           = 4;
    public static final double GUARD_STROLL         = 3;
    /** How recently someone must have struck a guardian's ally for it to answer them, in ticks. */
    public static final int    GUARD_MEMORY         = 100;
    public static final int    SEARCH_INTERVAL       = 10;
    public static final int    VIGIL_SEARCH_INTERVAL = 3;

    // Labourers -------------------------------------------------------------------------------------------------------

    /** Stacks a labourer carries in its pouch by size; without one it carries a single stack. */
    public static int pouchSlots(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 9;
            case MEDIUM -> 18;
            case LARGE -> 27;
        };
    }

    public static final int    BARE_SLOTS           = 1;
    /** How near a labourer must stand to a block or its depot to work it. */
    public static final double WORK_REACH           = 2.2;
    /** Ticks a labourer spends on one crop, and on each log of a tree before it falls. */
    public static final int    REAP_TICKS           = 12;
    public static final int    CHOP_TICKS_BASE      = 30;
    public static final int    CHOP_TICKS_PER_LOG   = 4;
    /** Ticks between a labourer's looks over its ring for work. */
    public static final int    SURVEY_INTERVAL      = 40;
    /** Ticks a labourer tries to reach a job before giving it up, and how long it leaves that place alone after. */
    public static final int    JOB_PATIENCE         = 300;
    public static final int    SHUN_TICKS           = 1200;
    /** How far below and above its chime's foot a labourer looks for crops and trees. */
    public static final int    WORK_BELOW           = 3;
    public static final int    WORK_ABOVE           = 4;
    /** A tree is felled whole only while it stands within these bounds of its stump and has enough leaves grown on it, so a built frame of logs is left. */
    public static final int    TREE_MAX_LOGS        = 256;
    public static final int    TREE_MAX_HEIGHT      = 32;
    public static final int    TREE_MAX_SPREAD      = 8;
    public static final int    TREE_MIN_LEAVES      = 4;
    /** A furnace is topped up once its input or fuel falls under this share of a stack, and emptied once its output reaches it. */
    public static final double TOP_UP_SHARE         = 0.5;

    // Expeditions ------------------------------------------------------------------------------------------------------

    /**
     * The part of a wave a creature brings the first time it enters a dungeon or district not yet cleared: a garrison's worth at most, never a
     * player's, since no creature fights as one.
     */
    public static double waveShare(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 0.02;
            case MEDIUM -> 0.05;
            case LARGE -> 0.1;
        };
    }

    /** Ticks between a creature's looks at where it stands, for waves and loans. */
    public static final int    PLACE_INTERVAL       = 20;
    /** A follower within this of where its player stood before a portal or a long jump is carried along. */
    public static final double CARRY_REACH          = 24;
    /** A move longer than this in one tick counts as a jump its followers are carried over. */
    public static final double JUMP_DISTANCE        = 16;
    /** Ticks a Metal creature is held after an arc or a ring of current strikes it. */
    public static final int    STUN_TICKS           = 15;
    /** Ticks after a stun ends in which no arc or ring holds it again, so a gallery's collars can't keep it pinned. */
    public static final int    STUN_GRACE_TICKS     = 100;

    private AbominationBalance()
    {
    }

    // Grafts ------------------------------------------------------------------------------------------------------------------------------------------

    /** How often a graft's feed is looked at, and Hungry eats the loot round it. */
    public static final int    GRAFT_FEED_TICKS     = 20;
    /** How often a Thorned graft pricks what touches it, how hard, and how close it must be. */
    public static final int    GRAFT_THORN_TICKS    = 20;
    public static final float  GRAFT_THORN_DAMAGE   = 1;
    public static final double GRAFT_THORN_REACH    = 0.3;
    /** How often a Nourishing graft mends its maker's side, and how far. */
    public static final int    GRAFT_NOURISH_TICKS  = 100;
    public static final double GRAFT_NOURISH_REACH  = 4;
    /** How far a Hungry graft eats loot, and the share of its health a kill mends. */
    public static final double GRAFT_HUNGRY_REACH   = 3;
    public static final float  GRAFT_HUNGRY_MEND    = 0.1F;
    /** How long a Snaring blow slows, and a Soporific one slows and weakens. */
    public static final int    GRAFT_SNARE_TICKS    = 40;
    public static final int    GRAFT_SOPOR_TICKS    = 60;
    /** How long a Fruit or Sap graft takes to ripen on its back while fed. */
    public static final int    GRAFT_RIPEN_TICKS    = 3600;
    /** How often an Essence graft pours while it keeps to its chime, and how much. */
    public static final int    GRAFT_ESSENCE_TICKS  = 160;
    public static final int    GRAFT_ESSENCE        = 1;
    /** How far a Spores graft's puff reaches when it is struck. */
    public static final double GRAFT_SPORE_REACH    = 3;
    /** How often a Runner graft's labourer sows where it walks, and a Spore graft's sows a few blocks off, and how far off. */
    public static final int    GRAFT_RUNNER_TICKS   = 600;
    public static final int    GRAFT_SPORE_TICKS    = 1200;
    public static final double GRAFT_SPORE_LEAST    = 3;
    public static final double GRAFT_SPORE_MOST     = 5;

    // Memories --------------------------------------------------------------------------------------------------------------------------------------

    /** The share of its health a creature remembers having been down to. */
    public static final float  BRINK_REMEMBERED     = 0.15F;
    /** How near its maker must be for it to take a look at them. */
    public static final double MAKER_SEEN           = 16;

    // Perennial creatures ---------------------------------------------------------------------------------------------------------------------------

    /** Fed ticks a Perennial Cabbage takes to grow a body back, by its size. */
    public static int perennialTicks(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 12_000;
            case MEDIUM -> 24_000;
            case LARGE -> 48_000;
        };
    }

    /** How often a cabbage looks at its feed and grows. */
    public static final int PERENNIAL_STEP_TICKS = 20;
}
