package net.voxelindustry.voidheart.client.screen;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SearchHintTest
{
    private static final List<String> NAMES = List.of("Cobblestone", "Chiseled Voidstone", "Void Pearl", "Diamond");

    @Test
    void aNameTheQueryBeginsIsFinishedInItsOwnCase()
    {
        assertThat(SearchHint.complete("cob", NAMES)).isEqualTo("blestone");
        assertThat(SearchHint.complete("chiseled v", NAMES)).isEqualTo("oidstone");
    }

    @Test
    void theLikeliestNameGoesFirst()
    {
        assertThat(SearchHint.complete("c", NAMES)).isEqualTo("obblestone");
    }

    @Test
    void failingAWholeName_theLastWordIsFinishedFromAnyName()
    {
        assertThat(SearchHint.complete("pea", NAMES)).isEqualTo("rl");
        assertThat(SearchHint.complete("red pea", NAMES)).isEqualTo("rl");
    }

    @Test
    void nothingIsSuggestedForABlankQueryAWordJustEndedOrANameAlreadyWhole()
    {
        assertThat(SearchHint.complete("", NAMES)).isEmpty();
        assertThat(SearchHint.complete("void ", NAMES)).isEmpty();
        assertThat(SearchHint.complete("diamond", NAMES)).isEmpty();
        assertThat(SearchHint.complete("xyz", NAMES)).isEmpty();
    }
}
