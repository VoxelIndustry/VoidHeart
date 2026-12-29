package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.voxelindustry.voidheart.common.world.atelier.AtelierMaterial;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GunStrafeTest
{
    private static final double RIM = ARENA_RADIUS - 0.5;
    private static final double WALKS = 4.3 / 20;

    @Test
    void itComesOutShowsItsLineRakesItAndGoesBackIn()
    {
        assertThat(GunStrafe.out(-10)).isZero();
        assertThat(GunStrafe.out(GUN_DEPLOY)).isEqualTo(1);
        assertThat(GunStrafe.out(GunStrafe.FOLDS)).isEqualTo(1);
        assertThat(GunStrafe.out(GunStrafe.GONE)).isZero();
        int rounds = 0;
        for (int age = -20; age < GunStrafe.GONE + 20; age++)
            if (GunStrafe.shoots(age))
            {
                rounds++;
                assertThat(GunStrafe.shows(age)).isTrue();
                assertThat(GunStrafe.out(age)).isEqualTo(1);
            }
        assertThat(rounds).isEqualTo((GunStrafe.RAKES + 1) / GUN_ROUND_EVERY);
        assertThat(GunStrafe.along(GunStrafe.FIRES)).isZero();
        assertThat(GunStrafe.along(GunStrafe.FOLDS)).isEqualTo(1);
    }

    /** From when the line holds still there is time to walk clear of its middle, where it was laid, even straight along the gun's aim. */
    @Test
    void whoeverItIsLaidOnCanWalkOffIt()
    {
        double wide = GUN_HIT_RADIUS + 0.3;
        double lands = GunStrafe.FIRES + (GUN_LINE / 2 - wide) / GUN_PACE;
        assertThat((lands - GunStrafe.LOCKS) * WALKS).isGreaterThan(wide * 2);
        assertThat(GUN_PACE).as("nobody outruns it down the line").isGreaterThan(5.6 / 20);
    }

    /** Rounds land close enough together that nobody on the line stands between two. */
    @Test
    void noGapInTheLineIsSafe()
    {
        assertThat(GUN_PACE * GUN_ROUND_EVERY).isLessThan((GUN_HIT_RADIUS + 0.3) * 2);
        assertThat(GunStrafe.strikes(GUN_HIT_RADIUS + 0.2, 0, 0, 0.3, 1.8)).isTrue();
        assertThat(GunStrafe.strikes(GUN_HIT_RADIUS + 0.4, 0, 0, 0.3, 1.8)).isFalse();
        assertThat(GunStrafe.strikes(0, 0, 1.2, 0.3, 1.8)).as("jumped over").isFalse();
    }

    @Test
    void theLineRunsThroughItsTargetAndKeepsToTheChart()
    {
        for (int port = 0; port < GUN_PORTS; port++)
            for (double turn = -GUN_TURN; turn <= GUN_TURN; turn += GUN_TURN)
                for (double x = -20; x <= 20; x += 4)
                    for (double z = -20; z <= 20; z += 4)
                    {
                        if (Math.hypot(x, z) >= RIM)
                            continue;
                        double angle = Math.PI * 2 * port / GUN_PORTS;
                        double[] line = GunStrafe.line(Math.cos(angle) * 23, Math.sin(angle) * 23, x, z, turn, RIM);
                        double length = Math.hypot(line[2] - line[0], line[3] - line[1]);
                        assertThat(length).isLessThanOrEqualTo(GUN_LINE + 1E-6);
                        assertThat(Math.hypot(line[0], line[1])).isLessThanOrEqualTo(RIM + 1E-6);
                        assertThat(Math.hypot(line[2], line[3])).isLessThanOrEqualTo(RIM + 1E-6);
                        assertThat(Math.hypot(x - line[0], z - line[1]) + Math.hypot(line[2] - x, line[3] - z)).as("through its target").isCloseTo(length, within(1E-6));
                    }
    }

    @Test
    void moreGunsComeOutAgainstMorePlayers()
    {
        assertThat(GunStrafe.guns(0)).isZero();
        assertThat(GunStrafe.guns(1)).isEqualTo(2);
        assertThat(GunStrafe.guns(3)).isEqualTo(4);
        assertThat(GunStrafe.guns(20)).isEqualTo(GUNS_MOST).isLessThanOrEqualTo(GUN_PORTS);
        assertThat(GunStrafe.interval(true)).isLessThan(GunStrafe.interval(false)).isGreaterThan(GunStrafe.GONE + GUNS_MOST * GUN_STAGGER);
    }

    /** Every port has solid wall behind it, and nothing in the room before it that its gun would come out into. */
    @Test
    void everyPortIsInTheDrumsWall()
    {
        var plan = AtelierPlan.get();
        int y = FOUNDRY_FLOOR + 1 + GUN_HEIGHT;
        for (int port = 0; port < GUN_PORTS; port++)
        {
            double angle = Math.PI * 2 * port / GUN_PORTS;
            double wall = -1;
            for (double out = ARENA_RADIUS - 6; out <= ARENA_RADIUS + 1.5 && wall < 0; out += 0.05)
                if (!plan.isFree(at(CENTRE_X, Math.cos(angle) * out), y, at(CENTRE_Z, Math.sin(angle) * out)))
                    wall = out;
            assertThat(wall).as("port %d", port).isGreaterThan(ARENA_RADIUS - 1);
            var behind = plan.material(at(CENTRE_X, Math.cos(angle) * (wall + 0.1)), y, at(CENTRE_Z, Math.sin(angle) * (wall + 0.1)));
            assertThat(behind).as("behind port %d", port).isNotEqualTo(AtelierMaterial.AIR);
        }
    }

    private static int at(int middle, double off)
    {
        return (int) Math.floor(middle + 0.5 + off);
    }
}
