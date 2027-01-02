package net.voxelindustry.voidheart.common.content.conquest.lens;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.ConquestRewards;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import net.voxelindustry.voidheart.common.content.conquest.war.Account;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Alarm;
import net.voxelindustry.voidheart.common.content.conquest.war.Lesson;
import net.voxelindustry.voidheart.common.content.conquest.war.Report;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.Undoing;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.Strength;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A client showing a table with a Dominion Lens asks for the war on it over and over, naming the last second it was told of, and is only answered once
 * there is more to tell.
 */
public final class WarPayloads
{
    public static final double VIEWER_DISTANCE = 48;
    /** Lines of a chronicle told at once; the client asks for the rest as it hears of these. */
    static final int           MOST_TOLD       = 128;

    private static final StreamCodec<ByteBuf, Set<Strength>> STRENGTHS = ByteBufCodecs.VAR_INT.map(WarPayloads::strengths, WarPayloads::bits);

    static final StreamCodec<ByteBuf, WorldSpec> SPEC = StreamCodec.composite(
            ByteBufCodecs.LONG, WorldSpec::seed,
            named(WorldSize.values()), WorldSpec::size,
            named(Land.values()), WorldSpec::land,
            named(People.values()), WorldSpec::people,
            STRENGTHS, WorldSpec::strengths,
            WorldSpec::new);

    static final StreamCodec<ByteBuf, Optional<Account>> ACCOUNT = ByteBufCodecs.optional(ByteBufCodecs.fromCodec(Account.CODEC));

    private static final StreamCodec<ByteBuf, Optional<HaulSight>> HAUL = ByteBufCodecs.optional(HaulSight.STREAM_CODEC);

    private static final int HELD   = 1;
    private static final int JOINED = 2;
    private static final int SEEN   = 4;
    private static final int FOUGHT = 8;
    private static final int RAZED  = 16;
    private static final int WALLED = 32;
    private static final int RITE   = 64;

    private static final StreamCodec<ByteBuf, WarSight.Rite> RITES = StreamCodec.composite(
            named(Aid.values()), WarSight.Rite::aid,
            ByteBufCodecs.VAR_INT, WarSight.Rite::rests,
            WarSight.Rite::new);

    private static final StreamCodec<ByteBuf, WarSight.Field> FIELD = StreamCodec.of((buffer, field) ->
    {
        buffer.writeByte(Math.round(field.steeped() * 255));
        buffer.writeByte((field.held() ? HELD : 0) | (field.joined() ? JOINED : 0) | (field.seen() ? SEEN : 0) | (field.fought() ? FOUGHT : 0)
                | (field.razed() ? RAZED : 0) | (field.walled() ? WALLED : 0) | (field.rite().isPresent() ? RITE : 0));
        field.rite().ifPresent(rite -> RITES.encode(buffer, rite));
    }, buffer ->
    {
        float steeped = buffer.readUnsignedByte() / 255F;
        int marks = buffer.readUnsignedByte();
        return new WarSight.Field(steeped, (marks & HELD) != 0, (marks & JOINED) != 0, (marks & SEEN) != 0, (marks & FOUGHT) != 0, (marks & RAZED) != 0,
                (marks & WALLED) != 0, (marks & RITE) != 0 ? Optional.of(RITES.decode(buffer)) : Optional.empty());
    });

