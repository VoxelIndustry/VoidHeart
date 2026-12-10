package net.voxelindustry.voidheart.common.content.repair;

import net.voxelindustry.voidheart.common.content.essence.OfferingHarvest;

/**
 * How much the mending altar restores, on the same terms as an anvil and the Mending enchantment.
 */
public final class MendingRepair
{
    /**
     * As with Mending, a point of experience restores two of durability.
     */
    public static final int DURABILITY_PER_EXPERIENCE = 2;

    private MendingRepair()
    {
    }

    /**
     * As at an anvil, a repair material restores a quarter of the tool, at least one point.
     */
    public static int materialRepair(int maxDamage, int damage)
    {
        return Math.min(damage, Math.max(1, maxDamage / 4));
    }

    /**
     * @return the Offering that mends this much damage: the experience Mending would spend on it, at Offering's price
     */
    public static long offeringFor(int damage)
    {
        long points = (Math.max(0, damage) + DURABILITY_PER_EXPERIENCE - 1) / DURABILITY_PER_EXPERIENCE;
        return points * OfferingHarvest.PRICE_PER_POINT;
    }

    /**
     * @return the experience's worth spent in one gulp: no more than the gulp, what is held, or the tool still needs
     */
    public static int experienceToDrain(int damage, int available, int gulp)
    {
        var needed = (damage + DURABILITY_PER_EXPERIENCE - 1) / DURABILITY_PER_EXPERIENCE;
        return Math.max(0, Math.min(gulp, Math.min(available, needed)));
    }

    /**
     * @return the damage left once the given experience is spent on it
     */
    public static int damageAfterExperience(int damage, int experience)
    {
        return Math.max(0, damage - experience * DURABILITY_PER_EXPERIENCE);
    }
}
