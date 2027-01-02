package net.voxelindustry.voidheart.common.content.conquest.lens;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.common.content.conquest.war.Alarm;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a client showing a table with a Dominion Lens is told of every war that can be turned to on it, asked for over and over. */
public final class FrontPayloads
{
    /** Parts of a whole a world's steeping is told in, so that a war is only told again once it can be seen to have moved. */
    private static final int STEPS = 50;
    private static final int MOST  = 16;

    /**
     * A war in short.
     *
     * @param number the world's among those adrift, or 0 for a war no portal leads to or of somebody else's
     */
    public record Front(long war, int number, WorldSpec spec, float steeped, Alarm alarm, War.Outcome outcome, Storm storm)
    {
        private static final StreamCodec<ByteBuf, Front> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Front::war,
                ByteBufCodecs.VAR_INT, Front::number,
                WarPayloads.SPEC, Front::spec,
                ByteBufCodecs.FLOAT, Front::steeped,
                WarPayloads.named(Alarm.values()), Front::alarm,
                WarPayloads.named(War.Outcome.values()), Front::outcome,
                WarPayloads.named(Storm.values()), Front::storm,
                Front::new);

        private static Front of(Waged waged, UUID owner)
        {
            var war = waged.war();
            return new Front(waged.id(), waged.owner().equals(owner) ? waged.number() : 0, war.plan().spec(), Math.round(war.steepedShare() * STEPS) / (float) STEPS,
                    war.alarm(), war.outcome(), war.storm());
        }
    }

    /** @param mark of what the client last heard, or 0 */
    public record Request(BlockPos table, int mark) implements CustomPacketPayload
    {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_fronts_request"));

        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Request::table,
                ByteBufCodecs.INT, Request::mark,
                Request::new);

        @Override
        public Type<Request> type()
        {
            return TYPE;
        }
    }

    /** @param yours whether whoever is told may turn it */
    public record Shown(BlockPos table, int mark, long shown, boolean room, boolean yours, List<Front> fronts) implements CustomPacketPayload
    {
        public static final Type<Shown> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_fronts"));

        public static final StreamCodec<ByteBuf, Shown> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Shown::table,
                ByteBufCodecs.INT, Shown::mark,
                ByteBufCodecs.VAR_LONG, Shown::shown,
                ByteBufCodecs.BOOL, Shown::room,
                ByteBufCodecs.BOOL, Shown::yours,
                Front.CODEC.apply(ByteBufCodecs.list(MOST)), Shown::fronts,
                Shown::new);

        @Override
        public Type<Shown> type()
        {
            return TYPE;
        }
    }

    /** Turns a table to another of its wars, or to the worlds adrift. */
    public record Turn(BlockPos table, long to) implements CustomPacketPayload
    {
        public static final Type<Turn> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_front_turn"));

        public static final StreamCodec<ByteBuf, Turn> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Turn::table,
                ByteBufCodecs.VAR_LONG, Turn::to,
                Turn::new);

        @Override
        public Type<Turn> type()
        {
            return TYPE;
        }
    }

    private FrontPayloads()
    {
    }

    public static void handle(Request request, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var seen = Fronts.at(player, request.table());
        if (seen == null)
            return;
        var fronts = seen.wars().stream().limit(MOST).map(waged -> Front.of(waged, seen.owner())).toList();
        long shown = seen.shown() == null ? DominionTable.DRIFT : seen.shown().id();
        boolean yours = AdriftPayloads.may(player, seen.owner());
        int mark = Objects.hash(fronts, shown, seen.hasRoom(), yours);
        if (mark != request.mark())
            ServerPlayNetworking.send(player, new Shown(request.table(), mark, shown, seen.hasRoom(), yours, fronts));
    }

    public static void handle(Turn turn, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        if (AdriftPayloads.reached(player, turn.table()) == null)
            return;
        var seen = Fronts.at(player, turn.table());
        boolean stands = turn.to() == DominionTable.DRIFT ? seen.hasRoom() : seen.wars().stream().anyMatch(waged -> waged.id() == turn.to());
        if (!stands)
            return;
        Fronts.turn(player.level(), turn.table(), turn.to());
        player.level().playSound(null, turn.table(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.7F, 0.8F);
    }
}
