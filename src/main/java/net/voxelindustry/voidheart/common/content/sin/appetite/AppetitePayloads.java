package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class AppetitePayloads
{
    /**
     * Asks to take an upgrade for the Ravenous tool in a slot of the player's own inventory. The server checks it all again.
     */
    public record Take(int slot, AppetiteUpgrade upgrade) implements CustomPacketPayload
    {
        public static final Type<Take> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "appetite_take"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Take> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Take::slot,
                AppetiteUpgrade.STREAM_CODEC.cast(), Take::upgrade,
                Take::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Take take, ServerPlayNetworking.Context context)
        {
            var player = context.player();
            var inventory = player.getInventory();
            if (take.slot() < 0 || take.slot() >= inventory.getContainerSize() || !player.isAlive() || player.isSpectator())
                return;
            var tool = inventory.getItem(take.slot());
            if (Appetites.take(player, tool, take.upgrade()))
            {
                inventory.setChanged();
                player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.7F, 0.6F);
                player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.8F, 0.8F);
            }
        }
    }

    /**
     * Asks to open the appetite of the Ravenous tool in a slot of the player's own inventory, sent from the client so it also works from the creative
     * inventory, which never tells the server of a click.
     */
    public record Open(int slot) implements CustomPacketPayload
    {
        public static final Type<Open> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "appetite_open"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Open> STREAM_CODEC = ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf> cast().map(Open::new, Open::slot);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Open open, ServerPlayNetworking.Context context)
        {
            AppetiteMenu.open(context.player(), open.slot());
        }
    }

    private AppetitePayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Take.TYPE, Take.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Take.TYPE, Take::handle);
        PayloadTypeRegistry.serverboundPlay().register(Open.TYPE, Open.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Open.TYPE, Open::handle);
        OreScentPayload.register();
        SecondMouth.register();
    }
}
