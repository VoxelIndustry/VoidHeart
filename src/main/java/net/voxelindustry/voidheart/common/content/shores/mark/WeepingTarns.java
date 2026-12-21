package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresWeepingEffects;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.world.shores.WeepingStones;
import net.voxelindustry.voidheart.common.world.shores.WeepingTarn;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Fills the Weeper's tarns while the Weeping falls on them, ring by ring as {@link WeepingTarn} times it, with black blood pools that slow, taint and
 * are bottled as the rain's are and dry once it stops. Only tarns somebody stands near are kept count of, and a column is filled once a Weeping, so a
 * pool bottled stays taken until the next. Never saved: a tarn left mid-fill starts its count again.
 */
public final class WeepingTarns
{
    public static final int    EVERY  = 20;
    /** How near someone must stand for a tarn to fill, and how long one nobody stood near is remembered. */
    public static final double REACH  = 64;
    static final int           FORGET = 30 * 20;

    private static final Map<Long, Tarn> TARNS = new HashMap<>();

    private WeepingTarns()
    {
    }

    private static final class Tarn
    {
        int  wet;
        long seen;
        final Set<Long> laid = new HashSet<>();
    }

    public static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null)
        {
            TARNS.clear();
            return;
        }
        long now = level.getGameTime();
        if (now % EVERY != 0 || !level.tickRateManager().runsNormally())
            return;
        var plan = ShoresPlan.of(level.getSeed());
        var touched = new HashSet<Long>();
        for (var player : level.players())
        {
            if (player.isSpectator())
                continue;
            int dominion = ShoresTerrain.dominionNear(player.getBlockX());
            if (plan.pilgrim(dominion) != ShoresPilgrim.WEEPER)
                continue;
            for (var mark : plan.marks(dominion).marks())
            {
                if (!(mark instanceof WeepingStones stones))
                    continue;
                double dx = mark.x() + 0.5 - player.getX();
                double dz = mark.z() + 0.5 - player.getZ();
                if (dx * dx + dz * dz > REACH * REACH || !touched.add(key(mark.x(), mark.z())))
                    continue;
                weep(level, stones, now, EVERY);
            }
        }
        TARNS.values().removeIf(tarn -> now - tarn.seen > FORGET);
    }

    /** Counts a while of rain on a tarn and fills what it has come to, or forgets its count where no rain falls. */
    private static void weep(ServerLevel level, WeepingStones stones, long now, int ticks)
    {
        long id = key(stones.x(), stones.z());
        float rain = ShoresWeepingEffects.weeping(stones.x());
        if (rain <= 0)
        {
            TARNS.remove(id);
            return;
        }
        var tarn = TARNS.computeIfAbsent(id, ignored -> new Tarn());
        tarn.wet += Math.round(ticks * rain);
        tarn.seen = now;
        fill(level, stones, tarn);
    }

    private static int fill(ServerLevel level, WeepingStones stones, Tarn tarn)
    {
        var pool = (BlackBloodPoolBlock) ShoresContent.BLACK_BLOOD_POOL;
        int laid = 0;
        for (var cell : stones.tarnCells())
        {
            // The cells come ring by ring, and no column of a ring fills before the ring begins
            if (WeepingTarn.FIRST + cell[2] * WeepingTarn.RING_TICKS > tarn.wet)
                break;
            if (WeepingTarn.fillsAfter(cell[2], cell[0], cell[1]) > tarn.wet)
                continue;
            var pos = new BlockPos(cell[0], stones.feet(), cell[1]);
            // A cell is kept once its pool is laid, so bottling the pool doesn't fill it again this Weeping; one blocked is tried again
            if (!level.isLoaded(pos) || tarn.laid.contains(pos.asLong()) || !level.getBlockState(pos).isAir())
                continue;
            var state = pool.placed(level, pos);
            if (state == null || !level.setBlock(pos, state, Block.UPDATE_ALL))
                continue;
            tarn.laid.add(pos.asLong());
            laid++;
        }
        return laid;
    }

    /** Fills a tarn to its rim at once while the Weeping falls on it, for review, and says how many pools it laid. */
    public static int soak(ServerLevel level, WeepingStones stones)
    {
        if (ShoresWeepingEffects.weeping(stones.x()) <= 0)
            return 0;
        var tarn = TARNS.computeIfAbsent(key(stones.x(), stones.z()), ignored -> new Tarn());
        tarn.wet = Math.max(tarn.wet, WeepingTarn.full(stones.rings()));
        tarn.seen = level.getGameTime();
        return fill(level, stones, tarn);
    }

    /** Forgets every tarn's count, as a server stopping does. */
    public static void reset()
    {
        TARNS.clear();
    }

    private static long key(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFF_FFFFL;
    }
}
