package net.voxelindustry.voidheart.common.content.hoard.shelf;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

class ShelfPicksTest
{
    private static final List<String> NONE = places(null, null, null, null);

    private static List<String> places(String... kinds)
    {
        return Arrays.asList(kinds);
    }

    private static ShelfPicks.Near<String> filled(boolean leads, String... kinds)
    {
        return new ShelfPicks.Near<>(List.of(), List.of(), List.of(kinds), leads);
    }

    private static ShelfPicks.Near<String> keeping(boolean leads, String... kinds)
    {
        return new ShelfPicks.Near<>(List.of(kinds), List.of(), List.of(), leads);
    }

    private static ShelfPicks.Near<String> waiting(boolean leads, String... kinds)
    {
        return new ShelfPicks.Near<>(List.of(), List.of(kinds), List.of(), leads);
    }

    private static List<String> pick(List<String> kept, List<String> before, Map<String, Long> held, Collection<String> follows)
    {
        return ShelfPicks.pick(kept, before, held, follows, List.of());
    }

    @Test
    void keptPlace_showsItsKindOnlyWhileHeld()
    {
        var kept = places(null, "ember", null, "searing");

        assertThat(pick(kept, NONE, Map.of("ember", 1L, "arcane", 1L), List.of())).containsExactly(null, "ember", null, null);
    }

    @Test
    void placesKeptForOneKind_showAsManyAsAreHeld_thoseShowingItFirst()
    {
        var kept = places("a", "a", "a", null);

        assertThat(pick(kept, NONE, Map.of("a", 2L), List.of())).containsExactly("a", "a", null, null);
        assertThat(pick(kept, places(null, "a", "a", null), Map.of("a", 2L), List.of())).containsExactly(null, "a", "a", null);
    }

    @Test
    void freePlaces_fillInTheCategorysOrder()
    {
        var held = Map.of("a", 9L, "b", 8L, "c", 7L, "d", 6L, "e", 5L);

        assertThat(pick(NONE, NONE, held, List.of("a", "b", "c", "d", "e"))).containsExactly("a", "b", "c", "d");
    }

    @Test
    void eachItemStandsOnItsOwn_everyKindOnceBeforeAnyTwice()
    {
        var follows = List.of("a", "b");

        assertThat(pick(NONE, NONE, Map.of("a", 5L, "b", 1L), follows)).containsExactly("a", "b", "a", "a");
        assertThat(pick(NONE, NONE, Map.of("a", 2L, "b", 1L), follows)).containsExactly("a", "b", "a", null);
    }

    @Test
    void shownKind_staysWhereItStandsHoweverTheOrderMoves()
    {
        var held = Map.of("a", 1L, "c", 1L, "d", 1L, "e", 1L);

        assertThat(pick(NONE, places("a", "b", "c", "d"), held, List.of("e", "d", "c", "a"))).containsExactly("a", "e", "c", "d");
    }

    @Test
    void kindStandingNowhere_takesThePlaceOfOneStandingSeveralTimes()
    {
        var before = places("a", "a", "a", "b");

        assertThat(pick(NONE, before, Map.of("a", 9L, "b", 1L, "c", 1L), List.of("a", "b", "c"))).containsExactly("a", "a", "c", "b");
        // But no kind standing once gives way
        assertThat(pick(NONE, places("a", "b", "c", "d"), Map.of("a", 1L, "b", 1L, "c", 1L, "d", 1L, "e", 1L), List.of("e", "a", "b", "c", "d")))
                .containsExactly("a", "b", "c", "d");
    }

    @Test
    void keptKind_isCountedBeforeFilledOnes()
    {
        assertThat(pick(places(null, null, "a", null), places("a", null, null, null), Map.of("a", 1L, "b", 1L), List.of("a", "b"))).containsExactly("b", null, "a", null);
    }

    @Test
    void keptKindRunOut_leavesItsPlaceEmptyRatherThanFilled()
    {
        var held = Map.of("a", 1L, "b", 1L, "c", 1L, "d", 1L);

        assertThat(pick(places("gone", null, null, null), NONE, held, List.of("a", "b", "c", "d"))).containsExactly(null, "a", "b", "c");
    }

    @Test
    void kindOutOfTheCategory_leaves()
    {
        assertThat(pick(NONE, places("oil", null, null, null), Map.of("oil", 1L, "elixir", 1L), List.of("elixir"))).containsExactly("elixir", null, null, null);
    }

