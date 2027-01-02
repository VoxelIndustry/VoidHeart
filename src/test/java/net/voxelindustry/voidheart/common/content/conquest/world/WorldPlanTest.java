package net.voxelindustry.voidheart.common.content.conquest.world;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WorldPlanTest
{
    private static final List<WorldPlan> PLANS = plans();

    private static List<WorldPlan> plans()
    {
        var plans = new ArrayList<WorldPlan>();
        for (var size : WorldSize.values())
            for (var land : Land.values())
                for (var people : People.values())
                    plans.add(WorldPlan.of(WorldSpec.of(size.ordinal() * 100L + land.ordinal() * 10L + people.ordinal(), size, land, people)));
        return plans;
    }

    @Test
    void of_givenTheSameSpec_thenTheSameWorld()
    {
        for (var plan : PLANS.subList(0, 30))
        {
            var again = WorldPlan.of(plan.spec());

            assertThat(again.territories()).isEqualTo(plan.territories());
            assertThat(again.landing()).isEqualTo(plan.landing());
            assertThat(again.capital()).isEqualTo(plan.capital());
        }
    }

    @Test
    void of_givenAnySpec_thenEachTerritoryIsWholeAndHoldsItsSeat()
    {
        for (var plan : PLANS)
        {
            assertThat(plan.size()).isEqualTo(plan.spec().size().territories);
            for (var territory : plan.territories())
            {
                assertThat(plan.owner(territory.x(), territory.z())).isEqualTo(territory.index());
                assertThat(reached(plan, territory)).as("%s of %s", territory, plan.spec()).isEqualTo(territory.cells());
            }
        }
    }

    private static int reached(WorldPlan plan, Territory territory)
    {
        var seen = new boolean[plan.span()][plan.span()];
        var open = new ArrayDeque<int[]>();
        open.add(new int[] { territory.x(), territory.z() });
        seen[territory.x()][territory.z()] = true;
        int reached = 0;
        while (!open.isEmpty())
        {
            var at = open.poll();
            reached++;
            for (var step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            {
                int x = at[0] + step[0];
                int z = at[1] + step[1];
                if (plan.owner(x, z) != territory.index() || seen[x][z])
                    continue;
                seen[x][z] = true;
                open.add(new int[] { x, z });
            }
        }
        return reached;
    }

    @Test
    void of_givenAnySpec_thenEveryTerritoryCanBeReachedAndBordersGoBothWays()
    {
        for (var plan : PLANS)
        {
            for (var territory : plan.territories())
            {
                assertThat(plan.steps(plan.landing(), territory.index())).isNotNegative();
                for (int near : territory.neighbours())
                    assertThat(plan.territory(near).neighbours()).contains(territory.index());
            }
        }
    }

    @Test
    void of_givenAnySpec_thenTheLandingIsOnADryRimWithTheCapitalFarOff()
    {
        for (var plan : PLANS)
        {
            var landing = plan.territory(plan.landing());
            int farthest = plan.territories().stream().mapToInt(territory -> plan.steps(plan.landing(), territory.index())).max().orElseThrow();

            assertThat(landing.rim()).isTrue();
            assertThat(landing.ground()).isNotEqualTo(Ground.WATER);
            assertThat(landing.site()).isEqualTo(Site.NONE);
            assertThat(plan.territory(plan.capital()).site()).isEqualTo(Site.CAPITAL);
            assertThat(plan.steps(plan.landing(), plan.capital())).isGreaterThanOrEqualTo(Math.max(3, farthest - 1));
        }
    }

    @Test
    void of_givenAPeople_thenItsSitesStandAndNoneInTheWater()
    {
        for (var plan : PLANS)
        {
            var spec = plan.spec();
            assertThat(count(plan, Site.CITY)).isEqualTo(spec.people().cities(spec.size()));
            assertThat(count(plan, Site.SETTLEMENT)).isEqualTo(spec.people().settlements(spec.size()));
            assertThat(plan.territories()).noneMatch(territory -> territory.ground() == Ground.WATER && territory.site() != Site.NONE);
        }
    }

    private static long count(WorldPlan plan, Site site)
    {
        return plan.territories().stream().filter(territory -> territory.site() == site).count();
    }

    @Test
    void of_givenLands_thenEachIsKnownByItsGround()
    {
        assertThat(share(Land.DROWNED, Ground.WATER, Ground.MARSH)).isGreaterThan(share(Land.ARID, Ground.WATER, Ground.MARSH) + 0.2);
        assertThat(share(Land.HIGHLAND, Ground.HILLS, Ground.PASS)).isGreaterThan(share(Land.DROWNED, Ground.HILLS, Ground.PASS) + 0.2);
        assertThat(share(Land.VERDANT, Ground.FOREST)).isGreaterThan(share(Land.VOLCANIC, Ground.FOREST) + 0.2);
    }

    private static double share(Land land, Ground... grounds)
    {
        var kinds = Arrays.asList(grounds);
        return PLANS.stream().filter(plan -> plan.spec().land() == land).flatMap(plan -> plan.territories().stream())
                .mapToInt(territory -> kinds.contains(territory.ground()) ? 1 : 0).average().orElseThrow();
    }

    @Test
    void of_givenASeed_thenAsManyStrengthsAsItsSizeAndNoneItsPeopleCouldNotHave()
    {
        for (var size : WorldSize.values())
            for (long seed = 0; seed < 200; seed++)
            {
                var spec = WorldSpec.of(seed, size);

                assertThat(spec.strengths()).hasSize(size.strengths).allMatch(spec.people()::mayHave);
            }
    }
}
