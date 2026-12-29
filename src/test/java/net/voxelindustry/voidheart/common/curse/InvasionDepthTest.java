package net.voxelindustry.voidheart.common.curse;

import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.keep.KeepGround;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthStage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InvasionDepthTest
{
    @Test
    void outOfEveryInvasionNothingClimbs()
    {
        assertThat(InvasionDepth.of(null, null)).isNull();
    }

    @Test
    void aYoungBreachsFleshKeepsItsOldDepth()
    {
        assertThat(InvasionDepth.of(HarvestStage.RIBCAGE, null)).isEqualTo(CorruptionBalance.BREACH);
        assertThat(InvasionDepth.of(HarvestStage.GATHERING, null)).isEqualTo(CorruptionBalance.BREACH);
    }

    @Test
    void fleshDeepensWithEveryStage()
    {
        int last = 0;
        for (var stage : new HarvestStage[] { HarvestStage.GATHERING, HarvestStage.CALL, HarvestStage.DESCENT, HarvestStage.HARVEST })
        {
            int ceiling = InvasionDepth.of(stage, null).ceiling();
            assertThat(ceiling).isGreaterThanOrEqualTo(last);
            last = ceiling;
        }
        assertThat(last).isEqualTo(CorruptionBalance.SANCTUM.ceiling());
    }

    @Test
    void theOvercastReachesOffTheFleshFromTheGatheringOn()
    {
        assertThat(InvasionDepth.overcast(HarvestStage.RIBCAGE)).isNull();
        assertThat(InvasionDepth.of(null, HarvestStage.GATHERING)).isEqualTo(CorruptionBalance.OVERCAST);
        assertThat(InvasionDepth.of(null, HarvestStage.HARVEST)).isEqualTo(CorruptionBalance.OVERCAST_CALLED);
    }

    @Test
    void underBothTheDeeperHolds()
    {
        assertThat(InvasionDepth.of(HarvestStage.CALL, HarvestStage.CALL)).isEqualTo(CorruptionBalance.BREACH_CALL);
        // Off a young infestation's flesh under an older breach's overcast, the flesh is still deeper
        assertThat(InvasionDepth.of(HarvestStage.RIBCAGE, HarvestStage.HARVEST)).isEqualTo(CorruptionBalance.BREACH);
    }

    @Test
    void theOvercastStaysShallowerThanTheFlesh()
    {
        assertThat(CorruptionBalance.OVERCAST_CALLED.ceiling()).isLessThan(CorruptionBalance.BREACH.ceiling());
    }

    @Test
    void aKeepReachesWithinItsWallsAndDeeperAtItsTop()
    {
        assertThat(InvasionDepth.of(null, null, KeepGround.WARD)).isEqualTo(CorruptionBalance.KEEP);
        assertThat(InvasionDepth.of(null, null, KeepGround.CHAMBER)).isEqualTo(CorruptionBalance.KEEP_CHAMBER);
        assertThat(CorruptionBalance.KEEP_CHAMBER.ceiling()).isGreaterThan(CorruptionBalance.KEEP.ceiling());
        assertThat(InvasionDepth.of(HarvestStage.CALL, null, null)).isEqualTo(CorruptionBalance.BREACH_CALL);
    }

    @Test
    void inAKeepAndOnFleshTheDeeperHolds()
    {
        assertThat(InvasionDepth.of(HarvestStage.HARVEST, null, KeepGround.CHAMBER)).isEqualTo(CorruptionBalance.BREACH_HARVEST);
        assertThat(InvasionDepth.of(HarvestStage.RIBCAGE, HarvestStage.GATHERING, KeepGround.CHAMBER)).isEqualTo(CorruptionBalance.KEEP_CHAMBER);
    }

    @Test
    void theVerdureDeepensWithItsStageAndTheDeepestHolds()
    {
        VoidDepth last = null;
        for (var stage : OvergrowthStage.values())
        {
            var depth = InvasionDepth.of(null, null, null, stage);
            assertThat(depth.ceiling()).isGreaterThanOrEqualTo(last == null ? CorruptionBalance.BREACH.ceiling() : last.ceiling());
            last = depth;
        }
        assertThat(InvasionDepth.of(HarvestStage.HARVEST, null, null, OvergrowthStage.BLOOM)).isEqualTo(CorruptionBalance.BREACH_HARVEST);
        assertThat(InvasionDepth.of(null, null, KeepGround.WARD, OvergrowthStage.EDEN)).isEqualTo(CorruptionBalance.VERDURE_EDEN);
    }
}
