package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Companions follow whoever they follow everywhere: through a portal, into an armillary's bubble or across a long jump, the followers that stood near
 * where that player was are carried along to their side.
 */
public final class AbominationTravel
{
    private record Seen(ServerPlayer player, ResourceKey<Level> dimension, Vec3 position)
    {
    }

    private static final Map<UUID, Seen> seen = new HashMap<>();

    private AbominationTravel()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(AbominationTravel::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> seen.clear());
    }

    private static void tick(MinecraftServer server)
    {
        for (var player : server.getPlayerList().getPlayers())
        {
            var now = new Seen(player, player.level().dimension(), player.position());
            var before = seen.put(player.getUUID(), now);
            // A respawned player is a new body, and their followers wait where they fell
            if (before == null || before.player() != player || player.isSpectator())
                continue;
            boolean crossed = before.dimension() != now.dimension();
            if (!crossed && before.position().distanceTo(now.position()) <= AbominationBalance.JUMP_DISTANCE)
                continue;

            var from = server.getLevel(before.dimension());
            if (from == null)
                continue;
            var area = new AABB(before.position(), before.position()).inflate(AbominationBalance.CARRY_REACH);
            for (var body : from.getEntitiesOfClass(Abomination.class, area, body -> carriedWith(body, player)))
                bring(body, player);
        }
        seen.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    private static boolean carriedWith(Abomination body, ServerPlayer player)
    {
        return body.isAlive() && body.followed() == player && !body.keepsHome() && !body.isStaying() && !body.isPassenger() && !body.isVehicle();
    }

    /** Takes it to this player's side, in whatever level they stand. */
    public static void bring(Abomination body, ServerPlayer player)
    {
        var level = player.level();
        if (body.level() == level)
        {
            body.teleportToMaker(player);
            return;
        }
        var moved = body.teleport(new TeleportTransition(level, player.position(), Vec3.ZERO, body.getYRot(), body.getXRot(), TeleportTransition.DO_NOTHING));
        if (moved instanceof Abomination arrived)
        {
            arrived.setTarget(null);
            arrived.teleportToMaker(player);
        }
    }
}
