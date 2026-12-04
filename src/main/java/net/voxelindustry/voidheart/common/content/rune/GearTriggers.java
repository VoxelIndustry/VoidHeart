package net.voxelindustry.voidheart.common.content.rune;

/**
 * When the triggers of weapon and armor runes answer, apart from the game: a charged swing or a full draw for Strike, the step below a share of health for
 * Brink, and the rest each piece takes between answers.
 */
public final class GearTriggers
{
    private GearTriggers()
    {
    }

    /**
     * Whether a melee hit struck with this much of the swing's charge answers Strike.
     */
    public static boolean swingStrikes(float swingCharge)
    {
        return swingCharge >= RuneBalance.STRIKE_CHARGE;
    }

    /**
     * Whether an arrow answers Strike where it lands: a bow's only when drawn full, a crossbow's always, as its bolt is always loaded full.
     */
    public static boolean shotStrikes(boolean fromBow, boolean fullDraw)
    {
        return !fromBow || fullDraw;
    }

    /**
     * Whether a hit took the wearer from at or above the brink to below it, still alive. Health already below it doesn't answer again.
     */
    public static boolean crossesBrink(float before, float after, float max)
    {
        float brink = max * RuneBalance.BRINK_SHARE;
        return after > 0 && after < brink && before >= brink;
    }

    /**
     * Whether a piece that may answer again at {@code readyAt} answers now.
     */
    public static boolean rested(long now, long readyAt)
    {
        return now >= readyAt;
    }

    /**
     * The ticks an armor piece's rune rests after answering this trigger.
     */
    public static int rest(Glyph trigger)
    {
        return trigger == Glyph.BRINK ? RuneBalance.BRINK_REST_TICKS : RuneBalance.ARMOR_REST_TICKS;
    }
}
