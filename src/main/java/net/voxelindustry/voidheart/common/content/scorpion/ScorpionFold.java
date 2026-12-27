package net.voxelindustry.voidheart.common.content.scorpion;

/**
 * How a scorpion folds up, 0 standing and 1 the size of what is carried away: its limbs tuck in first, then it draws together. Unfolding is the same run
 * back. Pure and unit tested.
 */
public final class ScorpionFold
{
    /** When its limbs are all in, and when it starts to draw together. */
    private static final double TUCKED = 0.7, SHRINKS = 0.6;
    /** How large it is at the last. */
    public static final float LEAST = 0.14F;

    private ScorpionFold()
    {
    }

    /** One tick further toward folded, or back. */
    public static float step(float fold, boolean folding)
    {
        return Math.clamp(folding ? fold + 1F / ScorpionBalance.FOLD_TICKS : fold - 1F / ScorpionBalance.UNFOLD_TICKS, 0, 1);
    }

    /** How far its limbs are in, 0 to 1. */
    public static float tuck(float fold)
    {
        return eased(fold / TUCKED);
    }

    public static float size(float fold)
    {
        return 1 - (1 - LEAST) * eased((fold - SHRINKS) / (1 - SHRINKS));
    }

    private static float eased(double share)
    {
        double t = Math.clamp(share, 0, 1);
        return (float) (t * t * (3 - 2 * t));
    }
}
