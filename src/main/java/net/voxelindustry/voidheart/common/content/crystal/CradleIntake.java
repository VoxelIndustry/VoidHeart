package net.voxelindustry.voidheart.common.content.crystal;

import java.util.List;

/**
 * How much azurium a pouring cradle takes from a hopper or pipe. Pure, and unit tested.
 * <p>
 * It goes through the same rules as seeding by hand ({@link CradleGrowth#refusal}), counting what was already offered in transactions still open, so a
 * pipe moving several items at once never seeds more than fits. Only azurium is taken, never Fouled, since foulness only leaves a crystal by being scoured.
 */
public final class CradleIntake
{
    /**
     * One item offered: a shard is worth one, a bundle its size's worth.
     */
    public record Offer(CrystalKind kind, int worth, CrystalHabit habit)
    {
    }

    private CradleIntake()
    {
    }

    /**
     * @param growth  what the cradle holds now
     * @param pending what was taken in transactions still open, in order
     * @param offer   the item offered, one at a time
     * @param max     how many of them are offered
     * @return how many of them it takes
     */
    public static int fits(CradleGrowth.Saved growth, List<Offer> pending, Offer offer, long max)
    {
        if (max <= 0 || offer.worth() <= 0 || offer.kind() != CrystalKind.AZURIUM || offer.habit() == CrystalHabit.FOULED)
            return 0;
        var held = new CradleGrowth();
        held.load(growth);
        for (var taken : pending)
            held.seed(taken.kind(), taken.worth(), taken.habit());
        int fits = 0;
        while (fits < max && held.seed(offer.kind(), offer.worth(), offer.habit()))
            fits++;
        return fits;
    }
}
