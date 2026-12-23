package net.voxelindustry.voidheart.common.content.palatine.balance;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryPayloads.Shown;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class BalancePayloads
{
    /** What a balance offers for what lies in its low pan, by its socket, which opens the choice. */
    public record Offer(BlockPos socket, List<Shown> offers) implements CustomPacketPayload
    {
        public static final Type<Offer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "balance_offer"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Offer::socket,
                Shown.STREAM_CODEC.apply(ByteBufCodecs.list(BalanceOffers.MOST)), Offer::offers,
                Offer::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** What its weigher takes, by its place among the offers. */
    public record Take(BlockPos socket, int offer) implements CustomPacketPayload
    {
        public static final Type<Take> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "balance_take"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Take> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Take::socket,
                ByteBufCodecs.VAR_INT, Take::offer,
                Take::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * A balance a player has laid something in, as only they see it.
     *
     * @param pan    the middle of the high pan, feet height
     * @param offers what hangs over it, an icon each
     */
    public record Laid(BlockPos socket, BlockPos pan, ItemStack laid, List<ItemStack> offers)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Laid> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Laid::socket,
                BlockPos.STREAM_CODEC, Laid::pan,
                ItemStack.OPTIONAL_STREAM_CODEC, Laid::laid,
                ItemStack.OPTIONAL_LIST_STREAM_CODEC, Laid::offers,
                Laid::new);
    }

    /** Every balance a player has something laid in, none to one out of the halls. */
    public record Sync(List<Laid> laid) implements CustomPacketPayload
    {
        public static final Type<Sync> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "balances_laid"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC = StreamCodec.composite(
                Laid.STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::laid,
                Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private BalancePayloads()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Offer.TYPE, Offer.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Take.TYPE, Take.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Take.TYPE, (take, context) -> Balances.take(context.player(), take.socket(), take.offer()));
    }
}
