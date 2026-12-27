package net.voxelindustry.voidheart.common.content.star.nursery;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What passes between a star's screen and the nursery it was opened at. How the star looks is on the lance already. */
public final class StarPayloads
{
    /** What an owner may do about who their star serves. */
    public enum Sharing
    {
        /** Not theirs to say. */
        NOT_THEIRS,
        /** They are in no covenant to open it to. */
        NO_COVENANT,
        KEPT,
        OPENED
    }

    /**
     * What is told of a star.
     *
     * @param opens whether this opens the screen, rather than bringing one that stands open up to date
     * @param whose whose star it is
     * @param lines how it fares, a line for each thing
     */
    public record Told(BlockPos lance, boolean opens, Component whose, Sharing sharing, List<Component> lines) implements CustomPacketPayload
    {
        public static final Type<Told> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "star_told"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Told> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Told::lance,
                ByteBufCodecs.BOOL, Told::opens,
                ComponentSerialization.STREAM_CODEC, Told::whose,
                ByteBufCodecs.idMapper(index -> Sharing.values()[Math.floorMod(index, Sharing.values().length)], Sharing::ordinal), Told::sharing,
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), Told::lines,
                Told::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** Asks how the star fares now. @param toggles whether its owner first opens it to their covenant, or keeps it to themselves again */
    public record Ask(BlockPos lance, boolean toggles) implements CustomPacketPayload
    {
        public static final Type<Ask> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "star_ask"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Ask::lance,
                ByteBufCodecs.BOOL, Ask::toggles,
                Ask::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** How far from its lance a star's screen still answers. */
    public static final double REACH = 12;

    private StarPayloads()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Told.TYPE, Told.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Ask.TYPE, Ask.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Ask.TYPE, (ask, context) -> answer(context.player(), ask));
    }

    private static void answer(ServerPlayer player, Ask ask)
    {
        var lance = lanceIn(player, ask.lance());
        if (lance == null)
            return;
        if (ask.toggles())
            lance.toggleSharing(player);
        lance.show(player, false);
    }

    private static @Nullable KindlingLanceTile lanceIn(ServerPlayer player, BlockPos pos)
    {
        var level = player.level();
        return !player.isSpectator() && level.isLoaded(pos) && player.position().closerThan(Vec3.atCenterOf(pos), REACH)
                && level.getBlockEntity(pos) instanceof KindlingLanceTile lance ? lance : null;
    }
}
