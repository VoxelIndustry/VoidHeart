package net.voxelindustry.voidheart.common.content.carving;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class CarvingPayloads
{
    /** Every carving in the player's level, replacing what was sent before. */
    public record Laid(List<Carving> carvings) implements CustomPacketPayload
    {
        public static final Type<Laid> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "carvings"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Laid> STREAM_CODEC = StreamCodec.composite(
                Carving.STREAM_CODEC.apply(ByteBufCodecs.list()), Laid::carvings,
                Laid::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private CarvingPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Laid.TYPE, Laid.STREAM_CODEC);
    }
}
