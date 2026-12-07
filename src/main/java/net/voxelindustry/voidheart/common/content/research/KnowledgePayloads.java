package net.voxelindustry.voidheart.common.content.research;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Glyph;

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
    public record ColumnInfo(int count, double capacity, int radius, int boundless, double boundlessCapacity, int boundlessLimit)
    {
        public static final ColumnInfo NONE = new ColumnInfo(0, 0, 0, 0, 0, 0);

        public static final StreamCodec<RegistryFriendlyByteBuf, ColumnInfo> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ColumnInfo::count,
                ByteBufCodecs.DOUBLE, ColumnInfo::capacity,
                ByteBufCodecs.VAR_INT, ColumnInfo::radius,
                ByteBufCodecs.VAR_INT, ColumnInfo::boundless,
                ByteBufCodecs.DOUBLE, ColumnInfo::boundlessCapacity,
                ByteBufCodecs.VAR_INT, ColumnInfo::boundlessLimit,
                ColumnInfo::new);

        public double total()
        {
            return count * capacity + boundless * boundlessCapacity;
        }
    }

    /** What attunement, Meat Proxies, Cogitants and the Void Loom come to around a repository. */
    public record UpgradeInfo(int attunement, int tolerance, int proxies, int proxyStrain, int cogitants, int cogitantLimit, double cogitantRate, boolean loom,
                              int proxyLimit, double proxyInsightsPerHour)
    {
        public static final UpgradeInfo NONE = new UpgradeInfo(0, 0, 0, 0, 0, 0, 0, false, 0, 0);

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
     */
    public record InsightInfo(double nextCost, double growth, double resonancePerResearch, double resonanceFloor, List<Identifier> mateKnown)
    {
        public static final InsightInfo NONE = new InsightInfo(0, 1, 0, 1, List.of());

        public static final StreamCodec<RegistryFriendlyByteBuf, InsightInfo> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, InsightInfo::nextCost,
                ByteBufCodecs.DOUBLE, InsightInfo::growth,
                ByteBufCodecs.DOUBLE, InsightInfo::resonancePerResearch,
                ByteBufCodecs.DOUBLE, InsightInfo::resonanceFloor,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), InsightInfo::mateKnown,
                InsightInfo::new);
    }

    public record Snapshot(double knowledge, double cap, double rate, int insights, InsightInfo insight, Optional<Identifier> active,
                           Map<Identifier, Double> progress, List<Identifier> revealed, List<Identifier> completed, Map<Identifier, Integer> fed, ColumnInfo columns,
                           UpgradeInfo upgrades, List<Identifier> blueprints, List<Identifier> discovered) implements CustomPacketPayload
    {
        public static final Snapshot EMPTY = new Snapshot(0, 0, 0, 0, InsightInfo.NONE, Optional.empty(), Map.of(), List.of(), List.of(), Map.of(), ColumnInfo.NONE, UpgradeInfo.NONE,
                List.of(), List.of());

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
                ByteBufCodecs.<RegistryFriendlyByteBuf, Identifier, Integer, Map<Identifier, Integer>>map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT), Snapshot::fed,
                ColumnInfo.STREAM_CODEC, Snapshot::columns,
                UpgradeInfo.STREAM_CODEC, Snapshot::upgrades,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::blueprints,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::discovered,
                Snapshot::new);

        public double nextInsightCost()
        {
            return insight.nextCost();
        }

        public double insightCostGrowth()
        {
            return insight.growth();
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
     * The glyphs a player learned from carvings, which the research screen weighs against what a litany's arrangement asks. Sent with each snapshot.
     */
    public record LearnedGlyphs(List<Glyph> glyphs) implements CustomPacketPayload
    {
        public static final Type<LearnedGlyphs> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "learned_glyphs"));

        public static final StreamCodec<RegistryFriendlyByteBuf, LearnedGlyphs> STREAM_CODEC = ByteBufCodecs.idMapper(index -> Glyph.values()[index], Glyph::ordinal)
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
     * @param more whether something is left to start, so the repository standing idle is worth telling
     */
    public record Finished(Identifier research, boolean more) implements CustomPacketPayload
    {
        public static final Type<Finished> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "knowledge_finished"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Finished> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Finished::research,
                ByteBufCodecs.BOOL, Finished::more,
                Finished::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * Sent when a player presses something on the repository screen.
     */
    public record Action(Kind kind, Optional<Identifier> research) implements CustomPacketPayload
    {
        public static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "knowledge_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(index -> Kind.values()[index], Kind::ordinal), Action::kind,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), Action::research,
                Action::new);

        public enum Kind
        {
            BUY_INSIGHT,
            REVEAL,
            TOGGLE
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** Pausing is always allowed, starting only with the strain borne. */
    private static boolean mayToggle(PlayerKnowledge data, Map<Identifier, Research> tree, Identifier id)
    {
        var research = tree.get(id);
        return research != null && (data.getActive().filter(id::equals).isPresent() || data.canBear(research, Knowledge.rules()));
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Snapshot.TYPE, Snapshot.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Recipes.TYPE, Recipes.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(LearnedGlyphs.TYPE, LearnedGlyphs.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Visit.TYPE, Visit.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Finished.TYPE, Finished.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Action.TYPE, Action.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Action.TYPE, KnowledgePayloads::handle);
    }

    private static void handle(Action action, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        // A mate reading someone else's repository can do nothing in it
        if (!(player.containerMenu instanceof KnowledgeRepositoryMenu menu) || menu.getVisiting() != null)
            return;

        var server = player.level().getServer();
        var data = Knowledge.of(server, player.getUUID());
        var tree = Knowledge.tree(server.registryAccess());

        boolean changed = switch (action.kind())
        {
            case BUY_INSIGHT -> data.buyInsight(Knowledge.rules());
            case REVEAL -> action.research().filter(id -> data.reveal(id, Knowledge.rules(), tree)).isPresent();
            case TOGGLE -> action.research().filter(id -> mayToggle(data, tree, id) && data.toggleActive(id)).isPresent();
        };

        if (changed)
            KnowledgeState.get(server).setDirty();
        Knowledge.sendSnapshot(player);
    }
}
