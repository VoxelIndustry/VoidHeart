package net.voxelindustry.voidheart.common.content.covenant;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook.Outcome;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryMenu;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The covenant plate of the repository screen: what the server tells a player of their covenant and the invitations around them, and what they ask of it.
 * Every request is checked against the rules on the server, whatever the plate offered.
 */
public final class CovenantPayloads
{
    private CovenantPayloads()
    {
    }

    public record Person(UUID id, String name, boolean online)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Person> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Person::id,
                ByteBufCodecs.stringUtf8(32), Person::name,
                ByteBufCodecs.BOOL, Person::online,
                Person::new);
    }

    /**
     * @param drawer whether the owner let them draw from the covenant's hoard through the works
     */
    public record Member(Person person, boolean owner, boolean inviter, boolean drawer)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Member> STREAM_CODEC = StreamCodec.composite(
                Person.STREAM_CODEC, Member::person,
                ByteBufCodecs.BOOL, Member::owner,
                ByteBufCodecs.BOOL, Member::inviter,
                ByteBufCodecs.BOOL, Member::drawer,
                Member::new);
    }

    /** An invitation the viewer received, with the name of the covenant it leads into when its sender has one. */
    public record Received(Person from, Optional<String> covenant)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Received> STREAM_CODEC = StreamCodec.composite(
                Person.STREAM_CODEC, Received::from,
                ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(CovenantBook.MAX_NAME_LENGTH)), Received::covenant,
                Received::new);
    }

    /**
     * What the viewer sees of covenants: theirs if any, the invitations they received and sent, and who online they could invite.
     *
     * @param invitable empty when the viewer may not invite
     */
    public record View(boolean inCovenant, Optional<String> name, boolean owner, boolean mayInvite, List<Member> members, List<Received> received,
                       List<Person> sent, List<Person> invitable) implements CustomPacketPayload
    {
        public static final View NONE = new View(false, Optional.empty(), false, true, List.of(), List.of(), List.of(), List.of());

        public static final Type<View> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "covenant_view"));

        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, View::inCovenant,
                ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(CovenantBook.MAX_NAME_LENGTH)), View::name,
                ByteBufCodecs.BOOL, View::owner,
                ByteBufCodecs.BOOL, View::mayInvite,
                Member.STREAM_CODEC.apply(ByteBufCodecs.list()), View::members,
                Received.STREAM_CODEC.apply(ByteBufCodecs.list()), View::received,
                Person.STREAM_CODEC.apply(ByteBufCodecs.list()), View::sent,
                Person.STREAM_CODEC.apply(ByteBufCodecs.list()), View::invitable,
                View::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * What came of a press, told on the screen itself, where the action bar would be hidden behind it.
     *
     * @param key  under {@code voidheart.covenant.result.}
     * @param args player and covenant names; an empty one stands for someone the server never saw
     */
    public record Result(boolean done, String key, List<String> args) implements CustomPacketPayload
    {
        public static final Type<Result> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "covenant_result"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Result> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Result::done,
                ByteBufCodecs.stringUtf8(64), Result::key,
                ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list()), Result::args,
                Result::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** The player's covenant mates, so their own client knows whom a barrier lets through or holds back. Sent on joining and on every change. */
    public record Mates(List<UUID> mates) implements CustomPacketPayload
    {
        public static final Type<Mates> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "covenant_mates"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Mates> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), Mates::mates,
                Mates::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public record Act(Kind kind, Optional<UUID> target, String name) implements CustomPacketPayload
    {
        public static final Type<Act> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "covenant_act"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Act> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(index -> Kind.values()[index], Kind::ordinal), Act::kind,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Act::target,
                ByteBufCodecs.stringUtf8(64), Act::name,
                Act::new);

        public enum Kind
        {
            INVITE,
            WITHDRAW,
            ACCEPT,
            DECLINE,
            EJECT,
            ALLOW_INVITES,
            DENY_INVITES,
            ALLOW_DRAWING,
            DENY_DRAWING,
            RENAME,
            LEAVE
        }

        public static Act on(Kind kind, UUID target)
        {
            return new Act(kind, Optional.of(target), "");
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Result.TYPE, Result.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Mates.TYPE, Mates.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Act.TYPE, CovenantPayloads::handle);
    }

    private static void handle(Act act, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        // Covenants are made at a repository, like everything else the screen does
        if (!(player.containerMenu instanceof KnowledgeRepositoryMenu))
            return;

        var server = player.level().getServer();
        var self = player.getUUID();
        var target = act.target().orElse(null);
        var covenants = Covenants.get(server);
        boolean wasOwner = covenants.read(book -> book.of(self).map(covenant -> covenant.owner().equals(self)).orElse(false));
        var covenantBefore = covenants.read(book -> book.of(self).flatMap(CovenantBook.Covenant::name).orElse(""));
        boolean targetOnline = target != null && server.getPlayerList().getPlayer(target) != null;
        var outcome = switch (act.kind())
        {
            case INVITE -> !targetOnline ? Outcome.NOT_ALLOWED : covenants.change(book -> book.invite(self, target));
            case WITHDRAW -> target == null ? Outcome.NO_INVITATION : covenants.change(book -> book.withdraw(self, target));
            case ACCEPT -> target == null ? Outcome.NO_INVITATION : covenants.change(book -> book.accept(self, target));
            case DECLINE -> target == null ? Outcome.NO_INVITATION : covenants.change(book -> book.decline(self, target));
            case EJECT -> target == null ? Outcome.NOT_MEMBER : covenants.change(book -> book.eject(self, target));
            case ALLOW_INVITES -> target == null ? Outcome.NOT_MEMBER : covenants.change(book -> book.allowInvites(self, target, true));
            case DENY_INVITES -> target == null ? Outcome.NOT_MEMBER : covenants.change(book -> book.allowInvites(self, target, false));
            case ALLOW_DRAWING -> target == null ? Outcome.NOT_MEMBER : covenants.change(book -> book.allowDrawing(self, target, true));
            case DENY_DRAWING -> target == null ? Outcome.NOT_MEMBER : covenants.change(book -> book.allowDrawing(self, target, false));
            case RENAME -> covenants.change(book -> book.rename(self, act.name()));
            case LEAVE -> covenants.change(book -> book.leave(self));
        };

        var name = target == null ? "" : nameOf(server, target);
        Result result;
        if (act.kind() == Act.Kind.INVITE && !targetOnline)
            result = new Result(false, "offline", List.of(name));
        else if (!outcome.done())
            result = new Result(false, outcome.name().toLowerCase(java.util.Locale.ROOT), List.of(name));
        else
        {
            result = switch (act.kind())
            {
                case INVITE -> new Result(true, "invited", List.of(name));
                case WITHDRAW -> new Result(true, "withdrawn", List.of(name));
                case ACCEPT ->
                {
                    var joined = covenants.read(book -> book.of(self).flatMap(CovenantBook.Covenant::name));
                    yield joined.map(covenant -> new Result(true, "joined", List.of(covenant))).orElse(new Result(true, "joined_unnamed", List.of(name)));
                }
                case DECLINE -> new Result(true, "declined", List.of(name));
                case EJECT -> new Result(true, "ejected", List.of(name));
                case ALLOW_INVITES -> new Result(true, "allowed", List.of(name));
                case DENY_INVITES -> new Result(true, "revoked", List.of(name));
                case ALLOW_DRAWING -> new Result(true, "draw_allowed", List.of(name));
                case DENY_DRAWING -> new Result(true, "draw_revoked", List.of(name));
                case RENAME -> act.name().isBlank() ? new Result(true, "unnamed", List.of()) : new Result(true, "renamed", List.of(act.name().strip()));
                case LEAVE -> new Result(true, wasOwner ? "dissolved" : "left", List.of(covenantBefore));
            };
            if (act.kind() == Act.Kind.INVITE)
                tellInvited(server, self, target);
            else if (act.kind() == Act.Kind.EJECT)
                tellEjected(server, target, covenantBefore);
        }
        ServerPlayNetworking.send(player, result);
        // Everyone at a repository sees a covenant change at once, the invited and the ejected among them
        sendToEveryoneAtARepository(server);
    }

    private static void tellInvited(MinecraftServer server, UUID from, UUID to)
    {
        var invited = server.getPlayerList().getPlayer(to);
        if (invited != null)
            invited.sendSystemMessage(Component.translatable(MODID + ".covenant.invited", server.getPlayerList().getPlayer(from) != null
                    ? Component.literal(nameOf(server, from)) : Component.translatable(MODID + ".covenant.unknown")));
    }

    private static void tellEjected(MinecraftServer server, UUID ejected, String covenant)
    {
        var player = server.getPlayerList().getPlayer(ejected);
        if (player != null)
            player.sendSystemMessage(covenant.isEmpty() ? Component.translatable(MODID + ".covenant.ejected_unnamed")
                    : Component.translatable(MODID + ".covenant.ejected", covenant));
    }

    public static void sendMates(ServerPlayer player)
    {
        ServerPlayNetworking.send(player, new Mates(List.copyOf(Covenants.matesOf(player.level().getServer(), player.getUUID()))));
    }

    /** After a change, everyone online learns their mates anew and everyone at a repository sees the covenant as it now stands. */
    public static void sendToEveryoneAtARepository(MinecraftServer server)
    {
        for (var player : server.getPlayerList().getPlayers())
        {
            sendMates(player);
            if (player.containerMenu instanceof KnowledgeRepositoryMenu)
                send(player);
        }
    }

    public static void send(ServerPlayer player)
    {
        ServerPlayNetworking.send(player, viewOf(player));
    }

    static View viewOf(ServerPlayer player)
    {
        var server = player.level().getServer();
        var self = player.getUUID();
        return Covenants.get(server).read(book ->
        {
            var covenant = book.of(self);
            var members = covenant.map(found -> found.members().stream()
                    .map(id -> new Member(person(server, id), found.owner().equals(id), found.inviters().contains(id), found.mayDraw(id)))
                    .sorted(Comparator.comparing((Member member) -> !member.owner()).thenComparing(member -> member.person().name(), String.CASE_INSENSITIVE_ORDER))
                    .toList()).orElse(List.of());
            var received = book.invitationsTo(self).stream()
                    .map(invitation -> new Received(person(server, invitation.from()), book.of(invitation.from()).flatMap(CovenantBook.Covenant::name)))
                    .toList();
            var sent = book.invitationsFrom(self).stream().map(invitation -> person(server, invitation.to())).toList();
            boolean mayInvite = covenant.map(found -> found.mayInvite(self)).orElse(true);
            var invitable = !mayInvite ? List.<Person>of() : server.getPlayerList().getPlayers().stream()
                    .filter(other -> !book.allied(self, other.getUUID()) && sent.stream().noneMatch(person -> person.id().equals(other.getUUID())))
                    .map(other -> new Person(other.getUUID(), other.getScoreboardName(), true))
                    .sorted(Comparator.comparing(Person::name, String.CASE_INSENSITIVE_ORDER))
                    .toList();
            return new View(covenant.isPresent(), covenant.flatMap(CovenantBook.Covenant::name), covenant.filter(found -> found.owner().equals(self)).isPresent(),
                    mayInvite, members, received, sent, invitable);
        });
    }

    private static Person person(MinecraftServer server, UUID id)
    {
        return new Person(id, nameOf(server, id), server.getPlayerList().getPlayer(id) != null);
    }

    public static String nameOf(MinecraftServer server, UUID id)
    {
        var online = server.getPlayerList().getPlayer(id);
        if (online != null)
            return online.getScoreboardName();
        return server.services().nameToIdCache().get(id).map(NameAndId::name).orElse("");
    }
}
