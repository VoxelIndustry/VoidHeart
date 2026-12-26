package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.RecipeSheet;
import net.voxelindustry.voidheart.common.content.research.Research;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Where reading an item leads in the research: its page, under the research that makes or describes it, or else the research whose recipe makes it, shown
 * on the map. An item whose research is hidden leads nowhere, exactly like one the research never mentions, so reading it gives nothing away.
 */
public sealed interface ReadingDestination
{
    /** The item's own page. */
    record Page(Identifier item) implements ReadingDestination
    {
    }

    /** A research shown on the map, for an item one of its recipes makes but no page describes. */
    record OnMap(Identifier research) implements ReadingDestination
    {
    }

    /** Nothing to read. */
    record None() implements ReadingDestination
    {
    }

    None NONE = new None();

    /**
     * @param hidden whether a research is out of the reader's sight
     */
    static ReadingDestination of(Identifier item, Map<Identifier, Research> tree, Collection<RecipeSheet> sheets, Predicate<Identifier> hidden)
    {
        var owner = owner(item, tree, hidden);
        if (owner.isPresent())
            return hidden.test(owner.get()) ? NONE : new Page(item);

        return sheets.stream()
                .filter(sheet -> sheet.output().filter(output -> output.item().equals(item)).isPresent())
                .flatMap(sheet -> sheet.research().stream())
                .filter(tree::containsKey)
                .filter(research -> !hidden.test(research))
                .sorted()
                .findFirst()
                .<ReadingDestination>map(OnMap::new)
                .orElse(NONE);
    }

    /** The research an item's page is shown under: the first, by id, that unlocks or describes it. */
    static Optional<Identifier> owner(Identifier item, Map<Identifier, Research> tree)
    {
        return tree.entrySet().stream()
                .filter(entry -> entry.getValue().hasPageFor(item))
                .map(Map.Entry::getKey)
                .sorted()
                .findFirst();
    }

    /** As above, but a research in the reader's sight comes before any hidden one, so that a page listed under several shows as soon as one of them does. */
    static Optional<Identifier> owner(Identifier item, Map<Identifier, Research> tree, Predicate<Identifier> hidden)
    {
        return firstInSight(tree, research -> research.hasPageFor(item), hidden);
    }

    /** The first research, by id, of those that match and are in sight, or failing any the first hidden one. */
    static Optional<Identifier> firstInSight(Map<Identifier, Research> tree, Predicate<Research> matching, Predicate<Identifier> hidden)
    {
        var matched = tree.entrySet().stream().filter(entry -> matching.test(entry.getValue())).map(Map.Entry::getKey).sorted().toList();
        return matched.stream().filter(hidden.negate()).findFirst().or(() -> matched.stream().findFirst());
    }

    default boolean leadsAnywhere()
    {
        return !(this instanceof None);
    }
}
