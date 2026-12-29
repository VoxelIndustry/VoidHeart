package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.util.Mth;

/**
 * The rules of closing a breach: its ribs take blows until they break, Contravoid sutures the tear once every rib is down, and the node is left
 * scarred. Pure, so it is unit tested.
 */
public final class BreachClosing
{
    // How much of its width the tear loses as the suture is paid, before it draws shut
    private static final float SUTURE_NARROWING = 0.6F;

    private BreachClosing()
    {
    }

    /**
     * What one blow does to a rib: the striker's attack damage, weakened as a swing is when the weapon hasn't recovered, as vanilla scales a blow.
     *
     * @param strength how far the weapon has recovered since the last swing, from 0 to 1
     */
    public static float blow(double attackDamage, float strength)
    {
        if (!(attackDamage > 0))
            return 0;
        float recovered = Mth.clamp(strength, 0, 1);
        return (float) (attackDamage * (0.2F + recovered * recovered * 0.8F));
    }

    /**
     * How much harm brings down a rib that only partly stands, rising or regrowing: as much of a whole one's health as stands of it.
     */
    public static float partialHealth(int standing, int planned)
    {
        return planned <= 0 ? 0 : InvasionBalance.RIB_HEALTH * Mth.clamp(standing / (float) planned, 0, 1);
    }

    /**
     * Contravoid to suture a tear that grew this many ribs: a rib's worth each, and one rib's worth for a tear that grew none.
     */
    public static int sutureCost(int ribsGrown)
    {
        return InvasionBalance.SUTURE_PER_RIB * Math.max(1, ribsGrown);
    }

    /**
     * How many of the ribs grown are broken.
     */
    public static int broken(int ribsGrown, int brokenMask)
    {
        return Integer.bitCount(brokenMask & grownMask(ribsGrown));
    }

    /**
     * Whether every rib it grew is broken, so the suture can take. A tear that grew none has none to break.
     */
    public static boolean allDown(int ribsGrown, int brokenMask)
    {
        return broken(ribsGrown, brokenMask) >= Math.max(0, ribsGrown);
    }

    /**
     * The lowest rib grown that is broken, or -1 if none is.
     */
    public static int firstBroken(int ribsGrown, int brokenMask)
    {
        int mask = brokenMask & grownMask(ribsGrown);
        return mask == 0 ? -1 : Integer.numberOfTrailingZeros(mask);
    }

    private static int grownMask(int ribsGrown)
    {
        int ribs = Math.clamp(ribsGrown, 0, InvasionBalance.RIBS);
        return ribs >= 31 ? -1 : (1 << ribs) - 1;
    }

    /**
     * Whether a breach has been left alone long enough, since a rib last broke, a blow last landed or Contravoid last came in, to mend and regrow.
     */
    public static boolean quiet(long now, long stirredAt)
    {
        return stirredAt == Long.MIN_VALUE || now - stirredAt >= InvasionBalance.RIB_REGROW_TICKS;
    }

    /**
     * Contravoid a second the tear breathes out into collectors: a share for each rib standing, while it is left alone and before any Contravoid has gone
     * into its suture. A breach under siege holds its breath, so a relay pouring its own leak back into it pays nothing, and once the suture has been
     * fed it leaks no more, so the suture is paid from what was gathered before, never by the breach itself.
     *
     * @param quiet whether it has been left alone, see {@link #quiet}
     */
    public static float leakPerSecond(int ribsGrown, int brokenMask, int paid, boolean quiet)
    {
        if (!quiet || paid > 0)
            return 0;
        int standing = Math.clamp(ribsGrown, 0, InvasionBalance.RIBS) - broken(ribsGrown, brokenMask);
        return InvasionBalance.LEAK_PER_RIB * Math.max(0, standing);
    }

    /**
     * Whether it draws shut now: every rib down and the suture paid in full.
     */
    public static boolean sutured(int ribsGrown, int brokenMask, int paid)
    {
        return allDown(ribsGrown, brokenMask) && paid >= sutureCost(ribsGrown);
    }

    /**
     * How wide the tear stands against its width by its ribs: narrowing as the suture is paid, then to nothing as it draws shut.
     *
     * @param sutured share of the suture paid, from 0 to 1
     * @param closing how far it has drawn shut, from 0 to 1
     */
    public static float narrowing(float sutured, float closing)
    {
        float open = 1 - SUTURE_NARROWING * Mth.clamp(sutured, 0, 1);
        return open * (1 - Mth.clamp(closing, 0, 1));
    }

    /**
     * The least taint a scarred node heals to.
     */
    public static float taintFloor(boolean scarred)
    {
        return scarred ? InvasionBalance.SCAR_TAINT_FLOOR : 0;
    }

    /**
     * A node's taint after healing, held at its scar's floor.
     */
    public static float floored(float taint, boolean scarred)
    {
        return Math.max(taint, taintFloor(scarred));
    }

    /**
     * A node's taint going from one value to another, healing held at its scar's floor, though a node already under it is never raised by healing.
     */
    public static float healed(float before, float after, boolean scarred)
    {
        return after >= before ? after : Math.max(after, Math.min(before, taintFloor(scarred)));
    }

    /**
     * Mass a scarred node's breach starts with when it breaks again.
     */
    public static double rebreakMass(double lastMass)
    {
        return Double.isFinite(lastMass) ? Math.max(0, lastMass) * InvasionBalance.REBREAK_MASS_SHARE : 0;
    }

    /**
     * The most ribs a scarred node's breach grows when it breaks again: one fewer than the last, and at least one.
     */
    public static int rebreakRibs(int lastRibs)
    {
        return Math.clamp(lastRibs - 1, 1, InvasionBalance.RIBS);
    }
}
