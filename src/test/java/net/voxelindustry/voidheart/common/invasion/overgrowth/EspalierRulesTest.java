package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Bearing;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Seat;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class EspalierRulesTest
{
    private static final List<Allele> TEMPERS = List.of(Allele.INERT, Allele.THORNED, Allele.SNARING, Allele.SOPORIFIC, Allele.HUNGRY, Allele.NOURISHING);

    @Test
    void theyComeFromTheOrchardOn()
    {
        assertThat(OvergrowthStage.values()).extracting(EspalierRules::most).containsExactly(0, 0, 1, 2, 3);
    }

    @Test
    void everyArmReachesFurtherThanAChangeling()
    {
        for (var temper : TEMPERS)
            assertThat(EspalierRules.blow(temper).reach()).as("%s", temper).isGreaterThan(ChangelingRules.LANDS + 0.45);
    }

    @Test
    void aBlowTellsOnWhoeverStaysAndMissesWhoeverStepsAway()
    {
        for (var temper : TEMPERS)
        {
            var blow = EspalierRules.blow(temper);
            assertThat(EspalierRules.reaches(blow, 1, 0.3, 0, 2)).as("%s", temper).isTrue();
            var aim = EspalierRules.aims(blow, 1, 0.3, 0, 2);
            assertThat(EspalierRules.tells(blow, aim, 0.3, 0, 2)).as("%s", temper).isTrue();
            assertThat(EspalierRules.tells(blow, aim, 0.3, 0, blow.sweeps() ? blow.reach() + 0.2 : 4.4)).as("%s", temper).isFalse();
            assertThat(EspalierRules.tells(blow, aim, 0.3, 0, -1)).as("%s, behind it", temper).isFalse();
        }
    }

    /** But for a Snaring one's runners, thrown further than it strikes. */
    @Test
    void whoeverStaysWhereAnArmReachedThemIsStruck()
    {
        for (var temper : TEMPERS)
        {
            var blow = EspalierRules.blow(temper);
            for (int side = -1; side <= 1; side++)
                for (double x = -4.5; x <= 4.5; x += 0.1)
                    for (double z = -1.5; z <= 3.4; z += 0.1)
                        if (EspalierRules.reaches(blow, side, x, 0, z))
                            assertThat(EspalierRules.tells(blow, EspalierRules.aims(blow, side, x, 0, z), x, 0, z)).as("%s, side %s, at %s, %s", temper, side, x, z).isTrue();
        }
    }

    /** What a sprint covers from where a blow settles to where it lands gets a player clear of every one but the sweep. */
    @Test
    void aSprintGetsClear()
    {
        double sprint = 0.28 * (EspalierRules.WIND_UP - EspalierRules.SETTLES + EspalierRules.LANDS);
        for (var temper : TEMPERS)
            if (!EspalierRules.blow(temper).sweeps())
                assertThat(EspalierRules.blow(temper).wide()).as("%s", temper).isLessThan(sprint);
    }

    @Test
    void edgeOnOnlyTheNearestArmReaches()
    {
        for (int seed = 0; seed < 8; seed++)
        {
            int reach = 0;
            for (int arm = 0; arm < EspalierShape.ARMS; arm++)
                if (EspalierRules.reaches(EspalierRules.blow(Allele.INERT), EspalierShape.side(seed, arm), 2.5, 0, 0))
                {
                    reach++;
                    assertThat(EspalierShape.rest(seed, arm).x()).isPositive();
                    assertThat(EspalierRules.aims(EspalierRules.blow(Allele.INERT), EspalierShape.side(seed, arm), 2.5, 0, 0).z()).isZero();
                }
            assertThat(reach).isEqualTo(1);
        }
    }

    @Test
    void onlyAHungryArmDevoursTheNearlyDead()
    {
        for (var temper : TEMPERS)
            assertThat(EspalierRules.harm(temper, 2, 20) > EspalierRules.harm(temper, 20, 20)).as("%s", temper).isEqualTo(temper == Allele.HUNGRY);
    }

    @Test
    void aNourishingArmStrikesOnceItIsAlone()
    {
        assertThat(EspalierRules.onlyMends(Allele.NOURISHING, false)).isTrue();
        assertThat(EspalierRules.onlyMends(Allele.NOURISHING, true)).isFalse();
        assertThat(EspalierRules.onlyMends(Allele.INERT, false)).isFalse();
    }

    /** One low on one side, one high on the other and one over the trunk, all nearly in one plane, and no two seeds' alike. */
    @Test
    void itIsGrownFlat()
    {
        for (int seed = 0; seed < 32; seed++)
        {
            var low = EspalierShape.rest(seed, EspalierShape.LOW);
            var high = EspalierShape.rest(seed, EspalierShape.HIGH);
            var crown = EspalierShape.rest(seed, EspalierShape.CROWN);
            assertThat(low.x() * high.x()).isNegative();
            assertThat(high.y() - low.y()).isGreaterThan(0.8);
            assertThat(crown.y() - high.y()).isGreaterThan(0.8);
            for (var seat : List.of(low, high, crown))
                assertThat(Math.abs(seat.z())).isLessThanOrEqualTo(0.5);
        }
        assertThat(EspalierShape.rest(1, 0)).isNotEqualTo(EspalierShape.rest(3, 0));
    }

    @Test
    void anArmGoesFromWhereItIsToWhereItsBearingHoldsIt()
    {
        var start = new Seat(1, 2, 0.5);
        var aim = new Seat(0.4, 0.2, 2);
        for (int arm = 0; arm < EspalierShape.ARMS; arm++)
        {
            for (var bearing : Bearing.values())
                assertThat(EspalierShape.seat(5, arm, bearing, 0, start, aim)).as("%s", bearing).isEqualTo(start);
            assertThat(EspalierShape.seat(5, arm, Bearing.HELD, 100, start, aim)).isEqualTo(EspalierShape.rest(5, arm));
            assertThat(EspalierShape.seat(5, arm, Bearing.STRUCK, EspalierRules.LANDS + 5, start, aim)).isEqualTo(aim);
            assertThat(EspalierShape.seat(5, arm, Bearing.STRUCK, 100, start, aim)).isEqualTo(EspalierShape.rest(5, arm));
            assertThat(EspalierShape.seat(5, arm, Bearing.DRAWN, EspalierRules.WIND_UP, start, aim).z()).as("drawn back").isLessThan(EspalierShape.rest(5, arm).z());
            assertThat(EspalierShape.seat(5, arm, Bearing.DROOPING, 100, start, aim).y()).as("in a sickle's reach").isLessThan(0.6);
        }
    }

    @Test
    void itRisesFromAmongThoseLyingRoundIt()
    {
        for (int arm = 0; arm < EspalierShape.ARMS; arm++)
        {
            assertThat(EspalierShape.rising(9, arm, 0)).isEqualTo(EspalierShape.lies(9, arm));
            assertThat(EspalierShape.rising(9, arm, 0.2F)).as("still lying as it breaks the ground").isEqualTo(EspalierShape.lies(9, arm));
            assertThat(EspalierShape.rising(9, arm, 1)).isEqualTo(EspalierShape.rest(9, arm));
        }
        assertThat(EspalierShape.trunk(1)).isEqualTo(1);
        assertThat(EspalierShape.toppled(0)).isZero();
        assertThat(EspalierShape.toppled(EspalierShape.TOPPLES)).isCloseTo(1, within(1.0E-4F));
        assertThat(EspalierShape.left(EspalierShape.TOPPLES)).isEqualTo(1);
        assertThat(EspalierShape.left(EspalierShape.TOPPLES + EspalierShape.WITHERS)).isZero();
    }

    /** Walked in a line, its feet keep near it, never two off the ground at once, and stay planted between steps. */
    @Test
    void itWalksOnPlantedFeet()
    {
        var feet = new RootFeet();
        double x = 0, speed = 0.09;
        int landed = 0;
        for (int tick = 0; tick < 300; tick++)
        {
            x += speed;
            if (feet.tick(x, 0, 0, 90, speed, 0, (gx, gy, gz) -> 0))
                landed++;
            int lifted = 0;
            for (int foot = 0; foot < RootFeet.FEET; foot++)
            {
                if (feet.at(foot, 1, 1) > 1.0E-4)
                    lifted++;
                else if (tick > 0 && feet.at(foot, 1, 0) < 1.0E-4)
                    assertThat(Math.abs(feet.at(foot, 0, 1) - feet.at(foot, 0, 0))).as("slid at %s", tick).isLessThan(0.2);
                assertThat(Math.abs(feet.at(foot, 0, 1) - x)).as("left behind at %s", tick).isLessThan(3);
            }
            assertThat(lifted).isLessThanOrEqualTo(1);
        }
        assertThat(landed).isGreaterThan(12);
    }
}
