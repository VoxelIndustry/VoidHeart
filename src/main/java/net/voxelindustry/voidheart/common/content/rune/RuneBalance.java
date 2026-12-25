package net.voxelindustry.voidheart.common.content.rune;

/**
 * The numbers of the rune system, all guesses to tune from play.
 */
public final class RuneBalance
{
    public static final int ELEMENT_WEIGHT = 5;

    /** Essence an element glyph draws from the Graving Table when laid. */
    public static final int ELEMENT_ESSENCE    = 250;
    /** Essence each aspect's tank in the Graving Table holds. */
    public static final int TABLE_TANK         = 1_000;

    /** Essence of its rune's element a Rune Staff holds at least, and how many casts it holds once its rune asks more than that allows. */
    public static final int    STAFF_CHARGE          = 3_000;
    public static final int    STAFF_CASTS           = 12;
    /**
     * How much harder a rune let go by hand or laid in the world strikes than the base harms below say, and every litany with it: enough that a staff
     * holds its own beside a netherite blade in the Daedalus. A weapon's or armor's rune, which rides on blows already struck, keeps the base.
     */
    public static final float  CAST_DAMAGE_SCALE     = 3;
    /** Essence a cast draws: a base, and more the heavier the rune. */
    public static final int    CAST_BASE             = 10;
    public static final int    CAST_PER_WEIGHT       = 3;
    /** Ticks the glyph lights on the staff's head before the cast leaves it. */
    public static final int    CAST_WINDUP           = 4;
    public static final int    COOLDOWN_BASE         = 10;
    public static final int    COOLDOWN_PER_WEIGHT   = 2;
    /** How far a staff's Touch reaches, in blocks. */
    public static final double TOUCH_REACH           = 4;
    public static final double BOLT_SPEED            = 1.1;
    public static final double BOLT_RANGE            = 32;
    public static final int    FIERY_BURN_SECONDS    = 5;
    public static final float  FIERY_BOLT_DAMAGE     = 3;
    public static final double FIERY_BOLT_KNOCKBACK  = 0.6;
    /** Ticks Stillness's Touch keeps a creature from jumping and sprinting. */
    public static final int    STILLED_TICKS         = 100;
    /** Ticks a Stillness Bolt pins its target in place. */
    public static final int    PINNED_TICKS          = 30;
    /** What a boss takes instead of being stilled or pinned: a brief slow. */
    public static final int    BOSS_SLOW_TICKS       = 20;

    /**
     * Essence of its rune's element a weapon holds at least, and an armor piece, and how many answers each holds once its rune asks more than that allows.
     * Armor answers every blow taken with no aim, so it holds as many as a few fights ask before a pedestal.
     */
    public static final int    WEAPON_CHARGE         = 600;
    public static final int    WEAPON_ANSWERS        = 30;
    public static final int    ARMOR_CHARGE          = 400;
    public static final int    ARMOR_ANSWERS         = 40;
    /** Share of a cast's cost an armor piece's answer draws: it rides on a blow already taken, and answers far more often than a hand chooses to. */
    public static final float  ARMOR_PRICE_SHARE     = 0.5F;
    /** Essence of each element a Rune Pedestal holds, and what it pours into the tool floating over it every {@link #PEDESTAL_POUR_TICKS}. */
    public static final int    PEDESTAL_TANK         = 1_000;
    public static final int    PEDESTAL_POUR         = 60;
    public static final int    PEDESTAL_POUR_TICKS   = 10;
    /** Void energy a Rune Pedestal draws for each point of charge it pours into a Void rune, which no essence pays. */
    public static final long   PEDESTAL_VOID_PER_CHARGE = 24;
    /** Memoriam shards and Graving Ink setting a slate into a weapon or armor piece takes, so it remembers the rune. */
    public static final int    GEAR_MEMORIAM         = 1;
    public static final int    GEAR_INK              = 1;
    /** How far Kill's rune leaps from the slain to the next creature, and how far Wound and Brink look for one when no attacker is in reach. */
    public static final double LEAP_REACH            = 8;
    /** How wide Fall's Touch lands around the wearer. */
    public static final double FALL_RADIUS           = 3;
    /** Blocks a wearer must fall for Fall to answer the landing, hurt or not. */
    public static final double FALL_MIN_DISTANCE     = 4;
    /** Brink answers when the wearer drops below this share of their health. */
    public static final float  BRINK_SHARE           = 1F / 3;
    /** Ticks before an armor piece's rune answers again: Wound and Fall, then Brink. */
    public static final int    ARMOR_REST_TICKS      = 30;
    public static final int    BRINK_REST_TICKS      = 600;