    @Test
    void itemsShownOrKeptNearby_areNotShownAgain()
    {
        var held = Map.of("a", 3L, "b", 1L);

        assertThat(ShelfPicks.pick(NONE, NONE, held, List.of("a", "b"), List.of(filled(false, "a"), keeping(false, "b")))).containsExactly("a", "a", null, null);
    }

    @Test
    void tooFewForBoth_staysOnTheLeadingShelf()
    {
        var before = places("a", null, null, null);

        assertThat(ShelfPicks.pick(NONE, before, Map.of("a", 1L), List.of("a"), List.of(filled(true, "a")))).containsOnlyNulls();
        assertThat(ShelfPicks.pick(NONE, before, Map.of("a", 1L), List.of("a"), List.of(filled(false, "a")))).containsExactly("a", null, null, null);
        assertThat(ShelfPicks.pick(before, before, Map.of("a", 1L), List.of(), List.of(keeping(true, "a")))).containsOnlyNulls();
    }

    @Test
    void keptPlaces_oneTakenFromIsNotRefilledFromAnotherShelf()
    {
        var kept = places("a", null, null, null);
        var held = Map.of("a", 1L);

        // The leading shelf's was taken, the other's stays
        assertThat(ShelfPicks.pick(kept, NONE, held, List.of(), List.of(keeping(false, "a")))).containsOnlyNulls();
        assertThat(ShelfPicks.pick(kept, kept, held, List.of(), List.of(waiting(true, "a")))).containsExactly("a", null, null, null);
        // With none standing, the leading shelf shows it alone
        assertThat(ShelfPicks.pick(kept, NONE, held, List.of(), List.of(waiting(false, "a")))).containsExactly("a", null, null, null);
        assertThat(ShelfPicks.pick(kept, NONE, held, List.of(), List.of(waiting(true, "a")))).containsOnlyNulls();
    }

    @Test
    void itemKeptNearby_isGivenUpToItWhicheverLeads()
    {
        assertThat(ShelfPicks.pick(NONE, places("a", null, null, null), Map.of("a", 1L), List.of("a"), List.of(keeping(false, "a")))).containsOnlyNulls();
        assertThat(ShelfPicks.pick(places("a", null, null, null), NONE, Map.of("a", 1L), List.of(), List.of(filled(true, "a")))).containsExactly("a", null, null, null);
    }

    @Test
    void aRowOfShelves_showsEveryItemOnce_andSettles()
    {
        var follows = List.of("a", "b", "c", "d");
        var row = new ArrayList<List<String>>(Collections.nCopies(6, NONE));

        // More items than places, fewer, then a new kind
        settle(row, Map.of("a", 40L, "b", 3L, "c", 1L), follows);
        assertThat(row.stream().flatMap(List::stream)).doesNotContainNull().hasSize(24);
        assertThat(count(row, "b")).isEqualTo(3);
        assertThat(count(row, "c")).isEqualTo(1);

        settle(row, Map.of("a", 40L, "b", 3L, "c", 1L, "d", 2L), follows);
        assertThat(count(row, "d")).isEqualTo(1);

        settle(row, Map.of("a", 10L, "b", 3L, "c", 1L, "d", 2L), follows);
        assertThat(count(row, "a")).isEqualTo(10);
        assertThat(count(row, "d")).isEqualTo(2);
        assertThat(row.stream().flatMap(List::stream).filter(Objects::nonNull)).hasSize(16);
    }

    private static long count(List<List<String>> row, String kind)
    {
        return row.stream().flatMap(List::stream).filter(kind::equals).count();
    }

    /** Has each shelf of a row look in turn until none changes, which it must soon. */
    private static void settle(List<List<String>> row, Map<String, Long> held, List<String> follows)
    {
        for (int round = 0; round < 6; round++)
        {
            boolean changed = false;
            for (int shelf = 0; shelf < row.size(); shelf++)
            {
                var near = new ArrayList<ShelfPicks.Near<String>>();
                for (int other = 0; other < row.size(); other++)
                    if (other != shelf)
                        near.add(filled(other < shelf, row.get(other).stream().filter(Objects::nonNull).toArray(String[]::new)));
                var shown = ShelfPicks.pick(NONE, row.get(shelf), held, follows, near);
                changed |= !shown.equals(row.get(shelf));
                row.set(shelf, shown);
            }
            if (!changed)
                return;
        }
        throw new AssertionError("The row never settles: " + row);
    }
}
