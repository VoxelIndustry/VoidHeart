package net.voxelindustry.voidheart.common.energy.reactor;

/**
 * The essences Contravoid cancels against, each giving its own share of a pair's energy. Pure, so the burn is tested without the essence registry.
 */
public enum ReactorEssence
{
    STILLNESS(ReactorBalance.STILLNESS_FACTOR),
    FIERY(ReactorBalance.FIERY_FACTOR),
    SUFFERING(ReactorBalance.SUFFERING_FACTOR),
    /**
     * Not an essence but a crystal fed as shards: once its fusion is lit, it burns alone and Contravoid isn't taken.
     */
    ALLICIUM(ReactorBalance.ALLICIUM_FACTOR);

    private final double factor;

    ReactorEssence(double factor)
    {
        this.factor = factor;
    }

    /**
     * Whether each pair burned takes a Contravoid as well: all but allicium's fusion.
     */
    public boolean consumesContravoid()
    {
        return this != ALLICIUM;
    }

    /**
     * Essence one pair takes from the intake: {@link ReactorBalance#ESSENCE_PER_PAIR}, but allicium counts its own pairs.
     */
    public int essencePerPair()
    {
        return consumesContravoid() ? ReactorBalance.ESSENCE_PER_PAIR : 1;
    }

    /**
     * Void energy one pair gives with this essence.
     */
    public double pairEnergy()
    {
        return ReactorBalance.PAIR_ENERGY * factor;
    }

    /**
     * Void energy a tick at the fullest burn.
     */
    public long fullOutput()
    {
        return (long) Math.floor(ReactorBalance.MAX_PAIRS * pairEnergy() + 1e-9);
    }
}
