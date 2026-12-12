package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Thurifer's Censer, carried in the relic slot ({@link PilgrimRelics}): each time its carrier lands from a jump or a fall, a ring of false light
 * ({@link CenserRing}) runs out from where they land, further and harder the further they fell, hurting and throwing back the foes it passes. Rings
 * need a moment's rest between them ({@link CenserRings}). A fall counts from the highest its carrier rose since they last stood; climbing, swimming,
 * flying and riding count none.
 */
public final class ThurifersCenser
{
    /** Each player's height where they last stood or the highest they rose since, and when their last ring rose. */
    private static final Map<UUID, Fall> FALLS = new HashMap<>();

    private static final class Fall
    {
        boolean grounded = true;
        double  highest;
        long    rang     = Long.MIN_VALUE / 2;

        Fall(double y)
        {
            highest = y;
        }
    }

    private ThurifersCenser()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(ThurifersCenser::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> FALLS.clear());
    }

    public static boolean carries(Player player)
    {
        return PilgrimRelics.carries(player, VoidHeartItems.THURIFERS_CENSER);
    }

    private static void tick(MinecraftServer server)
    {
        FALLS.keySet().removeIf(uuid -> server.getPlayerList().getPlayer(uuid) == null);
        for (var player : server.getPlayerList().getPlayers())
            watch(player);
    }

    private static void watch(ServerPlayer player)
    {
        var fall = FALLS.computeIfAbsent(player.getUUID(), uuid -> new Fall(player.getY()));
        boolean grounded = player.onGround();
        if (player.isSpectator() || player.getAbilities().flying || player.isPassenger() || player.onClimbable() || player.isInWater())
        {
            fall.grounded = grounded;
            fall.highest = player.getY();
            return;
        }
        // Standing, it keeps where they stand, so a fall off a ledge counts from the ledge
        if (!grounded)
        {
            fall.highest = Math.max(fall.highest, player.getY());
            fall.grounded = false;
            return;
        }
        boolean landed = !fall.grounded;
        fall.grounded = true;
        double fell = fall.highest - player.getY();
        fall.highest = player.getY();
        if (!landed || !(player.level() instanceof ServerLevel level))
            return;
        long now = level.getGameTime();
        if (!CenserRings.rings(fell, now - fall.rang) || !carries(player))
            return;
        fall.rang = now;
        CenserRing.send(level, player, new Vec3(player.getX(), player.getY(), player.getZ()), fell);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.THURIFER_HYMN, SoundSource.PLAYERS, 0.7F,
                1.2F + (float) (CenserRings.reach(fell) / CenserRings.FARTHEST) * 0.3F);
    }
}
