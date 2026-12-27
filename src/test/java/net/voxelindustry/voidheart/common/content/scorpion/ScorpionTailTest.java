package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** How a scorpion's tail bends: onto whatever it may reach, over its riders, and its sting along its lance. */
class ScorpionTailTest
{
    @Test
    void itsTipComesDownOnWhateverIsInReach()
    {
        var random = new Random(27);
        for (int i = 0; i < 2000; i++)
        {
            var way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            var point = ScorpionTail.ROOT.add(way.scale(2.5 + random.nextDouble() * (STING_REACH - 2.5)));
            assertThat(ScorpionTail.tip(ScorpionTail.reaching(point)).distanceTo(point)).as("to " + point).isLessThan(0.05);
        }
    }

    @Test
    void strikingAheadItPassesOverItsRiders()
    {
        for (double along = 3; along <= 6.5; along += 0.5)
            for (double aside = -2; aside <= 2; aside++)
                for (double up = 0; up <= 3; up++)
                {
                    var pose = ScorpionTail.reaching(new Vec3(aside, up, along));
                    // Where its middle passes, over the gunner's head
                    var at = ScorpionTail.ROOT;
                    double highest = 0, pitch = 0;
                    for (float bend : pose.bends())
                    {
                        pitch += bend;
                        at = at.add(0, Math.sin(pitch) * ScorpionTail.LINK * pose.stretch(), 0);
                        highest = Math.max(highest, at.y);
                    }
                    assertThat(highest).as(aside + " " + up + " " + along).isGreaterThan(GUNNER_UP + 1.5);
                }
    }

    @Test
    void atRestItStaysClosedOverItsBack()
    {
        var tip = ScorpionTail.tip(ScorpionTail.REST);
        assertThat(tip.x).isCloseTo(0, within(1e-6));
        assertThat(tip.y).isBetween(3.5, 7.0);
        assertThat(ScorpionTail.pointing(ScorpionTail.REST).z).isPositive();
    }

    @Test
    void itsStingPointsAlongItsLance()
    {
        var random = new Random(5);
        for (int i = 0; i < 500; i++)
        {
            var way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            assertThat(ScorpionTail.pointing(ScorpionTail.aiming(way)).distanceTo(way)).as(way.toString()).isLessThan(1e-3);
        }
    }

    @Test
    void halfWayBetweenTwoPosesIsHalfWay()
    {
        var half = ScorpionTail.REST.toward(ScorpionTail.COCKED, 0.5F);
        assertThat(half.bends()[0]).isCloseTo((ScorpionTail.REST.bends()[0] + ScorpionTail.COCKED.bends()[0]) / 2, within(1e-6F));
        assertThat(ScorpionTail.tip(ScorpionTail.REST.toward(ScorpionTail.COCKED, 1)).distanceTo(ScorpionTail.tip(ScorpionTail.COCKED))).isLessThan(1e-4);
    }
}
