package net.voxelindustry.voidheart.common.content.rune;

/**
 * The numbers of the rune system, all guesses to tune from play.
 */
public final class RuneBalance
{
    public static final int ELEMENT_WEIGHT = 5;

    /** Essence an element glyph draws from the Graving Table when laid. */
    public static final int ELEMENT_ESSENCE    = 250;
    /** Experience levels a Void or Offering glyph takes when laid, since neither is an essence. */
    public static final int ELEMENT_EXPERIENCE = 3;
    /** Essence each aspect's tank in the Graving Table holds. */
    public static final int TABLE_TANK         = 1_000;

    /** Essence of its rune's element a Rune Staff holds. */
    public static final int    STAFF_CHARGE          = 1_000;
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

    /** Essence of its rune's element a weapon holds, and an armor piece. */
    public static final int    WEAPON_CHARGE         = 600;
    public static final int    ARMOR_CHARGE          = 400;
    /** Essence of each element a Rune Pedestal holds, and what it pours into the tool floating over it every {@link #PEDESTAL_POUR_TICKS}. */
    public static final int    PEDESTAL_TANK         = 1_000;
    public static final int    PEDESTAL_POUR         = 20;
    public static final int    PEDESTAL_POUR_TICKS   = 10;
    /** Void energy a Rune Pedestal draws for each point of charge it pours into a Void rune, which no essence pays. */
    public static final long   PEDESTAL_VOID_PER_CHARGE = 24;
    /** Memoriam shards and Graving Ink setting a slate into a weapon or armor piece takes, so it remembers the rune. */
    public static final int    GEAR_MEMORIAM         = 1;
    public static final int    GEAR_INK              = 1;
    /** How charged a swing must be for Strike, the rapier's rule, so spam clicking does nothing. */
    public static final float  STRIKE_CHARGE         = 0.9F;
    /** How far Kill's rune leaps from the slain to the next creature, and how far Wound and Brink look for one when no attacker is in reach. */
    public static final double LEAP_REACH            = 8;
    /** How wide Fall's Touch lands around the wearer. */
    public static final double FALL_RADIUS           = 3;
    /** Brink answers when the wearer drops below this share of their health. */
    public static final float  BRINK_SHARE           = 1F / 3;
    /** Ticks before an armor piece's rune answers again: Wound and Fall, then Brink. */
    public static final int    ARMOR_REST_TICKS      = 30;
    public static final int    BRINK_REST_TICKS      = 600;

    public static int castCost(Rune rune)
    {
        return CAST_BASE + CAST_PER_WEIGHT * rune.weight();
    }

    public static int cooldown(Rune rune)
    {
        return COOLDOWN_BASE + COOLDOWN_PER_WEIGHT * rune.weight();
    }

    /**
     * What laying a glyph costs, paid once and never given back.
     */
    public enum Payment
    {
        /** The element's own essence, from the table's tanks */
        ESSENCE,
        EXPERIENCE,
        /** Graving Ink from the inscriber's inventory, one per cell the glyph covers */
        INK,
        /** A crystal shard of the temper's habit, of any crystal */
        SHARD
    }

    public record Cost(Payment payment, int amount)
    {
    }

    public static Cost cost(Glyph glyph)
    {
        return switch (glyph.role())
        {
            case ELEMENT -> glyph == Glyph.VOID || glyph == Glyph.OFFERING
                            ? new Cost(Payment.EXPERIENCE, ELEMENT_EXPERIENCE)
                            : new Cost(Payment.ESSENCE, ELEMENT_ESSENCE);
            case TEMPER -> new Cost(Payment.SHARD, 1);
            case FORM, TRIGGER, TARGET -> new Cost(Payment.INK, glyph.shape().size());
        };
    }

    private RuneBalance()
    {
    }

    public static int weight(Glyph glyph)
    {
        return switch (glyph)
        {
            case FIERY, STILLNESS, SUFFERING, CONTRAVOID, VOID, OFFERING -> ELEMENT_WEIGHT;

            case TOUCH -> 0;
            case BOLT -> 5;
            case CHAIN, BEAM -> 10;
            case BURST, WARD -> 15;

            case CAST, STRIKE, WOUND, TREAD, SIGNAL, ANSWER -> 0;
            case KILL, FALL, APPROACH, HARM, TIDE, REST, CHANGE -> 2;
            case BRINK, HEARTBREAK, GAZE, CONCORD -> 5;

            case SEARING, STILL, SCOURED -> 5;
            case WRUNG, DEEP -> 10;
            case CLEAR -> 15;
            // Paid in corruption on each use instead
            case FOULED -> 0;

            case BLOCK, ITEM -> 5;
        };
    }
}
