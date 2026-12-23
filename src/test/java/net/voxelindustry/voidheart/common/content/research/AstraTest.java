package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AstraTest
{
    private static final KnowledgeRules RULES = new KnowledgeRules(0.1, 30, 10, 0.2);

    private static final Identifier CROWN  = Identifier.fromNamespaceAndPath("voidheart", "crown");
    private static final Identifier THORN  = Identifier.fromNamespaceAndPath("voidheart", "thorn");
    private static final Identifier JEWEL  = Identifier.fromNamespaceAndPath("voidheart", "jewel");
    private static final Identifier SPIKE  = Identifier.fromNamespaceAndPath("voidheart", "spike");
    private static final Identifier ITEM   = Identifier.withDefaultNamespace("stone");

    private static final Map<Identifier, Research> TREE = Map.of(
            JEWEL, research(CROWN, 2),
            SPIKE, research(THORN, 1));

    private static Research research(Identifier constellation, int breakthroughs)
    {
        return new Research(4, Constellation.of(constellation), ITEM, 0, 100, 1, List.of(), 0, 0, 0, 0, List.of(), List.of())
                .onPage(ResearchPage.STAR).costingBreakthroughs(breakthroughs);
    }

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void cost_risesByTheSameStepForEachBreakthroughMade()
    {
        assertThat(Astra.costOf(0)).isEqualTo(AstraBalance.FIRST_COST);
        assertThat(Astra.costOf(1) - Astra.costOf(0)).isEqualTo(AstraBalance.COST_STEP);
        assertThat(Astra.costOf(5) - Astra.costOf(4)).isEqualTo(AstraBalance.COST_STEP);
    }

    @Test
    void advance_coldAstra_worksAtTheBaseRateAtFirst()
    {
        var astra = Astra.COLD.fed(1).advance(1);

        assertThat(astra.poured()).isCloseTo(AstraBalance.BASE_RATE, within(AstraBalance.BASE_RATE * 0.05));
        assertThat(astra.fed()).isCloseTo(1 - astra.poured(), within(1E-9));
    }

    @Test
    void advance_makesABreakthroughOnceItsPriceIsWorked_andCarriesWhatIsLeft()
    {
        var astra = Astra.COLD.fed((int) (Astra.costOf(0) + 2)).advance(3600);

        assertThat(astra.made()).isEqualTo(1);
        assertThat(astra.held()).isEqualTo(1);
        assertThat(astra.poured()).isCloseTo(2, within(1E-6));
        assertThat(astra.fed()).isZero();
    }

    @Test
    void advance_burn_worksAPileFasterThanTheBaseRateWould()
    {
        int pile = 600;
        double coldSeconds = pile / AstraBalance.BASE_RATE;
        var astra = Astra.COLD.fed(pile);
        double seconds = 0;
        while (astra.working())
        {
            astra = astra.advance(10);
            seconds += 10;
        }

        assertThat(seconds).isLessThan(coldSeconds * 0.5);
        assertThat(astra.burn()).isEqualTo(Astra.Burn.ABLAZE);
    }

    @Test
    void advance_cools_onceNothingIsLeftToWork()
    {
        var hot = new Astra(0, 0, 0, 0, AstraBalance.ABLAZE_HEAT * 2);

        var later = hot.advance(AstraBalance.HEAT_HALF_LIFE);

        assertThat(hot.burn()).isEqualTo(Astra.Burn.ABLAZE);
        assertThat(later.heat()).isCloseTo(AstraBalance.ABLAZE_HEAT, within(1E-9));
        assertThat(hot.advance(AstraBalance.HEAT_HALF_LIFE * 8).burn()).isEqualTo(Astra.Burn.COLD);
    }

    @Test
    void advance_comesOutNearTheSame_howeverTheTimeIsSplit()
    {
        var start = Astra.COLD.fed(400);

        var whole = start.advance(300);
        var pieces = start;
        for (int i = 0; i < 300; i++)
            pieces = pieces.advance(1);
        var odd = start.advance(0.3).advance(123.7).advance(176);

        assertThat(pieces.poured() + pieces.made() * 100).isCloseTo(whole.poured() + whole.made() * 100, within(0.01));
        assertThat(odd.fed()).isCloseTo(whole.fed(), within(0.05));
    }

    @Test
    void lacking_isWhatAFeedStillNeedsToMakeTheNextBreakthrough()
    {
        assertThat(Astra.COLD.lacking()).isEqualTo((int) Astra.costOf(0));
        assertThat(new Astra(2, 1.5, 0, 0, 0).lacking()).isEqualTo((int) Astra.costOf(0) - 3);
        assertThat(new Astra(Astra.costOf(0) + 4, 0, 0, 0, 0).lacking()).isZero();
    }

    @Test
    void feed_takesInsightsHeld_andNoMore()
    {
        var data = new PlayerKnowledge();
        data.addInsights(4 - data.getInsights());

        assertThat(data.feedAstra(CROWN, 10)).isEqualTo(4);
        assertThat(data.getInsights()).isZero();
        assertThat(data.astraOf(CROWN).fed()).isEqualTo(4);
        assertThat(data.feedAstra(CROWN, 1)).isZero();
    }

    @Test
    void withdraw_givesBackOnlyInsightsWaitingWhole_neverTheOneBittenInto()
    {
        var data = new PlayerKnowledge();
        data.addInsights(5 - data.getInsights());
        data.feedAstra(CROWN, 5);
        // Half of the first insight worked: four wait whole
        data.workAstra(CROWN, 0.5 / AstraBalance.BASE_RATE);
        assertThat(data.astraOf(CROWN).waiting()).isEqualTo(4);

        assertThat(data.withdrawAstra(CROWN, 10)).isEqualTo(4);
        assertThat(data.getInsights()).isEqualTo(4);
        assertThat(data.astraOf(CROWN).fed()).isCloseTo(0.5, within(0.05));
        assertThat(data.withdrawAstra(CROWN, 1)).isZero();
    }

    @Test
    void settle_worksEveryAstraApart()
    {
        var data = new PlayerKnowledge();
        int pile = (int) Astra.costOf(0) + 10;
        data.addInsights(pile);
        data.settle(0, RULES, TREE);
        data.feedAstra(CROWN, pile);

        data.settle(20 * 3600, RULES, TREE);

        assertThat(data.astraOf(CROWN).made()).isGreaterThan(0);
        assertThat(data.astraOf(THORN)).isEqualTo(Astra.COLD);
    }

    @Test
    void reveal_onTheStar_spendsItsOwnConstellationsBreakthroughs_neverAnothers()
    {
        var data = new PlayerKnowledge();
        data.addInsights((int) (Astra.costOf(0) + Astra.costOf(1)) + 10);
        data.settle(0, RULES, TREE);
        // Two breakthroughs of the thorn's, none of the crown's
        data.feedAstra(THORN, (int) (Astra.costOf(0) + Astra.costOf(1)));
        data.settle(20 * 3600, RULES, TREE);
        int insights = data.getInsights();

        assertThat(data.astraOf(THORN).held()).isEqualTo(2);
        assertThat(data.reveal(JEWEL, RULES, TREE)).isFalse();
        assertThat(data.reveal(SPIKE, RULES, TREE)).isTrue();
        assertThat(data.astraOf(THORN).held()).isEqualTo(1);
        assertThat(data.getInsights()).isEqualTo(insights);
    }

    @Test
    void codec_keepsTheAstras()
    {
        var data = new PlayerKnowledge();
        data.addInsights(10);
        data.feedAstra(CROWN, 7);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var read = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(read.astraOf(CROWN)).isEqualTo(data.astraOf(CROWN));
    }
}
