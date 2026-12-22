package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A thrown Glebe Fruit's thorns, runners or spores let out, sent to everyone near so they draw them.
 *
 * @param at   where it burst, or for runners the ground under that
 * @param seed varies the look of each
 */
public record FruitBurstPayload(FruitTaste taste, Vec3 at, int seed) implements CustomPacketPayload
{
    public static final Type<FruitBurstPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "glebe_fruit_burst"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FruitBurstPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(id -> FruitTaste.values()[Math.clamp(id, 0, FruitTaste.values().length - 1)], FruitTaste::ordinal), FruitBurstPayload::taste,
            Vec3.STREAM_CODEC, FruitBurstPayload::at,
            ByteBufCodecs.INT, FruitBurstPayload::seed,
            FruitBurstPayload::new);

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
    }

    @Override
    public Type<FruitBurstPayload> type()
    {
        return TYPE;
    }
}
