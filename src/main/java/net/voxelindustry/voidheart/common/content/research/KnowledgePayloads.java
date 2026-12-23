package net.voxelindustry.voidheart.common.content.research;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Glyphs;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class KnowledgePayloads
{
    /**
     * What the repository screen shows, sent every second while it is open and after every action.
     */
    /**
     * What the columns of a repository come to. Told by the server since research and its config both decide it.
     *
     * @param boundless         the boundless columns that count, past those standing beyond the limit
     * @param boundlessCapacity what each of them holds, which grows with every insight spent on finished research
     */
    public record ColumnInfo(int count, double capacity, int radius, int boundless, double boundlessCapacity, int boundlessLimit, int limit)
    {
        public static final ColumnInfo NONE = new ColumnInfo(0, 0, 0, 0, 0, 0, 0);

        public static final StreamCodec<RegistryFriendlyByteBuf, ColumnInfo> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ColumnInfo::count,
                ByteBufCodecs.DOUBLE, ColumnInfo::capacity,
                ByteBufCodecs.VAR_INT, ColumnInfo::radius,
                ByteBufCodecs.VAR_INT, ColumnInfo::boundless,
                ByteBufCodecs.DOUBLE, ColumnInfo::boundlessCapacity,
                ByteBufCodecs.VAR_INT, ColumnInfo::boundlessLimit,
                ByteBufCodecs.VAR_INT, ColumnInfo::limit,
                ColumnInfo::new);

        /** Whether some finished archive limits how many columns count. */
        public boolean limited()
        {
            return limit < Integer.MAX_VALUE;
        }

        /** The plain columns that count, no more than the limit. */
        public int counted()
        {
            return Math.min(count, limit);
        }

        public double total()
        {
            return counted() * capacity + boundless * boundlessCapacity;
        }
    }

    /**
     * How fast the repository works now: the steps of momentum the slot holds, how many different things were fed lately, and what each of the three
     * engines multiplies gathering by.
     */
    public record PaceInfo(int momentum, int momentumMax, int variety, double varietyFactor, double steadyFactor, double outsideFactor, double momentumFactor)
    {
        public static final PaceInfo NONE = new PaceInfo(0, 0, 0, 1, 1, 1, 1);

        public static final StreamCodec<RegistryFriendlyByteBuf, PaceInfo> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PaceInfo::momentum,
                ByteBufCodecs.VAR_INT, PaceInfo::momentumMax,
                ByteBufCodecs.VAR_INT, PaceInfo::variety,
                ByteBufCodecs.DOUBLE, PaceInfo::varietyFactor,
                ByteBufCodecs.DOUBLE, PaceInfo::steadyFactor,
                ByteBufCodecs.DOUBLE, PaceInfo::outsideFactor,
                ByteBufCodecs.DOUBLE, PaceInfo::momentumFactor,
                PaceInfo::new);

        public static PaceInfo of(PlayerKnowledge data, KnowledgeRules rules, java.util.Map<Identifier, Research> tree)
        {
            return new PaceInfo(data.momentumSteps(rules), rules.pace().momentumSteps(), data.variety(rules), data.varietyFactor(rules), data.steadyFactor(rules, tree),
                    data.outsideFactor(rules), data.momentumFactor(rules));
        }
    }

    /** What attunement, Meat Proxies, Cogitants and the Void Loom come to around a repository, and the pace they set. */
    public record UpgradeInfo(int attunement, int tolerance, int proxies, int proxyStrain, int cogitants, int cogitantLimit, double cogitantRate, boolean loom,
                              int proxyLimit, double proxyInsightsPerHour, PaceInfo pace)
    {
        public static final UpgradeInfo NONE = new UpgradeInfo(0, 0, 0, 0, 0, 0, 0, false, 0, 0, PaceInfo.NONE);

        public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeInfo> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, UpgradeInfo::attunement,
                ByteBufCodecs.VAR_INT, UpgradeInfo::tolerance,
                ByteBufCodecs.VAR_INT, UpgradeInfo::proxies,
                ByteBufCodecs.VAR_INT, UpgradeInfo::proxyStrain,
                ByteBufCodecs.VAR_INT, UpgradeInfo::cogitants,
                ByteBufCodecs.VAR_INT, UpgradeInfo::cogitantLimit,
                ByteBufCodecs.DOUBLE, UpgradeInfo::cogitantRate,
                ByteBufCodecs.BOOL, UpgradeInfo::loom,
                ByteBufCodecs.VAR_INT, UpgradeInfo::proxyLimit,
                ByteBufCodecs.DOUBLE, UpgradeInfo::proxyInsightsPerHour,
                PaceInfo.STREAM_CODEC, UpgradeInfo::pace,
                UpgradeInfo::new);

        public int bearable()
        {
            return tolerance + proxies * proxyStrain;
        }

        /** Insights the counted proxies make in an hour. */
        public double insightsPerHour()
        {
            return Math.min(proxies, proxyLimit) * proxyInsightsPerHour;
        }

        public int countedCogitants()
        {
            return Math.min(cogitants, cogitantLimit);
        }
    }

    /**
     * What the next insight costs and how prices climb, with how finished research lowers what revealing costs. Told by the server since config decides it.
     *
     * @param mateKnown what covenant mates have finished, which costs less to reveal and to finish
     * @param progress  knowledge already poured into the next insight
     * @param astras    the astras of the star's face the player has fed, by constellation id, where insights go to become breakthroughs
     */
    public record InsightInfo(double nextCost, double increment, double resonancePerResearch, double resonanceFloor, List<Identifier> mateKnown, double progress,
                              Map<Identifier, Astra> astras)
    {
        public static final InsightInfo NONE = new InsightInfo(0, 0, 0, 1, List.of(), 0, Map.of());

        public static final StreamCodec<RegistryFriendlyByteBuf, InsightInfo> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, InsightInfo::nextCost,
                ByteBufCodecs.DOUBLE, InsightInfo::increment,
                ByteBufCodecs.DOUBLE, InsightInfo::resonancePerResearch,
                ByteBufCodecs.DOUBLE, InsightInfo::resonanceFloor,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), InsightInfo::mateKnown,
                ByteBufCodecs.DOUBLE, InsightInfo::progress,
                ByteBufCodecs.<RegistryFriendlyByteBuf, Identifier, Astra, Map<Identifier, Astra>>map(HashMap::new, Identifier.STREAM_CODEC, Astra.STREAM_CODEC), InsightInfo::astras,
                InsightInfo::new);
    }

    /**
     * What the player has found below: the discoveries made, and the mod's items held at some point.
     */
    public record FoundInfo(List<Identifier> discovered, List<Identifier> noticed)
    {
        public static final FoundInfo NONE = new FoundInfo(List.of(), List.of());

        public static final StreamCodec<RegistryFriendlyByteBuf, FoundInfo> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), FoundInfo::discovered,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), FoundInfo::noticed,
                FoundInfo::new);
    }

    public record Snapshot(double knowledge, double cap, double rate, int insights, InsightInfo insight, Optional<Identifier> active,
                           Map<Identifier, Double> progress, List<Identifier> revealed, List<Identifier> completed, Map<Identifier, Double> fed, ColumnInfo columns,
                           UpgradeInfo upgrades, List<Identifier> blueprints, FoundInfo found) implements CustomPacketPayload
    {
        public static final Snapshot EMPTY = new Snapshot(0, 0, 0, 0, InsightInfo.NONE, Optional.empty(), Map.of(), List.of(), List.of(), Map.of(), ColumnInfo.NONE, UpgradeInfo.NONE,
                List.of(), FoundInfo.NONE);

        public static final Type<Snapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "knowledge_snapshot"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Snapshot::knowledge,
                ByteBufCodecs.DOUBLE, Snapshot::cap,
                ByteBufCodecs.DOUBLE, Snapshot::rate,
                ByteBufCodecs.VAR_INT, Snapshot::insights,
                InsightInfo.STREAM_CODEC, Snapshot::insight,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), Snapshot::active,
                ByteBufCodecs.<RegistryFriendlyByteBuf, Identifier, Double, Map<Identifier, Double>>map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.DOUBLE), Snapshot::progress,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::revealed,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::completed,
                ByteBufCodecs.<RegistryFriendlyByteBuf, Identifier, Double, Map<Identifier, Double>>map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.DOUBLE), Snapshot::fed,
                ColumnInfo.STREAM_CODEC, Snapshot::columns,
                UpgradeInfo.STREAM_CODEC, Snapshot::upgrades,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::blueprints,
                FoundInfo.STREAM_CODEC, Snapshot::found,
                Snapshot::new);

        public List<Identifier> discovered()
        {
            return found.discovered();
        }

        public List<Identifier> noticed()
        {
            return found.noticed();
        }

        public double nextInsightCost()
        {
            return insight.nextCost();
        }

        /** What the next insight still asks once what was poured into it is counted. */
        public double remainingInsightCost()
        {
            return Math.max(0, insight.nextCost() - insight.progress());
        }

        /** How much each insight bought adds to the price of the next. */
        public double insightIncrement()
        {
            return insight.increment();
        }

        /** What revealing a research costs this player, lowered by what they already finished in its constellation, as the server works it out. */
        public int insightPrice(Research research, Map<Identifier, Research> tree)
        {
            int price = resonantPrice(research, tree);
            var id = tree.entrySet().stream().filter(entry -> entry.getValue() == research).map(Map.Entry::getKey).findFirst();
            return KnowledgeMath.mateInsightPrice(price, id.filter(insight.mateKnown()::contains).isPresent());
        }

        /** What revealing costs from resonance alone, before any mate's knowledge lowers it. */
        public int resonantPrice(Research research, Map<Identifier, Research> tree)
        {
            return KnowledgeMath.resonantPrice(research.insightCost(), KnowledgeMath.finishedIn(research.constellation(), completed, tree),
                    insight.resonancePerResearch(), insight.resonanceFloor());
        }

        /** The astra of a constellation as last told, cold until first fed. */
        public Astra astra(Identifier constellation)
        {
            return insight.astras().getOrDefault(constellation, Astra.COLD);
        }

        /** Breakthroughs of its constellation revealing a research of the star's face costs this player, as the server works it out. */
        public int breakthroughPrice(Identifier id, Research research)
        {
            return KnowledgeMath.mateInsightPrice(research.breakthroughCost(), mateKnows(id));
        }

        /** Whether a covenant mate has finished this research, making it cheaper. */
        public boolean mateKnows(Identifier id)
        {
            return insight.mateKnown().contains(id);
        }

        /** What finishing this research takes this player, as the server works it out. */
        public double knowledgeCost(Identifier id, Research research)
        {
            return KnowledgeMath.mateKnowledgeCost(research.knowledgeCost(), mateKnows(id));
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The research a player finished and whether research gates recipes, so recipe viewers hide what the player can't use yet. Sent on joining and whenever it
     * changes.
     */
    public record Unlocked(boolean gating, List<Identifier> completed) implements CustomPacketPayload
    {
        public static final Type<Unlocked> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "research_unlocked"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Unlocked> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Unlocked::gating,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Unlocked::completed,
                Unlocked::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The glyphs a player learned from carvings, which the research screen weighs against what a litany's arrangement asks. Sent with each snapshot.
     */
    public record LearnedGlyphs(List<Glyph> glyphs) implements CustomPacketPayload
    {
        public static final Type<LearnedGlyphs> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "learned_glyphs"));

        public static final StreamCodec<RegistryFriendlyByteBuf, LearnedGlyphs> STREAM_CODEC = Glyphs.STREAM_CODEC
                .apply(ByteBufCodecs.list()).map(LearnedGlyphs::new, LearnedGlyphs::glyphs).cast();

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * What the repository's pages need to know of recipes, which otherwise never leave the server. Sent when the screen opens.
     */
    public record Recipes(List<RecipeSheet> sheets) implements CustomPacketPayload
    {
        public static final Type<Recipes> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "knowledge_recipes"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Recipes> STREAM_CODEC = StreamCodec.composite(
                RecipeSheet.STREAM_CODEC.apply(ByteBufCodecs.list()), Recipes::sheets,
                Recipes::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * Whether the screen shows a covenant mate's repository rather than the player's own, sent with every snapshot.
     *
     * @param reach  what the reader may see of it: what they finished themselves, and what lies one step beyond
     * @param veiled what the owner revealed or finished past that reach, shown only as a dark shape
     */
    public record Visit(boolean visiting, String owner, List<Identifier> reach, List<Identifier> veiled) implements CustomPacketPayload
    {
        public static final Visit NONE = new Visit(false, "", List.of(), List.of());

        public static final Type<Visit> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "knowledge_visit"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Visit> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Visit::visiting,
                ByteBufCodecs.stringUtf8(32), Visit::owner,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Visit::reach,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Visit::veiled,
                Visit::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * A research finished while its player was away from the repository, shown to them as a toast.
     *
     * @param more   whether something is left to start, so the repository standing idle is worth telling
     * @param glyphs the glyphs only this research taught, told in a toast of their own once the research's has gone
     */
    public record Finished(Identifier research, boolean more, List<Glyph> glyphs) implements CustomPacketPayload
    {
        public static final Type<Finished> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "knowledge_finished"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Finished> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Finished::research,
                ByteBufCodecs.BOOL, Finished::more,
                GLYPHS, Finished::glyphs,
                Finished::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, List<Glyph>> GLYPHS = Glyphs.STREAM_CODEC
            .apply(ByteBufCodecs.list()).cast();

    /**
     * Glyphs a player just came to know, from a finished research or a carving read, shown to them as a toast.
     */
    public record GlyphsGained(List<Glyph> glyphs) implements CustomPacketPayload
    {
        public static final Type<GlyphsGained> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "glyphs_gained"));

        public static final StreamCodec<RegistryFriendlyByteBuf, GlyphsGained> STREAM_CODEC = GLYPHS.map(GlyphsGained::new, GlyphsGained::glyphs);

        /** Tells a player of the glyphs, if there are any and their client can be told. */
        public static void send(ServerPlayer player, List<Glyph> glyphs)
        {
            if (!glyphs.isEmpty() && ServerPlayNetworking.canSend(player, TYPE))
                ServerPlayNetworking.send(player, new GlyphsGained(List.copyOf(glyphs)));
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * Sent when a player presses something on the repository screen.
     *
     * @param confirmed whether the player was warned that breaking off a running research loses its momentum, and pressed again
     * @param count     how many insights to feed to an astra or take back from it, unread by the other kinds
     */
    public record Action(Kind kind, Optional<Identifier> research, boolean confirmed, int count) implements CustomPacketPayload
    {
        public static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "knowledge_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(index -> Kind.values()[index], Kind::ordinal), Action::kind,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), Action::research,
                ByteBufCodecs.BOOL, Action::confirmed,
                ByteBufCodecs.VAR_INT, Action::count,
                Action::new);

        public Action(Kind kind, Optional<Identifier> research)
        {
            this(kind, research, false);
        }

        public Action(Kind kind, Optional<Identifier> research, boolean confirmed)
        {
            this(kind, research, confirmed, 1);
        }

        public enum Kind
        {
            BUY_INSIGHT,
            REVEAL,
            TOGGLE,
            /** Feeds insights to the astra of the constellation named in place of a research. */
            FEED_ASTRA,
            /** Takes back insights waiting on the orbit of the astra of the constellation named in place of a research. */
            WITHDRAW_ASTRA
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * Sent once an astra was fed or insights taken back, after the snapshot showing it, whether or not it took. Snapshots also come of themselves, so
     * the screen could not tell from them which of its presses they already count.
     *
     * @param count how many insights the press asked for, not how many were moved
     */
    public record AstraAnswered(Action.Kind kind, Identifier constellation, int count) implements CustomPacketPayload
    {
        public static final Type<AstraAnswered> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "astra_answered"));

        public static final StreamCodec<RegistryFriendlyByteBuf, AstraAnswered> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(index -> Action.Kind.values()[index], Action.Kind::ordinal), AstraAnswered::kind,
                Identifier.STREAM_CODEC, AstraAnswered::constellation,
                ByteBufCodecs.VAR_INT, AstraAnswered::count,
                AstraAnswered::new);

        private static void send(ServerPlayer player, Action action)
        {
            if (action.kind() == Action.Kind.FEED_ASTRA || action.kind() == Action.Kind.WITHDRAW_ASTRA)
                action.research().ifPresent(constellation -> ServerPlayNetworking.send(player, new AstraAnswered(action.kind(), constellation, action.count())));
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** The research screen opened or closed away from any repository: while it is open, the reader's snapshot is kept current, though nothing can be worked. */
    public record Reading(boolean open) implements CustomPacketPayload
    {
        public static final Type<Reading> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "knowledge_reading"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Reading> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Reading::open, Reading::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** Breaking off a research with momentum built must be confirmed, so a stray click never throws it away. */
    private static boolean losesMomentum(PlayerKnowledge data, Identifier id)
    {
        return data.breaksOff(id) && data.momentumSteps(Knowledge.rules()) > 0;
    }

    /** Pausing is always allowed, starting only with the strain borne. */
    private static boolean mayToggle(PlayerKnowledge data, Map<Identifier, Research> tree, Identifier id)
    {
        var research = tree.get(id);
        return research != null && (data.getActive().filter(id::equals).isPresent() || data.canBear(research, Knowledge.rules()));
    }

    /** Only a constellation of the star's face has an astra, and only once one of its researches is in the player's sight. */
    static boolean hasAstra(PlayerKnowledge data, Map<Identifier, Research> tree, Identifier constellation)
    {
        return tree.values().stream().anyMatch(research -> research.revealedByBreakthroughs() && research.constellation().id().equals(constellation)
                                                           && research.isInSight(data.getCompleted(), data.getBlueprints()));
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Snapshot.TYPE, Snapshot.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Recipes.TYPE, Recipes.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(LearnedGlyphs.TYPE, LearnedGlyphs.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Unlocked.TYPE, Unlocked.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Visit.TYPE, Visit.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Finished.TYPE, Finished.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GlyphsGained.TYPE, GlyphsGained.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AstraAnswered.TYPE, AstraAnswered.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Action.TYPE, Action.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Action.TYPE, KnowledgePayloads::handle);
        PayloadTypeRegistry.serverboundPlay().register(Reading.TYPE, Reading.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Reading.TYPE, (payload, context) -> Knowledge.setReading(context.player(), payload.open()));
    }

    /** Reveals a research once the player carries its offerings, taking them along with its insights. */
    private static boolean reveal(ServerPlayer player, PlayerKnowledge data, Map<Identifier, Research> tree, Identifier id)
    {
        var research = tree.get(id);
        if (research == null || !Offering.carried(player.getInventory(), research.offerings()) || !data.reveal(id, Knowledge.rules(), tree))
            return false;
        Offering.take(player.getInventory(), research.offerings());
        return true;
    }

    private static void handle(Action action, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        // A mate reading someone else's repository can do nothing in it
        if (!(player.containerMenu instanceof KnowledgeRepositoryMenu menu) || menu.getVisiting() != null)
        {
            AstraAnswered.send(player, action);
            return;
        }

        var server = player.level().getServer();
        var data = Knowledge.of(server, player.getUUID());
        var tree = Knowledge.tree(server.registryAccess());

        boolean changed = switch (action.kind())
        {
            case BUY_INSIGHT -> data.pourInsight(Knowledge.rules(), data.cap(Knowledge.rules(), tree));
            case REVEAL -> action.research().filter(id -> reveal(player, data, tree, id)).isPresent();
            case TOGGLE -> action.research().filter(id -> mayToggle(data, tree, id) && (action.confirmed() || !losesMomentum(data, id)) && data.toggleActive(id)).isPresent();
            case FEED_ASTRA -> action.research().filter(constellation -> hasAstra(data, tree, constellation) && data.feedAstra(constellation, action.count()) > 0).isPresent();
            case WITHDRAW_ASTRA -> action.research().filter(constellation -> data.withdrawAstra(constellation, action.count()) > 0).isPresent();
        };

        if (changed)
            KnowledgeState.get(server).setDirty();
        Knowledge.sendSnapshot(player);
        AstraAnswered.send(player, action);
    }
}
