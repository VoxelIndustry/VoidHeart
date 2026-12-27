package net.voxelindustry.voidheart.common.content.hoard.shelf;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShelfPicksTest
{
    private static final List<String> NONE = places(null, null, null, null);

    private static List<String> places(String... kinds)
    {
        return Arrays.asList(kinds);
    }

    @Test
    void keptPlace_showsItsKindOnlyWhileHeld()
    {
        var kept = places(null, "ember", null, "searing");

        assertThat(ShelfPicks.pick(kept, NONE, List.of("ember", "arcane"), List.of())).containsExactly(null, "ember", null, null);
    }

    @Test
    void freePlaces_fillInTheCategorysOrder()
    {
        var follows = List.of("a", "b", "c", "d", "e");

        assertThat(ShelfPicks.pick(NONE, NONE, follows, follows)).containsExactly("a", "b", "c", "d");
    }

    @Test
    void shownKind_staysWhereItStandsHoweverTheOrderMoves()
    {
        var before = places("a", "b", "c", "d");
        var follows = List.of("e", "d", "c", "a");

        assertThat(ShelfPicks.pick(NONE, before, follows, follows)).containsExactly("a", "e", "c", "d");
    }

    @Test
    void keptKind_isNotShownTwice()
    {
        var follows = List.of("a", "b");

        assertThat(ShelfPicks.pick(places(null, null, "a", null), places("a", null, null, null), follows, follows)).containsExactly("b", null, "a", null);
    }

    @Test
    void keptKindRunOut_leavesItsPlaceEmptyRatherThanFilled()
    {
        var follows = List.of("a", "b", "c", "d", "e");

        assertThat(ShelfPicks.pick(places("gone", null, null, null), NONE, follows, follows)).containsExactly(null, "a", "b", "c");
    }

    @Test
    void kindOutOfTheCategory_leaves()
    {
        assertThat(ShelfPicks.pick(NONE, places("oil", null, null, null), List.of("oil", "elixir"), List.of("elixir"))).containsExactly("elixir", null, null, null);
    }

    @Test
    void kindsOfAShelfNearby_areLeftToIt()
    {
        var near = new ShelfPicks.Near<>(places("kept", null, null, null), places(null, "a", null, null), false);

        assertThat(ShelfPicks.elsewhere(NONE, List.of(near))).containsExactlyInAnyOrder("kept", "a");
    }

    @Test
    void kindBothShow_staysOnTheLeadingShelfAlone()
    {
        var both = places("a", null, null, null);

        assertThat(ShelfPicks.elsewhere(both, List.of(new ShelfPicks.Near<>(NONE, both, true)))).containsExactly("a");
        assertThat(ShelfPicks.elsewhere(both, List.of(new ShelfPicks.Near<>(NONE, both, false)))).isEmpty();
    }

    @Test
    void kindKeptNearby_isGivenUpToItWhicheverLeads()
    {
        var kept = places("a", null, null, null);

        assertThat(ShelfPicks.elsewhere(kept, List.of(new ShelfPicks.Near<>(kept, kept, false)))).containsExactly("a");
    }
}
