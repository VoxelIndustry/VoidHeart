package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.world.item.Item;

/**
 * A bottle of blood brewed in the athanor, poured into an organ's font a bottle at a time for a making richer than its maker's own blood.
 */
public class BloodBottleItem extends Item
{
    private final BloodTier tier;

    public BloodBottleItem(Properties properties, BloodTier tier)
    {
        super(properties);
        this.tier = tier;
    }

    public BloodTier tier()
    {
        return tier;
    }
}
