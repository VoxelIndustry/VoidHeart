package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.AvenueLight;
import net.voxelindustry.voidheart.common.world.shores.LampAvenue;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * The lamps of the Lamplighter's avenues as they burn: whoever stands at a cold one's post kindles it a little each tick, losing it slowly once they step
 * away, and the army reads which burn to keep out of their light. The lamps keep their own flames; only the kindling is held here, unsaved.
 */
public final class AvenueLamps
{
    /** How far from an avenue's middle a place may lie and still be near its lamps. */
    private static final double NEAR = 24;
    /** Sparks at a kindling lamp's wick every so many ticks. */
    private static final int    SPARK_EVERY = 4;

    private static final Map<Long, Integer> KINDLING = new HashMap<>();
    private static @Nullable ServerLevel     kindlingIn;

    private AvenueLamps()
    {
    }

    /** The avenue near a place, if its dominion is the Lamplighter's. */
    public static @Nullable LampAvenue near(ServerLevel level, double x, double z)
    {
        var plan = ShoresPlan.of(level.getSeed());
        int dominion = VoidShores.dominionAt((int) Math.floor(x));
        if (dominion < 0 || plan.pilgrim(dominion) != ShoresPilgrim.LAMPLIGHTER)
            return null;
        return plan.marks(dominion).near(x, z, NEAR) instanceof LampAvenue avenue ? avenue : null;
    }

    /** The lamps burning near a place, each its post's middle and how far its light keeps the army out. */
    public static List<double[]> burning(ServerLevel level, double x, double z)
    {
        var avenue = near(level, x, z);
        if (avenue == null)
            return List.of();
        var lit = new ArrayList<double[]>();
        var cursor = new BlockPos.MutableBlockPos();
        for (int[] lamp : avenue.lamps())
        {
            cursor.set(lamp[0], lamp[1], lamp[2]);
            if (!level.isLoaded(cursor))
                continue;
            var state = level.getBlockState(cursor);
            if (state.is(ShoresContent.AVENUE_LAMP) && state.getValue(AvenueLampBlock.FLAME) != AvenueLight.OUT)
                lit.add(new double[] { lamp[0] + 0.5, lamp[2] + 0.5, AvenueLight.shun(state.getValue(AvenueLampBlock.FLAME)) });
        }
        return lit;
    }

    /** A step of one of the army's turned along the edge of every burning lamp's light it would step into. */
    public static Vec3 keepOut(ServerLevel level, Entity mob, Vec3 step)
    {
        var lit = burning(level, mob.getX(), mob.getZ());
        if (lit.isEmpty())
            return step;
        double dx = step.x, dz = step.z;
        for (double[] lamp : lit)
        {
            double[] kept = AvenueLight.keepOut(mob.getX(), mob.getZ(), dx, dz, lamp[0], lamp[1], lamp[2]);
            dx = kept[0];
            dz = kept[1];
        }
        return dx == step.x && dz == step.z ? step : new Vec3(dx, step.y, dz);
    }

    /** The burning lamp whose light a place stands deep in, nearest first, or null. */
    public static double @Nullable [] lightAround(ServerLevel level, double x, double z)
    {
        double[] nearest = null;
        double best = Double.MAX_VALUE;
        for (double[] lamp : burning(level, x, z))
        {
            double away = Math.hypot(x - lamp[0], z - lamp[1]);
            if (AvenueLight.deepIn(x, z, lamp[0], lamp[1], lamp[2]) && away < best)
            {
                best = away;
                nearest = lamp;
            }
        }
        return nearest;
    }

    /** Whoever stands at a cold lamp's post kindles it, a little each tick, losing it slowly once they step away. */
    public static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null || !level.tickRateManager().runsNormally())
            return;
        if (level != kindlingIn)
        {
            KINDLING.clear();
            kindlingIn = level;
        }
        var tended = new HashSet<Long>();
        for (var player : level.players())
        {
            if (player.isSpectator())
                continue;
            var avenue = near(level, player.getX(), player.getZ());
            if (avenue == null)
                continue;
            for (int[] lamp : avenue.lamps())
                if (AvenueLight.atPost(player.getX(), player.getY(), player.getZ(), lamp[0] + 0.5, avenue.feet() + 1, lamp[2] + 0.5))
                    tended.add(BlockPos.asLong(lamp[0], lamp[1], lamp[2]));
        }
        long now = level.getGameTime();
        for (long key : tended)
        {
            var pos = BlockPos.of(key);
            var state = level.getBlockState(pos);
            if (!state.is(ShoresContent.AVENUE_LAMP) || state.getValue(AvenueLampBlock.FLAME) != AvenueLight.OUT)
            {
                KINDLING.remove(key);
                continue;
            }
            int kindled = KINDLING.merge(key, 1, Integer::sum);
            if (kindled >= AvenueLight.KINDLE_TICKS)
            {
                KINDLING.remove(key);
                AvenueLampBlock.kindle(level, pos);
            }
            else if (now % SPARK_EVERY == 0)
                AvenueLampBlock.spark(level, pos, kindled / (double) AvenueLight.KINDLE_TICKS);
        }
        var fading = KINDLING.entrySet().iterator();
        while (fading.hasNext())
        {
            var entry = fading.next();
            if (tended.contains(entry.getKey()))
                continue;
            int left = entry.getValue() - AvenueLight.KINDLE_FADES;
            if (left <= 0)
                fading.remove();
            else
                entry.setValue(left);
        }
    }

    /** How far a lamp's kindling has come, for review. */
    public static int kindling(BlockPos lamp)
    {
        return KINDLING.getOrDefault(lamp.asLong(), 0);
    }
}
