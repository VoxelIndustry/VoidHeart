package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a player looking over a glebe with a sickle in hand sees of it: every cell of the planting they look at, which of them are its sports, and where
 * it meets a strain it contests ground with. Looking at a Trellis, they see the floor of its bower, or as much of
 * one as was grown so far. The server alone knows whose a cell is, so it works it out every few ticks and tells the player as it changes.
 */
public final class SickleSight
{
    private static final int    EVERY = 5;
    /** How far off a glebe can be looked over. */
    private static final double REACH = 24;

    /**
     * One cell of the glebe looked over.
     *
     * @param sport  whether a sport of the strain first planted holds it
     * @param rivals the sides it meets a rival on, a bit for each {@link Direction} by its 3D data value
     */
    public record Spot(long position, boolean sport, int rivals)
    {
        private static final int SPORT = 1 << 6;

        static final StreamCodec<RegistryFriendlyByteBuf, Spot> CODEC = StreamCodec.of((buffer, spot) ->
        {
            buffer.writeLong(spot.position);
            buffer.writeByte(spot.rivals | (spot.sport ? SPORT : 0));
        }, buffer ->
        {
            long position = buffer.readLong();
            int marks = buffer.readByte();
            return new Spot(position, (marks & SPORT) != 0, marks & SPORT - 1);
        });

        public boolean meetsRival(Direction side)
        {
            return (rivals & 1 << side.get3DDataValue()) != 0;
        }
    }

    /** The glebe the player looks over, empty once they look over none. */
    public record Seen(List<Spot> spots) implements CustomPacketPayload
    {
        public static final Type<Seen> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "sickle_sight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Seen> CODEC = StreamCodec.composite(Spot.CODEC.apply(ByteBufCodecs.list()), Seen::spots, Seen::new);

        @Override
        public Type<Seen> type()
        {
            return TYPE;
        }
    }

    private static final Map<UUID, List<Spot>> SENT = new HashMap<>();

    private SickleSight()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Seen.TYPE, Seen.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(SickleSight::tick);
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
            var spots = player.isHolding(GlebeContent.SICKLE) ? lookedOver(player) : List.<Spot>of();
            if (spots.equals(SENT.getOrDefault(player.getUUID(), List.of())))
                continue;
            if (spots.isEmpty())
                SENT.remove(player.getUUID());
            else
                SENT.put(player.getUUID(), spots);
            ServerPlayNetworking.send(player, new Seen(spots));
        }
    }

    private static List<Spot> lookedOver(ServerPlayer player)
    {
        var level = player.level();
        if (!GlebeState.growsIn(level) || !(player.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return List.of();
        return of(level, hit.getBlockPos());
    }

    /** The glebe with a cell there, or the floor of what stands round a Trellis there, or nothing where neither does. */
    public static List<Spot> of(ServerLevel level, BlockPos pos)
    {
        var state = GlebeState.get(level);
        if (level.getBlockState(pos).is(GlebeContent.TRELLIS))
            return state.bowers().floorOf(pos).stream().map(cell -> new Spot(cell, false, 0)).toList();
        var glebe = state.glebe();
        int lineage = glebe.lineageAt(pos.asLong());
        if (glebe.lineage(lineage) == null)
            return List.of();
        var rivals = new HashMap<Integer, Boolean>();
        var owner = state.ownerOf(lineage);
        var spots = new ArrayList<Spot>();
        for (var planting : glebe.plantings())
        {
            if (planting.lineage() != lineage)
                continue;
            boolean sport = glebe.isSport(planting);
            for (long cell : planting.cells())
            {
                int sides = 0;
                for (var side : Direction.values())
                {
                    int other = neighbour(glebe, cell, side);
                    if (other != Glebe.NONE && other != lineage && rivals.computeIfAbsent(other, with -> !mates(level, owner, state.ownerOf(with))))
                        sides |= 1 << side.get3DDataValue();
                }
                spots.add(new Spot(cell, sport, sides));
            }
        }
        return spots;
    }

    /** The lineage beside a cell, a step up or down included, or {@link Glebe#NONE}. */
    private static int neighbour(Glebe glebe, long cell, Direction side)
    {
        long beside = BlockPos.offset(cell, side);
        int lineage = glebe.lineageAt(beside);
        if (lineage != Glebe.NONE || side.getAxis().isVertical())
            return lineage;
        lineage = glebe.lineageAt(BlockPos.offset(beside, Direction.UP));
        return lineage != Glebe.NONE ? lineage : glebe.lineageAt(BlockPos.offset(beside, Direction.DOWN));
    }

    /** Whether two planters are mates, whose strains leave each other's ground be. */
    private static boolean mates(ServerLevel level, UUID owner, UUID other)
    {
        return owner != null && other != null && !owner.equals(other) && Covenants.allied(level.getServer(), owner, other);
    }
}
