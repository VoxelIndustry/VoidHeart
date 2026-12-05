package net.voxelindustry.voidheart.common.content.rune;

/**
 * When the triggers of weapon and armor runes answer, apart from the game: a full draw for Strike, the step below a share of health for Brink, and the rest
 * each piece takes between answers. A swing's charge for Strike is read by ChargedSwings, the rapier's rule.
 */
public final class GearTriggers
{
    private GearTriggers()
    {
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
     * Whether a landing answers Fall: one from at least {@link RuneBalance#FALL_MIN_DISTANCE} blocks, whether or not it hurt, so feather falling or a slime
     * block still lets it answer. A landing in water never reaches here.
     */
    public static boolean landsHard(double fallDistance)
    {
        return fallDistance >= RuneBalance.FALL_MIN_DISTANCE;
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
