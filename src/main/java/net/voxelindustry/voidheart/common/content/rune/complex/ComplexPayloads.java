package net.voxelindustry.voidheart.common.content.rune.complex;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the client is told of rune complexes: those homed in each chunk it sees, which are dark, ghosts shown to one player before or instead of laying, and complexes
 * firing.
 */
public final class ComplexPayloads
{
    /**
     * Every complex homed in one chunk the player sees, replacing what was sent for that chunk before. Sent with the chunk, and again whenever they change.
     *
     * @param chunk the chunk, packed
     */
    public record Laid(long chunk, List<LaidComplex> complexes) implements CustomPacketPayload
    {
        public static final Type<Laid> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_complexes"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Laid> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.LONG, Laid::chunk,
                LaidComplex.STREAM_CODEC.apply(ByteBufCodecs.list()), Laid::complexes,
                Laid::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * A complex shown as a ghost for a while: where it would lie, or, refused, the part that fit.
     */
    public record Ghost(LaidComplex complex, boolean refused) implements CustomPacketPayload
    {
        public static final Type<Ghost> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_complex_ghost"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Ghost> STREAM_CODEC = StreamCodec.composite(
                LaidComplex.STREAM_CODEC, Ghost::complex,
                ByteBufCodecs.BOOL, Ghost::refused,
                Ghost::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * A laid complex firing from one of its nodes, played out by each client from the complex alone (see {@link ComplexFiring}).
     *
     * @param entry  the line whose message woke the node, or -1 when its own trigger did
     * @param onward whether the light runs on through the runes downstream, as the review command shows it, or stops at the messages leaving this one
     */
    public record Fire(int complex, int node, int entry, boolean onward) implements CustomPacketPayload
    {
        public static final Type<Fire> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_complex_fire"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Fire> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fire::complex,
                ByteBufCodecs.VAR_INT, Fire::node,
                ByteBufCodecs.VAR_INT.map(entry -> entry - 1, entry -> entry + 1), Fire::entry,
                ByteBufCodecs.BOOL, Fire::onward,
                Fire::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The ids of the complexes in the player's level too spent to answer, and of those graved in black blood, replacing what was sent before.
     */
    public record Look(List<Integer> dark, List<Integer> inked) implements CustomPacketPayload
    {
        public static final Type<Look> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_complex_look"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Look> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Look::dark,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Look::inked,
                Look::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private ComplexPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Laid.TYPE, Laid.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Ghost.TYPE, Ghost.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fire.TYPE, Fire.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Look.TYPE, Look.STREAM_CODEC);
    }
}
