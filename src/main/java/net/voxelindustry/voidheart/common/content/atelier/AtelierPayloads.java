package net.voxelindustry.voidheart.common.content.atelier;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What the atelier sends its readers. */
public final class AtelierPayloads
{
    /** Opens a leaf of writing to read, named by the lang key its text is under. */
    public record Read(String leaf) implements CustomPacketPayload
    {
        public static final Type<Read> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "atelier_read"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Read> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Read::leaf, Read::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private AtelierPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Read.TYPE, Read.STREAM_CODEC);
    }
}
