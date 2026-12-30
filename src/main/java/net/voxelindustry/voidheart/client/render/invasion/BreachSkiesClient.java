package net.voxelindustry.voidheart.client.render.invasion;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.voxelindustry.voidheart.common.invasion.BreachSkies;
import net.voxelindustry.voidheart.common.invasion.Swarm;

import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * The breaches the server has told this client of, with their stages, for what is drawn over their regions from afar. Replaced whole at each sync and
 * forgotten on leaving the server.
 */
public final class BreachSkiesClient
{
    private static volatile List<BreachSkies.Sky> skies    = List.of();
    private static volatile List<BlockPos>        arteries = List.of();
    private static volatile List<Swarm.Host>      hosts    = List.of();

    private BreachSkiesClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(BreachSkies.Sync.TYPE, (payload, context) ->
        {
            skies = List.copyOf(payload.skies());
            arteries = List.copyOf(payload.arteries());
            hosts = List.copyOf(payload.hosts());
        });
        // A pool churns while a gathering breach stands near enough to have dug it
        net.voxelindustry.voidheart.common.invasion.BreachAcidFluid.CHURNING = pos ->
        {
            int reach = net.voxelindustry.voidheart.common.invasion.InvasionBalance.POOL_REACH;
            for (var sky : skies)
            {
                if (!sky.stage().atLeast(net.voxelindustry.voidheart.common.invasion.HarvestStage.GATHERING))
                    continue;
                long dx = pos.getX() - sky.x(), dz = pos.getZ() - sky.z();
                if (dx * dx + dz * dz <= (long) reach * reach)
                    return true;
            }
            return false;
        };
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
        {
            skies = List.of();
            arteries = List.of();
            hosts = List.of();
        });
    }

    public static List<BreachSkies.Sky> skies()
    {
        return skies;
    }

    /**
     * The land of every living breach and infestation, which the swarm lives over.
     */
    public static List<Swarm.Host> hosts()
    {
        return hosts;
    }

    /**
     * The nexus of every infestation that runs an artery home.
     */
    public static List<BlockPos> arteries()
    {
        return arteries;
    }
}
