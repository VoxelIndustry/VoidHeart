package net.voxelindustry.voidheart.common.content.shroud;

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
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.ShroudGate;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Wraith Ink held in the Daedalus drifts toward the nearest shroud gate. The server works out where and tells the holder's client, which draws it.
 */
public final class InkTug
{
    private static final int EVERY = 10;
    /** How many districts out a gate is looked for. One district in three has one, so this all but always finds it. */
    private static final int REACH = 3;

    /** Where the ink in the player's hand drifts, empty once it drifts nowhere. */
    public record Pull(Optional<BlockPos> toward) implements CustomPacketPayload
    {
        public static final Type<Pull> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "ink_tug"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pull> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(BlockPos.STREAM_CODEC),
                Pull::toward, Pull::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private static final Map<UUID, BlockPos> SENT = new HashMap<>();

    private InkTug()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Pull.TYPE, Pull.STREAM_CODEC);
        ServerTickEvents.END_SERVER_TICK.register(InkTug::tick);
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
            var toward = player.level().dimension() == VoidDaedalus.WORLD_KEY && holdsInk(player)
                    ? toward(player.level().getSeed(), player.getBlockX(), player.getBlockY(), player.getBlockZ()) : null;
            var sent = SENT.get(player.getUUID());
            if (toward == null ? sent == null : toward.equals(sent))
                continue;
            if (toward == null)
                SENT.remove(player.getUUID());
            else
                SENT.put(player.getUUID(), toward);
            ServerPlayNetworking.send(player, new Pull(Optional.ofNullable(toward)));
        }
    }

    private static boolean holdsInk(ServerPlayer player)
    {
        return isInk(player.getItemInHand(InteractionHand.MAIN_HAND)) || isInk(player.getItemInHand(InteractionHand.OFF_HAND));
    }

    public static boolean isInk(ItemStack stack)
    {
        return stack.is(VoidHeartItems.WRAITH_INK);
    }

    /** @return the altar of the gate nearest a place, or null when none stands within reach */
    public static BlockPos toward(long seed, int x, int y, int z)
    {
        var here = DistrictPos.at(x, z);
        var candidates = new ArrayList<DistrictPos>();
        for (int dz = -REACH; dz <= REACH; dz++)
        {
            for (int dx = -REACH; dx <= REACH; dx++)
            {
                var district = new DistrictPos(here.x() + dx, here.z() + dz);
                if (DistrictPlans.mayHaveShroud(seed, district))
                    candidates.add(district);
            }
        }
        // Nearest first, as planning a district is only worth it while it could hold a gate nearer than the one found
        candidates.sort(Comparator.comparingDouble(district -> distanceTo(district, x, z)));

        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var district : candidates)
        {
            if (distanceTo(district, x, z) >= bestDistance)
                break;
            ShroudGate gate = DistrictPlans.get(seed, district).shroudGate();
            if (gate == null)
                continue;
            var altar = new BlockPos(gate.altarX(), gate.altarY(), gate.altarZ());
            double distance = Math.sqrt(altar.distToCenterSqr(x + 0.5, y + 0.5, z + 0.5));
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = altar;
            }
        }
        return best;
    }

    /** How near anything in a district could stand to a place, across the ground. */
    private static double distanceTo(DistrictPos district, int x, int z)
    {
        int dx = Math.max(0, Math.max(district.originX() - x, x - (district.originX() + DistrictPos.SIZE - 1)));
        int dz = Math.max(0, Math.max(district.originZ() - z, z - (district.originZ() + DistrictPos.SIZE - 1)));
        return Math.hypot(dx, dz);
    }
}
