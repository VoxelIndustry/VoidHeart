package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Glyph;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Everything a player learned. Time is only applied when {@link #settle} is called, which lets knowledge keep flowing with the repository unloaded and its owner away.
 */
public class PlayerKnowledge
{
    public static final int STARTING_INSIGHTS = 1;

    /** Whose owner takes a cut from the growth of insight prices for good, beside the Void Loom's. */
    public static final Identifier BOUNDLESS_ARCHIVE = Identifier.fromNamespaceAndPath("voidheart", "boundless_archive");

    private static final double FINISHED = 1E-6;

    // A record codec holds 16 fields at most, so the blueprints and discoveries are added beside them, still flat in the saved data
    private static final MapCodec<PlayerKnowledge> FIELDS = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("knowledge", 0D).forGetter(PlayerKnowledge::getKnowledge),
            Codec.LONG.optionalFieldOf("last_settled", -1L).forGetter(data -> data.lastSettled),
            Codec.INT.optionalFieldOf("insights", 0).forGetter(PlayerKnowledge::getInsights),
            Codec.INT.optionalFieldOf("insights_bought", 0).forGetter(PlayerKnowledge::getInsightsBought),
            Codec.unboundedMap(Identifier.CODEC, Codec.INT).optionalFieldOf("fed", Map.of()).forGetter(data -> data.fed),
            Identifier.CODEC.listOf().optionalFieldOf("revealed", List.of()).forGetter(data -> List.copyOf(data.revealed)),
            Identifier.CODEC.listOf().optionalFieldOf("completed", List.of()).forGetter(data -> List.copyOf(data.completed)),
            Codec.unboundedMap(Identifier.CODEC, Codec.DOUBLE).optionalFieldOf("progress", Map.of()).forGetter(data -> data.progress),
            Identifier.CODEC.optionalFieldOf("active").forGetter(PlayerKnowledge::getActive),
            GlobalPos.CODEC.optionalFieldOf("repository").forGetter(PlayerKnowledge::getRepository),
            Codec.INT.optionalFieldOf("columns", 0).forGetter(PlayerKnowledge::getColumns),
            Codec.intRange(0, Strain.MAX_ATTUNEMENT).optionalFieldOf("attunement", 0).forGetter(PlayerKnowledge::getAttunement),
            Codec.INT.optionalFieldOf("cogitants", 0).forGetter(PlayerKnowledge::getCogitants),
            Codec.BOOL.optionalFieldOf("loom", false).forGetter(PlayerKnowledge::hasLoom),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.DOUBLE).optionalFieldOf("proxies", Map.of()).forGetter(PlayerKnowledge::getProxies),
            Codec.DOUBLE.optionalFieldOf("insight_trickle", 0D).forGetter(data -> data.insightTrickle)
    ).apply(instance, PlayerKnowledge::new));

    public static final Codec<PlayerKnowledge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FIELDS.forGetter(data -> data),
            Identifier.CODEC.listOf().optionalFieldOf("blueprints", List.of()).forGetter(data -> List.copyOf(data.blueprints)),
            Identifier.CODEC.listOf().optionalFieldOf("discovered", List.of()).forGetter(data -> List.copyOf(data.discovered)),
            Codec.INT.optionalFieldOf("boundless_columns", 0).forGetter(PlayerKnowledge::getBoundlessColumns),
            Codec.STRING.listOf().optionalFieldOf("glyphs", List.of()).forGetter(data -> data.glyphs.stream().map(Glyph::getSerializedName).toList()),
            Identifier.CODEC.listOf().optionalFieldOf("litanies", List.of()).forGetter(data -> List.copyOf(data.litanies)),
            Identifier.CODEC.listOf().optionalFieldOf("migrations", List.of()).forGetter(data -> List.copyOf(data.migrations))
    ).apply(instance, (data, blueprints, discovered, boundless, glyphs, litanies, migrations) ->
    {
        data.blueprints.addAll(blueprints);
        data.discovered.addAll(discovered);
        data.boundlessColumns = boundless;
        // A glyph renamed or removed since is dropped rather than failing the whole save
        for (var glyph : Glyph.values())
            if (glyphs.contains(glyph.getSerializedName()))
                data.glyphs.add(glyph);
        data.litanies.addAll(litanies);
        data.migrations.addAll(migrations);
        return data;
    }));

    public enum Feed
    {
        ACCEPTED,
        EXHAUSTED,
        FULL
    }

    @Getter
    private       double                   knowledge;
    private       long                     lastSettled;
    @Getter
    private       int                      insights;
    @Getter
    private       int                      insightsBought;
    @Getter
    private final Map<Identifier, Integer> fed;
    @Getter
    private final Set<Identifier>          revealed;
    @Getter
    private final Set<Identifier>          completed;
    @Getter
    private final Map<Identifier, Double>  progress;
    @Getter
    private       Optional<Identifier>     active;
    @Getter
    private       Optional<GlobalPos>      repository;
    /** Knowledge Columns around the bound repository when it was last looked at, since it may be unloaded when knowledge flows. */
    @Getter
    private       int                      columns;
    /** Boundless columns around the bound repository when it was last looked at, counted apart from the plain ones. */
    private       int                      boundlessColumns;
    /** Raised by the void heart, then by each graft eaten. */
    @Getter
    private       int                      attunement;
    /** Cogitants around the bound repository when it was last looked at, like the columns. */
    @Getter
    private       int                      cogitants;
    private       boolean                  loom;
    /** Seconds each Meat Proxy around the bound repository can still bear strain, worn here as research runs and told back to the blocks. */
    @Getter
    private       Map<UUID, Double>        proxies;
    /** The part of an insight the proxies have made so far. */
    private       double                   insightTrickle;
    /** Learned from what the void's bosses leave behind, each one bringing its research into sight. */
    @Getter
    private final Set<Identifier>          blueprints = new HashSet<>();
    /**
     * What the player's covenant mates have finished, which costs them less. Never saved: it is the mates' own knowledge, read again on every lookup, so
     * leaving a covenant takes the discount away and research already under way keeps its progress.
     */
    private       Set<Identifier>          mateKnown  = Set.of();
    private final Set<Identifier>          discovered = new HashSet<>();
    /** Glyphs the player can lay on a slate, learned through research or from carved surfaces. */
    private final Set<Glyph>               glyphs     = EnumSet.noneOf(Glyph.class);
    @Getter
    private final Set<Identifier>          litanies   = new HashSet<>();
    /** One-time changes to saved research already made to this player's, see {@link ResearchMigration#grantMoved}. */
    private final Set<Identifier>          migrations = new HashSet<>();

    /** Knowledge begun now, which no earlier tree ever held, so no migration is owed it. */
    public PlayerKnowledge()
    {
        this(0, -1, STARTING_INSIGHTS, 0, Map.of(), List.of(), List.of(), Map.of(), Optional.empty(), Optional.empty(), 0, 0, 0, false, Map.of(), 0);
        migrations.addAll(ResearchMigration.MOVED.keySet());
    }

    private PlayerKnowledge(double knowledge, long lastSettled, int insights, int insightsBought, Map<Identifier, Integer> fed, List<Identifier> revealed,
                            List<Identifier> completed, Map<Identifier, Double> progress, Optional<Identifier> active, Optional<GlobalPos> repository, int columns,
                            int attunement, int cogitants, boolean loom, Map<UUID, Double> proxies, double insightTrickle)
    {
        this.knowledge = knowledge;
        this.lastSettled = lastSettled;
        this.insights = insights;
        this.insightsBought = insightsBought;
        this.fed = new HashMap<>(fed);
        this.revealed = new HashSet<>(revealed);
        this.completed = new HashSet<>(completed);
        this.progress = new HashMap<>(progress);
        this.active = active;
        this.repository = repository;
        this.columns = columns;
        this.attunement = attunement;
        this.cogitants = cogitants;
        this.loom = loom;
        this.proxies = new HashMap<>(proxies);
        this.insightTrickle = insightTrickle;
    }

    /**
     * No repository bound means nothing flows in, though a running research still drains what is left in the pool.
     */
    public double rate(KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        if (repository.isEmpty())
            return 0;
        return rules.baseRate() + completedOf(tree).stream().mapToDouble(Research::passiveBonus).sum() + countedCogitants(rules) * cogitantRate(tree);
    }

    public int countedCogitants(KnowledgeRules rules)
    {
        return Math.min(cogitants, rules.cogitants());
    }

    /** What each Cogitant adds, from the deepest cogitation researched. */
    public double cogitantRate(Map<Identifier, Research> tree)
    {
        return completedOf(tree).stream().mapToDouble(Research::cogitantRate).max().orElse(0);
    }

    public boolean hasLoom()
    {
        return loom;
    }

    public double insightCost(KnowledgeRules rules)
    {
        return rules.insightCost(insightsBought, insightCuts());
    }

    /** The cuts taken from the growth of insight prices: the Void Loom's while one stands by, and the Boundless Archive's for good. */
    public int insightCuts()
    {
        return (loom ? 1 : 0) + (completed.contains(BOUNDLESS_ARCHIVE) ? 1 : 0);
    }

    public int tolerance()
    {
        return Strain.tolerance(attunement);
    }

    /** What the player bears now, with the proxies that still have something left. */
    public int bearableStrain(KnowledgeRules rules)
    {
        return tolerance() + Strain.alive(proxies) * rules.proxyStrain();
    }

    public boolean canBear(Research research, KnowledgeRules rules)
    {
        return research.strain() <= bearableStrain(rules);
    }

    /** Whether the running research is held back for want of someone to bear its strain. */
    public boolean isStrained(KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        return active.filter(id -> !completed.contains(id)).map(tree::get).filter(research -> !canBear(research, rules)).isPresent();
    }

    public double cap(KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        return rules.baseCap() + columns * columnCapacity(tree) + countedBoundless(rules) * boundlessCapacity(tree);
    }

    public int countedBoundless(KnowledgeRules rules)
    {
        return Math.min(boundlessColumns, rules.boundlessColumns());
    }

    /** What a boundless column holds: as much as a plain one for every insight the finished research cost. It grows by the same amount per insight while each
     * insight costs more than the last, so what can be held never outruns what insights cost. */
    public double boundlessCapacity(Map<Identifier, Research> tree)
    {
        return columnCapacity(tree) * insightsSpent(tree);
    }

    /** What the finished research cost in insights, by their base prices. */
    public int insightsSpent(Map<Identifier, Research> tree)
    {
        return completedOf(tree).stream().mapToInt(Research::insightCost).sum();
    }

    /** What each Knowledge Column holds, from the deepest archive researched. */
    public double columnCapacity(Map<Identifier, Research> tree)
    {
        return completedOf(tree).stream().mapToDouble(Research::columnCapacity).max().orElse(0);
    }

    private List<Research> completedOf(Map<Identifier, Research> tree)
    {
        return completed.stream().map(tree::get).filter(Objects::nonNull).toList();
    }

    /**
     * Applies the time passed since the last call.
     *
     * @return the research finished along the way, if any
     */
    public Optional<Identifier> settle(long gameTime, KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        double seconds = lastSettled < 0 ? 0 : (gameTime - lastSettled) / 20D;
        lastSettled = gameTime;
        if (seconds <= 0)
            return Optional.empty();
        trickleInsights(rules, seconds);

        var research = active.filter(id -> !completed.contains(id)).map(tree::get);
        if (research.isEmpty())
        {
            active = Optional.empty();
            knowledge = KnowledgeMath.accrue(knowledge, cap(rules, tree), rate(rules, tree), seconds);
            return Optional.empty();
        }

        var id = active.orElseThrow();
        double cost = knowledgeCostOf(id, research.get());
        if (cost - progress.getOrDefault(id, 0D) <= FINISHED)
        {
            progress.put(id, cost);
            grant(id);
            knowledge = KnowledgeMath.accrue(knowledge, cap(rules, tree), rate(rules, tree), seconds);
            return Optional.of(id);
        }
        // Strain beyond what the player bears lets the research run only as long as proxies carry it, knowledge still gathers for the rest
        int needed = Strain.proxiesNeeded(research.get().strain(), tolerance(), rules.proxyStrain());
        double covered = Strain.cover(proxies, needed, seconds).seconds();
        double rate = rate(rules, tree);
        var flow = KnowledgeMath.research(knowledge, cap(rules, tree), rate, cost - progress.getOrDefault(id, 0D), research.get().speed(rate), covered);

        knowledge = flow.knowledge();
        progress.put(id, cost - flow.remaining());
        proxies = new HashMap<>(Strain.cover(proxies, needed, flow.seconds()).proxies());

        boolean finished = flow.remaining() <= FINISHED;
        if (finished)
            grant(id);
        knowledge = KnowledgeMath.accrue(knowledge, cap(rules, tree), rate(rules, tree), seconds - flow.seconds());
        return finished ? Optional.of(id) : Optional.empty();
    }

    /** Proxies think too, and their thoughts come out as insights. Counted from those still alive when settling, which is often enough. */
    private void trickleInsights(KnowledgeRules rules, double seconds)
    {
        int thinking = Math.min(Strain.alive(proxies), rules.proxies());
        if (thinking <= 0)
            return;

        insightTrickle += thinking * rules.proxyInsightsPerHour() * seconds / 3600;
        int whole = (int) insightTrickle;
        insights += whole;
        insightTrickle -= whole;
    }

    /** From 0 to 1, how far the proxies are into making the next insight. */
    public double getInsightTrickle()
    {
        return insightTrickle;
    }

    public boolean buyInsight(KnowledgeRules rules)
    {
        double cost = insightCost(rules);
        if (knowledge < cost)
            return false;

        knowledge -= cost;
        insights++;
        insightsBought++;
        return true;
    }

    /**
     * A research can only be revealed from the roots of the tree or next to what the player already has, and not while something still hides it.
     */
    public boolean isDiscoverable(Research research)
    {
        return research.isDiscoverable(completed, blueprints);
    }

    public boolean knowsBlueprint(Identifier blueprint)
    {
        return blueprints.contains(blueprint);
    }

    /** @return whether it was not known yet */
    public boolean learnBlueprint(Identifier blueprint)
    {
        return blueprints.add(blueprint);
    }

    /** @return whether it was not made yet, which is when it pays */
    public boolean discover(Identifier discovery)
    {
        return discovered.add(discovery);
    }

    /** @return whether it was not made yet, which is when it runs */
    public boolean migrate(Identifier migration)
    {
        return migrations.add(migration);
    }

    public boolean hasMigrated(Identifier migration)
    {
        return migrations.contains(migration);
    }

    public Set<Identifier> getDiscovered()
    {
        return Collections.unmodifiableSet(discovered);
    }

    public void forgetDiscoveries()
    {
        discovered.clear();
    }

    public boolean knowsGlyph(Glyph glyph)
    {
        return glyphs.contains(glyph);
    }

    public Set<Glyph> getGlyphs()
    {
        return Collections.unmodifiableSet(glyphs);
    }

    /** Whether it was learned, or a finished research teaches it. */
    public boolean knowsGlyph(Glyph glyph, Map<Identifier, Research> tree)
    {
        return glyphs.contains(glyph) || completedOf(tree).stream().anyMatch(research -> research.glyphs().contains(glyph));
    }

    /** Every glyph the player can lay: those learned, and those their finished research teaches. */
    public Set<Glyph> knownGlyphs(Map<Identifier, Research> tree)
    {
        var known = EnumSet.noneOf(Glyph.class);
        known.addAll(glyphs);
        completedOf(tree).forEach(research -> known.addAll(research.glyphs()));
        return known;
    }

    /** @return whether it was not known yet */
    public boolean learnGlyph(Glyph glyph)
    {
        return glyphs.add(glyph);
    }

    /** @return whether it was known */
    public boolean forgetGlyph(Glyph glyph)
    {
        return glyphs.remove(glyph);
    }

    public boolean knowsLitany(Identifier litany)
    {
        return litanies.contains(litany);
    }

    /** Whether it was taught, or a finished research teaches it. */
    public boolean knowsLitany(Identifier litany, Map<Identifier, Research> tree)
    {
        if (litanies.contains(litany))
            return true;
        for (var done : completed)
        {
            var research = tree.get(done);
            if (research != null && research.litanies().contains(litany))
                return true;
        }
        return false;
    }

    /** @return whether it was not known yet */
    public boolean learnLitany(Identifier litany)
    {
        return litanies.add(litany);
    }

    /** @return whether it was known */
    public boolean forgetLitany(Identifier litany)
    {
        return litanies.remove(litany);
    }

    /** @return whether it was known */
    public boolean forgetBlueprint(Identifier blueprint)
    {
        return blueprints.remove(blueprint);
    }

    /** What revealing it costs now, lowered by what is already finished in its constellation and by a mate knowing it. */
    public int insightPriceOf(Research research, KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        var id = tree.entrySet().stream().filter(entry -> entry.getValue() == research).map(Map.Entry::getKey).findFirst();
        return KnowledgeMath.mateInsightPrice(rules.insightPrice(research, completed, tree), id.filter(mateKnown::contains).isPresent());
    }

    /** What finishing it takes, lowered when a mate already knows it. */
    public double knowledgeCostOf(Identifier id, Research research)
    {
        return KnowledgeMath.mateKnowledgeCost(research.knowledgeCost(), mateKnown.contains(id));
    }

    public Set<Identifier> getMateKnown()
    {
        return mateKnown;
    }

    public void setMateKnown(Set<Identifier> mateKnown)
    {
        this.mateKnown = Set.copyOf(mateKnown);
    }

    public boolean reveal(Identifier id, KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        var research = tree.get(id);
        if (research == null || revealed.contains(id) || !isDiscoverable(research))
            return false;
        int price = insightPriceOf(research, rules, tree);
        if (insights < price)
            return false;

        insights -= price;
        revealed.add(id);
        return true;
    }

    /**
     * Starts a revealed research, replacing the running one, or pauses it when it is the running one. Progress is kept either way.
     */
    public boolean toggleActive(Identifier id)
    {
        if (!revealed.contains(id) || completed.contains(id))
            return false;

        active = active.filter(id::equals).isPresent() ? Optional.empty() : Optional.of(id);
        return true;
    }

    public double yieldOf(Identifier item, double value)
    {
        return value * KnowledgeMath.feedMultiplier(fed.getOrDefault(item, 0));
    }

    public Feed feed(Identifier item, double value, double cap)
    {
        double gain = yieldOf(item, value);
        if (gain <= 0)
            return Feed.EXHAUSTED;
        if (knowledge >= cap)
            return Feed.FULL;

        knowledge = Math.min(cap, knowledge + gain);
        fed.merge(item, 1, Integer::sum);
        return Feed.ACCEPTED;
    }

    public void bind(Optional<GlobalPos> repository)
    {
        // What stands around another repository is not this, it reports its own shortly
        if (!this.repository.equals(repository))
        {
            columns = 0;
            boundlessColumns = 0;
            cogitants = 0;
            loom = false;
            proxies = new HashMap<>();
        }
        this.repository = repository;
    }

    public int getBoundlessColumns()
    {
        return boundlessColumns;
    }

    public void setBoundlessColumns(int boundless)
    {
        boundlessColumns = Math.max(0, boundless);
    }

    public void setColumns(int columns)
    {
        this.columns = Math.max(0, columns);
    }

    public void setUpgrades(int cogitants, boolean loom)
    {
        this.cogitants = Math.max(0, cogitants);
        this.loom = loom;
    }

    /**
     * Takes the proxies found around the repository, keeping the wear applied here since they were last seen.
     *
     * @return what each of them has left, to be told back to the blocks
     */
    public Map<UUID, Double> reportProxies(Map<UUID, Double> found)
    {
        var merged = new HashMap<UUID, Double>();
        found.forEach((id, left) -> merged.put(id, Math.max(0, Math.min(left, proxies.getOrDefault(id, left)))));
        proxies = merged;
        return Map.copyOf(merged);
    }

    /** @return whether that raised it */
    public boolean attune(int level)
    {
        if (level <= attunement || level > Strain.MAX_ATTUNEMENT)
            return false;
        attunement = level;
        return true;
    }

    public void addKnowledge(double amount)
    {
        knowledge = Math.max(0, knowledge + amount);
    }

    public void addInsights(int amount)
    {
        insights = Math.max(0, insights + amount);
    }

    public boolean hasCompletedResearch()
    {
        return !completed.isEmpty();
    }

    public void grant(Identifier id)
    {
        revealed.add(id);
        completed.add(id);
        progress.remove(id);
        active = active.filter(running -> !running.equals(id));
    }
}
