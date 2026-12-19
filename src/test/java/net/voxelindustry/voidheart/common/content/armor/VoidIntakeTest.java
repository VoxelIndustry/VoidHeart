package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.LoadShedding.Stage;
import net.voxelindustry.voidheart.common.curse.CorruptionBalance;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.VOID_INTAKE;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The void intake: where it fits, how many a frame takes, and how much it breathes by the depth of the void around its wearer.
 */
class VoidIntakeTest
{
    @Test
    void theCoreTakesThreeIntakesAndNoMore()
    {
        var grids = ArmorGrids.EMPTY;
        for (int x = 0; x < ArmorBalance.INTAKE_LIMIT; x++)
        {
            assertThat(grids.refusal(CORE, VOID_INTAKE, x, 0, 0)).isNull();
            grids = grids.with(CORE, new Placement(VOID_INTAKE, x, 0, 0));
        }
        assertThat(grids.stats().intakes()).isEqualTo(ArmorBalance.INTAKE_LIMIT);
        assertThat(grids.refusal(CORE, VOID_INTAKE, 3, 0, 0)).isNotNull();
        assertThat(grids.refusal(ArmorGridKind.LIMBS, VOID_INTAKE, 0, 0, 0)).isNotNull();
    }

    @Test
    void itBreathesMoreTheDeeperTheVoid()
    {
        double outside = VoidIntake.perTick(1, null);
        double shallows = VoidIntake.perTick(1, CorruptionBalance.DUNGEONS[0]);
        double daedalus = VoidIntake.perTick(1, CorruptionBalance.DAEDALUS);
        double shores = VoidIntake.perTick(1, CorruptionBalance.SHORES);
        assertThat(outside).isEqualTo(ArmorBalance.INTAKE_PER_TICK);
        assertThat(shallows).isGreaterThan(outside);
        assertThat(daedalus).isGreaterThan(shallows);
        assertThat(shores).isGreaterThan(daedalus).isEqualTo(outside * (1 + ArmorBalance.INTAKE_DEPTH_BONUS));
        assertThat(VoidIntake.perTick(3, CorruptionBalance.DAEDALUS)).isEqualTo(3 * daedalus);
        assertThat(VoidIntake.perTick(0, CorruptionBalance.SHORES)).isZero();
    }

    @Test
    void itNeverKeepsAFightingFrameGoingAndOnlyOutbreathesAStandingOneDeep()
    {
        var stats = new ArmorStats(0, false, false, 0, false, false, false, false, 0, ArmorBalance.INTAKE_LIMIT);
        double deepest = VoidIntake.perTick(stats.intakes(), CorruptionBalance.SHORES);
        double outside = VoidIntake.perTick(stats.intakes(), null);
        long standing = ArmorDrain.perTick(ArmorLoad.of(stats, Set.of(), Stage.FULL));
        assertThat(deepest).isLessThan(stats.fightDrain());
        assertThat(deepest).isGreaterThan(standing);
        assertThat(outside).isLessThan(standing);
    }

    @Test
    void aLimpFrameBanksUntilItCanStir()
    {
        long capacity = ArmorBalance.FRAME_CAPACITY;
        assertThat(VoidIntake.released(5.7, capacity / 2, capacity)).isEqualTo(5);
        assertThat(VoidIntake.released(ArmorBalance.INTAKE_RESTART - 1, 0, capacity)).isZero();
        assertThat(VoidIntake.released(ArmorBalance.INTAKE_RESTART, 0, capacity)).isEqualTo(ArmorBalance.INTAKE_RESTART);
    }

    @Test
    void aCutModuleWakesOnlyOnceTheIntakesBankedEnough()
    {
        long capacity = ArmorBalance.FRAME_CAPACITY;
        // Just under where the walking pylon is cut: the intakes top the frame up to the threshold and no further
        long threshold = (long) Math.ceil(capacity * ArmorBalance.SHED_PYLON);
        long charge = threshold - 10;
        assertThat(LoadShedding.stage(charge, capacity)).isEqualTo(Stage.NO_PYLON);
        long released = VoidIntake.released(18, charge, capacity);
        assertThat(LoadShedding.stage(charge + released, capacity)).isEqualTo(Stage.NO_PYLON);
        assertThat(LoadShedding.stage(charge + released + 1, capacity)).isNotEqualTo(Stage.NO_PYLON);
        // Banked enough, all of it goes in at once and the pylon wakes with room to spare
        assertThat(VoidIntake.released(ArmorBalance.INTAKE_RESTART, charge, capacity)).isEqualTo(ArmorBalance.INTAKE_RESTART);
    }

    @Test
    void aFrameRunningLowNeverCutsItsIntakes()
    {
        for (var stage : Stage.values())
            assertThat(stage.keeps(VOID_INTAKE)).isTrue();
    }
}
