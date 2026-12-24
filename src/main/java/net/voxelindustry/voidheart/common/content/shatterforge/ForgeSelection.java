package net.voxelindustry.voidheart.common.content.shatterforge;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.beam.BeamComposition;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which recipe a Shatter Forge runs, from its beam alone. A build runs the most demanding recipe its beam and monolith pairs allow for the item on its
 * source pillar.
 */
public final class ForgeSelection
{
    private static final Comparator<ShatterForgeRecipe> MOST_DEMANDING_FIRST = Comparator.comparingInt(ShatterForgeRecipe::totalAspectRequirement)
            .thenComparingInt(ShatterForgeRecipe::getMonolithCount)
            .reversed()
            .thenComparing(recipe -> recipe.getId().toString());

    private ForgeSelection()
    {
    }

    /**
     * @param error  null when a recipe was chosen, else why none could run
     * @param unpaid when short of essence, the least demanding recipe the build could otherwise run, whose lack is the one to report
     * @param pairs  when too short, the fewest pairs a recipe its beam could run asks, the forge's own counted; else 0
     */
    public record Choice(@Nullable ShatterForgeRecipe recipe, @Nullable FormationError error, @Nullable ShatterForgeRecipe unpaid, int pairs)
    {
        static Choice of(ShatterForgeRecipe recipe)
        {
            return new Choice(recipe, null, null, 0);
        }

        static Choice none(@Nullable FormationError error)
        {
            return new Choice(null, error, null, 0);
        }

        static Choice tooShort(int pairs)
        {
            return new Choice(null, FormationError.TOO_SHORT, null, pairs);
        }
    }

    /**
     * What a recipe asks beyond what a beam carries attuned, in monolith pairs per aspect, which an Officiant's reserve can attune from the energy the track
     * leaves untuned.
     *
     * @return the share per aspect, empty when the beam already meets the recipe, or null when its untuned energy falls short of it
     */
    public static @Nullable Map<EssenceType, Integer> reserveShare(BeamComposition beam, ShatterForgeRecipe recipe)
    {
        var share = new LinkedHashMap<EssenceType, Integer>();
        var sum = 0;
        for (var entry : recipe.getAspects().entrySet())
        {
            var missing = entry.getValue() - beam.amount(entry.getKey());
            if (missing > 0)
            {
                share.put(entry.getKey(), missing);
                sum += missing;
            }
        }
        return sum <= beam.unattuned() ? share : null;
    }

    /**
     * @return the beam with the recipe's missing aspects attuned out of its untuned energy, or the beam itself when it can't be
     */
    public static BeamComposition attuneFromReserve(BeamComposition beam, @Nullable ShatterForgeRecipe recipe)
    {
        var share = recipe == null ? null : reserveShare(beam, recipe);
        if (share == null || share.isEmpty())
            return beam;
        var attuned = new java.util.HashMap<>(beam.attuned());
        share.forEach((aspect, amount) -> attuned.merge(aspect, amount, Integer::sum));
        return new BeamComposition(attuned, beam.unattuned() - share.values().stream().mapToInt(Integer::intValue).sum());
    }

    /**
     * @return the essence a craft takes for the part of its requirement the reserve attunes, as a collector would be drained for it
     */
    public static int reserveDraw(ShatterForgeRecipe recipe, int missing)
    {
        var total = recipe.totalAspectRequirement();
        if (recipe.getDraw() == 0 || total == 0)
            return 0;
        return (int) Math.ceil(recipe.getDraw() * missing / (double) total);
    }

    public static boolean fits(ShatterForgeRecipe recipe, BeamComposition beam, int totalPairs)
    {
        return beam.satisfies(recipe.getAspects()) && totalPairs + 1 >= recipe.getMonolithCount();
    }

    /**
     * Why a build can't run a recipe, an Officiant's reserve attuning its untuned energy as {@link #attuneFromReserve} does.
     *
     * @param sources         source pillars the build holds
     * @param manyIngredients whether the forge takes recipes of several ingredients
     * @return everything it lacks, empty when it can run the recipe. Essence that the pairs it lacks would bring untuned is not told apart from them
     */
    public static List<ForgeLack> lacks(ShatterForgeRecipe recipe, BeamComposition beam, int totalPairs, int sources, boolean manyIngredients)
    {
        var lacks = new ArrayList<ForgeLack>();
        if (!manyIngredients && recipe.ingredientCount() != 1)
            lacks.add(ForgeLack.of(ForgeLack.Kind.ONE_INGREDIENT));
        else if (recipe.ingredientCount() > sources)
            lacks.add(ForgeLack.tooFew(ForgeLack.Kind.PILLARS, recipe.ingredientCount(), sources));

        var pairsLacking = Math.max(0, recipe.getMonolithCount() - (totalPairs + 1));
        if (pairsLacking > 0)
            lacks.add(ForgeLack.tooFew(ForgeLack.Kind.PAIRS, recipe.getMonolithCount(), totalPairs + 1));

        if (reserveShare(beam.plusUnattuned(pairsLacking), recipe) == null)
            lacks.add(ForgeLack.aspects(recipe.getAspects().entrySet().stream().filter(entry -> entry.getValue() > beam.amount(entry.getKey()))
                    .map(Map.Entry::getKey).sorted(Comparator.comparing(aspect -> aspect.identifier().toString())).toList()));
        return lacks;
    }

    /**
     * Given every recipe, this is what the build can be asked to make.
     *
     * @return the recipes the build can run, most demanding first
     */
    public static List<ShatterForgeRecipe> runnable(Collection<ShatterForgeRecipe> recipes, BeamComposition beam, int totalPairs)
    {
        return recipes.stream()
                .filter(recipe -> fits(recipe, beam, totalPairs))
                .sorted(MOST_DEMANDING_FIRST)
                .toList();
    }

    /**
     * Unpinned, a build short of essence for its most demanding recipe falls back to the next one it can pay for. Pinned to a recipe, it only
     * ever runs that one, and waits for what it lacks.
     *
     * @param matching recipes taking the item on the source pillar
     */
    public static Choice choose(Collection<ShatterForgeRecipe> matching, BeamComposition beam, int totalPairs, @Nullable Identifier pinned,
                                Predicate<ShatterForgeRecipe> hasEssence)
    {
        var candidates = pinned == null ? matching : matching.stream().filter(recipe -> recipe.getId().equals(pinned)).toList();
        if (candidates.isEmpty())
            return Choice.none(null);

        var passing = runnable(candidates, beam, totalPairs);
        if (passing.isEmpty())
        {
            var fewest = candidates.stream()
                    .filter(recipe -> beam.satisfies(recipe.getAspects()))
                    .mapToInt(ShatterForgeRecipe::getMonolithCount)
                    .min();
            return fewest.isPresent() ? Choice.tooShort(fewest.getAsInt()) : Choice.none(FormationError.MISSING_ASPECTS);
        }

        for (var recipe : passing)
        {
            if (hasEssence.test(recipe))
                return Choice.of(recipe);
        }
        return new Choice(null, FormationError.NOT_ENOUGH_ESSENCE, passing.getLast(), 0);
    }
}
