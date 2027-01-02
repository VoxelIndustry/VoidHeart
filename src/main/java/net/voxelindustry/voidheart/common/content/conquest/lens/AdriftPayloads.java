package net.voxelindustry.voidheart.common.content.conquest.lens;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.portal.Gates;
import net.voxelindustry.voidheart.common.content.conquest.war.Past;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a table with a Dominion Lens and no war shows: a client asks for the worlds adrift over it as it does for a war, and sends one off by a blow. */
public final class AdriftPayloads
{
    private static final double REACH = 10;

    private static final StreamCodec<ByteBuf, Adrift.Drifting> DRIFTING = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Adrift.Drifting::number,
            WarPayloads.SPEC, Adrift.Drifting::world,
            ByteBufCodecs.VAR_INT, drifting -> drifting.past().beaten(),
            WarPayloads.ACCOUNT, drifting -> drifting.past().account(),
            (number, world, beaten, account) -> new Adrift.Drifting(number, world, new Past(beaten, List.of(), account)));

    private AdriftPayloads()
    {
    }

    /** @param version of what the client last heard, or -1 */
    public record Request(BlockPos table, int version) implements CustomPacketPayload
    {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_adrift_request"));

        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Request::table,
                ByteBufCodecs.VAR_INT, Request::version,
                Request::new);

        @Override
        public Type<Request> type()
        {
            return TYPE;
        }
    }

    /**
     * @param yours  whether whoever is told may send one off
     * @param colour of the essence poured, 0 with none
     * @param called how much of what draws a world is poured
     */
    public record Shown(BlockPos table, int version, boolean yours, List<Optional<Adrift.Drifting>> worlds, int colour, float called)
            implements CustomPacketPayload
    {
        public static final Type<Shown> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_adrift"));

        public static final StreamCodec<ByteBuf, Shown> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Shown::table,
                ByteBufCodecs.VAR_INT, Shown::version,
                ByteBufCodecs.BOOL, Shown::yours,
                ByteBufCodecs.optional(DRIFTING).apply(ByteBufCodecs.list(Adrift.WORLDS)), Shown::worlds,
                ByteBufCodecs.INT, Shown::colour,
                ByteBufCodecs.FLOAT, Shown::called,
                Shown::new);

        @Override
        public Type<Shown> type()
        {
            return TYPE;
        }
    }

    public record LetGo(BlockPos table, int number) implements CustomPacketPayload
    {
        public static final Type<LetGo> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_adrift_let_go"));

        public static final StreamCodec<ByteBuf, LetGo> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, LetGo::table,
                ByteBufCodecs.VAR_INT, LetGo::number,
                LetGo::new);

        @Override
        public Type<LetGo> type()
        {
            return TYPE;
        }
    }

    /** Has a world given to the portal nearest whoever strikes it. */
    public record Give(BlockPos table, int number) implements CustomPacketPayload
    {
        public static final Type<Give> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_adrift_give"));

        public static final StreamCodec<ByteBuf, Give> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Give::table,
                ByteBufCodecs.VAR_INT, Give::number,
                Give::new);

        @Override
        public Type<Give> type()
        {
            return TYPE;
        }
    }

    public static void handle(Request request, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var seen = Fronts.at(player, request.table());
        if (seen != null && seen.shown() == null && AdriftWorlds.of(context.server(), seen.owner()).version() != request.version())
            show(player, seen.owner(), request.table());
    }

    public static void handle(LetGo letGo, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var table = letGo.table();
        var owner = reached(player, table);
        if (owner == null || at(owner, letGo.number()).isPresent())
            return;
        if (!AdriftWorlds.change(context.server(), owner, (adrift, now) -> adrift.letGo(letGo.number(), now)))
            return;
        player.level().playSound(null, table, VoidHeartSounds.ADRIFT_LEAVES, SoundSource.BLOCKS, 1, 1);
        show(player, owner, table);
    }

    public static void handle(Give give, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var owner = reached(player, give.table());
        if (owner == null)
            return;
        if (at(owner, give.number()).isEmpty())
            player.sendOverlayMessage(Gates.give(player, owner, give.number(), Fronts.at(player, give.table()).hasRoom()));
        at(owner, give.number()).ifPresent(waged ->
        {
            player.level().playSound(null, give.table(), VoidHeartSounds.ADRIFT_GIVEN, SoundSource.BLOCKS, 1, 1);
            Fronts.turn(player.level(), give.table(), waged.id());
        });
    }

    /** The war on for one of somebody's worlds adrift. */
    private static Optional<Waged> at(UUID owner, int number)
    {
        return Wars.allOf(owner).stream().filter(waged -> waged.counts() && waged.through() && waged.number() == number).findFirst();
    }

    /** Whose worlds lie over a table, null with none or for whoever may not touch them. */
    static @Nullable UUID reached(ServerPlayer player, BlockPos table)
    {
        var owner = WarPayloads.ownerOf(player, table);
        boolean reached = owner != null && !player.isSpectator() && player.position().distanceToSqr(Vec3.atCenterOf(table)) <= REACH * REACH && may(player, owner);
        return reached ? owner : null;
    }

    static boolean may(ServerPlayer player, UUID owner)
    {
        return Covenants.allied(player.level().getServer(), player.getUUID(), owner);
    }

    private static void show(ServerPlayer player, UUID owner, BlockPos table)
    {
        var adrift = AdriftWorlds.of(player.level().getServer(), owner);
        ServerPlayNetworking.send(player, new Shown(table, adrift.version(), may(player, owner), adrift.worlds(),
                adrift.calling().map(essence -> essence.colour() & 0xFFFFFF).orElse(0), adrift.called()));
    }
}
