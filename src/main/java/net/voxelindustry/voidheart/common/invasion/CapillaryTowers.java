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
import java.util.LinkedHashMap;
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

    // By nexus, with the artery plan they were scattered along, so a plan made again (its breach's reach grown) scatters them again
    private static final Map<Long, Scattered>                 SITES   = new HashMap<>();
    private static final Map<Long, Integer>                   TURN    = new HashMap<>();
    // Towers whole when last looked at, and those cut down with when they may grow again, by column
    private static final LongOpenHashSet                      WHOLE   = new LongOpenHashSet();
    private static final Long2LongOpenHashMap                 CUT     = new Long2LongOpenHashMap();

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
        // One tower to a column, however many nexuses scatter one there: the tallest asked of it
        var byColumn = new LinkedHashMap<Long, CapillarySites.Site>();
        for (var infestation : InfestationState.get(level).all())
        {
            if (infestation.node() != breach.node())
                continue;
            var nexus = infestation.nexus();
            var path = Arteries.path(breach, infestation);
            var scattered = SITES.get(nexus.asLong());
            if (scattered == null || scattered.path() != path)
            {
                scattered = new Scattered(path, CapillarySites.of(nexus.getX(), nexus.getZ(), path));
                SITES.put(nexus.asLong(), scattered);
            }
            for (var site : scattered.sites())
                byColumn.merge(column(site.x(), site.z()), site, (kept, other) -> other.height() > kept.height() ? other : kept);
        }
        return new ArrayList<>(byColumn.values());
    }

    private record Scattered(List<ArteryPath.Column> path, List<CapillarySites.Site> sites)
    {
    }

    /**
     * Looks at the next few towers, growing each a block, and tells how many stand whole.
     */
    static int tick(ServerLevel level, Breach breach)
    {
        var sites = sites(level, breach);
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
        // The heightmap may stand on the tower itself: step down its length to the land it rises from
        for (int down = 0; down < site.height() && level.getBlockState(cursor.below()).is(InvasionContent.BREACH_CAPILLARY); down++)
            cursor.move(0, -1, 0);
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
        // Asked of the breaches themselves, not of what ticking has seen, so a tower loaded before its breach's core isn't taken for an orphan
        for (var breach : BreachState.get(level).all())
            if (breach.stage() == HarvestStage.HARVEST)
                for (var site : sites(level, breach))
                    if (site.x() == pos.getX() && site.z() == pos.getZ())
                        return true;
        return false;
    }
}
