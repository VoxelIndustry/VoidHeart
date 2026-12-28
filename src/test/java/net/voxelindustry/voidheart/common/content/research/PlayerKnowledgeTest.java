package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge.Feed;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PlayerKnowledgeTest
{
    private static final KnowledgeRules RULES = new KnowledgeRules(0.1, 30, 10, 0.2);

    private static final Identifier ROOT  = Identifier.fromNamespaceAndPath("voidheart", "root");
    private static final Identifier CHILD = Identifier.fromNamespaceAndPath("voidheart", "child");
    private static final Identifier ITEM  = Identifier.fromNamespaceAndPath("minecraft", "ghast_tear");

    private static final Map<Identifier, Research> TREE = Map.of(
            ROOT, research(1, 10, List.of(), 0, 70),
            CHILD, research(2, 10, List.of(ROOT), 0.4, 0)
    );

    private static Research research(int insights, double cost, List<Identifier> requires, double passive, double cap)
    {
        return new Research(1, Constellation.RITES, ITEM, insights, cost, 1, requires, passive, cap, 0, 0, List.of(), List.of());
    }

    private PlayerKnowledge data;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp()
    {
        data = new PlayerKnowledge();
        data.addInsights(-PlayerKnowledge.STARTING_INSIGHTS);
        data.bind(Optional.of(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld")), BlockPos.ZERO)));
        data.setColumns(1);
        data.settle(0, RULES, TREE);
    }

    /** Insights the proxies made, apart from those bought or distilled from what the store could not hold. */
    private int thought()
    {
        return data.getInsights() - data.getInsightsBought();
    }

    private static long seconds(double seconds)
    {
        return (long) (seconds * 20);
    }

    @Test
    void new_thenHoldsOneInsightThatWasNotBought()
    {
        var fresh = new PlayerKnowledge();

        assertThat(fresh.getInsights()).isEqualTo(1);
        assertThat(fresh.getInsightsBought()).isZero();
    }

    @Test
    void setAttunement_givenLowerLevel_thenLowersIt_whereAttuneDoesNot()
    {
        var fresh = new PlayerKnowledge();
        fresh.attune(4);

        assertThat(fresh.attune(2)).isFalse();
        assertThat(fresh.getAttunement()).isEqualTo(4);

        fresh.setAttunement(2);
        assertThat(fresh.getAttunement()).isEqualTo(2);
        fresh.setAttunement(0);
        assertThat(fresh.getAttunement()).isZero();
    }

    @Test
    void codec_givenStartingInsightSpent_thenDoesNotComeBack()
    {
        var fresh = new PlayerKnowledge();
        fresh.reveal(ROOT, RULES, TREE);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, fresh).getOrThrow();

        assertThat(PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().getInsights()).isZero();
    }

    @Test
    void settle_givenTimePassing_thenGathersAtBaseRate()
    {
        data.settle(seconds(100), RULES, TREE);

        assertThat(data.getKnowledge()).isCloseTo(10, within(1E-9));
    }

    @Test
    void cap_countsColumnsAtTheBestResearchDone()
    {
        var tree = Map.of(ROOT, research(1, 10, List.of(), 0, 40), CHILD, research(2, 10, List.of(ROOT), 0, 200));
        data.setColumns(6);
        assertThat(data.cap(RULES, tree)).isEqualTo(RULES.baseCap());

        data.grant(ROOT);
        assertThat(data.cap(RULES, tree)).isEqualTo(RULES.baseCap() + 6 * 40);

        data.grant(CHILD);
        assertThat(data.cap(RULES, tree)).isEqualTo(RULES.baseCap() + 6 * 200);
    }

    @Test
    void cap_givenBoundlessColumns_thenEachHoldsAPlainColumnPerTenInsightsSpent()
    {
        var tree = Map.of(ROOT, research(1, 10, List.of(), 0, 40), CHILD, research(2, 10, List.of(ROOT), 0, 200));
        data.grant(ROOT);
        data.grant(CHILD);
        data.setColumns(6);
        data.setBoundlessColumns(2);

        // Root and child cost 3 insights in all, so each boundless column holds three tenths of a plain one
        assertThat(data.insightsSpent(tree)).isEqualTo(3);
        assertThat(data.cap(RULES, tree)).isEqualTo(RULES.baseCap() + 6 * 200 + 2 * 200 * 3 / 10D);

        data.setBoundlessColumns(9);
        assertThat(data.countedBoundless(RULES)).isEqualTo(RULES.boundlessColumns());
        assertThat(data.cap(RULES, tree)).isEqualTo(RULES.baseCap() + 6 * 200 + RULES.boundlessColumns() * 200 * 3 / 10D);
    }

    @Test
    void insightCost_givenTheBoundlessArchive_thenItsCutStacksWithTheLooms()
    {
        var tree = Map.of(PlayerKnowledge.BOUNDLESS_ARCHIVE, research(1, 10, List.of(), 0, 0));
        data.addInsights(10);
        for (int bought = 0; bought < 3; bought++)
        {
            data.addKnowledge(1000);
            data.buyInsight(RULES);
        }
        double step = 0.2;
        assertThat(data.insightCost(RULES)).isCloseTo(10 * (1 + step * 3), within(1E-9));

        data.grant(PlayerKnowledge.BOUNDLESS_ARCHIVE);
        double cut = step * (1 - RULES.loomCut());
        assertThat(data.insightCuts()).isEqualTo(1);
        assertThat(data.insightCost(RULES)).isCloseTo(10 * (1 + cut * 3), within(1E-9));

        data.setUpgrades(0, true);
        double twoCuts = step * (1 - 2 * RULES.loomCut());
        assertThat(data.insightCuts()).isEqualTo(2);
        assertThat(data.insightCost(RULES)).isCloseTo(10 * (1 + twoCuts * 3), within(1E-9));
    }

    @Test
    void codec_keepsBoundlessColumns()
    {
        data.setBoundlessColumns(3);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.getBoundlessColumns()).isEqualTo(3);
    }

    @Test
    void codec_keepsGlyphsAndLitanies()
    {
        data.learnGlyph(Glyph.FIERY);
        data.learnGlyph(Glyph.SEARING);
        data.learnLitany(Identifier.fromNamespaceAndPath("voidheart", "klein_star"));

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.getGlyphs()).containsExactlyInAnyOrder(Glyph.FIERY, Glyph.SEARING);
        assertThat(loaded.knowsLitany(Identifier.fromNamespaceAndPath("voidheart", "klein_star"))).isTrue();
    }

    @Test
    void codec_readsTheWiderHoardsOldBlueprint()
    {
        data.learnBlueprint(Identifier.fromNamespaceAndPath("voidheart", "wide_coffers"));

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();

        assertThat(PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().getBlueprints()).containsExactly(Blueprints.WIDE_COFFERS);
    }

    @Test
    void knowsGlyph_taughtByFinishedResearchWithoutLearningIt()
    {
        var script = Identifier.fromNamespaceAndPath("voidheart", "script");
        var tree = Map.of(script, research(1, 10, List.of(), 0, 0).teaching(List.of(Glyph.FIERY, Glyph.TOUCH)));
        data.learnGlyph(Glyph.FALL);

        assertThat(data.knowsGlyph(Glyph.FIERY, tree)).isFalse();
        assertThat(data.knownGlyphs(tree)).containsExactly(Glyph.FALL);

        data.grant(script);

        assertThat(data.knowsGlyph(Glyph.FIERY, tree)).isTrue();
        assertThat(data.knowsGlyph(Glyph.FALL, tree)).isTrue();
        assertThat(data.knowsGlyph(Glyph.CHAIN, tree)).isFalse();
        assertThat(data.knownGlyphs(tree)).containsExactlyInAnyOrder(Glyph.FIERY, Glyph.TOUCH, Glyph.FALL);
        assertThat(data.getGlyphs()).containsExactly(Glyph.FALL);
    }

    @Test
    void glyphsOnlyFrom_leavesOutWhatWasLearnedOrTaughtElsewhere()
    {
        var script = Identifier.fromNamespaceAndPath("voidheart", "script");
        var other = Identifier.fromNamespaceAndPath("voidheart", "other");
        var tree = Map.of(
                script, research(1, 10, List.of(), 0, 0).teaching(List.of(Glyph.FIERY, Glyph.TOUCH, Glyph.FALL)),
                other, research(1, 10, List.of(), 0, 0).teaching(List.of(Glyph.TOUCH)));
        data.learnGlyph(Glyph.FALL);
        data.grant(other);
        data.grant(script);

        assertThat(data.glyphsOnlyFrom(script, tree)).containsExactly(Glyph.FIERY);
        assertThat(data.glyphsOnlyFrom(Identifier.fromNamespaceAndPath("voidheart", "missing"), tree)).isEmpty();
    }

    @Test
    void codec_dropsGlyphsItNoLongerKnows()
    {
        data.learnGlyph(Glyph.FIERY);
        var saved = (CompoundTag) PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var glyphs = new ListTag();
        glyphs.add(StringTag.valueOf("fiery"));
        glyphs.add(StringTag.valueOf("forgotten_stroke"));
        saved.put("glyphs", glyphs);

        assertThat(PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().getGlyphs()).containsExactly(Glyph.FIERY);
    }

    @Test
    void bind_toAnotherRepository_thenForgetsItsColumns()
    {
        data.setColumns(6);
        data.bind(data.getRepository());
        assertThat(data.getColumns()).isEqualTo(6);

        data.setBoundlessColumns(2);
        data.bind(Optional.empty());
        assertThat(data.getColumns()).isZero();
        assertThat(data.getBoundlessColumns()).isZero();
    }

    @Test
    void settle_givenLongAbsence_thenStopsAtCap()
    {
        data.settle(seconds(100000), RULES, TREE);

        assertThat(data.getKnowledge()).isEqualTo(30);
    }

    @Test
    void settle_withoutRepository_thenGathersNothing()
    {
        data.bind(Optional.empty());

        data.settle(seconds(100), RULES, TREE);

        assertThat(data.getKnowledge()).isZero();
    }

    @Test
    void settle_cutIntoPieces_thenGathersTheSame()
    {
        for (int second = 1; second <= 100; second++)
            data.settle(seconds(second), RULES, TREE);

        assertThat(data.getKnowledge()).isCloseTo(10, within(1E-9));
    }

    @Test
    void buyInsight_eachOneDearerByAFifthOfTheFirst()
    {
        data.addKnowledge(10 + 12 + 14);

        assertThat(data.buyInsight(RULES)).isTrue();
        assertThat(data.buyInsight(RULES)).isTrue();
        assertThat(data.buyInsight(RULES)).isTrue();

        assertThat(data.getInsights()).isEqualTo(3);
        assertThat(data.getKnowledge()).isCloseTo(0, within(1E-9));
    }

    @Test
    void settle_givenFullStore_thenWhatSpillsOverDistilsIntoInsights()
    {
        // 90 knowledge flow in, 30 fill the store and 60 spill over: insights at 10, 12, 14 and 16, with 8 left toward the next
        data.settle(seconds(900), RULES, TREE);

        assertThat(data.getKnowledge()).isEqualTo(30);
        assertThat(data.getInsights()).isEqualTo(4);
        assertThat(data.getInsightsBought()).isEqualTo(4);
        assertThat(data.getInsightProgress()).isCloseTo(8, within(1E-9));
    }

    @Test
    void settle_cutIntoPieces_thenDistilsTheSame()
    {
        for (int second = 1; second <= 900; second++)
            data.settle(seconds(second), RULES, TREE);

        assertThat(data.getKnowledge()).isCloseTo(30, within(1E-9));
        assertThat(data.getInsights()).isEqualTo(4);
        assertThat(data.getInsightProgress()).isCloseTo(8, within(1E-6));
    }

    @Test
    void settle_givenKnowledgeAboveTheCap_thenAllThatFlowsInDistils()
    {
        data.addKnowledge(50);

        data.settle(seconds(50), RULES, TREE);

        assertThat(data.getKnowledge()).isEqualTo(50);
        assertThat(data.getInsightProgress()).isCloseTo(5, within(1E-9));
    }

    @Test
    void buyInsight_givenPartPoured_thenPaysOnlyTheRest()
    {
        data.distil(4, RULES);
        data.addKnowledge(6);

        assertThat(data.buyInsight(RULES)).isTrue();

        assertThat(data.getInsights()).isEqualTo(1);
        assertThat(data.getKnowledge()).isCloseTo(0, within(1E-9));
        assertThat(data.getInsightProgress()).isZero();
    }

    @Test
    void pourInsight_givenAPriceBeyondTheCap_thenPaysItInParts()
    {
        var dear = new KnowledgeRules(0.1, 30, 50, 1.2);
        data.addKnowledge(30);

        assertThat(data.pourInsight(dear, 30)).isTrue();
        assertThat(data.getKnowledge()).isZero();
        assertThat(data.getInsightProgress()).isEqualTo(30);
        assertThat(data.getInsights()).isZero();

        data.addKnowledge(25);
        assertThat(data.pourInsight(dear, 30)).isTrue();
        assertThat(data.getInsights()).isEqualTo(1);
        assertThat(data.getKnowledge()).isCloseTo(5, within(1E-9));
        assertThat(data.getInsightProgress()).isZero();
    }

    @Test
    void pourInsight_givenAPriceWithinTheCapAndTooLittleHeld_thenPoursNothing()
    {
        data.addKnowledge(9);

        assertThat(data.pourInsight(RULES, 30)).isFalse();

        assertThat(data.getKnowledge()).isEqualTo(9);
        assertThat(data.getInsightProgress()).isZero();
    }

    @Test
    void pourInsight_givenRemainderExactlyAtTheCap_thenWaitsForAFullStore()
    {
        var dear = new KnowledgeRules(0.1, 30, 50, 0.2);
        data.distil(20, dear);
        data.addKnowledge(29);

        assertThat(data.pourInsight(dear, 30)).isFalse();
        assertThat(data.getKnowledge()).isEqualTo(29);
        assertThat(data.getInsightProgress()).isEqualTo(20);

        data.addKnowledge(1);
        assertThat(data.pourInsight(dear, 30)).isTrue();
        assertThat(data.getInsightsBought()).isEqualTo(1);
        assertThat(data.getInsightProgress()).isZero();
        assertThat(data.getKnowledge()).isZero();
    }

    @Test
    void codec_keepsWhatWasPouredIntoTheNextInsight()
    {
        data.distil(7.5, RULES);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();

        assertThat(PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().getInsightProgress()).isEqualTo(7.5);
    }

    @Test
    void buyInsight_givenTooLittleKnowledge_thenTakesNothing()
    {
        data.addKnowledge(9);

        assertThat(data.buyInsight(RULES)).isFalse();

        assertThat(data.getKnowledge()).isEqualTo(9);
        assertThat(data.getInsights()).isZero();
    }

    @Test
    void reveal_onlyWorksNextToWhatThePlayerHas()
    {
        data.addInsights(5);

        assertThat(data.reveal(CHILD, RULES, TREE)).isFalse();
        assertThat(data.getInsights()).isEqualTo(5);

        assertThat(data.reveal(ROOT, RULES, TREE)).isTrue();
        assertThat(data.getInsights()).isEqualTo(4);
        assertThat(data.reveal(ROOT, RULES, TREE)).isFalse();

        data.grant(ROOT);
        assertThat(data.reveal(CHILD, RULES, TREE)).isTrue();
        assertThat(data.getInsights()).isEqualTo(2);
    }

    @Test
    void reveal_givenSiblingsFinished_thenCostsLessOnlyInTheirConstellation()
    {
        var first = Identifier.fromNamespaceAndPath("voidheart", "first");
        var second = Identifier.fromNamespaceAndPath("voidheart", "second");
        var third = Identifier.fromNamespaceAndPath("voidheart", "third");
        var elsewhere = Identifier.fromNamespaceAndPath("voidheart", "elsewhere");
        var rules = new KnowledgeRules(0.1, 30, 10, 0.2, 0.25, 12, 10, 3, 2, 0.1, 0.5, 4, KnowledgeRules.Pace.DEFAULT, 16);
        var tree = Map.of(
                ROOT, TREE.get(ROOT),
                first, new Research(1, Constellation.RITES, ITEM, 1, 10, 1, List.of(ROOT), 0, 0, 0, 0, List.of(), List.of()),
                second, new Research(1, Constellation.RITES, ITEM, 1, 10, 1, List.of(ROOT), 0, 0, 0, 0, List.of(), List.of()),
                third, new Research(1, Constellation.RITES, ITEM, 10, 10, 1, List.of(ROOT), 0, 0, 0, 0, List.of(), List.of()),
                elsewhere, new Research(1, Constellation.ARTIFICES, ITEM, 10, 10, 1, List.of(ROOT), 0, 0, 0, 0, List.of(), List.of()));
        data.grant(ROOT);
        data.grant(first);
        data.grant(second);
        data.addInsights(17);

        assertThat(data.insightPriceOf(tree.get(third), rules, tree)).isEqualTo(7);
        assertThat(data.reveal(third, rules, tree)).isTrue();
        assertThat(data.getInsights()).isEqualTo(10);
        assertThat(data.reveal(elsewhere, rules, tree)).isTrue();
        assertThat(data.getInsights()).isZero();
    }

    @Test
    void settle_givenAMateKnowsIt_thenFinishesOnFourFifthsOfTheKnowledge()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.toggleActive(ROOT);
        data.setMateKnown(Set.of(ROOT));

        assertThat(data.knowledgeCostOf(ROOT, TREE.get(ROOT))).isCloseTo(8, within(1E-9));
        assertThat(data.settle(seconds(81), RULES, TREE)).contains(ROOT);
    }

    @Test
    void settle_givenNoMateKnowsIt_thenTakesTheWholeCost()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.toggleActive(ROOT);

        assertThat(data.settle(seconds(81), RULES, TREE)).isEmpty();
    }

    @Test
    void settle_givenTheMateLeavesMidway_thenProgressStaysAndTheWholeCostIsDueAgain()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.toggleActive(ROOT);
        data.setMateKnown(Set.of(ROOT));
        data.settle(seconds(50), RULES, TREE);

        data.setMateKnown(Set.of());

        assertThat(data.settle(seconds(90), RULES, TREE)).isEmpty();
        assertThat(data.getProgress().get(ROOT)).isCloseTo(9, within(1E-9));
    }

    @Test
    void settle_givenProgressPastACostAMateJustLowered_thenFinishesAndGathersOnlyTheTimeThatPassed()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.toggleActive(ROOT);
        data.settle(seconds(90), RULES, TREE);
        assertThat(data.getProgress().get(ROOT)).isCloseTo(9, within(1E-9));

        data.setMateKnown(Set.of(ROOT));

        assertThat(data.settle(seconds(100), RULES, TREE)).contains(ROOT);
        assertThat(data.getCompleted()).contains(ROOT);
        // Ten seconds passed, and they gather at the base rate with nothing running
        assertThat(data.getKnowledge()).isBetween(0.0, 1.0 + 1E-9);
    }

    @Test
    void reveal_givenAMateKnowsIt_thenCostsTenPercentLess()
    {
        var pricey = Identifier.fromNamespaceAndPath("voidheart", "pricey");
        var tree = Map.of(pricey, research(20, 10, List.of(), 0, 0));
        data.addInsights(18);
        assertThat(data.reveal(pricey, RULES, tree)).as("twenty insights without a mate").isFalse();

        data.setMateKnown(Set.of(pricey));

        assertThat(data.insightPriceOf(tree.get(pricey), RULES, tree)).isEqualTo(18);
        assertThat(data.reveal(pricey, RULES, tree)).isTrue();
        assertThat(data.getInsights()).isZero();
    }

    @Test
    void reveal_givenTooFewInsights_thenRefuses()
    {
        assertThat(data.reveal(ROOT, RULES, TREE)).isFalse();
        assertThat(data.getRevealed()).isEmpty();
    }

    @Test
    void toggleActive_needsTheResearchRevealed()
    {
        assertThat(data.toggleActive(ROOT)).isFalse();
        assertThat(data.getActive()).isEmpty();
    }

    @Test
    void toggleActive_switchesAndPausesWhileKeepingProgress()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.addKnowledge(4);

        data.toggleActive(ROOT);
        assertThat(data.getActive()).contains(ROOT);
        data.settle(seconds(2), RULES, TREE);
        double progress = data.getProgress().get(ROOT);
        assertThat(progress).isCloseTo(2.2, within(1E-9));

        data.toggleActive(ROOT);
        assertThat(data.getActive()).isEmpty();
        double held = data.getKnowledge();
        data.settle(seconds(4), RULES, TREE);

        assertThat(data.getProgress().get(ROOT)).isEqualTo(progress);
        assertThat(data.getKnowledge()).isCloseTo(held + 0.2, within(1E-9));
    }

    @Test
    void settle_givenResearchFinishing_thenRestOfTheTimeUsesItsBonuses()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.addKnowledge(30);
        data.toggleActive(ROOT);

        // 10s to pour the 10 of the root, then 2000s of gathering under the cap of 30 + 70
        var finished = data.settle(seconds(2010), RULES, TREE);

        assertThat(finished).contains(ROOT);
        assertThat(data.getCompleted()).contains(ROOT);
        assertThat(data.getActive()).isEmpty();
        assertThat(data.getKnowledge()).isEqualTo(100);
    }

    @Test
    void settle_givenStoredKnowledge_thenAdvancesAtItsBurnPlusWhatIsGathered()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.addKnowledge(30);
        data.toggleActive(ROOT);

        data.settle(seconds(5), RULES, TREE);

        assertThat(data.getProgress().get(ROOT)).isCloseTo(5.5, within(1E-9));
        assertThat(data.getKnowledge()).isCloseTo(25, within(1E-9));
    }

    @Test
    void settle_givenResearchWaitingOnKnowledge_thenDoesNotFinish()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.toggleActive(ROOT);

        assertThat(data.settle(seconds(50), RULES, TREE)).isEmpty();

        assertThat(data.getProgress().get(ROOT)).isCloseTo(5, within(1E-9));
        assertThat(data.getKnowledge()).isZero();
    }

    @Test
    void settle_givenRemovedResearchRunning_thenDropsItAndGathers()
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, TREE);
        data.toggleActive(ROOT);

        data.settle(seconds(100), RULES, Map.of());

        assertThat(data.getActive()).isEmpty();
        assertThat(data.getKnowledge()).isCloseTo(10, within(1E-9));
    }

    @Test
    void feed_followsTheScheduleThenRefuses()
    {
        double total = 0;
        for (int fed = 0; fed < 8; fed++)
        {
            assertThat(data.feed(ITEM, 10, 1000)).isEqualTo(Feed.ACCEPTED);
            total = data.getKnowledge();
        }

        assertThat(total).isCloseTo(25, within(1E-9));
        assertThat(data.feed(ITEM, 10, 1000)).isEqualTo(Feed.EXHAUSTED);
        assertThat(data.getKnowledge()).isCloseTo(25, within(1E-9));
    }

    @Test
    void settle_givenTimePassing_thenWhatWasFedRecoversAStepEveryFortyMinutes()
    {
        for (int fed = 0; fed < 8; fed++)
            data.feed(ITEM, 10, 1000);
        assertThat(data.yieldOf(ITEM, 10)).isZero();

        data.settle(seconds(40 * 60), RULES, TREE);
        assertThat(data.yieldOf(ITEM, 10)).as("one step back, fading").isCloseTo(1, within(1E-9));

        data.settle(seconds(40 * 60 * 4), RULES, TREE);
        assertThat(data.yieldOf(ITEM, 10)).as("four steps back, drained").isCloseTo(3, within(1E-9));

        data.settle(seconds(40 * 60 * 8), RULES, TREE);
        assertThat(data.yieldOf(ITEM, 10)).as("fully recovered").isEqualTo(10);
    }

    @Test
    void settle_cutIntoPieces_thenRecoversTheSame()
    {
        data.feed(ITEM, 10, 1000);
        data.feed(ITEM, 10, 1000);
        for (int minute = 1; minute <= 60; minute++)
            data.settle(seconds(minute * 60), RULES, TREE);

        // Two feeds, an hour and a half of a step back: still one part fed, so still drained
        assertThat(data.getFed().get(ITEM)).isCloseTo(0.5, within(1E-9));
        assertThat(data.yieldOf(ITEM, 10)).isCloseTo(3, within(1E-9));
    }

    @Test
    void feed_givenOneFedEveryFortyMinutes_thenAlwaysGivesInFull()
    {
        for (int round = 1; round <= 5; round++)
        {
            assertThat(data.yieldOf(ITEM, 10)).isEqualTo(10);
            data.feed(ITEM, 10, 1000);
            data.settle(seconds(round * 40 * 60), RULES, TREE);
        }
    }

    @Test
    void variety_countsOnlyWhatWasFedWithinTheWindow()
    {
        var other = Identifier.fromNamespaceAndPath("minecraft", "echo_shard");
        data.feed(ITEM, 10, 1000);
        data.settle(seconds(60 * 60), RULES, TREE);
        data.feed(other, 10, 1000);
        assertThat(data.variety(RULES)).isEqualTo(2);

        data.settle(seconds(6 * 60 * 60 + 60), RULES, TREE);
        assertThat(data.variety(RULES)).as("the first fell out of the six hours").isEqualTo(1);
    }

    @Test
    void codec_readsLegacyIntegerFeedingHistoryWithoutInventingVariety()
    {
        var fed = new CompoundTag();
        fed.putInt(ITEM.toString(), 3);
        var saved = new CompoundTag();
        saved.put("fed", fed);

        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.getFed()).containsExactlyEntriesOf(Map.of(ITEM, 3D));
        assertThat(loaded.variety(RULES)).isZero();
        assertThat(loaded.getInsightProgress()).isZero();
        assertThat(loaded.getNoticed()).isEmpty();
    }

    @Test
    void codec_keepsWhenEachWasFed()
    {
        data.settle(seconds(100), RULES, TREE);
        data.feed(ITEM, 10, 1000);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.getFedAt()).containsEntry(ITEM, seconds(100));
        assertThat(loaded.getFed()).containsEntry(ITEM, 1D);
    }

    private static Identifier item(String path)
    {
        return Identifier.fromNamespaceAndPath("minecraft", path);
    }

    private static Map<Identifier, Research> cogitantTree()
    {
        return Map.of(ROOT, new Research(1, Constellation.ARCHIVE, ITEM, 1, 10, 1, List.of(), 0, 70, 0.05, 0, List.of(), List.of()),
                PlayerKnowledge.STEADY_MIND, research(1, 10, List.of(), 0, 0),
                PlayerKnowledge.OUTSIDE_THOUGHT, research(1, 10, List.of(), 0, 0));
    }

    @Test
    void rate_givenVariety_thenCogitantsThinkFaster()
    {
        var tree = cogitantTree();
        data.grant(ROOT);
        data.setUpgrades(12, false);
        assertThat(data.rate(RULES, tree)).isCloseTo(0.1 + 12 * 0.05, within(1E-9));

        for (var fed : List.of("echo_shard", "amethyst_shard", "ender_pearl", "ghast_tear", "nether_star"))
            data.feed(item(fed), 10, 1000);

        assertThat(data.variety(RULES)).isEqualTo(5);
        assertThat(data.rate(RULES, tree)).isCloseTo(0.1 + 12 * 0.05 * 1.5, within(1E-9));
    }

    @Test
    void rate_givenVarietyBeyondItsCap_thenStopsAtThreeTimes()
    {
        var tree = cogitantTree();
        data.grant(ROOT);
        data.setUpgrades(12, false);
        for (int fed = 0; fed < 30; fed++)
            data.feed(item("thing_" + fed), 10, 100000);

        assertThat(data.varietyFactor(RULES)).isEqualTo(3);
    }

    @Test
    void rate_givenSteadyMindAndOutsideThought_thenEachMultipliesAllThatIsGathered()
    {
        var tree = cogitantTree();
        data.grant(PlayerKnowledge.STEADY_MIND);
        assertThat(data.rate(RULES, tree)).isCloseTo(0.1 * (1 + 0.015), within(1E-9));

        data.grant(ROOT);
        data.grant(PlayerKnowledge.OUTSIDE_THOUGHT);
        for (int found = 0; found < 10; found++)
            data.discover(Identifier.fromNamespaceAndPath("voidheart", "place_" + found));

        assertThat(data.rate(RULES, tree)).isCloseTo(0.1 * (1 + 0.015 * 3) * (1 + 0.01 * 10), within(1E-9));
    }

    @Test
    void settle_givenVarietyRunningOutMidway_thenGathersAsIfSettledAtThatMoment()
    {
        var tree = cogitantTree();
        var whole = new PlayerKnowledge();
        var pieces = new PlayerKnowledge();
        for (var knowledge : List.of(whole, pieces))
        {
            knowledge.bind(data.getRepository());
            knowledge.setColumns(1);
            knowledge.grant(ROOT);
            knowledge.setUpgrades(12, false);
            knowledge.settle(0, RULES, tree);
            knowledge.feed(ITEM, 10, 1000);
            knowledge.addKnowledge(-knowledge.getKnowledge());
        }

        // The feed leaves the six-hour window halfway through the next twelve hours
        whole.settle(seconds(12 * 3600), RULES, tree);
        for (int hour = 1; hour <= 12; hour++)
            pieces.settle(seconds(hour * 3600), RULES, tree);

        assertThat(pieces.getInsightsBought()).isEqualTo(whole.getInsightsBought());
        assertThat(pieces.getInsightProgress()).isCloseTo(whole.getInsightProgress(), within(1E-6));
        // Six hours at 0.1 + 0.6 * 1.1 and six at 0.1 + 0.6, of which all past the cap of 100 distils into insights at 10, 12, 14...
        double gathered = 6 * 3600 * (0.1 + 0.6 * 1.1) + 6 * 3600 * (0.1 + 0.6);
        int bought = whole.getInsightsBought();
        assertThat(whole.getKnowledge()).isCloseTo(100, within(1E-9));
        assertThat(10D * bought + bought * (bought - 1D) + whole.getInsightProgress()).isCloseTo(gathered - 100, within(1E-6));
    }

    private static Map<Identifier, Research> longTree()
    {
        return Map.of(ROOT, new Research(1, Constellation.ARCHIVE, ITEM, 0, 100000, 1, List.of(), 0, 0, 0, 0, List.of(), List.of()),
                CHILD, new Research(1, Constellation.ARCHIVE, ITEM, 0, 100000, 1, List.of(), 0, 0, 0, 0, List.of(), List.of()));
    }

    @Test
    void momentum_buildsAStepEveryFifteenMinutesUpToThree()
    {
        var tree = longTree();
        data.reveal(ROOT, RULES, tree);
        data.toggleActive(ROOT);

        data.settle(seconds(14 * 60), RULES, tree);
        assertThat(data.momentumSteps(RULES)).isZero();
        data.settle(seconds(15 * 60), RULES, tree);
        assertThat(data.momentumSteps(RULES)).isEqualTo(1);
        data.settle(seconds(60 * 60), RULES, tree);
        assertThat(data.momentumSteps(RULES)).isEqualTo(3);
        assertThat(data.momentumFactor(RULES)).isCloseTo(1.3, within(1E-9));
    }

    @Test
    void momentum_speedsProgressWithoutDrawingMoreFromThePool()
    {
        var tree = longTree();
        data.reveal(ROOT, RULES, tree);
        data.toggleActive(ROOT);

        // Nothing held, so the research trickles at the base rate of 0.1: 15 minutes at 1, 15 at 1.1, 15 at 1.2, then 15 at 1.3
        data.settle(seconds(60 * 60), RULES, tree);

        assertThat(data.getProgress().get(ROOT)).isCloseTo(0.1 * 15 * 60 * (1 + 1.1 + 1.2 + 1.3), within(1E-6));
        assertThat(data.getKnowledge()).isZero();
    }

    @Test
    void momentum_settledInPieces_thenProgressesTheSame()
    {
        var tree = longTree();
        data.reveal(ROOT, RULES, tree);
        data.toggleActive(ROOT);
        for (int minute = 1; minute <= 77; minute++)
            data.settle(seconds(minute * 60), RULES, tree);

        double expected = 0.1 * 60 * (15 * 1 + 15 * 1.1 + 15 * 1.2 + 32 * 1.3);
        assertThat(data.getProgress().get(ROOT)).isCloseTo(expected, within(1E-6));
    }

    @Test
    void momentum_givenTheResearchBrokenOff_thenIsLost()
    {
        var tree = longTree();
        data.addInsights(10);
        data.reveal(ROOT, RULES, tree);
        data.reveal(CHILD, RULES, tree);
        data.toggleActive(ROOT);
        data.settle(seconds(31 * 60), RULES, tree);
        assertThat(data.momentumSteps(RULES)).isEqualTo(2);
        assertThat(data.breaksOff(CHILD)).isTrue();

        data.toggleActive(CHILD);

        assertThat(data.momentumSteps(RULES)).isZero();
    }

    @Test
    void momentum_givenAFinish_thenTheNextResearchTakesItUpAndAnEmptySlotLetsItFade()
    {
        var tree = Map.of(ROOT, new Research(1, Constellation.ARCHIVE, ITEM, 0, 0.1 * 60 * (15 + 15 * 1.1 + 15 * 1.2), 1, List.of(), 0, 0, 0, 0, List.of(), List.of()),
                CHILD, research(0, 100000, List.of(), 0, 0));
        data.reveal(ROOT, RULES, tree);
        data.reveal(CHILD, RULES, tree);
        data.toggleActive(ROOT);

        data.settle(seconds(45 * 60), RULES, tree);
        assertThat(data.getCompleted()).contains(ROOT);
        assertThat(data.momentumSteps(RULES)).as("held in the empty slot").isEqualTo(3);

        data.settle(seconds(60 * 60), RULES, tree);
        assertThat(data.momentumSteps(RULES)).as("faded a step in fifteen minutes").isEqualTo(2);

        assertThat(data.breaksOff(CHILD)).as("nothing runs, so nothing is broken off").isFalse();
        data.toggleActive(CHILD);
        assertThat(data.momentumSteps(RULES)).isEqualTo(2);
    }

    @Test
    @org.junit.jupiter.api.Timeout(5)
    void settle_givenTheRunningResearchGrantedWithMomentum_thenStillSettles()
    {
        var tree = longTree();
        data.reveal(ROOT, RULES, tree);
        data.toggleActive(ROOT);
        data.settle(seconds(20 * 60), RULES, tree);
        data.grant(ROOT);

        data.settle(seconds(60 * 60), RULES, tree);

        assertThat(data.getCompleted()).contains(ROOT);
        assertThat(data.momentumSteps(RULES)).isZero();
    }

    @Test
    void momentum_givenTheResearchHeldBackByStrain_thenDoesNotBuild()
    {
        var tree = Map.of(ROOT, new Research(1, Constellation.ARCHIVE, ITEM, 0, 100000, 1, List.of(), 0, 0, 0, 20, List.of(), List.of()));
        data.reveal(ROOT, RULES, tree);
        data.toggleActive(ROOT);

        data.settle(seconds(60 * 60), RULES, tree);

        assertThat(data.momentumSteps(RULES)).as("nobody bears its strain, so it never ran").isZero();
    }

    @Test
    void distil_givenALoomLoweringAPriceAlreadyPoured_thenCreditsTheInsight()
    {
        data.addKnowledge(10);
        data.buyInsight(RULES);
        // The next costs 12, or 11.5 once a loom takes a quarter off the step
        data.distil(11.6, RULES);
        assertThat(data.getInsights()).isEqualTo(1);

        data.setUpgrades(0, true);
        data.distil(0, RULES);

        assertThat(data.getInsights()).isEqualTo(2);
        assertThat(data.getInsightProgress()).isCloseTo(0.1, within(1E-9));
    }

    @Test
    void momentum_givenProxiesGivingOutMidway_thenTheCoveredStretchKeepsItsBoost()
    {
        var tree = Map.of(ROOT, new Research(1, Constellation.ARCHIVE, ITEM, 0, 100000, 1, List.of(), 0, 0, 0, 20, List.of(), List.of()));
        var proxy = UUID.randomUUID();
        data.attune(1);
        data.reportProxies(Map.of(proxy, 100000D));
        data.reveal(ROOT, RULES, tree);
        data.toggleActive(ROOT);
        data.settle(seconds(15 * 60), RULES, tree);
        assertThat(data.momentumSteps(RULES)).isEqualTo(1);
        double before = data.getProgress().get(ROOT);

        // The proxy bears 10 more seconds of a 20 second settle, all of them at the step already built
        data.reportProxies(Map.of(proxy, 10D));
        data.settle(seconds(15 * 60 + 20), RULES, tree);

        assertThat(data.getProgress().get(ROOT) - before).isCloseTo(10 * 0.1 * 1.1, within(1E-6));
    }

    @Test
    void codec_keepsMomentum()
    {
        var tree = longTree();
        data.reveal(ROOT, RULES, tree);
        data.toggleActive(ROOT);
        data.settle(seconds(20 * 60), RULES, tree);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.momentumSteps(RULES)).isEqualTo(1);
    }

    @Test
    void cap_givenMoreColumnsThanTheArchivesAllow_thenCountsOnlyTheLimitTheDeepestSets()
    {
        var deeper = Identifier.fromNamespaceAndPath("voidheart", "deeper");
        var tree = Map.of(ROOT, research(1, 10, List.of(), 0, 40).limitingColumns(8),
                deeper, research(1, 10, List.of(ROOT), 0, 70).limitingColumns(16));
        data.setColumns(40);

        data.grant(ROOT);
        assertThat(data.countedColumns(RULES, tree)).isEqualTo(8);
        assertThat(data.cap(RULES, tree)).isEqualTo(30 + 8 * 40);

        data.grant(deeper);
        assertThat(data.countedColumns(RULES, tree)).isEqualTo(16);
        assertThat(data.cap(RULES, tree)).isEqualTo(30 + 16 * 70);
    }

    @Test
    void cap_givenTheConfigSetsALimit_thenItReplacesTheArchives()
    {
        var rules = new KnowledgeRules(0.1, 30, 10, 0.2, 0.25, 12, 10, 3, 2, 0.1, 0.5, 4, KnowledgeRules.Pace.DEFAULT, 20);
        var tree = Map.of(ROOT, research(1, 10, List.of(), 0, 40).limitingColumns(8));
        data.grant(ROOT);
        data.setColumns(40);

        assertThat(data.countedColumns(rules, tree)).isEqualTo(20);
    }

    @Test
    void feed_givenFullPool_thenRefusesWithoutSpendingTheItem()
    {
        data.addKnowledge(30);

        assertThat(data.feed(ITEM, 10, 30)).isEqualTo(Feed.FULL);

        assertThat(data.yieldOf(ITEM, 10)).isEqualTo(10);
    }

    @Test
    void feed_nearTheCap_thenClampsToIt()
    {
        data.addKnowledge(25);

        assertThat(data.feed(ITEM, 10, 30)).isEqualTo(Feed.ACCEPTED);

        assertThat(data.getKnowledge()).isEqualTo(30);
    }

    @Test
    void rate_addsTheBonusesOfCompletedResearch()
    {
        assertThat(data.rate(RULES, TREE)).isEqualTo(0.1);

        data.grant(CHILD);

        assertThat(data.rate(RULES, TREE)).isCloseTo(0.5, within(1E-9));
    }

    private static final UUID PROXY = new UUID(0, 7);

    private static Map<Identifier, Research> strainedTree(int strain)
    {
        return Map.of(ROOT, new Research(1, Constellation.ARCHIVE, ITEM, 1, 10, 1, List.of(), 0, 70, 0.05, strain, List.of(), List.of()));
    }

    private void startStrained(Map<Identifier, Research> tree)
    {
        data.addInsights(1);
        data.reveal(ROOT, RULES, tree);
        data.addKnowledge(20);
        data.toggleActive(ROOT);
    }

    @Test
    void settle_givenStrainBeyondTolerance_thenResearchWaitsWhileKnowledgeGathers()
    {
        var tree = strainedTree(20);
        data.attune(1);
        startStrained(tree);

        assertThat(data.isStrained(RULES, tree)).isTrue();
        data.settle(seconds(10), RULES, tree);

        assertThat(data.getProgress().getOrDefault(ROOT, 0D)).isZero();
        assertThat(data.getKnowledge()).isCloseTo(21, within(1E-9));
    }

    @Test
    void settle_givenProxyBearingTheRest_thenResearchRunsAndWearsIt()
    {
        var tree = strainedTree(20);
        data.attune(1);
        data.reportProxies(Map.of(PROXY, 100D));
        startStrained(tree);

        assertThat(data.isStrained(RULES, tree)).isFalse();
        assertThat(data.settle(seconds(10), RULES, tree)).contains(ROOT);

        // Done once 10 is poured at its burn of 1 and the 0.1 gathered on top
        assertThat(data.getProxies().get(PROXY)).isCloseTo(100 - 10 / 1.1, within(1E-9));
    }

    @Test
    void settle_givenProxyGivingOut_thenResearchPausesWhereItWas()
    {
        var tree = strainedTree(20);
        data.attune(1);
        data.reportProxies(Map.of(PROXY, 4D));
        startStrained(tree);

        assertThat(data.settle(seconds(10), RULES, tree)).isEmpty();

        assertThat(data.getProgress().get(ROOT)).isCloseTo(4.4, within(1E-9));
        assertThat(data.getProxies().get(PROXY)).isZero();
        assertThat(data.isStrained(RULES, tree)).isTrue();
    }

    @Test
    void settle_givenStrainWithinTolerance_thenProxiesRest()
    {
        var tree = strainedTree(20);
        data.attune(2);
        data.reportProxies(Map.of(PROXY, 100D));
        startStrained(tree);

        data.settle(seconds(10), RULES, tree);

        assertThat(data.getProxies().get(PROXY)).isEqualTo(100);
    }

    @Test
    void reportProxies_keepsTheWearAppliedSinceTheyWereSeen()
    {
        data.reportProxies(Map.of(PROXY, 100D));
        var tree = strainedTree(20);
        data.attune(1);
        startStrained(tree);
        data.settle(seconds(5), RULES, tree);

        var left = data.reportProxies(Map.of(PROXY, 100D, new UUID(0, 8), 50D));

        assertThat(left.get(PROXY)).isCloseTo(95, within(1E-9));
        assertThat(left.get(new UUID(0, 8))).isEqualTo(50);
    }

    @Test
    void attune_onlyRises()
    {
        assertThat(data.attune(2)).isTrue();
        assertThat(data.attune(1)).isFalse();
        assertThat(data.attune(Strain.MAX_ATTUNEMENT + 1)).isFalse();
        assertThat(data.getAttunement()).isEqualTo(2);
    }

    @Test
    void rate_countsCogitantsUpToTheLimitOnceResearched()
    {
        var tree = strainedTree(0);
        data.setUpgrades(20, false);
        assertThat(data.rate(RULES, tree)).isEqualTo(0.1);

        data.grant(ROOT);

        assertThat(data.rate(RULES, tree)).isCloseTo(0.1 + 12 * 0.05, within(1E-9));
    }

    @Test
    void insightCost_givenLoom_thenClimbsAQuarterSlower()
    {
        data.addKnowledge(10 + 12);
        data.buyInsight(RULES);
        data.buyInsight(RULES);
        data.setUpgrades(0, true);

        assertThat(data.insightCost(RULES)).isCloseTo(10 * (1 + 0.15 * 2), within(1E-9));
    }

    @Test
    void insightCost_givenArchiveAndLoom_thenBothDiscountTheStep()
    {
        data.distil(36, RULES); // Three insights at 10, 12 and 14
        assertThat(data.insightCost(RULES)).isCloseTo(16, within(1E-9));

        data.grant(PlayerKnowledge.BOUNDLESS_ARCHIVE);
        assertThat(data.insightCost(RULES)).isCloseTo(14.5, within(1E-9));

        data.setUpgrades(0, true);
        assertThat(data.insightCost(RULES)).isCloseTo(13, within(1E-9));

        data.setUpgrades(0, false);
        assertThat(data.insightCost(RULES)).isCloseTo(14.5, within(1E-9));
    }

    @Test
    void bind_toAnotherRepository_thenForgetsWhatStoodAroundIt()
    {
        data.setUpgrades(3, true);
        data.reportProxies(Map.of(PROXY, 10D));

        data.bind(Optional.empty());

        assertThat(data.getCogitants()).isZero();
        assertThat(data.hasLoom()).isFalse();
        assertThat(data.getProxies()).isEmpty();
    }

    @Test
    void codec_keepsAttunementUpgradesAndProxies()
    {
        data.attune(2);
        data.setUpgrades(4, true);
        data.reportProxies(Map.of(PROXY, 12.5));
        data.settle(seconds(60), RULES, TREE);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.getAttunement()).isEqualTo(2);
        assertThat(loaded.getCogitants()).isEqualTo(4);
        assertThat(loaded.hasLoom()).isTrue();
        assertThat(loaded.getProxies()).containsEntry(PROXY, 12.5);
        assertThat(loaded.getInsightTrickle()).isCloseTo(data.getInsightTrickle(), within(1E-9)).isGreaterThan(0);
    }

    @Test
    void codec_keepsBlueprintsBesideTheOtherFields()
    {
        var blueprint = Identifier.fromNamespaceAndPath("voidheart", "design");
        data.learnBlueprint(blueprint);
        data.attune(3);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.getBlueprints()).containsExactly(blueprint);
        assertThat(loaded.getAttunement()).isEqualTo(3);
    }

    @Test
    void discover_onlyTheFirstTimeAndKeptWhenSaved()
    {
        var ghoul = Identifier.fromNamespaceAndPath("voidheart", "void_ghoul");

        assertThat(data.discover(ghoul)).isTrue();
        assertThat(data.discover(ghoul)).isFalse();

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertThat(loaded.getDiscovered()).containsExactly(ghoul);
        assertThat(loaded.discover(ghoul)).isFalse();

        loaded.forgetDiscoveries();
        assertThat(loaded.discover(ghoul)).isTrue();
    }

    @Test
    void reveal_givenABlueprintResearch_thenOnlyOnceTheBlueprintIsKnown()
    {
        var blueprint = Identifier.fromNamespaceAndPath("voidheart", "design");
        var hidden = Identifier.fromNamespaceAndPath("voidheart", "hidden");
        var tree = Map.of(ROOT, TREE.get(ROOT), hidden, new Research(1, Constellation.ARTIFICES, ITEM, 0, 10, 1, List.of(), 0, 0, 0, 0, List.of(), List.of(), List.of(),
                Optional.of(blueprint)));

        assertThat(data.reveal(hidden, RULES, tree)).isFalse();
        assertThat(data.learnBlueprint(blueprint)).isTrue();
        assertThat(data.learnBlueprint(blueprint)).isFalse();
        assertThat(data.reveal(hidden, RULES, tree)).isTrue();
    }

    @Test
    void reveal_givenClues_thenOnlyANoticedClueAllowsSpendingInsights()
    {
        var clue = item("clue");
        var otherClue = item("other_clue");
        var research = research(2, 10, List.of(ROOT), 0, 0).guided(new Research.Guide(false, 0, List.of(otherClue, clue)));
        var tree = Map.of(CHILD, research);
        data.addInsights(2);
        data.notice(ITEM);
        data.discover(otherClue);

        data.grant(ROOT);

        assertThat(research.isInSight(data.getCompleted(), data.getBlueprints())).isTrue();
        assertThat(data.isDiscoverable(research)).isFalse();
        assertThat(data.reveal(CHILD, RULES, tree)).isFalse();
        assertThat(data.getInsights()).isEqualTo(2);
        assertThat(data.getRevealed()).doesNotContain(CHILD);

        assertThat(data.notice(clue)).isTrue();
        assertThat(data.notice(clue)).isFalse();
        assertThat(data.isDiscoverable(research)).isTrue();
        assertThat(data.reveal(CHILD, RULES, tree)).isTrue();
        assertThat(data.getInsights()).isZero();
    }

    @Test
    void discoverable_givenClue_thenDoesNotBypassPrerequisitesOrBlueprint()
    {
        var gate = item("hidden_gate");
        var blueprint = item("design");
        var clue = item("clue");
        var research = new Research(1, Constellation.ARTIFICES, ITEM, 2, 10, 1, List.of(ROOT), 0, 0, 0, 0, List.of(), List.of(),
                List.of(gate), Optional.of(blueprint)).guided(new Research.Guide(false, 0, List.of(clue)));
        var noticed = Set.of(clue);

        assertThat(research.isDiscoverable(Set.of(gate), Set.of(blueprint), noticed)).as("missing adjacent research").isFalse();
        assertThat(research.isDiscoverable(Set.of(ROOT), Set.of(blueprint), noticed)).as("missing hidden prerequisite").isFalse();
        assertThat(research.isDiscoverable(Set.of(ROOT, gate), Set.of(), noticed)).as("missing blueprint").isFalse();
        assertThat(research.isDiscoverable(Set.of(ROOT, gate), Set.of(blueprint), noticed)).isTrue();
    }

    @Test
    void codec_keepsHeldCluesSeparateFromDiscoveries()
    {
        var clue = item("clue");
        var discovery = item("visited");
        data.notice(clue);
        data.discover(discovery);

        var saved = PlayerKnowledge.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerKnowledge.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.getNoticed()).containsExactly(clue);
        assertThat(loaded.getDiscovered()).containsExactly(discovery);
        loaded.forgetDiscoveries();
        assertThat(loaded.getNoticed()).containsExactly(clue);
    }

    @Test
    void settle_givenThreeProxies_thenTheyMakeNineInsightsInTwoHours()
    {
        data.reportProxies(Map.of(new UUID(0, 1), 100D, new UUID(0, 2), 100D, new UUID(0, 3), 100D));
        int before = thought();

        data.settle(seconds(7200), RULES, TREE);

        assertThat(thought() - before).isEqualTo(9);
    }

    @Test
    void settle_givenMoreProxiesThanCount_thenOnlyThreeThink()
    {
        data.reportProxies(Map.of(new UUID(0, 1), 100D, new UUID(0, 2), 100D, new UUID(0, 3), 100D, new UUID(0, 4), 100D));
        int before = thought();

        data.settle(seconds(7200), RULES, TREE);

        assertThat(thought() - before).isEqualTo(9);
    }

    @Test
    void settle_cutIntoPieces_thenProxiesKeepTheirPartialInsight()
    {
        data.reportProxies(Map.of(PROXY, 100D));
        int before = thought();
        for (int minute = 1; minute <= 60; minute++)
            data.settle(seconds(minute * 60), RULES, TREE);

        assertThat(thought() - before).isEqualTo(1);
        assertThat(data.getInsightTrickle()).isCloseTo(0.5, within(1E-9));
    }

    @Test
    void settle_givenWornOutProxy_thenItThinksNoMore()
    {
        data.reportProxies(Map.of(PROXY, 0D));
        int before = thought();

        data.settle(seconds(3600), RULES, TREE);

        assertThat(thought()).isEqualTo(before);
    }
}
