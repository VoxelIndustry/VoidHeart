package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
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
 * Its litanies and glyphs are known to whoever finished it, see the rune system's Litanies and {@link PlayerKnowledge#knowsGlyph(Glyph, java.util.Map)}.
 * Its guide says how the map leads to it, see {@link Guide}. A research raising what each Knowledge Column holds also says how many count, the deepest one
 * finished setting the limit, see {@link PlayerKnowledge#columnLimit}. Its pages are items it describes without making them, such as what is found below
 * or what another research's recipe makes from them, and which the repository then shows a page for under it as it does for what it unlocks. Its grants are
 * pages for what it lets a player use that no recipe makes, such as the reagents an organ takes, listed among what it unlocks. Its offerings are items taken
 * from the player's inventory along with its insights when it is revealed, see {@link Offering}. Its page is the face of the repository it is shown on, see
 * {@link ResearchPage}; a threshold belongs to no constellation, which its file says by naming none, see {@link Constellation#NONE}. Research on the
 * star's face is revealed for its breakthrough cost in breakthroughs of its constellation rather than for insights, see {@link Astra}. */
public record Research(int tier, Constellation constellation, Identifier icon, int insightCost, double knowledgeCost, double knowledgePerSecond,
                       List<Identifier> requires, double passiveBonus, double columnCapacity, double cogitantRate, int strain, List<Identifier> unlocks,
                       List<Identifier> recipes, List<Identifier> hiddenUntil, Optional<Identifier> blueprint, List<Identifier> litanies, List<Glyph> glyphs,
                       Guide guide, int columnLimit, List<Identifier> pages, List<Identifier> grants, List<Offering> offerings, ResearchPage page,
                       int breakthroughCost)
{
    /**
     * How the map leads a player to a research.
     *
     * @param beacon shown as a shadow before it can be reached, once every beacon before it on the golden path is done, so the player sees where the tree leads
     * @param golden its place on the golden path, the mod's main line, which a gilded seam marks on the map, counting from 1; 0 when off it
     * @param clues  items found below, any one of which must have been held before the research comes into reach, since what it makes needs them
     */
    public record Guide(boolean beacon, int golden, List<Identifier> clues)
    {
        public static final Guide NONE = new Guide(false, 0, List.of());

        public boolean isGolden()
        {
            return golden > 0;
        }
    }

    public Research(int tier, Constellation constellation, Identifier icon, int insightCost, double knowledgeCost, double knowledgePerSecond,
                    List<Identifier> requires, double passiveBonus, double columnCapacity, double cogitantRate, int strain, List<Identifier> unlocks,
                    List<Identifier> recipes, List<Identifier> hiddenUntil, Optional<Identifier> blueprint, List<Identifier> litanies, List<Glyph> glyphs,
                    Guide guide, int columnLimit, List<Identifier> pages)
    {
        this(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks, recipes, hiddenUntil,
                blueprint, litanies, glyphs, guide, columnLimit, pages, List.of(), List.of(), ResearchPage.EYE, 0);
    }

    public Research(int tier, Constellation constellation, Identifier icon, int insightCost, double knowledgeCost, double knowledgePerSecond,
                    List<Identifier> requires, double passiveBonus, double columnCapacity, double cogitantRate, int strain, List<Identifier> unlocks,
                    List<Identifier> recipes, List<Identifier> hiddenUntil, Optional<Identifier> blueprint, List<Identifier> litanies, List<Glyph> glyphs)
    {
        this(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks, recipes, hiddenUntil,
                blueprint, litanies, glyphs, Guide.NONE, 0, List.of(), List.of(), List.of(), ResearchPage.EYE, 0);
    }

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
            Constellation.CODEC.optionalFieldOf("constellation", Constellation.NONE).forGetter(Research::constellation),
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

    public static final Codec<Research> CODEC = RecordCodecBuilder.<Research>create(instance -> instance.group(
            FIELDS.forGetter(research -> research),
            Glyph.CODEC.listOf().optionalFieldOf("glyphs", List.of()).forGetter(Research::glyphs),
            Codec.BOOL.optionalFieldOf("beacon", false).forGetter(research -> research.guide().beacon()),
            Codec.intRange(0, 1000).optionalFieldOf("golden", 0).forGetter(research -> research.guide().golden()),
            Identifier.CODEC.listOf().optionalFieldOf("clues", List.of()).forGetter(research -> research.guide().clues()),
            Codec.intRange(0, 1024).optionalFieldOf("column_limit", 0).forGetter(Research::columnLimit),
            Identifier.CODEC.listOf().optionalFieldOf("pages", List.of())
                    .forGetter(research -> research.pages().stream().filter(page -> !research.grants().contains(page)).toList()),
            Identifier.CODEC.listOf().optionalFieldOf("grants", List.of()).forGetter(Research::grants),
            Offering.LIST_CODEC.optionalFieldOf("offerings", List.of()).forGetter(Research::offerings),
            ResearchPage.CODEC.optionalFieldOf("page", ResearchPage.EYE).forGetter(Research::page),
            Codec.intRange(0, 1000).optionalFieldOf("breakthrough_cost", 0).forGetter(Research::breakthroughCost)
    ).apply(instance, (research, glyphs, beacon, golden, clues, columnLimit, pages, grants, offerings, page, breakthroughs) -> research.teaching(glyphs)
            .guided(new Guide(beacon, golden, List.copyOf(clues))).limitingColumns(columnLimit)
            .describing(java.util.stream.Stream.concat(pages.stream(), grants.stream()).toList()).granting(grants).offering(offerings).onPage(page)
            .costingBreakthroughs(breakthroughs)))
            // Only a threshold may leave its constellation out: anything else that forgets it would lie on the map as a nameless island
            .validate(research -> research.constellation().isNamed() || research.page() == ResearchPage.THRESHOLD ? DataResult.success(research)
                    : DataResult.error(() -> "A research on the " + research.page().getSerializedName() + " face must name its constellation"))
            // Revealed only for breakthroughs, a research of the star's face asking none would be free
            .validate(research -> !research.revealedByBreakthroughs() || research.breakthroughCost() > 0 ? DataResult.success(research)
                    : DataResult.error(() -> "A research on the star's face must ask a breakthrough_cost"));

    /** The same research, teaching these glyphs. */
    public Research teaching(List<Glyph> glyphs)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, List.copyOf(glyphs), guide, columnLimit, pages, grants, offerings, page, breakthroughCost);
    }

    /** The same research, led to by this guide. */
    public Research guided(Guide guide)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, glyphs, guide, columnLimit, pages, grants, offerings, page, breakthroughCost);
    }

    /** The same research, letting that many Knowledge Columns count. */
    public Research limitingColumns(int columnLimit)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, glyphs, guide, columnLimit, pages, grants, offerings, page, breakthroughCost);
    }

    /** The same research, with a page for each of these items besides what it unlocks. */
    public Research describing(List<Identifier> pages)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, glyphs, guide, columnLimit, List.copyOf(pages), grants, offerings, page, breakthroughCost);
    }

    /** The same research, granting these items, each of which it also describes. */
    public Research granting(List<Identifier> grants)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, glyphs, guide, columnLimit, pages, List.copyOf(grants), offerings, page, breakthroughCost);
    }

    /** The same research, asking these offerings when revealed. */
    public Research offering(List<Offering> offerings)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, glyphs, guide, columnLimit, pages, grants, List.copyOf(offerings), page, breakthroughCost);
    }

    /** The same research, shown on this face of the repository. */
    public Research onPage(ResearchPage page)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, glyphs, guide, columnLimit, pages, grants, offerings, page, breakthroughCost);
    }

    /** The same research, revealed for this many breakthroughs of its constellation, as research on the star's face is. */
    public Research costingBreakthroughs(int breakthroughCost)
    {
        return new Research(tier, constellation, icon, insightCost, knowledgeCost, knowledgePerSecond, requires, passiveBonus, columnCapacity, cogitantRate, strain, unlocks,
                recipes, hiddenUntil, blueprint, litanies, glyphs, guide, columnLimit, pages, grants, offerings, page, breakthroughCost);
    }

    /** Whether revealing it spends its constellation's breakthroughs rather than insights: research on the star's face. */
    public boolean revealedByBreakthroughs()
    {
        return page == ResearchPage.STAR;
    }

    /** Whether the repository shows a page for this item under it: what it unlocks, and what it describes without making. */
    public boolean hasPageFor(Identifier item)
    {
        return unlocks.contains(item) || pages.contains(item);
    }

    /**
     * Whether it is in sight: from the roots of the tree or next to what is done, once whatever hides it is done too. A research in sight whose clue has not
     * been found yet shows only as a shadow, see {@link #isDiscoverable(Collection, Collection, Collection)}.
     */
    public boolean isInSight(Collection<Identifier> completed, Collection<Identifier> blueprints)
    {
        return (requires.isEmpty() || requires.stream().anyMatch(completed::contains)) && completed.containsAll(hiddenUntil)
               && blueprint.map(blueprints::contains).orElse(true);
    }

    /** Whether it can be revealed: in sight, and with one of its clues held at some point, when it has any. */
    public boolean isDiscoverable(Collection<Identifier> completed, Collection<Identifier> blueprints, Collection<Identifier> noticed)
    {
        return isInSight(completed, blueprints) && cluesFound(noticed);
    }

    /** Whether one of its clues has been held, or it needs none. */
    public boolean cluesFound(Collection<Identifier> noticed)
    {
        return guide.clues().isEmpty() || guide.clues().stream().anyMatch(noticed::contains);
    }

    /** As {@link #isDiscoverable(Collection, Collection, Collection)} for a player who knows no blueprint and has found nothing. */
    public boolean isDiscoverable(Collection<Identifier> completed)
    {
        return isDiscoverable(completed, List.of(), List.of());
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
