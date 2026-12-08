package net.voxelindustry.voidheart.common.world.dungeon;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.util.RandomSource;

public record DungeonBlueprint(DungeonSize size, DungeonTheme theme, int difficulty, DungeonLayout layout, long seed)
{
    // Harder dungeons tend to be buried, without either layout being certain
    private static final double[] BURIED_CHANCE = { 0.05, 0.25, 0.5, 0.75, 0.95 };
    /** A Grand Theatre mostly hangs in the void in pieces, as its house reads best seen from outside. */
    private static final double THEATRE_BURIED_SHARE = 0.5;

    public DungeonBlueprint
    {
        if (theme.floatsOnly())
            layout = DungeonLayout.FLOATING;
    }

    public static DungeonBlueprint of(long worldSeed, DungeonAddress address)
    {
        // Dungeons lie close together in position, and the first roll of nearly equal seeds is nearly equal
        long seed = HashCommon.murmurHash3(worldSeed * 31 + address.origin().asLong());
        double buried = BURIED_CHANCE[address.difficulty() - DungeonAddress.MIN_DIFFICULTY] * (address.theme() == DungeonTheme.THEATRE ? THEATRE_BURIED_SHARE : 1);
        var layout = RandomSource.create(seed).nextDouble() < buried
                     || address.theme().isAlwaysBuried()
                     ? DungeonLayout.BURIED
                     : DungeonLayout.FLOATING;
        return new DungeonBlueprint(address.size(), address.theme(), address.difficulty(), layout, seed);
    }

    public boolean isBuried()
    {
        return layout == DungeonLayout.BURIED;
    }
}
