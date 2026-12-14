package net.voxelindustry.voidheart.common.content.shatterforge;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Which pillar holds which of a recipe's ingredients. A forge takes its ingredients from the pillars ending its tracks, one to a pillar and in no
 * order, and every item held must be one of them, so nothing is shattered that the recipe doesn't ask for.
 */
public final class ForgeIngredients
{
    private ForgeIngredients()
    {
    }

    /**
     * @param held    what the pillars hold, empty ones left out
     * @param wanted  the recipe's ingredients
     * @param matches whether an ingredient takes a held item
     * @return for each held item, the index of the ingredient it is, or null when the items held are not exactly the recipe's ingredients
     */
    public static <H, I> int @Nullable [] assign(List<H> held, List<I> wanted, BiPredicate<I, H> matches)
    {
        if (held.size() != wanted.size() || held.isEmpty())
            return null;
        var assignment = new int[held.size()];
        Arrays.fill(assignment, -1);
        return place(0, held, wanted, matches, assignment, new boolean[wanted.size()]) ? assignment : null;
    }

    private static <H, I> boolean place(int index, List<H> held, List<I> wanted, BiPredicate<I, H> matches, int[] assignment, boolean[] taken)
    {
        if (index == held.size())
            return true;
        for (var i = 0; i < wanted.size(); i++)
        {
            if (taken[i] || !matches.test(wanted.get(i), held.get(index)))
                continue;
            taken[i] = true;
            assignment[index] = i;
            if (place(index + 1, held, wanted, matches, assignment, taken))
                return true;
            taken[i] = false;
        }
        assignment[index] = -1;
        return false;
    }
}
