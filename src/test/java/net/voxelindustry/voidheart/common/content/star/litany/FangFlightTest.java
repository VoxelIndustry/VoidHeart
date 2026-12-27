package net.voxelindustry.voidheart.common.content.star.litany;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.star.litany.FangFlight.Prey;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FangFlightTest
{
    private static double turned(Vec3 from, Vec3 to)
    {
        return Math.acos(Math.clamp(from.normalize().dot(to.normalize()), -1, 1));
    }

    /** Flies at a place, a creature of half a block round it, for as long as a fang lives. @return at which ticks it struck it, clear of it between two */
    private static List<Integer> strikes(Vec3 at, Vec3 velocity, Vec3 prey)
    {
        var strikes = new java.util.ArrayList<Integer>();
        for (int tick = 0; tick < FangMaking.LIFE_TICKS; tick++)
        {
            var step = FangFlight.steer(at, velocity, prey);
            assertThat(step.length()).isCloseTo(FangFlight.SPEED, within(1.0E-6));
            assertThat(turned(velocity, step)).isLessThanOrEqualTo(FangFlight.TURN + 1.0E-6);
            double nearest = at.distanceTo(prey);
            for (int part = 1; part <= 10; part++)
                nearest = Math.min(nearest, at.add(step.scale(part / 10D)).distanceTo(prey));
            at = at.add(step);
            velocity = step;
            if (nearest < 0.5 + FangFlight.GRAZE && (strikes.isEmpty() || tick - strikes.getLast() >= FangFlight.CLEAR))
                strikes.add(tick);
        }
        return strikes;
    }

    @Test
    void itStrikesFromAnywhereRoundItsPreyRatherThanCircleIt()
    {
        var random = new Random(7);
        for (int run = 0; run < 500; run++)
        {
            var at = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(1 + random.nextDouble() * 15);
            var velocity = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(FangFlight.SPEED);
            assertThat(strikes(at, velocity, Vec3.ZERO)).as("from %s going %s", at, velocity).hasSizeGreaterThanOrEqualTo(2);
        }
    }

    @Test
    void aloneWithOneFoeItComesBackForAllItsStrikes()
    {
        assertThat(strikes(new Vec3(8, 0, 0), new Vec3(-FangFlight.SPEED, 0, 0), Vec3.ZERO)).hasSizeGreaterThanOrEqualTo(FangMaking.STRIKES);
    }

    @Test
    void itTurnsOnWhatIsRightBehindIt()
    {
        for (var heading : List.of(new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, -1, 0), new Vec3(0.3, 0.9, 0.1)))
            assertThat(turned(heading, FangFlight.turn(heading, heading.scale(-5)))).isCloseTo(FangFlight.TURN, within(1.0E-6));
    }

    @Test
    void itSkimsAFaceAndIsThrownBackFromOneMetHeadOn()
    {
        var up = new Vec3(0, 1, 0);
        var skimmed = FangFlight.skim(new Vec3(1, -0.4, 0), up);
        assertThat(skimmed.y).isPositive();
        assertThat(skimmed.x).isGreaterThan(0.9);
        var thrown = FangFlight.skim(new Vec3(0.05, -1, 0), up);
        assertThat(thrown.y).isGreaterThan(0.9);
        assertThat(thrown.length()).isCloseTo(FangFlight.SPEED, within(1.0E-6));
        // Already leaving it
        assertThat(FangFlight.skim(new Vec3(1, 0.4, 0), up)).isEqualTo(new Vec3(1, 0.4, 0));
    }

    @Test
    void theFangsOfACastSpreadBeforeTheyShare()
    {
        var near = new Prey(4, 1, true, false);
        var far = new Prey(20, 0, true, false);
        assertThat(FangFlight.pick(List.of(near, far))).isEqualTo(1);
        assertThat(FangFlight.pick(List.of(near, new Prey(20, 1, true, false)))).isZero();
        assertThat(FangFlight.pick(List.of())).isEqualTo(-1);
    }

    @Test
    void itGoesOnToAnotherBeforeItComesBackToTheOneItStruck()
    {
        var struck = new Prey(1, 0, false, true);
        assertThat(FangFlight.pick(List.of(struck, new Prey(20, 2, true, false)))).isEqualTo(1);
        assertThat(FangFlight.pick(List.of(struck))).isZero();
        assertThat(FangFlight.pick(List.of(new Prey(5, 0, true, true), new Prey(9, 0, true, false)))).isEqualTo(1);
    }

    @Test
    void theyHangApartInAnArcOverTheHead()
    {
        var right = new Vec3(1, 0, 0);
        for (int fangs : new int[] { FangMaking.DENSE_FANGS, FangMaking.FANGS, FangMaking.SWOLLEN_FANGS })
        {
            for (int slot = 1; slot < fangs; slot++)
                assertThat(FangFlight.hangsAt(slot, fangs, right).distanceTo(FangFlight.hangsAt(slot - 1, fangs, right))).isGreaterThan(0.2);
            assertThat(FangFlight.hangsAt(0, fangs, right).x).isCloseTo(-FangFlight.hangsAt(fangs - 1, fangs, right).x, within(1.0E-6));
        }
    }
}
