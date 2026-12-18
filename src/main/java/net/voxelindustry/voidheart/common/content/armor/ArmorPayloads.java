package net.voxelindustry.voidheart.common.content.armor;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class ArmorPayloads
{
    /**
     * A wearer pressed the key of one of the frame's sights, counted from the first key after the racks'.
     */
    public record Capability(int index) implements CustomPacketPayload
    {
        public static final Type<Capability> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "void_armor_capability"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Capability> STREAM_CODEC = ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast()
                .map(Capability::new, Capability::index);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Capability capability, ServerPlayNetworking.Context context)
        {
            ArmorHotbar.useCapability(context.player(), capability.index());
        }
    }

    /**
     * A wearer with the Assault Staff raised puts it down, or holds the use key to fire it, fresh on the first tick of a hold.
     */
    public record Assault(int act) implements CustomPacketPayload
    {
        public static final int DISARM = 0;
        public static final int FIRE   = 1;
        public static final int HOLD   = 2;

        public static final Type<Assault> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "void_armor_assault"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Assault> STREAM_CODEC = ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast()
                .map(Assault::new, Assault::act);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Assault assault, ServerPlayNetworking.Context context)
        {
            if (assault.act() == DISARM)
                AssaultStaff.disarm(context.player());
            else
                AssaultStaff.trigger(context.player(), assault.act() == FIRE);
        }
    }

    /**
     * A wearer dragged one of the frame's keys onto another of its kind: a rack onto a rack, or a capability onto a capability, counted from the first
     * key after the racks'.
     */
    public record Arrange(boolean racks, int from, int to) implements CustomPacketPayload
    {
        public static final Type<Arrange> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "void_armor_arrange"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Arrange> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Arrange::racks,
                ByteBufCodecs.VAR_INT, Arrange::from,
                ByteBufCodecs.VAR_INT, Arrange::to,
                Arrange::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Arrange arrange, ServerPlayNetworking.Context context)
        {
            ArmorHotbar.arrange(context.player(), arrange.racks(), arrange.from(), arrange.to());
        }
    }

    private ArmorPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Capability.TYPE, Capability.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Capability.TYPE, Capability::handle);
        PayloadTypeRegistry.serverboundPlay().register(Assault.TYPE, Assault.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Assault.TYPE, Assault::handle);
        PayloadTypeRegistry.serverboundPlay().register(Arrange.TYPE, Arrange.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Arrange.TYPE, Arrange::handle);
    }
}
