package net.voxelindustry.voidheart.common.content.armillary;

import com.mojang.serialization.JavaOps;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ArmillaryChartTest
{
    private static final ArmillaryChart.Rules RULES = new ArmillaryChart.Rules(10, 100, 3, 500, 40, 200, 300, 300);

    /** Never scans, so bubbles can fade without new ones taking their place. */
    private static final ArmillaryChart.Rules NO_SCANS = new ArmillaryChart.Rules(Integer.MAX_VALUE, Integer.MAX_VALUE, 3, 500, 40, 200, 300, 300);
    // Grows with the number of themes: each one more is another to wait through
    private static final int LONGEST_THEME_WAIT = 60;

    private static final int FULL = ArmillaryDepths.STRATA_REACH;

    private final RandomSource random = RandomSource.create(42);

    private void tick(ArmillaryChart chart, int ticks)
    {
        for (int tick = 0; tick < ticks; tick++)
            chart.tick(RULES, random, FULL);
    }

    private VoidBubble found(ArmillaryChart chart)
    {
        var bubble = chart.find(RULES, random, FULL);
        assertThat(chart.bubbles()).contains(bubble);
        return bubble;
    }

    @Test
    void finds_firstBubbleEarly_thenOnePerScan()
    {
        var chart = new ArmillaryChart();
        tick(chart, 9);
        assertThat(chart.bubbles()).isEmpty();

        chart.tick(RULES, random, FULL);
        assertThat(chart.bubbles()).hasSize(1);

        tick(chart, 99);
        assertThat(chart.bubbles()).hasSize(1);
        chart.tick(RULES, random, FULL);
        assertThat(chart.bubbles()).hasSize(2);
    }

    @Test
    void finds_onlyAsDeepAsItReaches()
    {
        var chart = new ArmillaryChart();
        for (int reach = 1; reach <= DungeonAddress.MAX_DIFFICULTY; reach++)
        {
            var depths = new HashSet<Integer>();
            for (int find = 0; find < 300; find++)
                depths.add(chart.find(RULES, random, reach).difficulty());
            assertThat(depths).as("reach %s", reach).hasSize(reach).contains(1, reach);
        }
        var depths = new HashSet<Integer>();
        for (int find = 0; find < 300; find++)
            depths.add(chart.find(RULES, random, FULL).difficulty());
        assertThat(depths).containsExactlyInAnyOrder(1, 2, 3, 4, 5);
    }

    /**
     * The deepest depth it reaches is the one to open bubbles in, so it turns up about as often as the shallows until the strata is felt.
     */
    @Test
    void theDepthBeingWorked_turnsUpOften()
    {
        for (int reach = 2; reach <= DungeonAddress.MAX_DIFFICULTY; reach++)
        {
            var weights = ArmillaryChart.reachableWeights(reach);
            int total = Arrays.stream(weights).sum();
            assertThat(weights[reach - 1] / (float) total).as("reach %s", reach).isGreaterThan(0.2F);
        }
        assertThat(ArmillaryChart.reachableWeights(FULL)).containsExactly(35, 28, 20, 12, 5);
    }

    @Test
    void findsOnlyDungeonsThatExist_includingEveryTheme()
    {
        var chart = new ArmillaryChart();
        var themes = new HashSet<DungeonTheme>();
        for (int bubble = 0; bubble < 500; bubble++)
        {
            var found = chart.find(RULES, random, FULL);
            assertThat(found.theme().comesIn(found.size())).as("%s", found).isTrue();
            themes.add(found.theme());
        }
        assertThat(themes).containsExactlyInAnyOrder(DungeonTheme.values());
    }

    @Test
    void neverFindsTheSameThemeTwiceInARow()
    {
        var chart = new ArmillaryChart();
        DungeonTheme last = null;
        for (int bubble = 0; bubble < 2000; bubble++)
        {
            var theme = chart.find(RULES, random, FULL).theme();
            assertThat(theme).as("find %s", bubble).isNotEqualTo(last);
            last = theme;
        }
    }

    /**
     * A theme long unseen grows likelier with every find, so none is left out for long. The longest waits are the themes that skip small bubbles.
     */
    @Test
    void longUnseenThemes_growLikelier()
    {
        var chart = new ArmillaryChart();
        var lastSeen = new EnumMap<DungeonTheme, Integer>(DungeonTheme.class);
        int longestWait = 0;
        for (int find = 0; find < 2000; find++)
        {
            var theme = chart.find(RULES, random, FULL).theme();
            longestWait = Math.max(longestWait, find - lastSeen.getOrDefault(theme, 0));
            lastSeen.put(theme, find);
        }
        System.out.println("Longest wait for a theme: " + longestWait + " finds");
        assertThat(longestWait).isLessThanOrEqualTo(LONGEST_THEME_WAIT);
    }

    @Test
    void themeDraw_justFoundStartsOver_andTheLongUnseenWeighMost()
    {
        var themes = List.of(DungeonTheme.CATHEDRAL, DungeonTheme.FOUNDRY, DungeonTheme.PALACE);
        var lastFound = Map.of(DungeonTheme.CATHEDRAL, 9, DungeonTheme.FOUNDRY, 8, DungeonTheme.PALACE, 2);
        var counts = new EnumMap<DungeonTheme, Integer>(DungeonTheme.class);
        for (int draw = 0; draw < 9000; draw++)
            counts.merge(ThemeDraw.pick(themes, lastFound, 10, random), 1, Integer::sum);

        assertThat(counts).doesNotContainKey(DungeonTheme.CATHEDRAL);
        // Foundry two finds back weighs 2, Palace eight finds back weighs 8
        assertThat(counts.get(DungeonTheme.PALACE)).isBetween(6800, 7600);
        assertThat(counts.get(DungeonTheme.FOUNDRY)).isBetween(1400, 2200);
    }

    @Test
    void themeDraw_whenOnlyTheLastThemeFits_stillFindsIt()
    {
        var themes = List.of(DungeonTheme.GLASSED);
        assertThat(ThemeDraw.pick(themes, Map.of(DungeonTheme.GLASSED, 3), 4, random)).isEqualTo(DungeonTheme.GLASSED);
    }

    @Test
    void savedChart_remembersTheThemesItFound_afterTheirBubblesFaded()
    {
        var chart = new ArmillaryChart();
        for (int find = 0; find < 5; find++)
            chart.find(RULES, random, FULL);
        var last = chart.bubbles().getLast().theme();
        for (int tick = 0; tick <= RULES.fadeTicks(); tick++)
            chart.tick(NO_SCANS, random, FULL);
        assertThat(chart.bubbles()).isEmpty();

        var encoded = (Map<?, ?>) ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, chart).getOrThrow();
        assertThat((Map<?, ?>) encoded.get("theme_found")).isNotEmpty();
        var decoded = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, encoded).getOrThrow();
        var reencoded = (Map<?, ?>) ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, decoded).getOrThrow();
        assertThat(reencoded.get("theme_found")).isEqualTo(encoded.get("theme_found"));

        for (int find = 0; find < 50; find++)
        {
            var copy = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, encoded).getOrThrow();
            assertThat(copy.find(RULES, random, FULL).theme()).isNotEqualTo(last);
        }
    }

    @Test
    void chartSavedBeforeThemesWereRemembered_recallsThemFromItsBubbles()
    {
        var chart = new ArmillaryChart();
        for (int find = 0; find < 5; find++)
            chart.find(RULES, random, FULL);
        var last = chart.bubbles().getLast().theme();

        var legacy = new HashMap<Object, Object>((Map<?, ?>) ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, chart).getOrThrow());
        legacy.remove("theme_found");
        for (int find = 0; find < 50; find++)
        {
            var copy = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, legacy).getOrThrow();
            assertThat(copy.find(RULES, random, FULL).theme()).isNotEqualTo(last);
        }
    }

    @Test
    void stopsFinding_onceTheChartIsFull()
    {
        var chart = new ArmillaryChart();
        tick(chart, 400);
        assertThat(chart.bubbles()).hasSize(RULES.maxBubbles());
    }

    @Test
    void untargetedBubbles_fade()
    {
        var chart = new ArmillaryChart();
        found(chart);
        tick(chart, RULES.fadeTicks() + 1);

        assertThat(chart.bubbles().stream().filter(bubble -> bubble.foundAt() == 0)).isEmpty();
    }

    @Test
    void targetedBubble_neverFades_andIsReachedInItsSearchTime()
    {
        var chart = new ArmillaryChart();
        var bubble = found(chart);
        assertThat(chart.target(bubble.id(), RULES, random)).isTrue();
        assertThat(chart.getPhase()).isEqualTo(ArmillaryChart.Phase.SEARCHING);

        int duration = ArmillaryChart.searchDuration(bubble.difficulty(), RULES);
        for (int tick = 1; tick < duration; tick++)
            assertThat(chart.tick(RULES, random, FULL)).isNotEqualTo(ArmillaryChart.Event.REACHED);
        assertThat(chart.tick(RULES, random, FULL)).isEqualTo(ArmillaryChart.Event.REACHED);
        assertThat(chart.getPhase()).isEqualTo(ArmillaryChart.Phase.REACHED);

        tick(chart, RULES.fadeTicks() * 2);
        assertThat(chart.target()).isNotNull();
    }

    @Test
    void searchTime_growsWithDepth()
    {
        assertThat(ArmillaryChart.searchDuration(1, RULES)).isEqualTo(RULES.minSearchTicks());
        assertThat(ArmillaryChart.searchDuration(5, RULES)).isEqualTo(RULES.maxSearchTicks());
        assertThat(ArmillaryChart.searchDuration(3, RULES)).isBetween(RULES.minSearchTicks(), RULES.maxSearchTicks());
    }

    @Test
    void retargeting_discardsProgress_andLetsTheLastBubbleFade()
    {
        var chart = new ArmillaryChart();
        var first = found(chart);
        var second = found(chart);
        chart.target(first.id(), RULES, random);
        tick(chart, 5);
        assertThat(chart.getSearchTicks()).isEqualTo(5);

        assertThat(chart.target(second.id(), RULES, random)).isTrue();
        assertThat(chart.getSearchTicks()).isZero();
        assertThat(chart.getTargetId()).isEqualTo(second.id());
        assertThat(chart.bubble(first.id()).fadeAt()).isNotEqualTo(VoidBubble.NEVER);
    }

    @Test
    void cannotConnect_beforeReaching()
    {
        var chart = new ArmillaryChart();
        chart.target(found(chart).id(), RULES, random);

        assertThat(chart.connect()).isFalse();
        assertThat(chart.getPhase()).isEqualTo(ArmillaryChart.Phase.SEARCHING);
    }

    @Test
    void whileConnected_targetCannotChange_andClosingSpendsTheBubble()
    {
        var chart = new ArmillaryChart();
        var bubble = found(chart);
        var other = found(chart);
        chart.target(bubble.id(), RULES, random);
        chart.advanceSearch(1);
        assertThat(chart.connect()).isTrue();

        assertThat(chart.target(other.id(), RULES, random)).isFalse();
        assertThat(chart.abandon(RULES)).isFalse();
        tick(chart, RULES.fadeTicks() * 2);
        assertThat(chart.target()).isNotNull();

        chart.connectionClosed();
        assertThat(chart.getPhase()).isEqualTo(ArmillaryChart.Phase.SCANNING);
        assertThat(chart.bubble(bubble.id()).broken()).isTrue();
        assertThat(chart.target(bubble.id(), RULES, random)).isFalse();

        tick(chart, ArmillaryChart.RUIN_TICKS);
        assertThat(chart.bubble(bubble.id())).isNull();
    }

    @Test
    void brokenBubble_leavesRoomForANewOne()
    {
        var chart = new ArmillaryChart();
        tick(chart, 400);
        assertThat(chart.liveBubbles()).isEqualTo(RULES.maxBubbles());

        chart.target(chart.bubbles().getFirst().id(), RULES, random);
        chart.advanceSearch(1);
        chart.connect();
        chart.connectionClosed();
        assertThat(chart.liveBubbles()).isEqualTo(RULES.maxBubbles() - 1);

        tick(chart, RULES.scanTicks());
        assertThat(chart.liveBubbles()).isEqualTo(RULES.maxBubbles());
    }

    @Test
    void savedChart_comesBackTheSame()
    {
        var chart = new ArmillaryChart();
        var bubble = found(chart);
        chart.target(bubble.id(), RULES, random);
        tick(chart, 7);

        var encoded = ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, chart).getOrThrow();
        var decoded = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, encoded).getOrThrow();

        assertThat(decoded.bubbles()).isEqualTo(chart.bubbles());
        assertThat(decoded.getTargetId()).isEqualTo(bubble.id());
        assertThat(decoded.getPhase()).isEqualTo(ArmillaryChart.Phase.SEARCHING);
        assertThat(decoded.getSearchTicks()).isEqualTo(7);
        assertThat(decoded.age()).isEqualTo(chart.age());
    }

    @Test
    void savedChart_withATargetThatIsGone_fallsBackToScanning()
    {
        var chart = new ArmillaryChart();
        chart.target(found(chart).id(), RULES, random);

        var saved = new HashMap<Object, Object>((Map<?, ?>) ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, chart).getOrThrow());
        saved.put("target", 999);

        var decoded = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, (Object) saved).getOrThrow();
        assertThat(decoded.getPhase()).isEqualTo(ArmillaryChart.Phase.SCANNING);
        assertThat(decoded.target()).isNull();
    }

    @Test
    void bubblesLieInsideTheirDepthBand()
    {
        var chart = new ArmillaryChart();
        for (int index = 0; index < 500; index++)
        {
            var bubble = chart.find(RULES, random, FULL);
            assertThat(bubble.y()).isBetween(VoidBubble.bandY(bubble.difficulty() - 1), VoidBubble.bandY(bubble.difficulty()));
            assertThat(bubble.y() + bubble.radius()).as("clear of the strata").isLessThan(ArmillaryChart.STRATA_TOP);
            assertThat(bubble.x()).isBetween(0F, 1F);
            assertThat(bubble.openCost()).isEqualTo(bubble.difficulty());
        }
    }

    @Test
    void strata_isSearchedForLikeABubble_andLandsSomewhereNewEachTime()
    {
        var chart = new ArmillaryChart();
        assertThat(chart.target(ArmillaryChart.STRATA, RULES, random)).isTrue();
        assertThat(chart.targetsStrata()).isTrue();
        assertThat(chart.target()).isNull();
        assertThat(chart.getSearchDuration()).isEqualTo(RULES.strataSearchTicks());
        var first = chart.getStrata();
        assertThat(first).isNotNull();
        assertThat(first.x()).isBetween(0F, 1F);

        for (int tick = 1; tick < RULES.strataSearchTicks(); tick++)
            assertThat(chart.tick(RULES, random, FULL)).isNotEqualTo(ArmillaryChart.Event.REACHED);
        assertThat(chart.tick(RULES, random, FULL)).isEqualTo(ArmillaryChart.Event.REACHED);
        assertThat(chart.connect()).isTrue();
        assertThat(chart.target(ArmillaryChart.STRATA, RULES, random)).as("held while connected").isFalse();

        chart.connectionClosed();
        assertThat(chart.getPhase()).isEqualTo(ArmillaryChart.Phase.SCANNING);
        assertThat(chart.getStrata()).isNull();

        chart.target(ArmillaryChart.STRATA, RULES, random);
        assertThat(chart.getStrata()).isNotEqualTo(first);
    }

    @Test
    void reachingForABubble_letsGoOfTheStrata_andTheOtherWayRound()
    {
        var chart = new ArmillaryChart();
        var bubble = found(chart);
        chart.target(ArmillaryChart.STRATA, RULES, random);

        assertThat(chart.target(bubble.id(), RULES, random)).isTrue();
        assertThat(chart.getStrata()).isNull();
        assertThat(chart.target(ArmillaryChart.STRATA, RULES, random)).isTrue();
        assertThat(chart.bubble(bubble.id()).fadeAt()).isNotEqualTo(VoidBubble.NEVER);

        assertThat(chart.abandon(RULES)).isTrue();
        assertThat(chart.targetsStrata()).isFalse();
        assertThat(chart.getStrata()).isNull();
    }

    @Test
    void savedChart_keepsWhereTheStrataWasReached()
    {
        var chart = new ArmillaryChart();
        chart.target(ArmillaryChart.STRATA, RULES, random);
        chart.advanceSearch(1);
        chart.connect();

        var encoded = ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, chart).getOrThrow();
        var decoded = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, encoded).getOrThrow();
        assertThat(decoded.targetsStrata()).isTrue();
        assertThat(decoded.getPhase()).isEqualTo(ArmillaryChart.Phase.CONNECTED);
        assertThat(decoded.getStrata()).isEqualTo(chart.getStrata());
    }

    @Test
    void savedChart_reachingForTheStrataWithoutAPoint_fallsBackToScanning()
    {
        var chart = new ArmillaryChart();
        chart.target(ArmillaryChart.STRATA, RULES, random);

        var saved = new HashMap<Object, Object>((Map<?, ?>) ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, chart).getOrThrow());
        saved.remove("strata");

        var decoded = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, (Object) saved).getOrThrow();
        assertThat(decoded.getPhase()).isEqualTo(ArmillaryChart.Phase.SCANNING);
        assertThat(decoded.targetsStrata()).isFalse();
    }
    @Test
    void shores_areSearchedForInTheirOwnTime_andNeverLandOnTheSealedDominion()
    {
        for (int attempt = 0; attempt < 200; attempt++)
        {
            var chart = new ArmillaryChart();
            assertThat(chart.target(ArmillaryChart.SHORES, RULES, random)).isTrue();
            assertThat(chart.targetsShores()).isTrue();
            assertThat(chart.targetsDeep()).isTrue();
            assertThat(chart.targetsStrata()).isFalse();
            assertThat(chart.getSearchDuration()).isEqualTo(RULES.shoresSearchTicks());

            var point = chart.getShores();
            assertThat(point).isNotNull();
            assertThat(point.dominion()).isBetween(0, ShoresLanding.SEALED - 1);
            assertThat(point.x()).isBetween(ArmillaryChart.SHORES_STRAND_WEST, ArmillaryChart.SHORES_STRAND_EAST);
        }
    }

    @Test
    void shores_areHeldWhileConnected_andForgottenOnceTheWayCloses()
    {
        var chart = new ArmillaryChart();
        chart.target(ArmillaryChart.SHORES, RULES, random);
        for (int tick = 1; tick < RULES.shoresSearchTicks(); tick++)
            assertThat(chart.tick(RULES, random, FULL)).isNotEqualTo(ArmillaryChart.Event.REACHED);
        assertThat(chart.tick(RULES, random, FULL)).isEqualTo(ArmillaryChart.Event.REACHED);
        assertThat(chart.connect()).isTrue();
        assertThat(chart.target(ArmillaryChart.SHORES, RULES, random)).as("held while connected").isFalse();
        assertThat(chart.target(ArmillaryChart.STRATA, RULES, random)).as("held while connected").isFalse();

        chart.connectionClosed();
        assertThat(chart.getPhase()).isEqualTo(ArmillaryChart.Phase.SCANNING);
        assertThat(chart.getShores()).isNull();
    }

    @Test
    void reachingForTheStrata_letsGoOfTheShores_andTheOtherWayRound()
    {
        var chart = new ArmillaryChart();
        chart.target(ArmillaryChart.SHORES, RULES, random);

        assertThat(chart.target(ArmillaryChart.STRATA, RULES, random)).isTrue();
        assertThat(chart.getShores()).isNull();
        assertThat(chart.targetsShores()).isFalse();
        assertThat(chart.target(ArmillaryChart.SHORES, RULES, random)).isTrue();
        assertThat(chart.getStrata()).isNull();

        assertThat(chart.abandon(RULES)).isTrue();
        assertThat(chart.targetsShores()).isFalse();
        assertThat(chart.getShores()).isNull();
    }

    @Test
    void savedChart_keepsWhereTheShoresWereReached()
    {
        var chart = new ArmillaryChart();
        chart.target(ArmillaryChart.SHORES, RULES, random);
        chart.advanceSearch(1);
        chart.connect();

        var encoded = ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, chart).getOrThrow();
        var decoded = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, encoded).getOrThrow();
        assertThat(decoded.targetsShores()).isTrue();
        assertThat(decoded.getPhase()).isEqualTo(ArmillaryChart.Phase.CONNECTED);
        assertThat(decoded.getShores()).isEqualTo(chart.getShores());
    }

    @Test
    void savedChart_reachingForTheShoresWithoutAPoint_fallsBackToScanning()
    {
        var chart = new ArmillaryChart();
        chart.target(ArmillaryChart.SHORES, RULES, random);

        var saved = new HashMap<Object, Object>((Map<?, ?>) ArmillaryChart.CODEC.encodeStart(JavaOps.INSTANCE, chart).getOrThrow());
        saved.remove("shores");

        var decoded = ArmillaryChart.CODEC.parse(JavaOps.INSTANCE, (Object) saved).getOrThrow();
        assertThat(decoded.getPhase()).isEqualTo(ArmillaryChart.Phase.SCANNING);
        assertThat(decoded.targetsShores()).isFalse();
    }
}
