package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Tells each player the strain they bear for runes, what their Graven Marks leave of it, whenever it changes, so a rune's tooltip can say how it weighs on
 * them in words.
 */
public final class RuneStrainSync
{
    private static final int CHECK_TICKS = 40;
    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();

    public record Strain(int bearable) implements CustomPacketPayload
    {
        public static final Type<Strain> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_strain"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Strain> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Strain::bearable, Strain::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private RuneStrainSync()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Strain.TYPE, Strain.STREAM_CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENT.remove(handler.getPlayer().getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(server ->
        {
            if (server.getTickCount() % CHECK_TICKS != 0)
                return;
            for (var player : server.getPlayerList().getPlayers())
            {
                int bearable = Math.max(1, GravenMarks.bearable(player));
                var before = SENT.put(player.getUUID(), bearable);
                if (before == null || before != bearable)
                    ServerPlayNetworking.send(player, new Strain(bearable));
            }
        });
    }
}
