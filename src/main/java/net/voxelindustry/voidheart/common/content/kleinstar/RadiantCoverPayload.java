package net.voxelindustry.voidheart.common.content.kleinstar;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Something that moves lit the faces round a place anew, see {@link RadiantCover#light}. Everyone near enough lights them for themselves. */
public record RadiantCoverPayload(Vec3 center, float radius) implements CustomPacketPayload
{
    public static final Type<RadiantCoverPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "radiant_cover"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RadiantCoverPayload> CODEC = StreamCodec.composite(
            Vec3.STREAM_CODEC, RadiantCoverPayload::center,
            ByteBufCodecs.FLOAT, RadiantCoverPayload::radius,
            RadiantCoverPayload::new);

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<RadiantCoverPayload> type()
    {
        return TYPE;
    }
}
