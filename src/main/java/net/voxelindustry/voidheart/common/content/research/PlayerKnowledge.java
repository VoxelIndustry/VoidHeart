package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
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
    /** Whose owner gathers more for every research finished. */
    public static final Identifier STEADY_MIND       = Identifier.fromNamespaceAndPath("voidheart", "steady_mind");
    /** Whose owner gathers more for every discovery made. */
    public static final Identifier OUTSIDE_THOUGHT   = Identifier.fromNamespaceAndPath("voidheart", "outside_thought");

    /** What contraptions called {@link Blueprints#WIDE_COFFERS} before its research asked for it by the id entering the Underway teaches. */
    private static final Identifier OLD_WIDE_COFFERS = Identifier.fromNamespaceAndPath("voidheart", "wide_coffers");

    private static final double FINISHED = 1E-6;

    // A record codec holds 16 fields at most, so the blueprints and discoveries are added beside them, still flat in the saved data
    private static final MapCodec<PlayerKnowledge> FIELDS = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("knowledge", 0D).forGetter(PlayerKnowledge::getKnowledge),
            Codec.LONG.optionalFieldOf("last_settled", -1L).forGetter(data -> data.lastSettled),
            Codec.INT.optionalFieldOf("insights", 0).forGetter(PlayerKnowledge::getInsights),
            Codec.INT.optionalFieldOf("insights_bought", 0).forGetter(PlayerKnowledge::getInsightsBought),
            // Counts were whole before feeding recovered; a whole number reads as a double just as well
            Codec.unboundedMap(Identifier.CODEC, Codec.DOUBLE).optionalFieldOf("fed", Map.of()).forGetter(data -> data.fed),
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
            Identifier.CODEC.listOf().optionalFieldOf("migrations", List.of()).forGetter(data -> List.copyOf(data.migrations)),
            Codec.DOUBLE.optionalFieldOf("insight_progress", 0D).forGetter(PlayerKnowledge::getInsightProgress),
            Identifier.CODEC.listOf().optionalFieldOf("noticed", List.of()).forGetter(data -> List.copyOf(data.noticed)),
            Codec.unboundedMap(Identifier.CODEC, Codec.LONG).optionalFieldOf("fed_at", Map.of()).forGetter(data -> data.fedAt),
            Codec.LONG.optionalFieldOf("momentum_since", -1L).forGetter(data -> data.momentumSince),
            Codec.LONG.optionalFieldOf("idle_since", -1L).forGetter(data -> data.idleSince),
            Codec.LONG.optionalFieldOf("held_momentum", 0L).forGetter(data -> data.heldMomentum),
            Codec.STRING.listOf().optionalFieldOf("carvings", List.of()).forGetter(data -> List.copyOf(data.carvings)),
            Codec.unboundedMap(Identifier.CODEC, Astra.CODEC).optionalFieldOf("astras", Map.of()).forGetter(data -> data.astras)
    ).apply(instance, (data, blueprints, discovered, boundless, glyphs, litanies, migrations, insightProgress, noticed, fedAt, momentumSince, idleSince, heldMomentum,
                       carvings, astras) ->
    {
        data.astras.putAll(astras);
        data.carvings.addAll(carvings);
        data.momentumSince = momentumSince;
        data.idleSince = idleSince;
        data.heldMomentum = heldMomentum;
        data.fedAt.putAll(fedAt);
        data.noticed.addAll(noticed);
        data.insightProgress = Math.max(0, insightProgress);
        // The wider hoard's blueprint was offered under another id once
        blueprints.forEach(blueprint -> data.blueprints.add(blueprint.equals(OLD_WIDE_COFFERS) ? Blueprints.WIDE_COFFERS : blueprint));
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
    /** How many of each item were fed, falling back as the repository recovers from it, so what it gives returns in time. */
    private final Map<Identifier, Double>  fed;
    /** When each item was last fed, in game ticks, which tells what was fed lately for the Cogitants' variety. */
    private final Map<Identifier, Long>    fedAt      = new HashMap<>();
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
    /** Knowledge already poured into the next insight, by the player or by what the repository could not hold. */
    private       double                   insightProgress;
    /** Learned from what the void's bosses leave behind, each one bringing its research into sight. */
    @Getter
    private final Set<Identifier>          blueprints = new HashSet<>();
    /**
     * What the player's covenant mates have finished, which costs them less. Never saved: it is the mates' own knowledge, read again on every lookup, so
     * leaving a covenant takes the discount away and research already under way keeps its progress.
     */
    private       Set<Identifier>          mateKnown  = Set.of();
    private final Set<Identifier>          discovered = new HashSet<>();
    /** When the running research's momentum began to build, in game ticks, or -1 while none runs. */
    private       long                     momentumSince = -1;
    /** When the slot fell empty with momentum still in it, or -1. */
    private       long                     idleSince     = -1;
    /** Ticks of momentum the slot held when it fell empty, fading as long again. */
    private       long                     heldMomentum;
    /** The mod's items the player has held at some point, which bring research waiting on them into reach and mark ingredients as found. */
    private final Set<Identifier>          noticed    = new HashSet<>();
    /** Glyphs the player can lay on a slate, learned through research or from carved surfaces. */
    private final Set<Glyph>               glyphs     = new java.util.TreeSet<Glyph>();
    @Getter
    private final Set<Identifier>          litanies   = new HashSet<>();
    /** The carvings this player has read whole, by kind, each opening the way to its place. */
    private final Set<String>              carvings   = new HashSet<>();
    /** The astras of the star's face this player has fed, by constellation id, each working its insights into breakthroughs of that constellation alone. */
    private final Map<Identifier, Astra>   astras     = new HashMap<>();
    /** One-time changes to saved research already made to this player's, see {@link ResearchMigration#grantMoved}. */
    private final Set<Identifier>          migrations = new HashSet<>();

    /** Knowledge begun now, which no earlier tree ever held, so no migration is owed it. */
    public PlayerKnowledge()
    {
        this(0, -1, STARTING_INSIGHTS, 0, Map.of(), List.of(), List.of(), Map.of(), Optional.empty(), Optional.empty(), 0, 0, 0, false, Map.of(), 0);
        migrations.addAll(ResearchMigration.MOVED.keySet());
    }

    private PlayerKnowledge(double knowledge, long lastSettled, int insights, int insightsBought, Map<Identifier, Double> fed, List<Identifier> revealed,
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
        double gathered = rules.baseRate() + completedOf(tree).stream().mapToDouble(Research::passiveBonus).sum()
                          + countedCogitants(rules) * cogitantRate(tree) * varietyFactor(rules);
        return gathered * steadyFactor(rules, tree) * outsideFactor(rules);
    }

    /** What the different things fed lately make each Cogitant think, as a multiple of its rate. */
    public double varietyFactor(KnowledgeRules rules)
    {
        return 1 + Math.min(rules.pace().cogitantVarietyMax(), rules.pace().cogitantVarietyStep() * variety(rules));
    }

    /** What Steady Mind multiplies all gathering by, growing with every research finished. */
    public double steadyFactor(KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        if (!completed.contains(STEADY_MIND))
            return 1;
        return 1 + rules.pace().steadyPerResearch() * completedOf(tree).size();
    }

    /** What Thought from Outside multiplies all gathering by, growing with every discovery made out in the void, a glebe's genes aside. */
    public double outsideFactor(KnowledgeRules rules)
    {
        if (!completed.contains(OUTSIDE_THOUGHT))
            return 1;
        return 1 + rules.pace().outsidePerDiscovery() * discovered.stream().filter(id -> !Discovery.isGene(id)).count();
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
        return rules.baseCap() + countedColumns(rules, tree) * columnCapacity(tree) + countedBoundless(rules) * boundlessCapacity(tree);
    }

    /** The plain columns that count, no more than the limit. */
    public int countedColumns(KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        return Math.min(columns, columnLimit(rules, tree));
    }

    /**
     * How many plain columns count: what the deepest archive finished allows, each raising it as it raises what a column holds. The config replaces it when
     * set, and no finished research naming a limit lets all of them count.
     */
    public int columnLimit(KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        if (rules.columns() > 0)
            return rules.columns();
        int limit = completedOf(tree).stream().mapToInt(Research::columnLimit).max().orElse(0);
        return limit > 0 ? limit : Integer.MAX_VALUE;
    }

    public int countedBoundless(KnowledgeRules rules)
    {
        return Math.min(boundlessColumns, rules.boundlessColumns());
    }

    /** How many insights spent on finished research make a boundless column hold one plain column more. */
    public static final int INSIGHTS_PER_BOUNDLESS_COLUMN = 10;

    /** What a boundless column holds: as much as a plain one for every ten insights the finished research cost. It grows by the same amount per insight while
     * each insight costs more than the last, so what can be held never outruns what insights cost. */
    public double boundlessCapacity(Map<Identifier, Research> tree)
    {
        return columnCapacity(tree) * insightsSpent(tree) / INSIGHTS_PER_BOUNDLESS_COLUMN;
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
        if (lastSettled < 0 || gameTime <= lastSettled)
        {
            lastSettled = gameTime;
            return Optional.empty();
        }
        // The astras work apart from the rest, at their own heat, so they are played forward over the whole time at once
        double astraSeconds = (gameTime - lastSettled) / 20D;
        astras.replaceAll((constellation, astra) -> astra.advance(astraSeconds));
        // What is gathered and how fast research runs change when something fed falls out of the variety window or momentum takes a step, so the time is
        // settled in pieces between those moments, each at its own pace, and any split of it comes out the same
        Optional<Identifier> finished = Optional.empty();
        while (lastSettled < gameTime)
        {
            long end = Math.min(gameTime, nextChange(rules));
            // A change already passed can never be settled up to again: the rest of the time goes in one piece rather than looping on it
            var done = settleSpan(end > lastSettled ? end : gameTime, rules, tree);
            if (done.isPresent())
                finished = done;
        }
        return finished;
    }

    /** The next moment after the last settle when the pace changes: something fed leaving the variety window, or momentum taking a step. */
    private long nextChange(KnowledgeRules rules)
    {
        long next = Long.MAX_VALUE;
        long window = (long) (rules.pace().varietyWindowMinutes() * 60 * 20);
        for (long at : fedAt.values())
            if (at + window > lastSettled)
                next = Math.min(next, at + window);
        long step = momentumStepTicks(rules);
        if (momentumSince >= 0 && active.isPresent() && step > 0 && momentumSteps(rules) < rules.pace().momentumSteps())
            next = Math.min(next, momentumSince + (momentumSteps(rules) + 1L) * step);
        return next;
    }

    private Optional<Identifier> settleSpan(long end, KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        long start = lastSettled;
        double seconds = (end - start) / 20D;
        try
        {
            return settleFor(seconds, start, rules, tree);
        }
        finally
        {
            lastSettled = end;
        }
    }

    private Optional<Identifier> settleFor(double seconds, long start, KnowledgeRules rules, Map<Identifier, Research> tree)
    {
        trickleInsights(rules, seconds);
        recoverFed(rules, seconds);

        var research = active.filter(id -> !completed.contains(id)).map(tree::get);
        if (research.isEmpty())
        {
            active = Optional.empty();
            momentumSince = -1;
            gather(rules, tree, seconds);
            return Optional.empty();
        }

        var id = active.orElseThrow();
        double cost = knowledgeCostOf(id, research.get());
        if (cost - progress.getOrDefault(id, 0D) <= FINISHED)
        {
            progress.put(id, cost);
            finishedAt(start, rules);
            grant(id);
            gather(rules, tree, seconds);
            return Optional.of(id);
        }
        // Strain beyond what the player bears lets the research run only as long as proxies carry it, knowledge still gathers for the rest
        int needed = Strain.proxiesNeeded(research.get().strain(), tolerance(), rules.proxyStrain());
        double covered = Strain.cover(proxies, needed, seconds).seconds();
        double rate = rate(rules, tree);
        // Momentum speeds all progress alike without drawing more from the pool, so the research runs as if it had that much less left
        double boost = momentumFactor(rules);
        var flow = KnowledgeMath.research(knowledge, cap(rules, tree), rate, (cost - progress.getOrDefault(id, 0D)) / boost, research.get().speed(rate), covered);

        knowledge = flow.knowledge();
        progress.put(id, cost - flow.remaining() * boost);
        proxies = new HashMap<>(Strain.cover(proxies, needed, flow.seconds()).proxies());

        boolean finished = flow.remaining() <= FINISHED;
        if (finished)
        {
            finishedAt(start + Math.round(flow.seconds() * 20), rules);
            grant(id);
        }
        // Held back for want of someone to bear its strain past what was covered, the research did not run, so its momentum did not build meanwhile.
        // Applied after the covered stretch, which ran at the momentum it had
        else if (momentumSince >= 0 && covered < seconds)
            momentumSince += Math.round((seconds - covered) * 20);
        gather(rules, tree, seconds - flow.seconds());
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

    /** Knowledge flows in up to the cap, and what the repository cannot hold distils into the next insight instead of being lost. */
    private void gather(KnowledgeRules rules, Map<Identifier, Research> tree, double seconds)
    {
        double cap = cap(rules, tree);
        double rate = rate(rules, tree);
        distil(KnowledgeMath.overflow(knowledge, cap, rate, seconds), rules);
        knowledge = KnowledgeMath.accrue(knowledge, cap, rate, seconds);
    }

    /** Pours knowledge into the next insight, making each one whose price it reaches and carrying what is left into the one after. */
    public void distil(double amount, KnowledgeRules rules)
    {
        // Nothing new poured still credits an insight already paid, as when a Void Loom lowers its price
        if (amount > 0)
            insightProgress += amount;
        double cost = insightCost(rules);
        // Paying exactly what is left must make the insight, whatever rounding the subtraction left behind
        while (insightProgress >= cost - FINISHED && cost > 0)
        {
            insightProgress = Math.max(0, insightProgress - cost);
            insights++;
            insightsBought++;
            cost = insightCost(rules);
        }
    }

    public double getInsightProgress()
    {
        return insightProgress;
    }

    /** What the next insight still asks once what was poured into it is counted. */
    public double insightRemaining(KnowledgeRules rules)
    {
        return Math.max(0, insightCost(rules) - insightProgress);
    }

    /**
     * Pours what the next insight still asks from what is held. When that is more than the repository could ever hold, all that is held is poured, so a
     * price beyond the cap is paid in parts.
     *
     * @return whether anything was poured
     */
    public boolean pourInsight(KnowledgeRules rules, double cap)
    {
        double remaining = insightRemaining(rules);
        if (knowledge >= remaining)
        {
            knowledge -= remaining;
            distil(remaining, rules);
            return true;
        }
        if (remaining > cap && knowledge > 0)
        {
            double poured = knowledge;
            knowledge = 0;
            distil(poured, rules);
            return true;
        }
        return false;
    }

    /** Pays what the next insight still asks, and only when that much is held. */
    public boolean buyInsight(KnowledgeRules rules)
    {
        double remaining = insightRemaining(rules);
        if (knowledge < remaining)
            return false;

        knowledge -= remaining;
        distil(remaining, rules);
        return true;
    }

    /**
     * A research can only be revealed from the roots of the tree or next to what the player already has, and not while something still hides it.
     */
    public boolean isDiscoverable(Research research)
    {
        return research.isDiscoverable(completed, blueprints, noticed);
    }

    /** @return whether it was not held before */
    public boolean notice(Identifier item)
    {
        return noticed.add(item);
    }

    public Set<Identifier> getNoticed()
    {
        return Collections.unmodifiableSet(noticed);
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

    public boolean hasDiscovered(Identifier discovery)
    {
        return discovered.contains(discovery);
    }

    public boolean hasRead(String carving)
    {
        return carvings.contains(carving);
    }

    /** @return whether it was not read yet */
    public boolean read(String carving)
    {
        return carvings.add(carving);
    }

    public boolean forgetCarving(String carving)
    {
        return carvings.remove(carving);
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
        var known = new java.util.TreeSet<Glyph>();
        known.addAll(glyphs);
        completedOf(tree).forEach(research -> known.addAll(research.glyphs()));
        return known;
    }

    /** The glyphs a research teaches that the player knows from nothing else: not learned, and taught by no other research they finished. */
    public List<Glyph> glyphsOnlyFrom(Identifier id, Map<Identifier, Research> tree)
    {
        var research = tree.get(id);
        if (research == null)
            return List.of();
        return research.glyphs().stream()
                .distinct()
                .filter(glyph -> !glyphs.contains(glyph))
                .filter(glyph -> completed.stream().filter(other -> !other.equals(id)).map(tree::get).filter(Objects::nonNull)
                        .noneMatch(other -> other.glyphs().contains(glyph)))
                .toList();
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

    /** Breakthroughs of its constellation revealing a research of the star's face costs, lowered as insights are when a mate already knows it. */
    public int breakthroughPriceOf(Identifier id, Research research)
    {
        return KnowledgeMath.mateInsightPrice(research.breakthroughCost(), mateKnown.contains(id));
    }

    /** The astra of a constellation, cold until first fed. */
    public Astra astraOf(Identifier constellation)
    {
        return astras.getOrDefault(constellation, Astra.COLD);
    }

    public Map<Identifier, Astra> getAstras()
    {
        return Collections.unmodifiableMap(astras);
    }

    /**
     * Feeds a constellation's astra up to this many insights, as many as are held.
     *
     * @return how many were fed
     */
    public int feedAstra(Identifier constellation, int insights)
    {
        int fed = Math.min(insights, this.insights);
        if (fed <= 0)
            return 0;
        this.insights -= fed;
        astras.put(constellation, astraOf(constellation).fed(fed));
        return fed;
    }

    /**
     * Takes back up to this many insights waiting whole on a constellation's astra.
     *
     * @return how many came back
     */
    public int withdrawAstra(Identifier constellation, int insights)
    {
        var astra = astraOf(constellation);
        int back = Math.min(Math.max(0, insights), astra.waiting());
        if (back <= 0)
            return 0;
        astras.put(constellation, astra.withdrawn(back));
        this.insights += back;
        return back;
    }

    /** Plays a constellation's astra forward, for review. */
    public void workAstra(Identifier constellation, double seconds)
    {
        astras.put(constellation, astraOf(constellation).advance(seconds));
    }

    /** Sets how many breakthroughs a constellation's astra holds, for review. */
    public void holdBreakthroughs(Identifier constellation, int held)
    {
        var astra = astraOf(constellation);
        astras.put(constellation, new Astra(astra.fed(), astra.poured(), astra.made(), Math.max(0, held), astra.heat()));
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
        if (research.revealedByBreakthroughs())
        {
            var constellation = research.constellation().id();
            int breakthroughs = breakthroughPriceOf(id, research);
            var astra = astraOf(constellation);
            if (astra.held() < breakthroughs)
                return false;
            astras.put(constellation, astra.spend(breakthroughs));
            revealed.add(id);
            return true;
        }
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

        if (breaksOff(id))
            loseMomentum();
        boolean pausing = active.filter(id::equals).isPresent();
        active = pausing ? Optional.empty() : Optional.of(id);
        if (!pausing)
            startMomentum();
        return true;
    }

    /** Whether pressing this research now would break off one still running: pausing it, or starting another in its place. */
    public boolean breaksOff(Identifier id)
    {
        return active.filter(running -> !completed.contains(running)).isPresent();
    }

    /** How many steps of momentum stand now: built while research runs, fading as long again while the slot is empty. */
    public int momentumSteps(KnowledgeRules rules)
    {
        long step = momentumStepTicks(rules);
        if (step <= 0)
            return 0;
        return (int) Math.min(rules.pace().momentumSteps(), momentumTicks(Math.max(0, lastSettled)) / step);
    }

    /** What momentum multiplies research progress by now. */
    public double momentumFactor(KnowledgeRules rules)
    {
        return 1 + rules.pace().momentumPerStep() * momentumSteps(rules);
    }

    private long momentumTicks(long now)
    {
        if (momentumSince >= 0 && active.isPresent())
            return Math.max(0, now - momentumSince);
        if (idleSince >= 0)
            return Math.max(0, heldMomentum - (now - idleSince));
        return 0;
    }

    private static long momentumStepTicks(KnowledgeRules rules)
    {
        return Math.round(rules.pace().momentumStepMinutes() * 60 * 20);
    }

    /** A research started now takes up what momentum the empty slot still holds. */
    private void startMomentum()
    {
        long now = Math.max(0, lastSettled);
        momentumSince = now - momentumTicks(now);
        idleSince = -1;
        heldMomentum = 0;
    }

    private void loseMomentum()
    {
        momentumSince = -1;
        idleSince = -1;
        heldMomentum = 0;
    }

    /** A research finishing leaves its momentum in the slot, no more than the most it counts for, to fade while nothing runs. */
    private void finishedAt(long tick, KnowledgeRules rules)
    {
        heldMomentum = Math.min(momentumTicks(tick), rules.pace().momentumSteps() * momentumStepTicks(rules));
        idleSince = tick;
        momentumSince = -1;
    }

    public double yieldOf(Identifier item, double value)
    {
        return value * KnowledgeMath.feedMultiplier(KnowledgeMath.feedSteps(fed.getOrDefault(item, 0D)));
    }

    /** Each item fed recovers one step of what it gives every so often, falling back steadily so that any split of the time recovers the same. */
    private void recoverFed(KnowledgeRules rules, double seconds)
    {
        double recovered = seconds / (rules.pace().feedRecoveryMinutes() * 60);
        fed.replaceAll((item, count) -> Math.max(0, count - recovered));
    }

    /** How many different items were fed within the variety window, as of the last settle. */
    public int variety(KnowledgeRules rules)
    {
        long window = (long) (rules.pace().varietyWindowMinutes() * 60 * 20);
        return (int) fedAt.values().stream().filter(at -> lastSettled - at < window).count();
    }

    public Map<Identifier, Long> getFedAt()
    {
        return Collections.unmodifiableMap(fedAt);
    }

    public Feed feed(Identifier item, double value, double cap)
    {
        double gain = yieldOf(item, value);
        if (gain <= 0)
            return Feed.EXHAUSTED;
        if (knowledge >= cap)
            return Feed.FULL;

        knowledge = Math.min(cap, knowledge + gain);
        fed.merge(item, 1D, Double::sum);
        fedAt.put(item, Math.max(0, lastSettled));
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

    /** Sets it to any level, lower too, as only an operator may. */
    public void setAttunement(int level)
    {
        attunement = Math.clamp(level, 0, Strain.MAX_ATTUNEMENT);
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
        // Granted while it ran, by a command or a migration rather than by finishing, it leaves no momentum running behind it
        if (active.filter(id::equals).isPresent())
            momentumSince = -1;
        active = active.filter(running -> !running.equals(id));
    }
}
