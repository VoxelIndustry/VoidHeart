package net.voxelindustry.voidheart.common.content.abomination;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * What a making may hold and what it costs: parts within the frame's slots and the blood's budget, the maker's own blood for Small frames alone, an organ
 * with enough ranks, a calling the organ offers, an empty place for a body of that size, a saddle back on a Medium or Large mount or soldier and nowhere else,
 * one mouth, a graft only of a strain its form takes, and no seat on an upright body.
 */
public final class MakingRules
{
    public enum Refusal
    {
        TOO_MANY_PARTS,
        OVER_BUDGET,
        MAKER_BLOOD_SMALL_ONLY,
        TOO_FEW_RANKS,
        UNKNOWN_PART,
        /** The font holds fewer draughts of the making's bottled blood than it takes. */
        SHORT_OF_BLOOD,
        PLACE_TAKEN,
        /** A mount needs a saddle back. */
        NO_SADDLE,
        /** A Small frame carries no rider, so it is never a mount and takes no saddle back. */
        TOO_SMALL_TO_RIDE,
        /** A saddle back only serves a mount, or a soldier that carries others to war. */
        SADDLE_UNRIDDEN,
        /** A body has one mouth: a Maw or a Feeding Mouth, not both. */
        ONE_MOUTH,
        /** The graft's strain doesn't take in this frame's form, see {@link GraftRules#fits}. */
        UNFIT_GRAFT,
        /** An upright body has no back to ride, so it is never a mount and takes no saddle back. */
        UPRIGHT_UNRIDDEN
    }

    private MakingRules()
    {
    }

    /**
     * Everything that keeps this design from being made, none when it can be.
     *
     * @param ranks     the complete ranks of pipes behind the organ's console
     * @param known     the parts its maker has learned
     * @param placeTaken whether the maker has no place left for this body
     */
    public static List<Refusal> check(AbominationDesign design, int ranks, Collection<AbominationPart> known, boolean placeTaken)
    {
        return check(design, ranks, known, placeTaken, Integer.MAX_VALUE);
    }

    /**
     * Everything that keeps this design from being made, none when it can be.
     *
     * @param ranks      the complete ranks of pipes behind the organ's console
     * @param known      the parts its maker has learned
     * @param placeTaken whether the maker has no place left for this body
     * @param bloodHeld  the draughts of the design's blood the font holds, without limit for the maker's own
     */
    public static List<Refusal> check(AbominationDesign design, int ranks, Collection<AbominationPart> known, boolean placeTaken, int bloodHeld)
    {
        var refusals = new ArrayList<Refusal>();
        if (design.parts().size() > design.size().slots())
            refusals.add(Refusal.TOO_MANY_PARTS);
        if (design.weight() > AbominationBalance.budget(design.blood()))
            refusals.add(Refusal.OVER_BUDGET);
        if (design.blood() == BloodTier.MAKER && design.size() != FrameSize.SMALL)
            refusals.add(Refusal.MAKER_BLOOD_SMALL_ONLY);
        if (ranks < design.size().ranks())
            refusals.add(Refusal.TOO_FEW_RANKS);
        if (!known.containsAll(design.parts()))
            refusals.add(Refusal.UNKNOWN_PART);
        if (bloodHeld < blood(design))
            refusals.add(Refusal.SHORT_OF_BLOOD);
        if (placeTaken)
            refusals.add(Refusal.PLACE_TAKEN);
        boolean mount = design.calling() == Calling.MOUNT;
        boolean saddle = design.has(AbominationPart.SADDLE_BACK);
        if (mount && !saddle)
            refusals.add(Refusal.NO_SADDLE);
        if ((mount || saddle) && design.size() == FrameSize.SMALL)
            refusals.add(Refusal.TOO_SMALL_TO_RIDE);
        if (saddle && !mount && design.calling() != Calling.SOLDIER)
            refusals.add(Refusal.SADDLE_UNRIDDEN);
        if (design.has(AbominationPart.MAW) && design.has(AbominationPart.FEEDING_MOUTH))
            refusals.add(Refusal.ONE_MOUTH);
        if (design.graft() != null && !GraftRules.fits(design.form().kind(), design.graft()))
            refusals.add(Refusal.UNFIT_GRAFT);
        if (design.biped() && (mount || saddle))
            refusals.add(Refusal.UPRIGHT_UNRIDDEN);
        return refusals;
    }

    /** Draughts of blood the making takes: the frame's own, one per weight of its parts, and more for Bulk. */
    public static int blood(AbominationDesign design)
    {
        return AbominationBalance.baseBlood(design.size()) + design.weight() + (design.has(OrganStop.BULK) ? AbominationBalance.BULK_BLOOD : 0);
    }

    /** Corruption the making gives its maker, once. */
    public static int corruption(AbominationDesign design)
    {
        return (int) Math.round(AbominationBalance.corruption(design.size()) * AbominationBalance.corruptionShare(design.blood()));
    }

    /**
     * Which tick of the hymn takes each draught: spread evenly over it, the last one a little before it ends so the body is whole when the hymn closes.
     *
     * @return whether a draught is drawn on this tick, counted from 0
     */
    public static boolean drawsOn(int tick, int draughts, int hymnTicks)
    {
        if (draughts <= 0 || tick < 0 || tick >= hymnTicks)
            return false;
        int step = Math.max(1, hymnTicks / (draughts + 1));
        return tick > 0 && tick % step == 0 && tick / step <= draughts;
    }
}
