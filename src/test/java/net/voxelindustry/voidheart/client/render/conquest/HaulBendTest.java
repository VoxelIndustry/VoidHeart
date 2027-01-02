package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class HaulBendTest
{
    private static final WorldPlan PLAN = WorldPlan.of(WorldSpec.of(9, WorldSize.MIDDLING, Land.HIGHLAND, People.FEUDAL));
    private static final HaulBend  BEND = new HaulBend(PLAN);
    private static final float     SHUT = (float) HaulFold.BENT_SHUT, LIFT = (float) HaulFold.lift(HaulFold.BENT_SHUT);

    private interface Cell
    {
        void at(int x, int z);
    }

    private static void eachCell(WorldPlan plan, Cell cell)
    {
        for (int z = 0; z < plan.span(); z++)
            for (int x = 0; x < plan.span(); x++)
                if (plan.owner(x, z) != WorldPlan.OUTSIDE)
                    cell.at(x, z);
    }

    @Test
    void leavesTheLandAloneUntilPulled()
    {
        assertThat(BEND.at(12, 4, 20, 0, 0)).isEqualTo(new Vector3f(12, 4, 20));
        eachCell(PLAN, (x, z) -> assertThat(BEND.at(x, 4, z, 0.002F, 0.08F).distance(x, 4, z)).as("%d, %d", x, z).isLessThan(0.6F));
    }

    @ParameterizedTest
    @EnumSource(WorldSize.class)
    void shutsIntoABall(WorldSize size)
    {
        var plan = WorldPlan.of(WorldSpec.of(4, size, Land.VERDANT, People.HOLY));
        var bend = new HaulBend(plan);
        var heart = bend.heart(SHUT, LIFT);
        float ball = bend.mean / ((float) Math.PI * SHUT);
        eachCell(plan, (x, z) -> assertThat(bend.at(x + 0.5F, 0, z + 0.5F, SHUT, LIFT).distance(heart)).as("%d, %d", x, z).isBetween(ball - 0.01F, ball + 0.01F));
        assertThat(ball * 2).as("much less room than it took").isLessThan(plan.span() * 0.5F);
    }

    @Test
    void itsEdgesMeetAtTheTop()
    {
        float ball = BEND.mean / ((float) Math.PI * SHUT);
        var top = BEND.heart(SHUT, LIFT).add(0, ball, 0);
        for (int way = 0; way < HaulBend.WAYS; way++)
        {
            double angle = way * 2 * Math.PI / HaulBend.WAYS;
            var edge = BEND.at(BEND.middleX + (float) Math.cos(angle) * BEND.reach[way], 0, BEND.middleZ + (float) Math.sin(angle) * BEND.reach[way], SHUT, LIFT);
            assertThat(edge.distance(top)).as("way %d", way).isLessThan(ball * 0.45F);
        }
    }

    @Test
    void whatStandsOnItFacesItsHeart()
    {
        var heart = BEND.heart(SHUT, LIFT);
        eachCell(PLAN, (x, z) -> assertThat(BEND.at(x, 5, z, SHUT, LIFT).distance(heart)).isLessThan(BEND.at(x, 0, z, SHUT, LIFT).distance(heart)));
    }

    @Test
    void neverTearsAsItFolds()
    {
        for (double seconds = HaulFold.THROWN; seconds < HaulFold.SHUT; seconds += 3)
        {
            float bent = (float) HaulFold.bent(seconds);
            float lift = (float) HaulFold.lift(bent);
            eachCell(PLAN, (x, z) ->
            {
                if (PLAN.owner(Math.min(x + 1, PLAN.span() - 1), z) != WorldPlan.OUTSIDE)
                    assertThat(BEND.at(x, 0, z, bent, lift).distance(BEND.at(x + 1, 0, z, bent, lift))).as("%d, %d bent %.2f", x, z, bent).isLessThan(2.6F);
            });
        }
    }
}
