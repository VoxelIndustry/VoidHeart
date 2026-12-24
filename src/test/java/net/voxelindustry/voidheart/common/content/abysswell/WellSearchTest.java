package net.voxelindustry.voidheart.common.content.abysswell;

import net.voxelindustry.voidheart.common.content.abysswell.WellSearch.Phase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WellSearchTest
{
    private static WellSearch searching(int ticks)
    {
        var search = new WellSearch();
        search.start();
        run(search, ticks, true, true);
        return search;
    }

    private static void run(WellSearch search, int ticks, boolean fed, boolean ready)
    {
        for (int tick = 0; tick < ticks; tick++)
            search.tick(fed, ready);
    }

    private static WellSearch open()
    {
        var search = searching(WellBalance.SEARCH_TICKS);
        run(search, WellBalance.FADE_TICKS + WellBalance.HELD_TICKS + WellBalance.COLLAPSE_TICKS + WellBalance.DARK_TICKS, true, true);
        assertThat(search.phase()).isEqualTo(Phase.OPEN);
        return search;
    }

    @Test
    void aFedSearchFindsFallsInAndOpens()
    {
        var search = searching(WellBalance.SEARCH_TICKS - 1);
        assertThat(search.phase()).isEqualTo(Phase.SEARCHING);
        assertThat(search.tick(true, true)).isTrue();
        assertThat(search.phase()).isEqualTo(Phase.FOUND);
        run(search, WellBalance.FADE_TICKS + WellBalance.HELD_TICKS, false, true);
        assertThat(search.phase()).isEqualTo(Phase.COLLAPSING);
        run(search, WellBalance.COLLAPSE_TICKS, false, true);
        assertThat(search.phase()).isEqualTo(Phase.DARK);
        run(search, WellBalance.DARK_TICKS, false, true);
        assertThat(search.phase()).isEqualTo(Phase.OPEN);
        assertThat(search.passable()).isFalse();
        run(search, WellBalance.OPENING_TICKS, true, true);
        assertThat(search.passable()).isTrue();
    }

    @Test
    void itStaysDarkUntilThereIsSomewhereToOpenOnto()
    {
        var search = searching(WellBalance.SEARCH_TICKS);
        run(search, 500, true, false);
        assertThat(search.phase()).isEqualTo(Phase.DARK);
        search.tick(true, true);
        assertThat(search.phase()).isEqualTo(Phase.OPEN);
    }

    @Test
    void aStarvedSearchStandsStillThenComesUndone()
    {
        var search = searching(1000);
        run(search, WellBalance.STILL_TICKS, false, true);
        assertThat(search.done()).isEqualTo(1000);
        assertThat(search.undoing()).isFalse();
        run(search, 100, false, true);
        assertThat(search.done()).isEqualTo(1000 - 100 * WellBalance.UNDOING);
        assertThat(search.undoing()).isTrue();
        // Fed again it goes on from what is left
        search.tick(true, true);
        assertThat(search.undoing()).isFalse();
        assertThat(search.done()).isEqualTo(1001 - 100 * WellBalance.UNDOING);
        run(search, WellBalance.STILL_TICKS + 1000, false, true);
        assertThat(search.phase()).isEqualTo(Phase.STILL);
    }

    @Test
    void aPortalStandsWhileFedAndShutsStarvedOrByHand()
    {
        var search = open();
        run(search, 20_000, true, true);
        assertThat(search.passable()).isTrue();
        run(search, WellBalance.STARVED_TICKS, false, true);
        assertThat(search.phase()).isEqualTo(Phase.OPEN);
        search.tick(false, true);
        assertThat(search.phase()).isEqualTo(Phase.CLOSING);
        run(search, WellBalance.CLOSING_TICKS, true, true);
        assertThat(search.phase()).isEqualTo(Phase.STILL);
        assertThat(search.done()).isZero();

        search = open();
        assertThat(search.stop()).isTrue();
        assertThat(search.phase()).isEqualTo(Phase.CLOSING);
        assertThat(search.stop()).isFalse();
    }
}
