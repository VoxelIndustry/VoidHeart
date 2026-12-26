package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.voxelindustry.voidheart.common.content.rune.Glyph;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.LOGGER;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What an addon has an existing research give besides its own, from data/&lt;namespace&gt;/voidheart/research_addition, synced to clients and laid over the
 * tree by {@link Knowledge#tree}. It only ever adds: what the research costs, asks and already gives stays as its own file says. As what a research gives is
 * read from the tree, whoever finished it before the addon came has the additions too.
 *
 * @param research the research added to
 */
public record ResearchAddition(Identifier research, List<Identifier> unlocks, List<Identifier> recipes, List<Identifier> pages, List<Identifier> grants,
                               List<Identifier> litanies, List<Glyph> glyphs, double passiveBonus, double columnCapacity, double cogitantRate)
{
    public static final ResourceKey<Registry<ResearchAddition>> REGISTRY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "research_addition"));

    private static final Codec<List<Identifier>> IDS   = Identifier.CODEC.listOf();
    private static final Codec<Double>           BONUS = Codec.doubleRange(0, Double.MAX_VALUE);

    public static final Codec<ResearchAddition> CODEC = RecordCodecBuilder.<ResearchAddition>create(instance -> instance.group(
            Identifier.CODEC.fieldOf("research").forGetter(ResearchAddition::research),
            IDS.optionalFieldOf("unlocks", List.of()).forGetter(ResearchAddition::unlocks),
            IDS.optionalFieldOf("recipes", List.of()).forGetter(ResearchAddition::recipes),
            IDS.optionalFieldOf("pages", List.of()).forGetter(ResearchAddition::pages),
            IDS.optionalFieldOf("grants", List.of()).forGetter(ResearchAddition::grants),
            IDS.optionalFieldOf("litanies", List.of()).forGetter(ResearchAddition::litanies),
            Glyph.CODEC.listOf().optionalFieldOf("glyphs", List.of()).forGetter(ResearchAddition::glyphs),
            BONUS.optionalFieldOf("passive_bonus", 0D).forGetter(ResearchAddition::passiveBonus),
            BONUS.optionalFieldOf("column_capacity", 0D).forGetter(ResearchAddition::columnCapacity),
            BONUS.optionalFieldOf("cogitant_rate", 0D).forGetter(ResearchAddition::cogitantRate)
    ).apply(instance, ResearchAddition::new))
            // A misspelt field is skipped without a word, so a file left with nothing to give is most likely one
            .validate(addition -> addition.isEmpty() ? DataResult.error(() -> "An addition to " + addition.research() + " must give something")
                    : DataResult.success(addition));

    public static void register()
    {
        DynamicRegistries.registerSynced(REGISTRY, CODEC);
        ServerLifecycleEvents.SERVER_STARTED.register(server ->
        {
            var tree = Knowledge.tree(server.registryAccess());
            all(server.registryAccess()).forEach((id, addition) ->
            {
                if (!tree.containsKey(addition.research()))
                    LOGGER.warning("Research addition " + id + " adds to " + addition.research() + ", which no data brings");
                else if (!tree.get(addition.research()).recipes().containsAll(addition.recipes()))
                    LOGGER.warning("Research addition " + id + " names recipes another research already names, which stay with it");
            });
        });
    }

    /** Every addition in the order of their ids, so that both sides lay them over the tree alike. */
    public static Map<Identifier, ResearchAddition> all(HolderLookup.Provider registries)
    {
        var additions = new TreeMap<Identifier, ResearchAddition>();
        registries.lookup(REGISTRY).ifPresent(lookup -> lookup.listElements().forEach(entry -> additions.put(entry.key().identifier(), entry.value())));
        return additions;
    }

    /**
     * Lays these additions over the tree. One to a research the tree lacks does nothing, and a recipe a research of the tree already names stays with that one,
     * since a recipe waits on a single research and naming it again could move its lock. Of two additions naming one, the first keeps it.
     */
    public static void addTo(Map<Identifier, Research> tree, Collection<ResearchAddition> additions)
    {
        var named = new HashSet<Identifier>();
        if (additions.stream().anyMatch(addition -> !addition.recipes().isEmpty()))
            tree.values().forEach(research -> named.addAll(research.recipes()));
        additions.forEach(addition -> tree.computeIfPresent(addition.research(), (id, research) ->
        {
            var added = addition.over(research, named);
            // The next addition to name one of these leaves it here
            named.addAll(addition.recipes());
            return added;
        }));
    }

    /** The research, giving this too, but for the recipes named already. What it already gives is never listed twice. */
    private Research over(Research base, Set<Identifier> named)
    {
        // What it grants is shown among what it unlocks, so an item is only ever one of the two
        var unlocked = joined(base.unlocks(), unlocks.stream().filter(item -> !base.grants().contains(item)).toList());
        var granted = joined(base.grants(), grants.stream().filter(item -> !unlocked.contains(item)).toList());
        // A research describes what it grants as well, see Research#CODEC
        var described = joined(base.pages(), Stream.concat(pages.stream().filter(item -> !unlocked.contains(item)), granted.stream()).toList());
        return new Research(base.tier(), base.constellation(), base.icon(), base.insightCost(), base.knowledgeCost(), base.knowledgePerSecond(), base.requires(),
                base.passiveBonus() + passiveBonus, base.columnCapacity() + columnCapacity, base.cogitantRate() + cogitantRate, base.strain(), unlocked,
                joined(base.recipes(), recipes.stream().filter(recipe -> !named.contains(recipe)).toList()), base.hiddenUntil(), base.blueprint(), joined(base.litanies(), litanies), joined(base.glyphs(), glyphs), base.guide(),
                base.columnLimit(), described, granted, base.offerings(), base.page(), base.breakthroughCost());
    }

    private boolean isEmpty()
    {
        return Stream.of(unlocks, recipes, pages, grants, litanies, glyphs).allMatch(List::isEmpty) && passiveBonus == 0 && columnCapacity == 0 && cogitantRate == 0;
    }

    private static <T> List<T> joined(List<T> own, List<T> added)
    {
        if (added.isEmpty())
            return own;
        var all = new LinkedHashSet<>(own);
        all.addAll(added);
        return List.copyOf(all);
    }
}
