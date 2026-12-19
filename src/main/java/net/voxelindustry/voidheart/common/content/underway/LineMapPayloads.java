package net.voxelindustry.voidheart.common.content.underway;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLineChart;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Sends a player the chart of the sector a line map hangs in, to read on its own screen. */
public final class LineMapPayloads
{
    public record Show(UnderwayLineChart chart) implements CustomPacketPayload
    {
        public static final Type<Show> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "underway_line_map"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> STREAM_CODEC = StreamCodec.of((buf, show) ->
        {
            var chart = show.chart();
            buf.writeVarInt(chart.minX());
            buf.writeVarInt(chart.minZ());
            buf.writeVarInt(chart.size());
            buf.writeVarInt(chart.here());
            ByteBufCodecs.BYTE_ARRAY.encode(buf, chart.cells());
            ByteBufCodecs.BYTE_ARRAY.encode(buf, chart.links());
            buf.writeVarInt(chart.atelier());
        }, buf -> new Show(new UnderwayLineChart(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), ByteBufCodecs.BYTE_ARRAY.decode(buf),
                ByteBufCodecs.BYTE_ARRAY.decode(buf), buf.readVarInt())));

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private LineMapPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Show.TYPE, Show.STREAM_CODEC);
    }

    /** @return whether a line map there charts a sector: only one hung in the Underway does, not one set down elsewhere */
    public static boolean read(ServerLevel level, BlockPos pos, ServerPlayer player)
    {
        if (level.dimension() != VoidDaedalus.WORLD_KEY || pos.getY() > UnderwayLevels.TOP_Y)
            return false;
        var gates = UnderwayGateOpening.of(level);
        ServerPlayNetworking.send(player, new Show(UnderwayLineChart.of(level.getSeed(), DistrictPos.at(pos.getX(), pos.getZ()),
                gate -> gates != null && gates.isOpen(net.voxelindustry.voidheart.common.world.underway.UnderwayGates.Gate.of(gate)))));
        return true;
    }
}
