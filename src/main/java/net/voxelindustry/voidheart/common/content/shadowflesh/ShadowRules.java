package net.voxelindustry.voidheart.common.content.shadowflesh;

/**
 * When Shadow Flesh takes its bearer's shape, and what that does and costs. Pure and unit tested.
 */
public final class ShadowRules
{
    /** How much faster the cloud runs than its bearer sprints: twice as fast. */
    public static final double SPEED = 1;
    /** What it adds to a jump, about two blocks and a half. */
    public static final double JUMP = 0.33;
    /** How much further it falls unhurt, so its own jump never hurts it. */
    public static final double SAFE_FALL = 4;
    /** How much harder it steers in the air, where the game ignores a runner's speed. */
    public static final float  AIR_PUSH = 2;
    /** Hunger spent each tick away from the void, over what sprinting costs. Four take a point of food or saturation. */
    public static final float  EXHAUSTION = 0.04F;

    private ShadowRules()
    {
    }

    /**
     * Whether a bearer is a cloud now.
     *
     * @param borne   by something else than their legs: a mount, wings, flight or a Void Armor's frame
     * @param inWater which smoke can't cross
     */
    public static boolean takesForm(boolean grafted, boolean sprinting, boolean borne, boolean inWater)
    {
        return grafted && sprinting && !borne && !inWater;
    }

    /** The hunger a tick as a cloud costs: none in the void, which carries its own. */
    public static float exhaustion(boolean inVoid)
    {
        return inVoid ? 0 : EXHAUSTION;
    }

    /** Whether a cloud's falls are still softened: while it lasts, and once it ends until its bearer lands. */
    public static boolean softensFall(boolean cloud, boolean softened, boolean onGround)
    {
        return cloud || softened && !onGround;
    }
}
