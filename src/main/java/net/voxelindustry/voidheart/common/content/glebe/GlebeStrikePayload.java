package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One head of an Armed strain striking, sent to everyone who sees it so they draw it, its leaves in its feed's colour.
 *
 * @param potted the side of its block a potted head's pot stands against, or none for a glebe's
 * @param targetId whom it is aimed at, one of those under a canopy's pod
 * @param lands how many ticks from now it lands
 * @param seed  varies the look of each strike
 */
public record GlebeStrikePayload(BlockPos head, Optional<Direction> potted, int targetId, HeadStrike strike, Allele feed, int lands, int seed) implements CustomPacketPayload
{
    public static final Type<GlebeStrikePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "glebe_strike"));

    private static final StreamCodec<RegistryFriendlyByteBuf, HeadStrike> STRIKE = StreamCodec.composite(
            allele(Locus.HABIT), HeadStrike::habit,
            allele(Locus.TEMPER), HeadStrike::temper,
            ByteBufCodecs.BOOL, HeadStrike::great,
            HeadStrike::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, GlebeStrikePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, GlebeStrikePayload::head,
            ByteBufCodecs.optional(Direction.STREAM_CODEC), GlebeStrikePayload::potted,
            ByteBufCodecs.VAR_INT, GlebeStrikePayload::targetId,
            STRIKE, GlebeStrikePayload::strike,
            allele(Locus.FEED), GlebeStrikePayload::feed,
            ByteBufCodecs.VAR_INT, GlebeStrikePayload::lands,
            ByteBufCodecs.INT, GlebeStrikePayload::seed,
            GlebeStrikePayload::new);

    /** One gene of a locus, by its id in the registry. */
    private static StreamCodec<io.netty.buffer.ByteBuf, Allele> allele(Locus locus)
    {
        return ByteBufCodecs.VAR_INT.map(id ->
        {
            var allele = Alleles.byRawId(id);
            return allele != null && allele.locus == locus ? allele : Allele.of(locus).getFirst();
        }, Alleles::rawId);
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<GlebeStrikePayload> type()
    {
        return TYPE;
    }
}
