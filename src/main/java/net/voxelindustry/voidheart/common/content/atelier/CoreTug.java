package net.voxelindustry.voidheart.common.content.atelier;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNetwork;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Kernacian Core held in the Daedalus leans toward the locks of those who made it: in the districts toward the hatch over the nearest hub whose atelier
 * stands, in the Underway toward that atelier's astrolabe lock. The server works out where, and tells the holder's client, which draws the pull and hums.
 */
public final class CoreTug
{
    private static final int EVERY = 10;
    /** The hatch's width, the stair shaft's under it. */
    private static final int HATCH_SIZE = 8;

    /** Where the core in the player's hand pulls, empty once it pulls nowhere. */
    public record Pull(Optional<BlockPos> toward) implements CustomPacketPayload
    {
        public static final Type<Pull> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "core_tug"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pull> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Pull::toward, Pull::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private static final Map<UUID, BlockPos> SENT = new HashMap<>();

    private CoreTug()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Pull.TYPE, Pull.STREAM_CODEC);
        ServerTickEvents.END_SERVER_TICK.register(CoreTug::tick);
        // A client starts with no pull, so whoever joins, or a world opened again in the same game, is told afresh
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> SENT.remove(handler.getPlayer().getUUID()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENT.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SENT.clear());
    }

    private static void tick(MinecraftServer server)
    {
        if (server.getTickCount() % EVERY != 0)
            return;
        for (var player : server.getPlayerList().getPlayers())
        {
            var toward = player.level().dimension() == VoidDaedalus.WORLD_KEY && holdsCore(player) ? toward(player.level().getSeed(), player.getBlockX(), player.getBlockY(), player.getBlockZ()) : null;
            var sent = SENT.get(player.getUUID());
            if (toward == null ? sent == null : toward.equals(sent))
                continue;
            if (toward == null)
                SENT.remove(player.getUUID());
            else
                SENT.put(player.getUUID(), toward);
            ServerPlayNetworking.send(player, new Pull(Optional.ofNullable(toward)));
        }
        SENT.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    public static boolean holdsCore(ServerPlayer player)
    {
        return isCore(player.getItemInHand(InteractionHand.MAIN_HAND)) || isCore(player.getItemInHand(InteractionHand.OFF_HAND));
    }

    public static boolean isCore(ItemStack stack)
    {
        return stack.is(VoidHeartItems.KERNACIAN_CORE) || stack.is(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE);
    }

    /** @return where a core held there pulls: the nearest built atelier's hub hatch over the Underway, its lock in it, or null when none stands near */
    public static BlockPos toward(long seed, int x, int y, int z)
    {
        var site = nearest(seed, x, y, z);
        return site == null ? null : target(seed, site, y);
    }

    /** @return the built atelier, among the regions round the one a place is in, whose hatch or lock a core held there would pull to nearest */
    public static AtelierSite nearest(long seed, int x, int y, int z)
    {
        var district = DistrictPos.at(x, z);
        int regionX = Math.floorDiv(district.x(), UnderwayNetwork.REGION);
        int regionZ = Math.floorDiv(district.z(), UnderwayNetwork.REGION);
        AtelierSite best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                var site = AtelierSite.ofRegion(seed, regionX + dx, regionZ + dz);
                if (!Ateliers.isBuilt(site))
                    continue;
                var target = target(seed, site, y);
                double distance = Math.hypot(target.getX() + 0.5 - x, target.getZ() + 0.5 - z);
                if (distance < bestDistance)
                {
                    bestDistance = distance;
                    best = site;
                }
            }
        }
        return best;
    }

    /** @return where an atelier pulls from a height: its hub's hatch over the Underway, its lock in it */
    private static BlockPos target(long seed, AtelierSite site, int y)
    {
        if (y > UnderwayLevels.TOP_Y)
        {
            var fort = UnderwayPlans.fort(seed, site.hub());
            int middle = HATCH_SIZE / 2;
            return new BlockPos(fort.hatchX() + middle, UnderwayLevels.TOP_Y + 2, fort.hatchZ() + middle);
        }
        return new BlockPos(site.worldX(AtelierPlan.LOCK_X, AtelierPlan.LOCK_Z), UnderwayLevels.MIN_Y + AtelierPlan.LOCK_Y, site.worldZ(AtelierPlan.LOCK_X, AtelierPlan.LOCK_Z));
    }
}
