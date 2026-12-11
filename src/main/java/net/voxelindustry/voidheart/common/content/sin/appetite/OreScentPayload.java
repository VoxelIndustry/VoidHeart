package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The ores a Ravenous tool with Ore scent smelled behind the walls of its bite, for its wielder alone, each with the id of its block state.
 */
public record OreScentPayload(List<BlockPos> ores, List<Integer> states) implements CustomPacketPayload
{
    public static final Type<OreScentPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "ore_scent"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OreScentPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), OreScentPayload::ores,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), OreScentPayload::states,
            OreScentPayload::new);

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, STREAM_CODEC);
    }

    @Override
    public Type<OreScentPayload> type()
    {
        return TYPE;
    }
}