    // Runes on block faces
    /** Charge a face rune holds of its element, and what it holds as it is graved. */
    public static final int    FACE_CHARGE           = 400;
    public static final int    FACE_START_CHARGE     = 100;
    public static final int    BLOOD_INK             = 800;
    /** Graving Ink a face takes on top of its glyphs' own price. */
    public static final int    FACE_INK              = 1;
    public static final int    FACE_REST_TICKS       = 40;
    /** Ticks between looks at what stands around a face rune, and between refills. */
    public static final int    FACE_SCAN_TICKS       = 4;
    public static final int    FACE_REFILL_TICKS     = 20;
    public static final double APPROACH_RADIUS       = 4;
    public static final double HARM_RADIUS           = 6;
    public static final double GAZE_RANGE            = 16;
    /** Ticks a player must look at a Gaze rune before it answers. */
    public static final int    GAZE_TICKS            = 20;
    /** How far a face rune's Touch reaches, and how far Signal looks for a creature in front of it. */
    public static final double FACE_TOUCH_REACH      = 4.5;
    public static final double FACE_SIGNAL_REACH     = 8;
    /** Charge ley under a face rune gives each refill when fully met, and the ley it asks for that. */
    public static final int    FACE_LEY_CHARGE       = 4;
    public static final double FACE_LEY_NEED         = 2;
    /** Charge void energy pours into a Void face rune each refill, at most. */
    public static final int    FACE_VOID_POUR        = 10;

    // Complexes of several runes
    /** Strain each edge of a complex weighs on top of its runes. */
    public static final int    EDGE_WEIGHT           = 1;
    /** Memoriam shards and Graving Ink setting a slate into a Graven Tablet takes, and the ink each edge costs when the complex is laid. */
    public static final int    TABLET_NODE_MEMORIAM  = 1;
    public static final int    TABLET_NODE_INK       = 1;
    public static final int    EDGE_INK              = 1;
    /** Ticks a Graven Tablet's ghost waits for the same face to be used again before it is forgotten. */
    public static final int    CONFIRM_TICKS         = 200;
    /** Ticks between a Tide rune's beats off a ley line, divided by the moon's tide on one. */
    public static final int    TIDE_TICKS            = 40;
    /** Ticks every rune upstream of a Concord rune must act within for it to answer. */
    public static final int    CONCORD_WINDOW        = 40;
    /** Ticks an output rune holds its redstone signal after it acts. */
    public static final int    OUTPUT_PULSE_TICKS    = 4;
    /** Work every complex in every level shares each server tick: a rune looking about costs one, a rune acting several. */
    public static final int    COMPLEX_TICK_BUDGET   = 384;
    public static final int    COMPLEX_LOOK_COST     = 1;
    public static final int    COMPLEX_ACT_COST      = 8;
    /** Ticks a Stillness rune on blocks holds a falling block where it lies. */
    public static final int    HOLD_FALLING_TICKS    = 600;
    /** Items a Suffering rune takes from a container each time it acts. */
    public static final int    SUFFERING_TAKE        = 16;

    // Runes acting on blocks and items
    /** How far a Bolt or Beam on blocks looks out from its face, how many blocks a Beam takes, and how many a Chain joins. */
    public static final int    TARGET_LINE_BLOCKS    = 8;
    public static final int    TARGET_BEAM_BLOCKS    = 6;
    public static final int    TARGET_CHAIN_BLOCKS   = 16;
    /** A Burst or Ward on blocks works the rune's square widened by this on every side, a layer at a time, as many layers deep as a Bolt's lane runs. */
    public static final int    TARGET_BURST_RADIUS   = 1;
    /** How far around the point a rune upstream acted at the items a rune answering it gathers lie, when it touched no block or item. */
    public static final double TARGET_ITEM_RADIUS    = 2.5;
    /** How many blocks past the blocks in front of it, on every side, a Burst or Ward on items gathers: a Lesser rune's reach is 9 blocks wide. */
    public static final int    TARGET_ITEM_BURST_BLOCKS = 4;
    /** Durability an Offering on an item mends each answer. */
    public static final int    OFFERING_REPAIR       = 25;

