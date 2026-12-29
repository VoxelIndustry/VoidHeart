package net.voxelindustry.voidheart.common.curse;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.glebe.BowerRests;
import net.voxelindustry.voidheart.common.content.mausoleum.Mausoleums;
import net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces;
import net.voxelindustry.voidheart.common.content.sanctum.Sanctums;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissures;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.invasion.keep.Keeps;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Once a second, each player's corruption drifts with where they stand: it climbs in the dungeons, the Daedalus, the Underway, the Shores and the palatine halls,
 * each to a ceiling of its own, holds in a fissure's seep, climbs on a breach's flesh and under its overcast, deeper as it nears the harvest, and fades anywhere else,
 * the pockets included, faster for whoever rests in a bower that draws it out ({@link BowerRests}).
 */
public final class VoidExposure
{
    private static final int TICK_INTERVAL = 20;

    private static final Map<UUID, Float> CARRY = new HashMap<>();

    private VoidExposure()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(VoidExposure::tickServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            CARRY.clear();
            StrainWhispers.clear();
        });
    }

    private static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % TICK_INTERVAL != 0 || !server.tickRateManager().runsNormally())
            return;
        for (var player : server.getPlayerList().getPlayers())
        {
            gather(player, TICK_INTERVAL / 20F);
            StrainWhispers.sense(player);
        }
    }

    /**
     * What standing where the player is for this many seconds does to their corruption. Called every second, and by tests to skip the slow wait.
     */
    public static void gather(ServerPlayer player, float seconds)
    {
        if (player.isSpectator())
            return;

        var depth = depthAt(player);
        var drift = CorruptionDrift.of(Corruption.get(player), CARRY.getOrDefault(player.getUUID(), 0F), depth, seconds,
                CorruptionBalance.FADE_PER_MINUTE * (depth == null ? BowerRests.fading(player) : 1));
        // Building and reviewing in creative never adds to it, but lets it fade
        if (drift.change() > 0 && player.isCreative())
            drift = new CorruptionDrift(0, 0);
        // A disruption field keeps the void out, though it can't draw out what is already in
        if (drift.change() > 0 && net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields.shelters(player))
            drift = new CorruptionDrift(0, 0);
        CARRY.put(player.getUUID(), drift.carry());
        if (drift.change() > 0 && depth != null)
            Corruption.raise(player, drift.change(), depth.ceiling());
        else if (drift.change() < 0)
        {
            Corruption.fade(player, -drift.change());
            BowerRests.faded(player, -drift.change());
        }
    }

    /**
     * The depth the player stands in, or null out of the void's reach, where corruption fades.
     */
    public static @Nullable VoidDepth depthAt(ServerPlayer player)
    {
        if (!(player.level() instanceof ServerLevel level))
            return null;
        var pos = player.blockPosition();
        var dimension = level.dimension();

        if (dimension == VoidDungeons.WORLD_KEY)
        {
            int sanctum = Sanctums.indexAt(pos);
            if (sanctum >= 0 && Sanctums.state(level.getServer()).get(sanctum) != null)
                return CorruptionBalance.SANCTUM;
            if (Mausoleums.inMausoleum(level, pos))
                return CorruptionBalance.MAUSOLEUM;
            var address = DungeonAddress.at(pos.getX(), pos.getZ());
            // Between the dungeons is still their dimension, as shallow as it gets
            int difficulty = address == null ? DungeonAddress.MIN_DIFFICULTY : address.difficulty();
            return CorruptionBalance.DUNGEONS[difficulty - DungeonAddress.MIN_DIFFICULTY];
        }
        if (dimension == VoidDaedalus.WORLD_KEY)
        {
            if (pos.getY() >= 0)
                return CorruptionBalance.DAEDALUS;
            return DiscoveryPlaces.inAtelier(level, pos.getX(), pos.getZ()) ? CorruptionBalance.ATELIER : CorruptionBalance.UNDERWAY;
        }
        if (dimension == VoidShores.WORLD_KEY)
            return CorruptionBalance.SHORES;
        if (dimension == VoidPalatine.WORLD_KEY)
            return CorruptionBalance.PALATINE;
        if (VoidFissures.strengthAt(level, player.getX(), player.getY(), player.getZ()) > 0)
            return CorruptionBalance.SEEP;
        return InvasionDepth.of(Breaches.fleshUnder(level, player), Breaches.overcastOver(level, player.getX(), player.getZ()),
                Keeps.groundUnder(level, player), Verdures.under(level, player));
    }

    public static void onLeave(ServerPlayer player)
    {
        CARRY.remove(player.getUUID());
        StrainWhispers.onLeave(player);
    }
}
