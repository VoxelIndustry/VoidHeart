package net.voxelindustry.voidheart.common.curse;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Tells the afflicted player's client what to perceive, and the clients around them what of it they see.
 */
public final class CursePayloads
{
    private CursePayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Begin.TYPE, Begin.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(End.TYPE, End.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Bear.TYPE, Bear.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Unbear.TYPE, Unbear.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Settled.TYPE, Settled.CODEC);
    }

    // The seed is shared so that both sides agree on anything the curse decides at random
    public record Begin(CurseKind kind, long seed) implements CustomPacketPayload
    {
        public static final Type<Begin> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "curse_begin"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Begin> CODEC = StreamCodec.composite(
                CurseKind.STREAM_CODEC, Begin::kind,
                ByteBufCodecs.VAR_LONG, Begin::seed,
                Begin::new);

        @Override
        public Type<Begin> type()
        {
            return TYPE;
        }
    }

    /**
     * Cuts the running curse short.
     */
    public record End() implements CustomPacketPayload
    {
        public static final Type<End> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "curse_end"));

        public static final StreamCodec<RegistryFriendlyByteBuf, End> CODEC = StreamCodec.unit(new End());

        @Override
        public Type<End> type()
        {
            return TYPE;
        }
    }

    // To the players watching one who bears a curse others see, which one, so each is drawn by its own renderer
    public record Bear(int entityId, CurseKind kind, long seed, int age) implements CustomPacketPayload
    {
        public static final Type<Bear> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "curse_bearer"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Bear> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Bear::entityId,
                CurseKind.STREAM_CODEC, Bear::kind,
                ByteBufCodecs.VAR_LONG, Bear::seed,
                ByteBufCodecs.VAR_INT, Bear::age,
                Bear::new);

        @Override
        public Type<Bear> type()
        {
            return TYPE;
        }
    }

    public record Unbear(int entityId) implements CustomPacketPayload
    {
        public static final Type<Unbear> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "curse_bearer_end"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Unbear> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Unbear::entityId,
                Unbear::new);

        @Override
        public Type<Unbear> type()
        {
            return TYPE;
        }
    }

    // From the afflicted client: the curse it ran with this seed is over, for curses that last until their client says so
    public record Settled(long seed) implements CustomPacketPayload
    {
        public static final Type<Settled> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "curse_settled"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Settled> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Settled::seed,
                Settled::new);

        @Override
        public Type<Settled> type()
        {
            return TYPE;
        }
    }
}