    // Forms: how far each reaches and how wide it spreads, before Deep
    /** How far a staff's Beam runs, and how far a staff looks for the first creature of a Chain, the point of a Burst or the ground of a Ward. */
    public static final double BEAM_RANGE            = 16;
    public static final double CHAIN_REACH           = 12;
    public static final double BURST_REACH           = 12;
    public static final double WARD_REACH            = 8;
    /** A Beam strikes what passes within this of its line. */
    public static final double BEAM_WIDTH            = 0.4;
    /** How far a Chain leaps from one creature to the next, and how many it links. */
    public static final double CHAIN_LEAP            = 6;
    public static final int    CHAIN_LINKS           = 4;
    public static final double BURST_RADIUS          = 3.5;
    public static final double WARD_RADIUS           = 3;
    /** The widest a Ward or a Void hole may spread, whatever stretches it. */
    public static final double WARD_WIDEST           = 8;
    /** How long a Ward lingers, and how often it acts on those inside. */
    public static final int    WARD_TICKS            = 200;
    public static final int    WARD_PULSE            = 20;

    // Fiery releases
    public static final float  FIERY_LINE_DAMAGE     = 2;
    public static final float  FIERY_BURST_DAMAGE    = 4;
    public static final double FIERY_BURST_PUSH      = 0.9;
    public static final int    EMBER_SECONDS         = 2;

    // Stillness holds
    /** Ticks a Beam slows what it crosses, and how much shorter each link of a Chain holds than the one before. */
    public static final int    STILLNESS_SLOW_TICKS  = 60;
    public static final float  STILLNESS_CHAIN_FADE  = 0.8F;
    public static final int    STILL_AIR_TICKS       = 30;

    // Suffering takes from one and gives to another
    /** Ticks an open wound bleeds, and the harm it does each second the wounded moves. */
    public static final int    BLEED_TICKS           = 100;
    /** How long a Verdant rune's harm roots its target, as Rooting Oil's does. */
    public static final int    VERDANT_ROOT_TICKS    = 30;
    public static final float  BLEED_DAMAGE          = 1;
    public static final float  SUFFERING_DAMAGE      = 3;
    public static final float  SUFFERING_LINE_DAMAGE = 2;
    /** Food the caster of a Suffering Bolt gains for each point of harm it does. */
    public static final float  SUFFERING_FEED        = 0.5F;
    /** Charge a Suffering Beam drains into its carrier for each point of harm, a Burst for each creature it wounds, and a Ward for each death inside. */
    public static final int    SUFFERING_DRAIN       = 5;
    public static final int    SUFFERING_BURST_FEED  = 15;
    public static final int    SUFFERING_DEATH_FEED  = 60;

    // Contravoid unmakes
    public static final int    RADIANT_TICKS         = 60;

    // Void folds
    /** Ticks a creature folded out of step can't act, and a Beam's shorter fold. */
    public static final int    FOLD_TICKS            = 40;
    public static final int    FOLD_LINE_TICKS       = 20;
    /** How far a Void Bolt or Chain pulls from, and how hard. */
    public static final double VOID_PULL_RADIUS      = 4;
    public static final double VOID_PULL             = 0.8;
    /** Ticks a Void Burst's hole stays open, pulling inward. */
    public static final int    HOLE_TICKS            = 60;

    // Offering gives, never to its user
    public static final float  OFFERING_HEAL         = 4;
    public static final float  OFFERING_LINE_HEAL    = 3;
    public static final int    OFFERING_SHIELD_TICKS = 200;
    public static final int    QUICKEN_TICKS         = 200;
    public static final int    SHRINE_TICKS          = 60;
    /** An Offering Beam binds a tether: how long it holds, how often it gives and what each pulse mends, and the charge its cast draws more for them. */
    public static final int    TETHER_TICKS          = 100;
    public static final int    TETHER_PULSE_TICKS    = 10;
    public static final float  TETHER_HEAL           = 1.5F;
    public static final int    TETHER_COST           = 40;
    /** How long a Scoured rune slows the corruption rising in a player it reaches, and by how much. */
    public static final int    SCOUR_TAINT_TICKS     = 1200;
    public static final float  SCOUR_TAINT_SLOW      = 0.5F;

