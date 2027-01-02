package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HaulChainTest
{
    private static final WorldPlan PLAN = WorldPlan.of(WorldSpec.of(3, WorldSize.MIDDLING, Land.VERDANT, People.FEUDAL));
    private static final HaulBend  BEND = new HaulBend(PLAN);

    private static Vector3f ring(int chain)
    {
        float half = PLAN.span() / 2F + 2;
        return HaulChain.ring(chain, PLAN.span() / 2F, PLAN.span() / 2F, half, half);
    }

    @Test
    void ringsStandOnTheEdge()
    {
        float half = PLAN.span() / 2F + 2;
        for (int chain = 0; chain < HaulChain.CHAINS; chain++)
        {
            var ring = ring(chain);
            assertThat(Math.max(Math.abs(ring.x - PLAN.span() / 2F), Math.abs(ring.z - PLAN.span() / 2F))).isCloseTo(half, org.assertj.core.data.Offset.offset(0.01F));
        }
    }

    @Test
    void runsFromItsRingAndNeverThroughTheLand()
    {
        for (float seconds : new float[] { 24, 60, 100, 140, 170 })
        {
            var pose = HaulPose.of(BEND, seconds);
            var heart = BEND.heart(pose.bent(), pose.lift());
            float ball = heart.y - pose.lift();
            for (int chain = 0; chain < HaulChain.CHAINS; chain++)
            {
                var path = HaulChain.path(pose, chain, ring(chain));
                assertThat(path.getFirst().distance(ring(chain))).isLessThan(0.01F);
                for (var at : path)
                    // The land above what it lies against begins a ball's width from the heart
                    assertThat(at.distance(heart)).as("chain %d at %.0f s", chain, seconds).isGreaterThan(ball - 1);
            }
        }
    }

    @Test
    void isThrownFartherAndFarther()
    {
        for (int chain = 0; chain < HaulChain.CHAINS; chain++)
        {
            float was = -1;
            for (float seconds = 0; seconds <= HaulFold.THROWN; seconds += 0.5F)
            {
                float length = HaulChain.length(HaulChain.path(HaulPose.of(BEND, seconds), chain, ring(chain)));
                assertThat(length).isGreaterThanOrEqualTo(was * 0.9F);
                was = length;
            }
            assertThat(was).isGreaterThan(20);
        }
    }

    @Test
    void liesOnTheTableOnceTheLandIsGone()
    {
        var pose = HaulPose.of(BEND, HaulBalance.SECONDS + 5);
        for (int chain = 0; chain < HaulChain.CHAINS; chain++)
        {
            var path = HaulChain.path(pose, chain, ring(chain));
            assertThat(path.getLast().y).isBetween(0.5F, 2F);
            assertThat(path).allSatisfy(at -> assertThat(at.x).isBetween(0F - 4, PLAN.span() + 4F));
        }
    }
}
