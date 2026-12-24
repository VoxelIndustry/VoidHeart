package net.voxelindustry.voidheart.common.content.works;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.hoard.HoardMenu;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The works view's traffic, all through the Reckoning's menu: what the stations can make, a plan asked for, orders begun and cancelled, levels to
 * keep, and the orders running with their progress.
 */
public final class WorksPayloads
{
    static final int PAGE_SIZE = 512;

    /**
     * One kind the works list.
     *
     * @param station the ordinal of the station kind that would make it but can't now, -1 when it can be made
     * @param recipe  the recipe that station would run, empty when it can be made
     */
    public record Offer(ItemVariant item, int station, String recipe)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.composite(
                ItemVariant.PACKET_CODEC, Offer::item,
                ByteBufCodecs.VAR_INT, Offer::station,
                ByteBufCodecs.STRING_UTF8, Offer::recipe,
                Offer::new);

        public boolean isBlocked()
        {
            return station >= 0;
        }
    }

    /**
     * @param offers what the stations can make, then what the owner knows how to make but no station can now
     */
    public record Makeable(int containerId, int page, int pages, List<Offer> offers) implements CustomPacketPayload
    {
        public static final Type<Makeable> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_makeable"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Makeable> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Makeable::containerId,
                ByteBufCodecs.VAR_INT, Makeable::page,
                ByteBufCodecs.VAR_INT, Makeable::pages,
                Offer.STREAM_CODEC.apply(ByteBufCodecs.list()), Makeable::offers,
                Makeable::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public record AskPlan(int containerId, ItemVariant item, long count) implements CustomPacketPayload
    {
        public static final Type<AskPlan> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_ask_plan"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AskPlan> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, AskPlan::containerId,
                ItemVariant.PACKET_CODEC, AskPlan::item,
                ByteBufCodecs.VAR_LONG, AskPlan::count,
                AskPlan::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * @param reserve what the owner's essence reserve holds of each aspect the plan drinks, by aspect id
     * @param choices the kinds of the plan with more than one way to make them, or a way set aside
     * @param awaits  what the hoard must hold before the item can be made at all, empty when nothing
     */
    public record Plan(int containerId, ItemVariant item, long count, WorksGraph graph, Map<String, Long> reserve, List<Choice> choices,
                       Optional<Component> awaits)
            implements CustomPacketPayload
    {
        public static final Type<Plan> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_plan"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Plan> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Plan::containerId,
                ItemVariant.PACKET_CODEC, Plan::item,
                ByteBufCodecs.VAR_LONG, Plan::count,
                WorksGraph.STREAM_CODEC, Plan::graph,
                ByteBufCodecs.<RegistryFriendlyByteBuf, String, Long, Map<String, Long>>map(LinkedHashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_LONG),
                plan -> new LinkedHashMap<>(plan.reserve()),
                Choice.STREAM_CODEC.apply(ByteBufCodecs.list()), Plan::choices,
                ComponentSerialization.OPTIONAL_STREAM_CODEC, Plan::awaits,
                Plan::new);

        /**
         * @return the choice of ways for a kind of the plan, or null when it has one way only
         */
        public @org.jetbrains.annotations.Nullable Choice choiceOf(ItemVariant item)
        {
            return choices.stream().filter(choice -> choice.item().equals(item)).findFirst().orElse(null);
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * @param covenant the covenant whose works were shown, empty for the viewer's own, so an order meant for one queue never lands in another
     */
    public record Begin(int containerId, java.util.Optional<java.util.UUID> covenant, ItemVariant item, long count) implements CustomPacketPayload
    {
        public static final Type<Begin> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_begin"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Begin> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Begin::containerId,
                ByteBufCodecs.optional(net.minecraft.core.UUIDUtil.STREAM_CODEC), Begin::covenant,
                ItemVariant.PACKET_CODEC, Begin::item,
                ByteBufCodecs.VAR_LONG, Begin::count,
                Begin::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * @param covenant the covenant whose works were shown, empty for the viewer's own, since each queue numbers its jobs on its own
     */
    public record Cancel(int containerId, java.util.Optional<java.util.UUID> covenant, int job) implements CustomPacketPayload
    {
        public static final Type<Cancel> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_cancel"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cancel> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cancel::containerId,
                ByteBufCodecs.optional(net.minecraft.core.UUIDUtil.STREAM_CODEC), Cancel::covenant,
                ByteBufCodecs.VAR_INT, Cancel::job,
                Cancel::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * @param station the station kind's ordinal
     */
    public record Aside(String recipe, int station)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Aside> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Aside::recipe,
                ByteBufCodecs.VAR_INT, Aside::station,
                Aside::new);
    }

    /**
     * @param ways     how many recipes make the kind
     * @param setAside those of them the owner set aside, oldest first
     */
    public record Choice(ItemVariant item, int ways, List<Aside> setAside)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Choice> STREAM_CODEC = StreamCodec.composite(
                ItemVariant.PACKET_CODEC, Choice::item,
                ByteBufCodecs.VAR_INT, Choice::ways,
                Aside.STREAM_CODEC.apply(ByteBufCodecs.list()), Choice::setAside,
                Choice::new);
    }

    /**
     * Sets aside the way a plan makes a kind, for every later plan, or brings back the kind's way set aside last.
     *
     * @param recipe    the recipe the plan uses for the kind, empty when it uses none
     * @param bringBack whether to bring a way back rather than set one aside
     */
    public record SetWayAside(int containerId, ItemVariant item, String recipe, boolean bringBack) implements CustomPacketPayload
    {
        public static final Type<SetWayAside> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_set_way_aside"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetWayAside> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SetWayAside::containerId,
                ItemVariant.PACKET_CODEC, SetWayAside::item,
                ByteBufCodecs.STRING_UTF8, SetWayAside::recipe,
                ByteBufCodecs.BOOL, SetWayAside::bringBack,
                SetWayAside::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * @param level how many to keep in the hoard, 0 to stop keeping it
     */
    public record Keep(int containerId, java.util.Optional<java.util.UUID> covenant, ItemVariant item, long level) implements CustomPacketPayload
    {
        public static final Type<Keep> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_keep"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Keep> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Keep::containerId,
                ByteBufCodecs.optional(net.minecraft.core.UUIDUtil.STREAM_CODEC), Keep::covenant,
                ItemVariant.PACKET_CODEC, Keep::item,
                ByteBufCodecs.VAR_LONG, Keep::level,
                Keep::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * @param remaining crafts not yet claimed, by recipe id
     * @param working   crafts being worked, by recipe id
     */
    public record Job(int id, String what, long count, WorksGraph graph, Map<String, Long> remaining, Map<String, Long> working)
    {
        private static final StreamCodec<RegistryFriendlyByteBuf, Map<String, Long>> COUNTS = ByteBufCodecs.<RegistryFriendlyByteBuf, String, Long, Map<String, Long>>map(
                LinkedHashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_LONG);

        static final StreamCodec<RegistryFriendlyByteBuf, Job> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Job::id,
                ByteBufCodecs.STRING_UTF8, Job::what,
                ByteBufCodecs.VAR_LONG, Job::count,
                WorksGraph.STREAM_CODEC, Job::graph,
                COUNTS, Job::remaining,
                COUNTS, Job::working,
                Job::new);

        /**
         * @return crafts of a recipe not yet finished
         */
        public long left(String recipe)
        {
            return remaining.getOrDefault(recipe, 0L) + working.getOrDefault(recipe, 0L);
        }

        /**
         * @return crafts of the whole order not yet finished
         */
        public long left()
        {
            return remaining.values().stream().mapToLong(Long::longValue).sum() + working.values().stream().mapToLong(Long::longValue).sum();
        }

        public static Job of(WorksQueue.Job job, WorksState.Owner works)
        {
            var remaining = new HashMap<String, Long>();
            var working = new HashMap<String, Long>();
            job.tasks().forEach(task ->
            {
                remaining.merge(task.recipe(), task.remaining(), Long::sum);
                working.merge(task.recipe(), task.working(), Long::sum);
            });
            return new Job(job.id(), job.what(), job.count(), works.graphs().getOrDefault(job.id(), WorksGraph.EMPTY), remaining, working);
        }
    }

    /**
     * The order a player's Reckoning tables show, their oldest running, and how many others wait behind it.
     */
    public record Shown(Optional<Job> job, int others) implements CustomPacketPayload
    {
        public static final Type<Shown> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_shown"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Shown> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(Job.STREAM_CODEC), Shown::job,
                ByteBufCodecs.VAR_INT, Shown::others,
                Shown::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public record Kept(ItemVariant item, long level)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Kept> STREAM_CODEC = StreamCodec.composite(
                ItemVariant.PACKET_CODEC, Kept::item,
                ByteBufCodecs.VAR_LONG, Kept::level,
                Kept::new);
    }

    /**
     * One Officiant of the owner's that is loaded.
     *
     * @param station the station kind's ordinal, -1 when it stands under nothing it serves
     * @param status  {@link #IDLE}, {@link #LAYING} or {@link #WORKING}
     * @param making  what its craft makes, empty while idle
     * @param makes   what the forge it serves can make with its build, empty for other stations
     */
    public record Station(net.minecraft.core.BlockPos pos, int station, int status, String making, List<ItemVariant> makes)
    {
        public static final int IDLE      = 0;
        public static final int LAYING    = 1;
        public static final int WORKING   = 2;
        /** Idle and still gathering void energy for a craft. */
        public static final int GATHERING = 3;
        /** Idle with no field reaching it, so it can't pay for a craft. */
        public static final int NO_FIELD  = 4;

        static final StreamCodec<RegistryFriendlyByteBuf, Station> STREAM_CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, Station::pos,
                ByteBufCodecs.VAR_INT, Station::station,
                ByteBufCodecs.VAR_INT, Station::status,
                ByteBufCodecs.STRING_UTF8, Station::making,
                ItemVariant.PACKET_CODEC.apply(ByteBufCodecs.list()), Station::makes,
                Station::new);
    }

    /**
     * @param forgeLacks what the forge nearest to running a recipe lacks for it, by recipe id, for those no forge served can run; empty with no forge
     */
    public record Roster(int containerId, List<Station> stations, Map<String, List<Component>> forgeLacks) implements CustomPacketPayload
    {
        public static final Type<Roster> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_roster"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Roster> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Roster::containerId,
                Station.STREAM_CODEC.apply(ByteBufCodecs.list()), Roster::stations,
                ByteBufCodecs.<RegistryFriendlyByteBuf, String, List<Component>, Map<String, List<Component>>>map(HashMap::new, ByteBufCodecs.STRING_UTF8,
                        ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list())), Roster::forgeLacks,
                Roster::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public record Jobs(int containerId, List<Job> jobs, List<Kept> keeps) implements CustomPacketPayload
    {
        public static final Type<Jobs> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_jobs"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Jobs> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Jobs::containerId,
                Job.STREAM_CODEC.apply(ByteBufCodecs.list()), Jobs::jobs,
                Kept.STREAM_CODEC.apply(ByteBufCodecs.list()), Jobs::keeps,
                Jobs::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * Whose works the Reckoning shows and orders into.
     *
     * @param available whether the viewer is in a covenant of two or more, so has covenant's works to turn to
     * @param locked    whether they may not turn to them, not being let draw on the covenant's hoard
     * @param shown     the covenant whose works it shows, empty when it shows the viewer's own
     */
    public record Scope(int containerId, boolean available, boolean locked, java.util.Optional<java.util.UUID> shown) implements CustomPacketPayload
    {
        public static final Type<Scope> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_scope"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Scope> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Scope::containerId,
                ByteBufCodecs.BOOL, Scope::available,
                ByteBufCodecs.BOOL, Scope::locked,
                ByteBufCodecs.optional(net.minecraft.core.UUIDUtil.STREAM_CODEC), Scope::shown,
                Scope::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * Turns the Reckoning to the covenant's works or back to the viewer's own, remembered for the next time.
     */
    public record SetScope(int containerId, boolean covenant) implements CustomPacketPayload
    {
        public static final Type<SetScope> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "works_set_scope"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetScope> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SetScope::containerId,
                ByteBufCodecs.BOOL, SetScope::covenant,
                SetScope::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private WorksPayloads()
    {
    }

    private static void session(ServerPlayer player, int containerId, Consumer<WorksSession> action)
    {
        if (player.containerMenu instanceof HoardMenu menu && menu.containerId == containerId && menu.session() != null)
            action.accept(menu.session());
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Makeable.TYPE, Makeable.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Plan.TYPE, Plan.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Jobs.TYPE, Jobs.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Shown.TYPE, Shown.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Roster.TYPE, Roster.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Scope.TYPE, Scope.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetScope.TYPE, SetScope.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AskPlan.TYPE, AskPlan.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Begin.TYPE, Begin.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Cancel.TYPE, Cancel.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Keep.TYPE, Keep.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetWayAside.TYPE, SetWayAside.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(AskPlan.TYPE, (ask, context) -> session(context.player(), ask.containerId(), s -> s.plan(ask.item(), ask.count())));
        ServerPlayNetworking.registerGlobalReceiver(Begin.TYPE, (begin, context) -> session(context.player(), begin.containerId(), s -> s.begin(begin.covenant(), begin.item(), begin.count())));
        ServerPlayNetworking.registerGlobalReceiver(Cancel.TYPE, (cancel, context) -> session(context.player(), cancel.containerId(), s -> s.cancel(cancel.covenant(), cancel.job())));
        ServerPlayNetworking.registerGlobalReceiver(Keep.TYPE, (keep, context) -> session(context.player(), keep.containerId(), s -> s.keep(keep.covenant(), keep.item(), keep.level())));
        ServerPlayNetworking.registerGlobalReceiver(SetScope.TYPE, (scope, context) -> session(context.player(), scope.containerId(), s -> s.setScope(scope.covenant())));
        ServerPlayNetworking.registerGlobalReceiver(SetWayAside.TYPE, (aside, context) -> session(context.player(), aside.containerId(),
                s -> s.setWayAside(aside.item(), aside.recipe(), aside.bringBack())));
    }
}