    // How a rune's weight reads in its tooltip, in words: alone, light up to HEFT_LIGHT and heavy up to HEFT_HEAVY; against its holder, it weighs on them
    // from HEFT_ON_YOU_SHARE / HEFT_ON_YOU_DIVISOR of what they bear
    public static final int    HEFT_LIGHT            = 10;
    public static final int    HEFT_HEAVY            = 25;
    public static final int    HEFT_ON_YOU_SHARE     = 3;
    public static final int    HEFT_ON_YOU_DIVISOR   = 4;

    /** Ticks a Still rune, other than a Bolt, gathers before it acts, and how wide its ring of script starts. */
    public static final int    STILL_WAIT_TICKS      = 16;
    public static final double STILL_GATHER_RADIUS   = 1.4;

    // Tempers
    public static final float  SEARING_STRENGTH      = 1.5F;
    public static final float  SEARING_DURATION      = 0.6F;
    // Searing pays for its strength in weight and in shorter effects, not in a longer rest, which left it weaker than plain
    public static final float  SEARING_REST          = 1;
    public static final float  STILL_DURATION        = 1.6F;
    public static final float  STILL_SPEED           = 0.6F;
    /** Charge a Wrung rune drinks back for each point of harm it does. */
    public static final float  WRUNG_CHARGE_PER_HARM = 4;
    public static final float  DEEP_RANGE            = 1.5F;
    public static final float  DEEP_IN_VOID          = 1.5F;
    public static final float  DEEP_OUT_OF_VOID      = 1;
    public static final float  FOULED_STRENGTH       = 1.4F;
    public static final int    FOULED_CORRUPTION     = 2;

    // Profane glyphs, each a ley glyph's stronger double
    /** Corruption each Deities glyph in a rune costs its user every time the rune answers, and what laying one costs its inscriber, once. */
    public static final int    PROFANE_CORRUPTION    = 3;
    public static final int    PROFANE_LAYING        = 5;
    /** Harm Hunger does as a touch, a bolt, along a line or chain, around a burst or gullet, and each pulse of a ward. */
    public static final float  HUNGER_DAMAGE         = 4;
    public static final float  HUNGER_BOLT_DAMAGE    = 5;
    public static final float  HUNGER_LINE_DAMAGE    = 3;
    public static final float  HUNGER_SPREAD_DAMAGE  = 3.5F;
    public static final float  HUNGER_PIT_DAMAGE     = 1.5F;
    /** Health its user mends for each point of harm Hunger does, and the charge a rune laid in the world drinks back instead. */
    public static final float  HUNGER_MEND           = 0.4F;
    public static final int    HUNGER_DRINK          = 4;
    /** Ticks of hunger a player struck by Hunger is left with, and the exhaustion each answer gnaws from its own user. */
    public static final int    HUNGER_STARVE_TICKS   = 100;
    public static final float  HUNGER_GNAW           = 2;
    /** How wide a Gullet opens, how hard it drags what stands inside toward its throat, and how far a staff looks for its point. */
    public static final double GULLET_RADIUS         = 5;
    public static final double GULLET_PULL           = 1.2;
    /** Teeth bites harder than Searing, without resting longer, and every harm it does opens a wound. */
    public static final float  TEETH_STRENGTH        = 1.6F;
    /** A Glut rune's strength grows by this for each kill in a row, each within the spree's window of the last, up to its cap. */
    public static final float  GLUT_STEP             = 0.25F;
    public static final int    GLUT_MAX_STEPS        = 4;
    public static final int    GLUT_SPREE_TICKS      = 100;

    /**
     * Corruption a rune costs its user each time it answers: Fouled's, and each Deities glyph's.
     */
    public static int corruption(Rune rune)
    {
        int corruption = 0;
        for (var placement : rune.placements())
            corruption += corruption(placement.glyph());
        return corruption;
    }

    public static int corruption(Glyph glyph)
    {
        if (glyph == Glyph.FOULED)
            return FOULED_CORRUPTION;
        return glyph.profane() ? PROFANE_CORRUPTION : 0;
    }

    /**
     * How much stronger a Glut rune answers after this many kills in a row, counting the one it answers.
     */
    public static float glutStrength(int spree)
    {
        return 1 + GLUT_STEP * Math.clamp(spree - 1, 0, GLUT_MAX_STEPS);
    }

