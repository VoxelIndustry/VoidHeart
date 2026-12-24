package net.voxelindustry.voidheart.common.content.palatine.reliquary;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class ReliquaryPayloads
{
    /** One thing held out as it is shown: a blueprint's design, or a bundle's name and what is in it. */
    public record Shown(Optional<BlueprintPayloads.Design> design, String bundle, List<ItemStack> items)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Shown> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(BlueprintPayloads.Design.STREAM_CODEC), Shown::design,
                ByteBufCodecs.STRING_UTF8, Shown::bundle,
                ItemStack.OPTIONAL_LIST_STREAM_CODEC, Shown::items,
                Shown::new);
    }

    /** What the reliquary whose case stands there holds out, which opens the choice. */
    public record Offer(BlockPos at, List<Shown> gifts) implements CustomPacketPayload
    {
        public static final Type<Offer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "reliquary_offer"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Offer::at,
                Shown.STREAM_CODEC.apply(ByteBufCodecs.list(ReliquaryGifts.OFFERED)), Offer::gifts,
                Offer::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** What its opener takes, by its place among what was held out. */
    public record Take(BlockPos at, int gift) implements CustomPacketPayload
    {
        public static final Type<Take> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "reliquary_take"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Take> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Take::at,
                ByteBufCodecs.VAR_INT, Take::gift,
                Take::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * A reliquary a player has set a shard in, as only they see it.
     *
     * @param holds what its case still holds out to them, an icon each, none once they have taken theirs
     */
    public record Lit(BlockPos at, BlockPos socket, List<ItemStack> holds)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Lit> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Lit::at,
                BlockPos.STREAM_CODEC, Lit::socket,
                ItemStack.OPTIONAL_LIST_STREAM_CODEC, Lit::holds,
                Lit::new);
    }

    /** Every reliquary a player has set a shard in, none to one out of the halls. */
    public record Sync(List<Lit> lit) implements CustomPacketPayload
    {
        public static final Type<Sync> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "reliquaries_lit"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC = StreamCodec.composite(
                Lit.STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::lit,
                Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private ReliquaryPayloads()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Offer.TYPE, Offer.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Take.TYPE, Take.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Take.TYPE, (take, context) -> Reliquaries.take(context.player(), take.at(), take.gift()));
    }
}
