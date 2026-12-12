package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * Each breach's landings, the coasts its raiding gorgers swim to ({@link CoastFinder}), worked out once from the world as it was made and kept, since
 * they never change.
 */
public final class BreachCoasts
{
    private static final int MAX_KEPT = 256;

    private static final Long2ObjectOpenHashMap<List<CoastFinder.Landing>> LANDINGS = new Long2ObjectOpenHashMap<>();

    private BreachCoasts()
    {
    }

    public static synchronized List<CoastFinder.Landing> landings(ServerLevel level, Breach breach)
    {
        if (LANDINGS.size() > MAX_KEPT)
            LANDINGS.clear();
        return LANDINGS.computeIfAbsent(breach.node(), k ->
        {
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            return List.copyOf(CoastFinder.landings(new CoastFinder.Column()
            {
                @Override
                public int surface(int x, int z)
                {
                    return generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                }

                @Override
                public int floor(int x, int z)
                {
                    return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                }
            }, breach.x(), breach.z(), InvasionBalance.RAID_RANGE));
        });
    }

    public static synchronized void clear()
    {
        LANDINGS.clear();
    }
}