    /**
     * Essence an armor piece's answer draws: a share of a cast's, never less than one.
     */
    public static int armorCost(Rune rune)
    {
        return Math.max(1, Math.round(castCost(rune) * ARMOR_PRICE_SHARE));
    }

    public static int castCost(Rune rune)
    {
        int cost = CAST_BASE + CAST_PER_WEIGHT * rune.weight();
        // An Offering Beam's tether mends pulse by pulse for its whole course, all paid by the cast
        if (rune.has(Glyph.OFFERING) && rune.of(GlyphRole.FORM).stream().anyMatch(form -> form.glyph().delivery() == FormDelivery.BEAM))
            cost += TETHER_COST;
        return cost;
    }

    /**
     * Essence a Rune Staff holds for a rune whose cast draws this much: enough for {@link #STAFF_CASTS} casts, and never less than {@link #STAFF_CHARGE}.
     */
    public static int staffCapacity(int demand)
    {
        return Math.max(STAFF_CHARGE, STAFF_CASTS * demand);
    }

    /**
     * Essence a weapon holds for a rune whose answer draws this much: enough for {@link #WEAPON_ANSWERS} answers, and never less than {@link #WEAPON_CHARGE}.
     */
    public static int weaponCapacity(int demand)
    {
        return Math.max(WEAPON_CHARGE, WEAPON_ANSWERS * demand);
    }

    /**
     * Essence an armor piece holds for a rune whose answer draws this much: enough for {@link #ARMOR_ANSWERS} answers, and never less than
     * {@link #ARMOR_CHARGE}.
     */
    public static int armorCapacity(int demand)
    {
        return Math.max(ARMOR_CHARGE, ARMOR_ANSWERS * demand);
    }

    /**
     * Ticks a staff rests after a cast, longer for a Searing rune.
     */
    public static int cooldown(Rune rune)
    {
        int ticks = COOLDOWN_BASE + COOLDOWN_PER_WEIGHT * rune.weight();
        return rune.has(Glyph.SEARING) ? Math.round(ticks * SEARING_REST) : ticks;
    }

    /**
     * What laying a glyph costs, paid once and never given back.
     */
    public enum Payment
    {
        /** The element's own essence, from the table's tanks */
        ESSENCE,
        /** Graving Ink from the inscriber's inventory, one per cell the glyph covers */
        INK,
        /** A crystal shard of the temper's habit, of any crystal */
        SHARD,
        /** The inscriber's own corruption, for a profane glyph */
        CORRUPTION
    }

    public record Cost(Payment payment, int amount)
    {
    }

    public static Cost cost(Glyph glyph)
    {
        if (glyph.counterpart() != null)
            return new Cost(Payment.CORRUPTION, PROFANE_LAYING);
        return switch (glyph.role())
        {
            case ELEMENT -> new Cost(Payment.ESSENCE, ELEMENT_ESSENCE);
            case TEMPER -> new Cost(Payment.SHARD, 1);
            case FORM, TRIGGER, TARGET -> new Cost(Payment.INK, glyph.shape().size());
        };
    }

    private RuneBalance()
    {
    }

    public static int weight(BuiltInGlyph glyph)
    {
        return switch (glyph)
        {
            case FIERY, STILLNESS, SUFFERING, CONTRAVOID, VOID, OFFERING, HUNGER -> ELEMENT_WEIGHT;

            case TOUCH -> 0;
            case BOLT -> 5;
            case CHAIN, BEAM -> 10;
            case BURST, WARD, GULLET -> 15;

            case CAST, STRIKE, WOUND, TREAD, SIGNAL, ANSWER -> 0;
            case KILL, GLUT, FALL, APPROACH, HARM, TIDE, REST, CHANGE, TILTH -> 2;
            case BRINK, HEARTBREAK, GAZE, CONCORD -> 5;

            case SEARING, STILL, SCOURED, VERDANT -> 5;
            case DEEP -> 5;
            case WRUNG -> 10;
            case CLEAR -> 15;
            // Paid in corruption on each use instead
            case FOULED, TEETH -> 0;

            case BLOCK -> 5;
            // One less than Block, so that attunement 3 bears the whole crop farm pattern
            case ITEM -> 4;
        };
    }
}
