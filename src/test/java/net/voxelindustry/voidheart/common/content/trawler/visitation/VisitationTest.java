package net.voxelindustry.voidheart.common.content.trawler.visitation;

import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.trawler.AnchorWaves;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

class VisitationTest
{
    @Test
    void everyPower_isSentAtSomeTheme()
    {
        var sent = EnumSet.noneOf(Visitation.class);
        for (var theme : DungeonTheme.values())
            sent.add(Visitation.of(theme));
        assertThat(sent).containsExactlyInAnyOrder(Visitation.values());
    }

    @Test
    void itComesWithTheWaveNearestHalfTheCharge()
    {
        assertThat(Visitation.wave(1)).as("half of 2400 is the third wave's 1200").isEqualTo(2);
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth <= DungeonAddress.MAX_DIFFICULTY; depth++)
        {
            int wave = Visitation.wave(depth);
            int half = TrawlBalance.setChargeTicks(depth) / 2;
            assertThat(wave).as("depth %s", depth).isBetween(1, AnchorWaves.count(depth) - 2);
            assertThat(Math.abs(Visitation.arrivesAt(wave) - half)).as("depth %s", depth).isLessThanOrEqualTo(TrawlBalance.WAVE_INTERVAL_TICKS / 2);
            assertThat(AnchorWaves.due(Visitation.arrivesAt(wave), depth)).as("the wave is due at that charge").isEqualTo(wave + 1);
        }
    }

    @Test
    void followers_growWithEachDefenderPastTheFirst()
    {
        assertThat(Visitation.followerCount(0)).isEqualTo(VisitationBalance.FOLLOWERS);
        assertThat(Visitation.followerCount(1)).isEqualTo(VisitationBalance.FOLLOWERS);
        assertThat(Visitation.followerCount(3)).isEqualTo(VisitationBalance.FOLLOWERS + 2 * VisitationBalance.FOLLOWERS_PER_DEFENDER);
    }

    @Test
    void theHead_growsStrongerDeeper()
    {
        assertThat(Visitation.headHealth(1)).isEqualTo(1);
        assertThat(Visitation.headDamage(1)).isEqualTo(1);
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth < DungeonAddress.MAX_DIFFICULTY; depth++)
        {
            assertThat(Visitation.headHealth(depth + 1)).isGreaterThan(Visitation.headHealth(depth));
            assertThat(Visitation.headDamage(depth + 1)).isGreaterThan(Visitation.headDamage(depth));
        }
    }

    @ParameterizedTest
    @EnumSource(Visitation.class)
    void aVisitation_bringsItsHeadFirst_andItsOwnFollowers(Visitation power)
    {
        var random = RandomSource.create(power.ordinal());
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth <= DungeonAddress.MAX_DIFFICULTY; depth++)
        {
            for (int defenders = 1; defenders <= 4; defenders++)
            {
                var arrivals = power.compose(depth, defenders, random);
                if (!power.comes())
                {
                    assertThat(arrivals).as("%s has no head yet", power).isEmpty();
                    continue;
                }
                assertThat(arrivals.getFirst().visitor()).isEqualTo(power.head());
                assertThat(arrivals.getFirst().elite()).as("a head is never an elite").isNull();
                assertThat(arrivals.stream().filter(arrival -> arrival.visitor().head)).hasSize(1);
                assertThat(arrivals).hasSize(1 + Visitation.followerCount(defenders));
                for (var arrival : arrivals.subList(1, arrivals.size()))
                {
                    assertThat(arrival.visitor().power).isEqualTo(power);
                    assertThat(arrival.visitor().depth).isLessThanOrEqualTo(depth);
                }
            }
        }
    }

    @Test
    void deeperVisitations_bringElites_andTheShallowestNone()
    {
        var random = RandomSource.create(7);
        for (int trial = 0; trial < 50; trial++)
            assertThat(Visitation.FLESH.compose(1, 4, random).stream().filter(arrival -> arrival.elite() != null)).isEmpty();
        int elites = 0;
        for (int trial = 0; trial < 50; trial++)
            elites += (int) Visitation.FLESH.compose(5, 4, random).stream().filter(arrival -> arrival.elite() != null).count();
        assertThat(elites).isPositive();
    }

    @Test
    void everyPowerWithAHead_hasFollowersAtTheShallowestDepth()
    {
        for (var power : Visitation.values())
        {
            if (power.comes())
                assertThat(power.followers().stream().filter(visitor -> visitor.depth <= DungeonAddress.MIN_DIFFICULTY)).as("%s", power).isNotEmpty();
        }
    }

    @Test
    void gorging_swellsAndHardens_upToFourRibs()
    {
        int gorged = 0;
        for (int rib = 0; rib < 6; rib++)
            gorged = GluttonGorge.swallow(gorged);
        assertThat(gorged).isEqualTo(GluttonGorge.MOST);
        assertThat(GluttonGorge.swell(0)).isZero();
        assertThat(GluttonGorge.bite(0)).isZero();
        assertThat(GluttonGorge.swell(2)).isGreaterThan(GluttonGorge.swell(1));
        assertThat(GluttonGorge.bite(9)).isEqualTo(GluttonGorge.bite(GluttonGorge.MOST));
    }

    @Test
    void theBrood_comesAsMawsInFlocks_theLargeOnlyDeeper()
    {
        var random = RandomSource.create(3);
        for (int trial = 0; trial < 30; trial++)
        {
            var shallow = Visitation.BROOD.compose(1, 1, random);
            assertThat(shallow.getFirst().visitor()).isEqualTo(Visitor.GYRE);
            assertThat(shallow.subList(1, shallow.size())).allMatch(arrival -> arrival.visitor() == Visitor.EYE_MAW);
        }
        boolean large = false;
        for (int trial = 0; trial < 50; trial++)
            large |= Visitation.BROOD.compose(4, 3, random).stream().anyMatch(arrival -> arrival.visitor() == Visitor.LARGE_EYE_MAW);
        assertThat(large).as("a deep enough bubble draws a large maw now and then").isTrue();
    }

    @Test
    void theGyre_blessesAFollowerInSight_laysWithNone_andWaitsWithItsBroodFull()
    {
        assertThat(GyreBrood.act(0, 1, true)).isEqualTo(GyreBrood.Act.BLESS);
        assertThat(GyreBrood.act(0, 1, false)).isEqualTo(GyreBrood.Act.LAY);
        assertThat(GyreBrood.act(GyreBrood.brood(1), 1, true)).isEqualTo(GyreBrood.Act.WAIT);
        assertThat(GyreBrood.act(GyreBrood.brood(1), 2, true)).as("a deeper bubble lets it keep more").isEqualTo(GyreBrood.Act.BLESS);
        assertThat(GyreBrood.cooldownAfter(GyreBrood.Act.WAIT)).isLessThan(GyreBrood.cooldownAfter(GyreBrood.Act.BLESS));
        assertThat(GyreBrood.THREAD_TICKS).as("the thread holds before the next blessing falls due").isLessThan(GyreBrood.INTERVAL_TICKS);
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth < DungeonAddress.MAX_DIFFICULTY; depth++)
            assertThat(GyreBrood.brood(depth + 1)).isGreaterThan(GyreBrood.brood(depth));
    }

    @Test
    void theVotary_unwindsTheCharge_neverPastWhereTheVisitationCame()
    {
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth <= DungeonAddress.MAX_DIFFICULTY; depth++)
        {
            int floor = VotaryUnwinding.floor(depth);
            assertThat(floor).as("depth %s", depth).isEqualTo(Visitation.arrivesAt(Visitation.wave(depth))).isLessThan(TrawlBalance.setChargeTicks(depth));
            assertThat(VotaryUnwinding.unwound(floor + 100, 10, floor)).isEqualTo(floor + 100 - 10 * VotaryUnwinding.UNWIND_PER_TICK);
            assertThat(VotaryUnwinding.unwound(floor + 5, 10, floor)).as("held at the floor").isEqualTo(floor);
            assertThat(VotaryUnwinding.unwound(floor - 50, 10, floor)).as("a charge already under it is left alone").isEqualTo(floor - 50);
        }
        assertThat(VotaryUnwinding.UNWIND_PER_TICK).as("it outpaces a player standing by").isGreaterThan(1);
        assertThat(VotaryUnwinding.REACH).isGreaterThan(VotaryUnwinding.KEEP_MAX);
    }

    @Test
    void theVotary_veilsEveryThirdBlow()
    {
        assertThat(VotaryUnwinding.veils(0)).isFalse();
        assertThat(VotaryUnwinding.veils(1)).isFalse();
        assertThat(VotaryUnwinding.veils(VotaryUnwinding.VEIL_BLOWS)).isTrue();
        assertThat(VotaryUnwinding.veils(VotaryUnwinding.VEIL_BLOWS + 1)).isFalse();
        assertThat(VotaryUnwinding.veils(2 * VotaryUnwinding.VEIL_BLOWS)).isTrue();
    }

    @Test
    void theVeiled_sendTheKeepsTroops_heavierDeeper()
    {
        var random = RandomSource.create(5);
        for (int trial = 0; trial < 30; trial++)
        {
            var shallow = Visitation.VEILED.compose(1, 2, random);
            assertThat(shallow.getFirst().visitor()).isEqualTo(Visitor.VOTARY);
            assertThat(shallow.subList(1, shallow.size())).allMatch(arrival -> arrival.visitor() == Visitor.FALLEN_GUARD);
        }
        boolean knight = false;
        for (int trial = 0; trial < 50; trial++)
            knight |= Visitation.VEILED.compose(4, 3, random).stream().anyMatch(arrival -> arrival.visitor() == Visitor.FALLEN_KNIGHT);
        assertThat(knight).isTrue();
    }

    @Test
    void theUsher_seatsLongerDeeper_neverPastItsLongest()
    {
        assertThat(UsherSeating.seatTicks(DungeonAddress.MIN_DIFFICULTY)).isEqualTo(UsherSeating.SEAT);
        for (int depth = DungeonAddress.MIN_DIFFICULTY; depth < DungeonAddress.MAX_DIFFICULTY; depth++)
            assertThat(UsherSeating.seatTicks(depth + 1)).isGreaterThanOrEqualTo(UsherSeating.seatTicks(depth)).isLessThanOrEqualTo(UsherSeating.SEAT_MAX);
        assertThat(UsherSeating.seatTicks(DungeonAddress.MAX_DIFFICULTY + 5)).isLessThanOrEqualTo(UsherSeating.SEAT_MAX);
        assertThat(UsherSeating.seatTicks(DungeonAddress.MAX_DIFFICULTY)).as("a seat should outlast a blink, never the wait for the next").isLessThan(UsherSeating.INTERVAL);
    }

    @Test
    void theUsher_offersASeatThatSteppingOutOfTheRingRefuses()
    {
        assertThat(UsherSeating.escaped(0.5, 0.5)).isFalse();
        assertThat(UsherSeating.escaped(UsherSeating.ESCAPE * 0.9, 0)).isFalse();
        assertThat(UsherSeating.escaped(UsherSeating.ESCAPE * 0.8, UsherSeating.ESCAPE * 0.8)).isTrue();
        assertThat(UsherSeating.escaped(0, -UsherSeating.ESCAPE - 0.1)).isTrue();
        assertThat(UsherSeating.ESCAPE).as("the ring is stepped out of beyond its open edge").isGreaterThan(UsherSeating.RING_OPEN);

        assertThat(UsherSeating.ring(0)).isEqualTo(UsherSeating.RING_OPEN);
        assertThat(UsherSeating.ring(UsherSeating.WINDUP)).isEqualTo(UsherSeating.RING_SEATED);
        assertThat(UsherSeating.ring(UsherSeating.WINDUP / 2F)).isStrictlyBetween(UsherSeating.RING_SEATED, UsherSeating.RING_OPEN);
        assertThat(UsherSeating.cooldownAfter(true)).isGreaterThan(UsherSeating.cooldownAfter(false));
    }

    @Test
    void aSeat_holdsFromItsStartForItsTicks()
    {
        assertThat(UsherSeating.holds(100, 80, 99)).isFalse();
        assertThat(UsherSeating.holds(100, 80, 100)).isTrue();
        assertThat(UsherSeating.holds(100, 80, 179)).isTrue();
        assertThat(UsherSeating.holds(100, 80, 180)).isFalse();
    }

    @Test
    void theDark_sendWraiths_theBeastsOnlyDeeper()
    {
        var random = RandomSource.create(11);
        for (int trial = 0; trial < 30; trial++)
        {
            var shallow = Visitation.DARK.compose(1, 2, random);
            assertThat(shallow.getFirst().visitor()).isEqualTo(Visitor.USHER);
            assertThat(shallow.subList(1, shallow.size())).allMatch(arrival -> arrival.visitor() == Visitor.WRAITH);
        }
        boolean beast = false;
        boolean scarab = false;
        for (int trial = 0; trial < 60; trial++)
        {
            for (var arrival : Visitation.DARK.compose(4, 3, random))
            {
                beast |= arrival.visitor() == Visitor.WRAITH_BEAST;
                scarab |= arrival.visitor() == Visitor.WRAITH_SCARAB;
            }
        }
        assertThat(beast).isTrue();
        assertThat(scarab).isTrue();
    }
}
