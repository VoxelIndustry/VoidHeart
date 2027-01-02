package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class RiteLookTest
{
    private static final WarLand LAND = new WarLand(WorldPlan.of(WorldSpec.of(1, WorldSize.MIDDLING, Land.VERDANT, People.FEUDAL)));

    private static RiteLook at(Aid aid, float since)
    {
        return RiteLook.of(aid, since, Math.max(0, aid.lasts - since), Aid.REST - since);
    }

    @ParameterizedTest
    @EnumSource(Aid.class)
    void aRiteFallsSpreadsThenDrawsBackAndLeavesAScar(Aid aid)
    {
        assertThat(at(aid, 0.2F).pouring()).isTrue();
        assertThat(at(aid, 0.2F).spread()).isZero();
        assertThat(at(aid, 1.5F).spread()).isBetween(0.2F, 0.8F);
        assertThat(at(aid, RiteLook.POURS + RiteLook.FALLS).pouring()).isFalse();
        assertThat(at(aid, 10).spread()).isEqualTo(1);
        assertThat(at(aid, aid.lasts - 2).spread()).isBetween(0.2F, 0.6F);
        assertThat(at(aid, aid.lasts + 1).spread()).isZero();
        assertThat(at(aid, aid.lasts + 1).scar()).isGreaterThan(0.95F);
        assertThat(at(aid, Aid.REST).scar()).isZero();
    }

    @Test
    void over_givenItsMiddleAndItsEdge_thenTheMiddleIsReachedFirst()
    {
        var look = at(Aid.STILLNESS, 1.5F);

        assertThat(look.over(0)).isEqualTo(1);
        assertThat(look.over(0.95F)).isZero();
        assertThat(at(Aid.STILLNESS, 30).over(0.999F)).isEqualTo(1);
    }

    @Test
    void everyTerritoryHasGroundToPourOnAndAThreadThatLandsInIt()
    {
        for (int territory = 0; territory < LAND.plan.size(); territory++)
        {
            var plot = new RitePlot(LAND, territory);
            int own = territory;
            assertThat(plot.cells).isNotEmpty().allSatisfy(cell ->
            {
                assertThat(LAND.plan.owner(cell.x(), cell.z())).isEqualTo(own);
                assertThat(cell.crown()).isGreaterThanOrEqualTo(cell.ground());
                assertThat(cell.deep()).isBetween(1, RitePlot.DEEPEST);
                assertThat(cell.order()).isBetween(0F, 1F);
            });
            assertThat(plot.beside).allSatisfy(cell -> assertThat(cell.deep()).isBetween(-RitePlot.BESIDE, -1));
            assertThat(LAND.plan.owner((int) plot.x, (int) plot.z)).isEqualTo(territory);
            assertThat(plot.foot).isPositive();
        }
    }

    @Test
    void everyTerritoryTearsOpenButNotWhole()
    {
        for (int territory = 0; territory < LAND.plan.size(); territory++)
        {
            var cells = new RitePlot(LAND, territory).cells;
            double torn = cells.stream().filter(cell -> Rent.gapes(LAND.rent(cell.x(), cell.z()), 1)).count() / (double) cells.size();
            assertThat(torn).as("territory " + territory).isBetween(0.04, 0.6);
            assertThat(cells).noneMatch(cell -> Rent.gapes(LAND.rent(cell.x(), cell.z()), 0));
            long half = cells.stream().filter(cell -> Rent.gapes(LAND.rent(cell.x(), cell.z()), 0.5F)).count();
            assertThat(half).isLessThanOrEqualTo((long) (torn * cells.size()));
        }
    }
}
