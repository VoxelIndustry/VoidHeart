package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.glebe.Genome;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What passes between a gardener's client and the server of their Herbal: its pages, their mates' and every name they see, and
 * the names they give. */
public final class HerbalPayloads
{
    /** What was written in the viewer's Herbal, or the whole of it. */
    public record Written(Herbal.Page page) implements CustomPacketPayload
    {
        public static final Type<Written> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "herbal_written"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Written> CODEC = StreamCodec.composite(HerbalCodecs.PAGE, Written::page, Written::new);

        @Override
        public Type<Written> type()
        {
            return TYPE;
        }
    }

    /** Who the viewer's covenant mates are, and what they are called. A copy drops the Herbal of anyone else. */
    public record Mates(Map<UUID, String> names) implements CustomPacketPayload
    {
        public static final Type<Mates> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "herbal_mates"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Mates> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(LinkedHashMap::new, UUIDUtil.STREAM_CODEC, ByteBufCodecs.STRING_UTF8), Mates::names, Mates::new);

        @Override
        public Type<Mates> type()
        {
            return TYPE;
        }
    }

    /** What was written in a mate's Herbal, or the whole of it. Each mate's comes apart, so no one packet holds a whole covenant's. */
    public record MateWritten(UUID mate, Herbal.Page page) implements CustomPacketPayload
    {
        public static final Type<MateWritten> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "herbal_mate_written"));
        public static final StreamCodec<RegistryFriendlyByteBuf, MateWritten> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, MateWritten::mate,
                HerbalCodecs.PAGE, MateWritten::page, MateWritten::new);

        @Override
        public Type<MateWritten> type()
        {
            return TYPE;
        }
    }

    /** Every name the viewer and their covenant mates gave strains, replacing those sent before. */
    public record Names(Map<Genome, String> names) implements CustomPacketPayload
    {
        public static final Type<Names> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "strain_names"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Names> CODEC = StreamCodec.composite(HerbalCodecs.NAMES, Names::names, Names::new);

        @Override
        public Type<Names> type()
        {
            return TYPE;
        }
    }

    /** A name given in the Herbal, blank to take a strain's name back. */
    public record Rename(Genome strain, String name) implements CustomPacketPayload
    {
        public static final Type<Rename> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "strain_rename"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Rename> CODEC = StreamCodec.composite(
                HerbalCodecs.STRAIN_SENT, Rename::strain,
                ByteBufCodecs.stringUtf8(StrainNames.LONGEST * 4), Rename::name,
                Rename::new);

        @Override
        public Type<Rename> type()
        {
            return TYPE;
        }
    }

    private HerbalPayloads()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Written.TYPE, Written.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Mates.TYPE, Mates.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MateWritten.TYPE, MateWritten.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Names.TYPE, Names.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Rename.TYPE, Rename.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Rename.TYPE, (rename, context) -> Herbals.rename(context.player(), rename.strain(), rename.name()));
    }
}
