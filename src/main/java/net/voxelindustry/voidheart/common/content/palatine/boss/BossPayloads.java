package net.voxelindustry.voidheart.common.content.palatine.boss;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class BossPayloads
{
    /** The weapons a boss's remnant holds out, which opens the choice. */
    public record Offer(int remnant, List<ItemStack> weapons) implements CustomPacketPayload
    {
        public static final Type<Offer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "palatine_boss_offer"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Offer::remnant,
                ItemStack.OPTIONAL_LIST_STREAM_CODEC, Offer::weapons,
                Offer::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** Which its fighter takes: the weapon itself, since what is held out may be another list by the time this comes. */
    public record Take(int remnant, Item weapon) implements CustomPacketPayload
    {
        public static final Type<Take> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "palatine_boss_take"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Take> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Take::remnant,
                ByteBufCodecs.registry(Registries.ITEM), Take::weapon,
                Take::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private BossPayloads()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Offer.TYPE, Offer.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Take.TYPE, Take.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Take.TYPE, (take, context) ->
        {
            if (context.player().level().getEntity(take.remnant()) instanceof BossRemnant remnant)
                PalatineBosses.take(context.player(), remnant, take.weapon());
        });
    }
}
