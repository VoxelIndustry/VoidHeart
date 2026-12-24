package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Tells whoever is in the halls which of the machines' sites are mended, for the far cells their client raises itself. */
public final class WreckSync
{
    public record Mended(List<Long> ids) implements CustomPacketPayload
    {
        public static final Type<Mended> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "palatine_mended"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Mended> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.LONG.<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list()), Mended::ids, Mended::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private WreckSync()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Mended.TYPE, Mended.STREAM_CODEC);
    }

    static void send(ServerLevel halls)
    {
        for (var player : halls.players())
            send(halls, player);
    }

    /** Sent before the key the client raises the halls from, so it never raises a mended site broken. */
    public static void send(ServerLevel halls, ServerPlayer player)
    {
        ServerPlayNetworking.send(player, new Mended(WreckState.get(halls).mended()));
    }
}
