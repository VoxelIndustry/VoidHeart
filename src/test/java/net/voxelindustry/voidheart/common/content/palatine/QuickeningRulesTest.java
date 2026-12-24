package net.voxelindustry.voidheart.common.content.palatine;

import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart.State;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningForms;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningGrowth;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningMove;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningDark;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningPhase;
import net.voxelindustry.voidheart.common.world.palatine.SeatFoot;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class QuickeningRulesTest
{
    /** Left alone it is whole after a wave for each limb. */
    @Test
    void itGrowsWholeLeftAlone()
    {
        var growth = new QuickeningGrowth(7);
        for (int wave = 0; wave < 5; wave++)
        {
            assertThat(growth.isWhole()).isFalse();
            var sprouted = growth.sprout();
            assertThat(growth.sprout()).as("one at a time").isNull();
            assertThat(growth.state(sprouted)).isEqualTo(State.SOFT);
            assertThat(growth.wave()).isEqualTo(sprouted);
            assertThat(growth.hard()).isEqualTo(wave + 1);
        }
        assertThat(growth.isWhole()).isTrue();
        assertThat(growth.sprout()).isNull();
    }

    /** A limb cut away waits behind all the others, and what is hard stays. */
    @Test
    void aCutLimbWaitsItsTurnAgain()
    {
        var growth = new QuickeningGrowth(3);
        var first = growth.sprout();
        assertThat(growth.cut()).isEqualTo(first);
        assertThat(growth.packed()).isZero();
        assertThat(growth.wave()).as("nothing to set").isNull();
        var seen = new HashSet<QuickPart>();
        for (int n = 0; n < 4; n++)
        {
            seen.add(growth.sprout());
            growth.wave();
        }
        assertThat(seen).hasSize(4).doesNotContain(first);
        assertThat(growth.sprout()).isEqualTo(first);
        assertThat(growth.cut()).isEqualTo(first);
        assertThat(growth.hard()).isEqualTo(4);
        assertThat(growth.sprout()).isEqualTo(first);
    }

    @Test
    void theOrderDiffers()
    {
        var firsts = new HashSet<QuickPart>();
        for (int seed = 0; seed < 40; seed++)
            firsts.add(new QuickeningGrowth(seed).sprout());
        assertThat(firsts).containsExactlyInAnyOrder(QuickPart.values());
    }

    /** Its limbs reach the open floor apart from one another, clear of the dais and of every pier. */
    @Test
    void itsLimbsTouchOpenFloor()
    {
        for (var part : QuickPart.values())
        {
            double angle = Math.toRadians(part.bearing()), u = Math.sin(angle) * QuickPart.OUT, w = Math.cos(angle) * QuickPart.OUT;
            assertThat(Math.max(Math.abs(u), Math.abs(w))).isGreaterThan(SeatFoot.DAIS + 0.5);
            for (int[] pier : SeatFoot.piers())
                assertThat(Math.hypot(pier[0] - u, pier[1] - w)).isGreaterThan(8);
            for (var other : QuickPart.values())
            {
                double turn = Math.toRadians(other.bearing() - part.bearing());
                assertThat(part == other || 2 * QuickPart.OUT * Math.abs(Math.sin(turn / 2)) > 7).as("%s by %s", part, other).isTrue();
            }
        }
    }

    /** No move follows itself, crystal comes back at least every third, and only the limbs it has are used. */
    @Test
    void itsMovesVary()
    {
        var growth = new QuickeningGrowth(5);
        var random = new Random(1);
        assertThat(QuickeningForms.next(growth, QuickeningMove.SPLINTERS, 1, random)).as("with no limb").isEqualTo(QuickeningMove.SPLINTERS);
        var has = List.of(growth.sprout(), growth.wave() == null ? QuickPart.CLAW : growth.sprout());
        var last = QuickeningMove.SPLINTERS;
        int since = 0;
        for (int done = 1; done < 200; done++)
        {
            var next = QuickeningForms.next(growth, last, done, random);
            assertThat(next).isNotEqualTo(last);
            since = next == QuickeningMove.SPLINTERS ? 0 : since + 1;
            assertThat(since).isLessThan(4);
            if (next != QuickeningMove.SPLINTERS)
                assertThat(has.stream().map(QuickPart::move)).contains(next);
            last = next;
        }
    }

    /** The blade goes over every bearing once, two blades twice; nobody is struck twice by one ring of the coil's passing. */
    @Test
    void whatRunsAlongTheFloorPassesOnce()
    {
        for (int bearing = 0; bearing < 360; bearing += 7)
        {
            int one = 0, two = 0;
            for (int tick = 0; tick <= QuickeningMove.SWEEP.ticks(true); tick++)
            {
                one += QuickeningForms.sweeps(tick, false, bearing) ? 1 : 0;
                two += QuickeningForms.sweeps(tick, true, bearing) ? 1 : 0;
            }
            assertThat(one).isEqualTo(1);
            assertThat(two).isEqualTo(2);
        }
        for (double far = 6; far < 38; far += 0.9)
        {
            int passes = 0;
            for (int tick = 0; tick <= QuickeningMove.COIL.ticks(false); tick++)
                passes += QuickeningForms.coils(tick, false, far) ? 1 : 0;
            // A leap keeps one up some nine ticks
            assertThat(passes).isBetween(1, 4);
        }
        assertThat(QuickeningForms.coils(QuickeningMove.COIL.ticks(true), true)).isEmpty();
        assertThat(QuickeningForms.coils(QuickeningMove.COIL.ticks(false), false)).isEmpty();
    }

    /** The claw rakes across its mark from one end of its arc to the other, and nothing outside it. */
    @Test
    void theClawRakesItsArc()
    {
        for (int bearing = -60; bearing <= 60; bearing += 3)
        {
            int found = bearing;
            boolean raked = java.util.stream.IntStream.rangeClosed(0, QuickeningMove.CLAW.ticks(true)).anyMatch(tick -> QuickeningForms.rakesOver(tick, found));
            if (Math.abs(bearing) <= QuickeningForms.RAKE_ARC)
                assertThat(raked).isTrue();
            else if (Math.abs(bearing) > QuickeningForms.RAKE_ARC + 5)
                assertThat(raked).isFalse();
        }
        assertThat(QuickeningForms.RAKE_FROM).isGreaterThan(QuickeningForms.SLAM + 10);
    }

    /** The gale never throws anyone off the edge: it dies away before it. */
    @Test
    void theGaleDiesByTheEdge()
    {
        assertThat(QuickeningForms.gale(50, true, 20)).isEqualTo(1);
        assertThat(QuickeningForms.gale(50, true, SeatFoot.HALF - 8)).isZero();
        assertThat(QuickeningForms.gale(20, true, 20)).isZero();
        assertThat(QuickeningForms.gale(QuickeningMove.GALE.ticks(true), true, 20)).isZero();
        assertThat(QuickeningForms.gale(QuickeningMove.GALE.ticks(false), false, 20)).isZero();
    }

    /** Dark between two waves, light as one passes, never all dark while it hangs open, and dark for good once it is whole. */
    @Test
    void theDarkFollowsTheBreath()
    {
        assertThat(QuickeningDark.dark(0)).isZero();
        assertThat(QuickeningDark.dark(0.15)).isZero();
        assertThat(QuickeningDark.dark(0.6)).isEqualTo(1);
        assertThat(QuickeningDark.dark(0.999)).isCloseTo(0, within(0.01));
        assertThat(QuickeningDark.dark(0.6, QuickeningPhase.GAPE)).isLessThan(0.5);
        assertThat(QuickeningDark.dark(0, QuickeningPhase.FINISHED)).isEqualTo(1);
        assertThat(QuickeningDark.dark(0.6, QuickeningPhase.SLEEP)).isZero();
    }
}
