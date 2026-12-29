package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * The one stem a garden's bud and what opens from it stand on: straight up from the ground, then bent over an even arc at its end. Pure, so what is struck
 * and what is drawn agree.
 *
 * @param straight how long it is under its crook, in blocks
 * @param crook    how long its crook is, in blocks
 * @param bend     how far over its end is, in degrees from upright
 * @param sunk     how far its foot is under the ground, in blocks
 */
public record GreatStem(float straight, float crook, float bend, float sunk)
{
    public float length()
    {
        return straight + crook;
    }

    /** How far over it is at a share of its length, in radians from upright. */
    public float over(float along)
    {
        return Math.max(0, along * length() - straight) / crook * bend * Mth.DEG_TO_RAD;
    }

    /** How far out ahead of its foot it is at a share of its length, in blocks. */
    public float out(float along)
    {
        float over = over(along);
        return over < 1.0E-3F ? 0 : arc() * (1 - Mth.cos(over));
    }

    /** How high over the ground it is at a share of its length, in blocks. */
    public float up(float along)
    {
        float over = over(along);
        return over < 1.0E-3F ? length() * along - sunk : straight - sunk + arc() * Mth.sin(over);
    }

    /** The radius its crook bends round. */
    private float arc()
    {
        return crook / Math.max(1.0E-3F, bend * Mth.DEG_TO_RAD);
    }
}
