package net.voxelindustry.voidheart.common.energy.reactor;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a failed reactor's pulse struck, told once to every player in the level so their clients draw the red arcs on the blocks it shut down and the
 * sparks off the players it stalled. Dark pylons among the blocks go on arcing while a dead zone covers them.
 */
public record ReactorPulsePayload(List<BlockPos> shutDown, List<BlockPos> pylons, List<UUID> stalled) implements CustomPacketPayload
{
    /** The most blocks told of, nearest the centre first, so a pulse through a dense base stays one small packet. */
    public static final int MAX_BLOCKS = 512;

    public static final Type<ReactorPulsePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "reactor_pulse"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ReactorPulsePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_BLOCKS)), ReactorPulsePayload::shutDown,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_BLOCKS)), ReactorPulsePayload::pylons,
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), ReactorPulsePayload::stalled,
            ReactorPulsePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, STREAM_CODEC);
    }

    static void send(ServerLevel level, ReactorScar scar, ReactorPulse.Struck struck)
    {
        var payload = new ReactorPulsePayload(nearest(scar, struck.shutDown()), nearest(scar, struck.pylons()), struck.stalled());
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    /**
     * Tells every player in the level of the blocks round an open way the blast went through, which arc as the pulse's do.
     */
    static void sendWay(ServerLevel level, List<BlockPos> rim)
    {
        var payload = new ReactorPulsePayload(rim, List.of(), List.of());
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private static List<BlockPos> nearest(ReactorScar scar, List<BlockPos> blocks)
    {
        if (blocks.size() <= MAX_BLOCKS)
            return blocks;
        var centre = new BlockPos(scar.x(), scar.y(), scar.z());
        return blocks.stream().sorted(java.util.Comparator.comparingDouble(pos -> pos.distSqr(centre))).limit(MAX_BLOCKS).toList();
    }
}