    private static final StreamCodec<ByteBuf, WarSight.Bodies> BODIES = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, WarSight.Bodies::kind,
            ByteBufCodecs.VAR_INT, WarSight.Bodies::width,
            ByteBufCodecs.VAR_INT, WarSight.Bodies::count,
            WarSight.Bodies::new);

    private static final StreamCodec<ByteBuf, WarSight.Sent> SENT = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WarSight.Sent::score,
            named(Role.values()), WarSight.Sent::role,
            WarSight.Sent::new);

    private static final StreamCodec<ByteBuf, WarSight.Host> HOST = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WarSight.Host::id,
            ByteBufCodecs.optional(SENT), WarSight.Host::sent,
            ByteBufCodecs.BOOL, WarSight.Host::champion,
            ByteBufCodecs.BOOL, WarSight.Host::posted,
            ByteBufCodecs.VAR_INT, WarSight.Host::at,
            ByteBufCodecs.VAR_INT, WarSight.Host::from,
            ByteBufCodecs.VAR_INT, WarSight.Host::bound,
            ByteBufCodecs.FLOAT, WarSight.Host::along,
            ByteBufCodecs.FLOAT, WarSight.Host::crossing,
            BODIES.apply(ByteBufCodecs.list()), WarSight.Host::bodies,
            WarSight.Host::new);

    private static final StreamCodec<ByteBuf, WarSight> SIGHT = StreamCodec.composite(
            SPEC, WarSight::spec,
            ByteBufCodecs.VAR_INT, WarSight::second,
            named(Alarm.values()), WarSight::alarm,
            named(War.Outcome.values()), WarSight::outcome,
            named(Storm.values()), WarSight::storm,
            FIELD.apply(ByteBufCodecs.list()), WarSight::fields,
            HOST.apply(ByteBufCodecs.list()), WarSight::hosts,
            ByteBufCodecs.stringUtf8(PerchTile.LONGEST_NAME).apply(ByteBufCodecs.list()), WarSight::names,
            ACCOUNT, WarSight::account,
            WarSight::new);

    private static final StreamCodec<ByteBuf, Report> REPORT = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Report::second,
            named(Report.Kind.values()), Report::kind,
            ByteBufCodecs.VAR_INT, Report::territory,
            ByteBufCodecs.VAR_INT, Report::score,
            orNull(Undoing.values()), report -> Optional.ofNullable(report.undoing()),
            orNull(Lesson.values()), report -> Optional.ofNullable(report.lesson()),
            orNull(Alarm.values()), report -> Optional.ofNullable(report.alarm()),
            orNull(Aid.values()), report -> Optional.ofNullable(report.aid()),
            (second, kind, territory, score, undoing, lesson, alarm, aid) ->
                    new Report(second, kind, territory, score, undoing.orElse(null), lesson.orElse(null), alarm.orElse(null), aid.orElse(null)));

    private WarPayloads()
    {
    }

    /**
     * @param war  which war the client last heard of, or 0
     * @param kept what it last heard is kept for its rites
     * @param haul how it last heard the haul of its world goes
     */
    public record Request(BlockPos table, long war, int second, List<Integer> kept, Optional<HaulSight> haul) implements CustomPacketPayload
    {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_war_request"));

        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Request::table,
                ByteBufCodecs.VAR_LONG, Request::war,
                ByteBufCodecs.VAR_INT, Request::second,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Aid.values().length)), Request::kept,
                HAUL, Request::haul,
                Request::new);

        @Override
        public Type<Request> type()
        {
            return TYPE;
        }
    }

    /**
     * @param war  0 with none
     * @param pace seconds of the war that pass in one
     * @param kept what is kept for each rite in the order they are listed, or nothing for whoever may not cast them
     */
    public record Shown(BlockPos table, long war, int pace, Optional<WarSight> sight, List<Integer> kept, Optional<HaulSight> haul) implements CustomPacketPayload
    {
        public static final Type<Shown> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_war"));

        public static final StreamCodec<ByteBuf, Shown> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Shown::table,
                ByteBufCodecs.VAR_LONG, Shown::war,
                ByteBufCodecs.VAR_INT, Shown::pace,
                ByteBufCodecs.optional(SIGHT), Shown::sight,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Aid.values().length)), Shown::kept,
                HAUL, Shown::haul,
                Shown::new);

        @Override
        public Type<Shown> type()
        {
            return TYPE;
        }
    }

    /** Pours a rite of a war on one of its territories, by whoever leans over the table it is shown on. */
    public record Cast(BlockPos table, long war, Aid aid, int territory) implements CustomPacketPayload
    {
        public static final Type<Cast> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_cast"));

        public static final StreamCodec<ByteBuf, Cast> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Cast::table,
                ByteBufCodecs.VAR_LONG, Cast::war,
                named(Aid.values()), Cast::aid,
                ByteBufCodecs.VAR_INT, Cast::territory,
                Cast::new);

        @Override
        public Type<Cast> type()
        {
            return TYPE;
        }
    }

    /** Has the world a war was won over hauled in, by whoever leans over the table it is shown on. */
    public record CallHaul(BlockPos table, long war) implements CustomPacketPayload
    {
        public static final Type<CallHaul> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_haul"));

        public static final StreamCodec<ByteBuf, CallHaul> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, CallHaul::table,
                ByteBufCodecs.VAR_LONG, CallHaul::war,
                CallHaul::new);

        @Override
        public Type<CallHaul> type()
        {
            return TYPE;
        }
    }

    /** Asked by whoever leans over a table, naming how many lines of its war's chronicle they have. */
    public record ChronicleRequest(BlockPos table, long war, int heard) implements CustomPacketPayload
    {
        public static final Type<ChronicleRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_chronicle_request"));

        public static final StreamCodec<ByteBuf, ChronicleRequest> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, ChronicleRequest::table,
                ByteBufCodecs.VAR_LONG, ChronicleRequest::war,
                ByteBufCodecs.VAR_INT, ChronicleRequest::heard,
                ChronicleRequest::new);

        @Override
        public Type<ChronicleRequest> type()
        {
            return TYPE;
        }
    }

    /** @param from how many lines came before these */
    public record Chronicled(BlockPos table, long war, int from, List<Report> lines) implements CustomPacketPayload
    {
        public static final Type<Chronicled> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_chronicle"));

        public static final StreamCodec<ByteBuf, Chronicled> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Chronicled::table,
                ByteBufCodecs.VAR_LONG, Chronicled::war,
                ByteBufCodecs.VAR_INT, Chronicled::from,
                REPORT.apply(ByteBufCodecs.list(MOST_TOLD)), Chronicled::lines,
                Chronicled::new);

        @Override
        public Type<Chronicled> type()
        {
            return TYPE;
        }
    }

    public static void handle(ChronicleRequest request, ServerPlayNetworking.Context context)
    {
        var seen = Fronts.at(context.player(), request.table());
        var waged = seen == null ? null : seen.war(request.war());
        if (waged == null)
            return;
        var told = waged.war().chronicle();
        if (request.heard() < 0 || request.heard() >= told.size())
            return;
        var lines = told.subList(request.heard(), Math.min(told.size(), request.heard() + MOST_TOLD)).stream().map(Report::told).toList();
        ServerPlayNetworking.send(context.player(), new Chronicled(request.table(), request.war(), request.heard(), lines));
    }

    public static void handle(Cast cast, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var seen = Fronts.at(player, cast.table());
        var waged = seen == null ? null : seen.war(cast.war());
        if (waged == null || !casts(player, seen.owner()))
            return;
        if (Knowledge.hasCompleted(player.level().getServer(), player.getUUID(), ConquestRewards.RITES)
            && Wars.cast(player.level().getServer(), seen.owner(), waged, cast.aid(), cast.territory()))
            ConquestRewards.poured(player);
        ServerPlayNetworking.send(player, shown(player, seen.owner(), cast.table(), waged));
    }

    public static void handle(CallHaul call, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var seen = Fronts.at(player, call.table());
        var waged = seen == null ? null : seen.war(call.war());
        if (waged == null || !casts(player, seen.owner()))
            return;
        Wars.haul(player.level().getServer(), waged);
        ServerPlayNetworking.send(player, shown(player, seen.owner(), call.table(), waged));
    }

    private static boolean casts(ServerPlayer player, UUID owner)
    {
        return Covenants.allied(player.level().getServer(), player.getUUID(), owner);
    }

    private static List<Integer> kept(ServerPlayer player, UUID owner)
    {
        return casts(player, owner) ? AdriftWorlds.of(player.level().getServer(), owner).aid().amounts() : List.of();
    }

    private static Shown shown(ServerPlayer player, UUID owner, BlockPos table, Waged waged)
    {
        return new Shown(table, waged.id(), waged.pace(), Optional.of(WarSight.of(waged.war(), waged.names(), waged.account())), kept(player, owner),
                waged.haulSight());
    }

    public static void handle(Request request, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var table = request.table();
        var seen = Fronts.at(player, table);
        if (seen == null)
            return;
        var owner = seen.owner();
        var waged = seen.shown();
        if (waged == null)
        {
            if (request.war() != 0)
                ServerPlayNetworking.send(player, new Shown(table, 0, 0, Optional.empty(), List.of(), Optional.empty()));
            return;
        }
        if (waged.id() != request.war() || waged.war().second() != request.second() || !kept(player, owner).equals(request.kept()) || !waged.haulSight().equals(request.haul()))
            ServerPlayNetworking.send(player, shown(player, owner, table, waged));
    }

    /** Whose wars and worlds a table a player stands near shows, or null where it shows none. One nobody placed shows whoever looks at it their own. */
    public static @Nullable UUID ownerOf(ServerPlayer player, BlockPos table)
    {
        if (player.position().distanceToSqr(Vec3.atCenterOf(table)) > VIEWER_DISTANCE * VIEWER_DISTANCE || !player.level().isLoaded(table))
            return null;
        var tile = OculusTableStructure.getTile(player.level(), table);
        return tile == null || !tile.getView().dominion() || tile.getView().asleep() ? null : tile.getOwner().orElse(player.getUUID());
    }

    static <T extends Enum<T>> StreamCodec<ByteBuf, T> named(T[] values)
    {
        return ByteBufCodecs.VAR_INT.map(index -> values[index], Enum::ordinal);
    }

    private static <T extends Enum<T>> StreamCodec<ByteBuf, Optional<T>> orNull(T[] values)
    {
        return ByteBufCodecs.optional(named(values));
    }

    private static Set<Strength> strengths(int bits)
    {
        var strengths = EnumSet.noneOf(Strength.class);
        for (var strength : List.of(Strength.values()))
            if ((bits >> strength.ordinal() & 1) != 0)
                strengths.add(strength);
        return strengths;
    }

    private static int bits(Set<Strength> strengths)
    {
        int bits = 0;
        for (var strength : strengths)
            bits |= 1 << strength.ordinal();
        return bits;
    }
}
