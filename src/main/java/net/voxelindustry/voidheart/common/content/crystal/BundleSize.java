package net.voxelindustry.voidheart.common.content.crystal;

import org.jspecify.annotations.Nullable;

/**
 * A bundle's size and the shards it is worth: what it breaks into in the grid and what a cradle grows it from. Binding it by hand from loose shards,
 * onto the size below, costs more than it is worth, so the cradle stays the way to grow crystal and the hand only the way to reach a size early.
 */
public enum BundleSize
{
    SMALL(1, 3),
    MEDIUM(2, 5),
    LARGE(4, 8);

    private final int worth;
    private final int bindingShards;

    BundleSize(int worth, int bindingShards)
    {
        this.worth = worth;
        this.bindingShards = bindingShards;
    }

    public int worth()
    {
        return worth;
    }

    /**
     * Loose shards bound onto the size below, or alone for a small bundle, to make one by hand.
     */
    public int bindingShards()
    {
        return bindingShards;
    }

    /**
     * The size a bundle of this one is bound onto by hand, or null for a small one, bound from shards alone.
     */
    public @Nullable BundleSize boundOnto()
    {
        return ordinal() == 0 ? null : values()[ordinal() - 1];
    }

    /**
     * Every shard a bundle of this size takes to bind by hand from nothing.
     */
    public int bindingCost()
    {
        var onto = boundOnto();
        return bindingShards + (onto == null ? 0 : onto.bindingCost());
    }

    /**
     * The largest size that many shards are worth, or null below one shard.
     */
    public static @Nullable BundleSize largestWithin(int worth)
    {
        BundleSize largest = null;
        for (var size : values())
        {
            if (size.worth <= worth)
                largest = size;
        }
        return largest;
    }

    /**
     * The smallest size worth more than that many shards, or null past a large bundle.
     */
    public static @Nullable BundleSize nextAbove(double worth)
    {
        for (var size : values())
        {
            if (size.worth > worth)
                return size;
        }
        return null;
    }
}
