package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.FoundationBalance;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import net.voxelindustry.voidheart.common.util.VoidVoice;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the void tells players near a breach to come: once each, when they come near a node tainted enough to break, when a tear opens near them,
 * and when they come near one whose sky tear holds it open.
 */
public final class BreachWarnings
{
    public static final String STIRRING_KEY = "voidheart.breach.stirring";
    public static final String OPENED_KEY   = "voidheart.breach.opened";
    public static final String BARED_KEY    = "voidheart.breach.bared";
    public static final String SKY_KEY      = "voidheart.breach.sky";
    public static final String BARED_SKY_KEY = "voidheart.breach.bared_sky";
    public static final String HELD_KEY     = "voidheart.breach.held";
    public static final String CLOSED_KEY   = "voidheart.breach.closed";

    // Nodes each player has already been warned of, forgotten once the node heals under the line or breaks
    private static final Map<UUID, LongSet> WARNED = new HashMap<>();

    // Breaches held open by their sky tear each player has already been told of, forgotten once that is shut
    private static final Map<UUID, LongSet> TOLD_OF_SKY = new HashMap<>();

    private BreachWarnings()
    {
    }

    /**
     * Warns every player near a node that may break of it, unless they already were.
     */
    static void warnOfBreakable(ServerLevel level)
    {
        var players = level.players();
        if (players.isEmpty() && WARNED.isEmpty())
            return;

        var taint = LeyTaintState.get(level);
        var breakable = new LongOpenHashSet();
        for (long node : taint.tainted())
        {
            if (taint.taint(node) >= FoundationBalance.BREACHED_FROM && !Breaches.isBroken(level, node))
                breakable.add(node);
        }
        WARNED.values().forEach(warned -> warned.retainAll(breakable));
        if (breakable.isEmpty())
            return;

        var topology = LeyTopology.get(level);
        if (topology.isEmpty())
            return;
        for (var player : players)
        {
            if (player.isSpectator())
                continue;
            var warned = WARNED.computeIfAbsent(player.getUUID(), id -> new LongOpenHashSet());
            for (long node : breakable)
            {
                if (warned.contains(node))
                    continue;
                var found = topology.get().node(node);
                if (found.isPresent() && near(player, found.get().x(), found.get().z(), InvasionBalance.STIRRING_WARN_RADIUS))
                {
                    warned.add(node);
                    VoidVoice.whisper(player, STIRRING_KEY);
                    break;
                }
            }
        }
    }

    /**
     * Tells every player near a breach under an open sky tear that it can't be closed while that gapes, unless they already were. One who has yet to
     * learn the cannon there is told after, as that message would cover the line.
     */
    static void warnOfSkies(ServerLevel level)
    {
        var held = new LongOpenHashSet();
        var breaches = BreachState.get(level).all();
        for (var breach : breaches)
            if (breach.isFormed() && breach.holdsSkyTearOpen())
                held.add(breach.node());
        TOLD_OF_SKY.values().forEach(told -> told.retainAll(held));
        if (held.isEmpty())
            return;
        for (var player : level.players())
        {
            if (player.isSpectator() || !Knowledge.of(level.getServer(), player.getUUID()).knowsBlueprint(Blueprints.CONTRAVOID_CANNON))
                continue;
            var told = TOLD_OF_SKY.computeIfAbsent(player.getUUID(), id -> new LongOpenHashSet());
            for (var breach : breaches)
            {
                if (held.contains(breach.node()) && near(player, breach.x(), breach.z(), InvasionBalance.OPENED_WARN_RADIUS) && told.add(breach.node()))
                {
                    VoidVoice.whisper(player, SKY_KEY);
                    break;
                }
            }
        }
    }

    /**
     * Tells everyone near a tear that has just opened: within the warning's radius, or near enough to have loaded its ground, since a tear broken
     * unseen opens only once someone's simulation distance reaches it.
     */
    static void warnOfOpened(ServerLevel level, BlockPos core)
    {
        int chunks = Math.max(level.getServer().getPlayerList().getSimulationDistance(), Math.ceilDiv(InvasionBalance.OPENED_WARN_RADIUS, 16)) + 1;
        int coreX = core.getX() >> 4, coreZ = core.getZ() >> 4;
        for (var player : level.players())
        {
            var chunk = player.chunkPosition();
            if (!player.isSpectator() && Math.max(Math.abs(chunk.x() - coreX), Math.abs(chunk.z() - coreZ)) <= chunks)
                VoidVoice.whisper(player, OPENED_KEY);
        }
    }

    /**
     * Tells everyone within the opened warning's radius of a tear.
     */
    static void tellNear(ServerLevel level, BlockPos core, String key)
    {
        for (var player : level.players())
            if (!player.isSpectator() && near(player, core.getX(), core.getZ(), InvasionBalance.OPENED_WARN_RADIUS))
                VoidVoice.whisper(player, key);
    }

    private static boolean near(ServerPlayer player, int x, int z, int radius)
    {
        double dx = player.getX() - (x + 0.5);
        double dz = player.getZ() - (z + 0.5);
        return dx * dx + dz * dz <= (double) radius * radius;
    }

    public static void onLeave(ServerPlayer player)
    {
        WARNED.remove(player.getUUID());
        TOLD_OF_SKY.remove(player.getUUID());
    }

    public static void clear()
    {
        WARNED.clear();
        TOLD_OF_SKY.clear();
    }
}
