package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;
import static org.assertj.core.api.Assertions.assertThat;

class ShoresIsletTowerTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L, 77, 2026 };

    @Test
    void eachEndHasASnappedTowerOnAnIsletPastIt()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (boolean west : new boolean[] { true, false })
            {
                String as = "seed " + seed + (west ? " west" : " east");
                var tower = plan.isletTower(west);
                assertThat(tower).as(as).isNotNull();
                var mooring = tower.mooring();
                assertThat(mooring.snapped()).as(as).isTrue();
                int reach = ShoresMooring.TOWER_HALF + ShoresMooring.APRON;
                if (west)
                    assertThat(mooring.x() + reach).as(as).isLessThan(ShoresTerrain.WEST);
                else
                    assertThat(mooring.x() - reach).as(as).isGreaterThanOrEqualTo(ShoresTerrain.EAST);
                // Well out in the fray, where the land has broken into islets
                assertThat(ShoresTerrain.fray(mooring.x())).as(as).isGreaterThan(0.4F);
                int dominion = west ? 0 : VoidShores.DOMINIONS - 1;
                assertThat(plan.levelling(dominion)).as(as).contains(tower);
            }
        }
    }

    @Test
    void theTowerStandsOnItsIsletAndClimbsToItsTop()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (boolean west : new boolean[] { true, false })
            {
                String as = "seed " + seed + (west ? " west" : " east");
                var mooring = plan.isletTower(west).mooring();
                for (int in = mooring.south() - ShoresMooring.APRON; in < mooring.south() + ShoresMooring.TOWER_LENGTH + ShoresMooring.APRON; in++)
                {
                    for (int x = mooring.x() - ShoresMooring.TOWER_HALF - ShoresMooring.APRON; x <= mooring.x() + ShoresMooring.TOWER_HALF + ShoresMooring.APRON; x++)
                    {
                        assertThat(ShoresTerrain.top(plan, x, -in)).as("%s at %d %d", as, x, -in).isNotEqualTo(NONE);
                        assertThat(ShoresTerrain.surface(plan, x, -in)).as("%s at %d %d", as, x, -in).isEqualTo(mooring.base());
                    }
                }
                int doorZ = -(mooring.south() + ShoresMooring.TOWER_LENGTH);
                var reached = ShoresMooringsTest.climb(mooring, mooring.x() - 1, mooring.floor(), doorZ);
                assertThat(reached).as(as).contains(ShoresMooringsTest.key(mooring.x(), mooring.deck(), mooring.chain().firstZ()));
            }
        }
    }

    @Test
    void itsChainHangsAwayIntoTheVoid()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (boolean west : new boolean[] { true, false })
            {
                String as = "seed " + seed + (west ? " west" : " east");
                var chain = plan.isletTower(west).mooring().chain();
                for (int across = -MooringChain.HALF_WIDTH; across <= MooringChain.HALF_WIDTH; across++)
                    assertThat(ShoresTerrain.top(plan, chain.x() + across, chain.lastZ())).as(as).isEqualTo(NONE);
                assertThat(chain.halves(chain.cells() - 1)).as(as).isLessThan(chain.halves(0) - 2 * 8);
                // Its last stretch runs over nothing at all
                for (int cell = chain.cells() - 10; cell < chain.cells(); cell++)
                {
                    for (int across = -MooringChain.HALF_WIDTH; across <= MooringChain.HALF_WIDTH; across++)
                        assertThat(ShoresTerrain.top(plan, chain.x() + across, chain.firstZ() + cell)).as(as).isEqualTo(NONE);
                }
            }
        }
    }

    @Test
    void nothingElseStandsWhereTheTowerDoes()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (boolean west : new boolean[] { true, false })
            {
                var tower = plan.isletTower(west);
                var mooring = tower.mooring();
                int dominion = west ? 0 : VoidShores.DOMINIONS - 1;
                for (int in = mooring.south() - ShoresMooring.APRON; in < mooring.south() + ShoresMooring.TOWER_LENGTH + ShoresMooring.APRON; in++)
                {
                    for (int x = mooring.x() - ShoresMooring.TOWER_HALF - ShoresMooring.APRON; x <= mooring.x() + ShoresMooring.TOWER_HALF + ShoresMooring.APRON; x++)
                    {
                        for (var structure : plan.structures(dominion))
                        {
                            if (structure != tower)
                                assertThat(structure.builtSpan(x, -in)).as("seed %d at %d %d", seed, x, -in).isNull();
                        }
                    }
                }
            }
        }
    }
}
