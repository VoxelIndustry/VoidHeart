package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The mod's main line through the tree, from the root down to the way into the Underway, and the places it leads on to once its research is done. Worked
 * out from the tree alone, so a research joins the path by being marked golden.
 */
public final class GoldenPath
{
    public static final Identifier ARMILLARY = Identifier.fromNamespaceAndPath("voidheart", "armillary");

    /** Where the path goes on past its research, each named by the discovery that marks having been there. */
    public enum Place
    {
        /** Any dungeon reached through the armillary. */
        DUNGEON(ARMILLARY, List.of("dungeon_size_small", "dungeon_size_medium", "dungeon_size_large")),
        UNDERWAY(Identifier.fromNamespaceAndPath("voidheart", "underway_key"), List.of("underway")),
        ATELIER(Identifier.fromNamespaceAndPath("voidheart", "underway_key"), List.of("kernacian_atelier"));

        private final Identifier       after;
        private final List<Identifier> reached;

        Place(Identifier after, List<String> reached)
        {
            this.after = after;
            this.reached = reached.stream().map(path -> Identifier.fromNamespaceAndPath("voidheart", path)).toList();
        }

        /** The research that opens the way there. */
        public Identifier after()
        {
            return after;
        }

        public boolean reached(Collection<Identifier> discovered)
        {
            return reached.stream().anyMatch(discovered::contains);
        }

        public String key()
        {
            return "voidheart.research.way_down." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private GoldenPath()
    {
    }

    /** The golden researches in the order the path takes them, which the data numbers, since the path may fork. */
    public static List<Identifier> steps(Map<Identifier, Research> tree)
    {
        return tree.entrySet().stream()
                .filter(entry -> entry.getValue().guide().isGolden())
                .sorted(Comparator.<Map.Entry<Identifier, Research>>comparingInt(entry -> entry.getValue().guide().golden()).thenComparing(entry -> entry.getKey().toString()))
                .map(Map.Entry::getKey)
                .toList();
    }

    private static List<Identifier> before(Research research)
    {
        var before = new ArrayList<>(research.requires());
        before.addAll(research.hiddenUntil());
        return before;
    }

    /** Whether a link of the map is part of the golden seam: both its ends golden, or a golden research growing from the eye. */
    public static boolean onPath(Identifier parent, Identifier child, Map<Identifier, Research> tree)
    {
        var to = tree.get(child);
        if (to == null || !to.guide().isGolden())
            return false;
        if (parent == null)
            return true;
        var from = tree.get(parent);
        return from != null && from.guide().isGolden();
    }

    /** The first golden research not done yet, empty once the whole path is done. */
    public static Optional<Identifier> nextStep(Map<Identifier, Research> tree, Collection<Identifier> completed)
    {
        return steps(tree).stream().filter(id -> !completed.contains(id)).findFirst();
    }

    /**
     * Where the path leads now, when that is a place rather than a research: a dungeon once the armillary is done and none has been reached, and past the
     * last research the Underway, then the Atelier.
     */
    public static Optional<Place> nextPlace(Map<Identifier, Research> tree, Collection<Identifier> completed, Collection<Identifier> discovered)
    {
        if (completed.contains(Place.DUNGEON.after()) && !Place.DUNGEON.reached(discovered))
            return Optional.of(Place.DUNGEON);
        if (nextStep(tree, completed).isPresent())
            return Optional.empty();
        for (var place : List.of(Place.UNDERWAY, Place.ATELIER))
            if (completed.contains(place.after()) && !place.reached(discovered))
                return Optional.of(place);
        return Optional.empty();
    }

    /**
     * Whether a beacon shows as a shadow now: once every other beacon before it on the golden path is done, so the way down is always in view one landmark
     * ahead.
     */
    public static boolean beaconShown(Identifier id, Map<Identifier, Research> tree, Collection<Identifier> completed)
    {
        var research = tree.get(id);
        if (research == null || !research.guide().beacon() || completed.contains(id))
            return false;
        return beaconsBefore(id, tree, new HashSet<>()).stream().allMatch(completed::contains);
    }

    private static Set<Identifier> beaconsBefore(Identifier id, Map<Identifier, Research> tree, Set<Identifier> seen)
    {
        var beacons = new HashSet<Identifier>();
        var research = tree.get(id);
        if (research == null || !seen.add(id))
            return beacons;
        for (var before : before(research))
        {
            var parent = tree.get(before);
            if (parent == null || !parent.guide().isGolden())
                continue;
            if (parent.guide().beacon())
                beacons.add(before);
            beacons.addAll(beaconsBefore(before, tree, seen));
        }
        return beacons;
    }
}
