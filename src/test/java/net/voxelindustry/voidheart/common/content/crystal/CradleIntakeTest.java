package net.voxelindustry.voidheart.common.content.crystal;

import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.crystal.CrystalHabit.FOULED;
import static net.voxelindustry.voidheart.common.content.crystal.CrystalHabit.NONE;
import static net.voxelindustry.voidheart.common.content.crystal.CrystalHabit.SEARING;
import static net.voxelindustry.voidheart.common.content.crystal.CrystalKind.AZURIUM;
import static net.voxelindustry.voidheart.common.content.crystal.CrystalKind.RUBRUM;
import static org.assertj.core.api.Assertions.assertThat;

class CradleIntakeTest
{
    private static final CradleIntake.Offer SHARD = new CradleIntake.Offer(AZURIUM, 1, NONE);

    private static CradleGrowth.Saved holding(CrystalKind kind, int worth, CrystalHabit habit)
    {
        var growth = new CradleGrowth();
        growth.seed(kind, worth, habit);
        return growth.save();
    }

    @Test
    void anEmptyCradle_takesShardsUpToALargeBundle()
    {
        assertThat(CradleIntake.fits(new CradleGrowth().save(), List.of(), SHARD, 64)).isEqualTo(CradleGrowth.MAX_WORTH);
    }

    @Test
    void takesOnlyWhatIsLeft_countingWhatWasAlreadyTakenThisTransaction()
    {
        var growth = holding(AZURIUM, 1, NONE);

        assertThat(CradleIntake.fits(growth, List.of(SHARD), SHARD, 64)).isEqualTo(CradleGrowth.MAX_WORTH - 2);
        assertThat(CradleIntake.fits(growth, List.of(SHARD, SHARD, SHARD), SHARD, 64)).isZero();
    }

    @Test
    void aBundle_fitsOnlyWhole()
    {
        var medium = new CradleIntake.Offer(AZURIUM, BundleSize.MEDIUM.worth(), NONE);

        assertThat(CradleIntake.fits(holding(AZURIUM, 2, NONE), List.of(), medium, 4)).isOne();
        assertThat(CradleIntake.fits(holding(AZURIUM, 3, NONE), List.of(), medium, 4)).isZero();
    }

    @Test
    void refusesAnythingButAzurium_andFoulCrystal()
    {
        var empty = new CradleGrowth().save();

        assertThat(CradleIntake.fits(empty, List.of(), new CradleIntake.Offer(RUBRUM, 1, NONE), 4)).isZero();
        assertThat(CradleIntake.fits(empty, List.of(), new CradleIntake.Offer(AZURIUM, 1, FOULED), 4)).isZero();
    }

    @Test
    void keepsToOneHabit_asSeedingByHandDoes()
    {
        var searing = new CradleIntake.Offer(AZURIUM, 1, SEARING);

        assertThat(CradleIntake.fits(holding(AZURIUM, 1, NONE), List.of(), searing, 4)).isZero();
        assertThat(CradleIntake.fits(new CradleGrowth().save(), List.of(searing), SHARD, 4)).isZero();
        assertThat(CradleIntake.fits(new CradleGrowth().save(), List.of(searing), searing, 4)).isEqualTo(CradleGrowth.MAX_WORTH - 1);
    }

    @Test
    void takesNothing_whenNothingIsOffered()
    {
        assertThat(CradleIntake.fits(new CradleGrowth().save(), List.of(), SHARD, 0)).isZero();
    }
}
