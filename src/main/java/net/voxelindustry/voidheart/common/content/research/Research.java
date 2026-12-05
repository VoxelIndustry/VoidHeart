package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Glyph;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** A node of the tree, from data/voidheart/voidheart/research, on the island of its constellation. Where it shows on the map is worked out from its requirements, see the client's ResearchMapPlan. Its recipes are the crafting and altar recipes refused until it is done, and unlocks is what they make, since a client is never told the recipes.
 * Strain is what running it weighs on the player, see {@link Strain}. Hidden until keeps it out of sight until all of those researches are done, without
 * hanging it from them on the map. A blueprint keeps it out of sight until the player has learned that blueprint, see {@link Blueprints}.
 * Its litanies and glyphs are known to whoever finished it, see the rune system's Litanies and {@link PlayerKnowledge#knowsGlyph(Glyph, java.util.Map)}. */
public record Research(int tier, Constellation constellation, Identifier icon, int insightCost, double knowledgeCost, double knowledgePerSecond,
                       List<Identifier> requires, double passiveBonus, double columnCapacity, double cogitantRate, int strain, List<Identifier> unlocks,
                       List<Identifier> recipes, List<Identifier> hiddenUntil, Optional<Identifier> blueprint, List<Identifier> litanies, List<Glyph> glyphs)
{
    public Research(int tier, Constellation constellation, Identifier icon, int insightCost, double knowledgeCost, double knowledgePerSecond,
                    List<Identifier> requires, double passiveBonus, double columnCapacity, double cogitantRate, int strain, List<Identifier> unlocks,
                    List<Identifier> recipes, List<Identifier> hiddenUntil, Optional<Identifier> blueprint, List<Identifier> litanies)
    {
        this(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks, recipes, hiddenUntil,
                blueprint, litanies, List.of());
    }

    public Research(int tier, Constellation constellation, Identifier icon, int insightCost, double knowledgeCost, double knowledgePerSecond,
                    List<Identifier> requires, double passiveBonus, double columnCapacity, double cogitantRate, int strain, List<Identifier> unlocks,
                    List<Identifier> recipes, List<Identifier> hiddenUntil, Optional<Identifier> blueprint)
    {
        this(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks, recipes, hiddenUntil,
                blueprint, List.of());
    }

    public Research(int tier, Constellation constellation, Identifier icon, int insightCost, double knowledgeCost, double knowledgePerSecond,
                    List<Identifier> requires, double passiveBonus, double columnCapacity, double cogitantRate, int strain, List<Identifier> unlocks,
                    List<Identifier> recipes, List<Identifier> hiddenUntil)
    {
        this(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks, recipes, hiddenUntil,
                Optional.empty());
    }

    public Research(int tier, Constellation constellation, Identifier icon, int insightCost, double knowledgeCost, double knowledgePerSecond,
                    List<Identifier> requires, double passiveBonus, double columnCapacity, double cogitantRate, int strain, List<Identifier> unlocks,
                    List<Identifier> recipes)
    {
        this(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks, recipes, List.of());
    }

    // A record codec holds 16 fields at most, so the glyphs are added beside the rest, still flat in the file
    private static final MapCodec<Research> FIELDS = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(1, 16).fieldOf("tier").forGetter(Research::tier),
            Constellation.CODEC.fieldOf("constellation").forGetter(Research::constellation),
            Identifier.CODEC.fieldOf("icon").forGetter(Research::icon),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("insight_cost").forGetter(Research::insightCost),
            Codec.doubleRange(0.001, Double.MAX_VALUE).fieldOf("knowledge_cost").forGetter(Research::knowledgeCost),
            Codec.doubleRange(0.001, Double.MAX_VALUE).fieldOf("knowledge_per_second").forGetter(Research::knowledgePerSecond),
            Identifier.CODEC.listOf().optionalFieldOf("requires", List.of()).forGetter(Research::requires),
            Codec.DOUBLE.optionalFieldOf("passive_bonus", 0D).forGetter(Research::passiveBonus),
            Codec.DOUBLE.optionalFieldOf("column_capacity", 0D).forGetter(Research::columnCapacity),
            Codec.DOUBLE.optionalFieldOf("cogitant_rate", 0D).forGetter(Research::cogitantRate),
            Codec.intRange(0, 1000).optionalFieldOf("strain", 0).forGetter(Research::strain),
            Identifier.CODEC.listOf().optionalFieldOf("unlocks", List.of()).forGetter(Research::unlocks),
            Identifier.CODEC.listOf().optionalFieldOf("recipes", List.of()).forGetter(Research::recipes),
            Identifier.CODEC.listOf().optionalFieldOf("hidden_until", List.of()).forGetter(Research::hiddenUntil),
            Identifier.CODEC.optionalFieldOf("blueprint").forGetter(Research::blueprint),
            Identifier.CODEC.listOf().optionalFieldOf("litanies", List.of()).forGetter(Research::litanies)
    ).apply(instance, Research::new));

    public static final Codec<Research> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FIELDS.forGetter(research -> research),
            Glyph.CODEC.listOf().optionalFieldOf("glyphs", List.of()).forGetter(Research::glyphs)
    ).apply(instance, Research::teaching));

    /** The same research, teaching these glyphs. */
    public Research teaching(List<Glyph> glyphs)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, List.copyOf(glyphs));
    }

    /** Whether it can be seen and revealed: from the roots of the tree or next to what is done, once whatever hides it is done too. */
    public boolean isDiscoverable(Collection<Identifier> completed, Collection<Identifier> blueprints)
    {
        return (requires.isEmpty() || requires.stream().anyMatch(completed::contains)) && completed.containsAll(hiddenUntil)
               && blueprint.map(blueprints::contains).orElse(true);
    }

    /** As {@link #isDiscoverable(Collection, Collection)} for a player who knows no blueprint. */
    public boolean isDiscoverable(Collection<Identifier> completed)
    {
        return isDiscoverable(completed, List.of());
    }

    /** How fast it progresses while stored knowledge lasts: its own burn from the store, and everything gathered meanwhile on top. */
    public double speed(double gathering)
    {
        return knowledgePerSecond + gathering;
    }

    public static String nameKey(Identifier id)
    {
        return "research." + id.getNamespace() + "." + id.getPath();
    }

    public static String descriptionKey(Identifier id)
    {
        return nameKey(id) + ".desc";
    }
}
