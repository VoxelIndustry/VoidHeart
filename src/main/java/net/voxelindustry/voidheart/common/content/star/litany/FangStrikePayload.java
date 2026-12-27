package net.voxelindustry.voidheart.common.content.star.litany;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Stellar Fang struck, sent to everyone who sees it, as the fang itself may be gone with its last strike.
 *
 * @param at   where it went into its foe
 * @param way  its step as it did
 * @param heat its star's
 */
public record FangStrikePayload(Vec3 at, Vec3 way, float heat) implements CustomPacketPayload
{
    public static final Type<FangStrikePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "stellar_fang_strike"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FangStrikePayload> CODEC = StreamCodec.composite(
            Vec3.STREAM_CODEC, FangStrikePayload::at,
            Vec3.STREAM_CODEC, FangStrikePayload::way,
            ByteBufCodecs.FLOAT, FangStrikePayload::heat,
            FangStrikePayload::new);

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<FangStrikePayload> type()
    {
        return TYPE;
    }
}
