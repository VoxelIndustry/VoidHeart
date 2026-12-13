package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A harvesting breach's capillary towers ({@link CapillarySites}): each grows a block at a time from the land up to its height, a bulb on its top, a few
 * towers looked at a tick in turn. A tower cut down waits a while before it grows again. How many stand whole hastens the harvest's front
 * ({@link BreachHarvest}). Kept only while running: the towers themselves are the record of how far each grew.
 */
public final class CapillaryTowers
{
    // How many towers are looked at a tick, and how long one cut down waits before it grows again
    public static final int TOWERS_PER_TICK = 4;
    public static final int REGROW_TICKS    = 2 * 60 * 20;

    private static final Map<Long, List<CapillarySites.Site>> SITES   = new HashMap<>();
    private static final Map<Long, Integer>                   TURN    = new HashMap<>();
    // Towers whole when last looked at, and those cut down with when they may grow again, by column
    private static final LongOpenHashSet                      WHOLE   = new LongOpenHashSet();
    private static final Long2LongOpenHashMap                 CUT     = new Long2LongOpenHashMap();
    // Every tower's column of every harvesting breach, for its lengths to know they are carried
    private static final LongOpenHashSet                      COLUMNS = new LongOpenHashSet();

    private CapillaryTowers()
    {
    }

    public static void install()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            SITES.clear();
            TURN.clear();
            WHOLE.clear();
            CUT.clear();
            COLUMNS.clear();
        });
    }

    private static long column(int x, int z)
    {
        return BlockPos.asLong(x, 0, z);
    }

    /**
     * Every tower of a harvesting breach, over each of its infestations and along their arteries.
     */
    static List<CapillarySites.Site> sites(ServerLevel level, Breach breach)
    {
        var sites = new ArrayList<CapillarySites.Site>();
        for (var infestation : InfestationState.get(level).all())
        {
            if (infestation.node() != breach.node())
                continue;
            var nexus = infestation.nexus();
            sites.addAll(SITES.computeIfAbsent(nexus.asLong(), key -> CapillarySites.of(nexus.getX(), nexus.getZ(), Arteries.path(breach, infestation))));
        }
        return sites;
    }

    /**
     * Looks at the next few towers, growing each a block, and tells how many stand whole.
     */
    static int tick(ServerLevel level, Breach breach)
    {
        var sites = sites(level, breach);
        for (var site : sites)
            COLUMNS.add(column(site.x(), site.z()));
        if (sites.isEmpty())
            return 0;
        int turn = TURN.getOrDefault(breach.node(), 0);
        long now = level.getGameTime();
        for (int looked = 0; looked < Math.min(TOWERS_PER_TICK, sites.size()); looked++)
        {
            var site = sites.get(turn % sites.size());
            turn++;
            grow(level, site, now);
        }
        TURN.put(breach.node(), turn % sites.size());
        int whole = 0;
        for (var site : sites)
            if (WHOLE.contains(column(site.x(), site.z())))
                whole++;
        return whole;
    }

    private static void grow(ServerLevel level, CapillarySites.Site site, long now)
    {
        long key = column(site.x(), site.z());
        if (!level.isLoaded(new BlockPos(site.x(), level.getSeaLevel(), site.z())))
            return;
        if (CUT.containsKey(key) && now < CUT.get(key))
            return;
        int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, site.x(), site.z());
        var cursor = new BlockPos.MutableBlockPos(site.x(), base, site.z());
        int standing = 0;
        while (standing < site.height() && level.getBlockState(cursor).is(InvasionContent.BREACH_CAPILLARY))
        {
            standing++;
            cursor.move(0, 1, 0);
        }
        if (standing >= site.height())
        {
            WHOLE.add(key);
            CUT.remove(key);
            return;
        }
        // Whole before and broken since, it was cut: it waits before it grows again
        if (WHOLE.remove(key))
        {
            CUT.put(key, now + REGROW_TICKS);
            return;
        }
        var state = level.getBlockState(cursor);
        if (!state.isAir() && !state.canBeReplaced())
            return;
        boolean top = standing == site.height() - 1;
        level.setBlock(cursor, InvasionContent.BREACH_CAPILLARY.defaultBlockState().setValue(BreachCapillaryBlock.BULB, top), 3);
        if (standing > 0)
        {
            var below = cursor.below();
            if (level.getBlockState(below).getValue(BreachCapillaryBlock.BULB))
                level.setBlock(below, InvasionContent.BREACH_CAPILLARY.defaultBlockState(), 3);
        }
        if (top)
        {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), cursor.getX() + 0.5,
                    cursor.getY() + 0.5, cursor.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, cursor, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 1F, 0.5F);
        }
    }

    /**
     * Whether a length standing in a column belongs to a harvesting breach's tower.
     */
    static boolean carried(ServerLevel level, BlockPos pos)
    {
        long key = column(pos.getX(), pos.getZ());
        if (!COLUMNS.contains(key))
            return false;
        for (var breach : BreachState.get(level).all())
            if (breach.stage() == HarvestStage.HARVEST)
                for (var site : sites(level, breach))
                    if (site.x() == pos.getX() && site.z() == pos.getZ())
                        return true;
        return false;
    }
}
