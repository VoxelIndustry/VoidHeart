package net.voxelindustry.voidheart.common.energy.distil;

import net.voxelindustry.voidheart.common.energy.engine.EngineFuel;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorEssence;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The guard against making void energy out of nothing: essence a pit makes must never burn back into more void energy than its band spent, even when
 * the rungs above it were gathered for free and its catalyst cost nothing. Every way essence becomes void energy is read from the engine's and the
 * reactor's own fuels, so a new fuel or a retune that would open a loop fails here.
 */
class DistillingLoopTest
{
    /**
     * Rules of the design, kept here rather than in {@link DistillBalance} so that tuning the numbers can't quietly loosen them.
     */
    private static final double MARGIN          = 2.0;
    private static final double CATALYST_MARGIN = 1.2;
    private static final double EPSILON         = 1e-9;

    /**
     * The most void energy one unit of each rung returns on its own. The engine burns an essence alone. The reactor needs a Contravoid for each pair,
     * so a pair's energy is counted against the Contravoid alone, its partner gathered for free.
     */
    private static Map<DistillRung, Double> bestReturns()
    {
        var returns = new EnumMap<DistillRung, Double>(DistillRung.class);
        for (var rung : DistillRung.values())
            returns.put(rung, 0D);
        for (var fuel : EngineFuel.values())
            returns.merge(DistillRung.valueOf(fuel.name()), fuel.density(), Math::max);
        for (var essence : ReactorEssence.values())
            if (essence.consumesContravoid())
                returns.merge(DistillRung.CONTRAVOID, essence.pairEnergy(), Math::max);
        return returns;
    }

    @Test
    void everyFuelIsARung()
    {
        var rungs = Arrays.stream(DistillRung.values()).map(Enum::name).toList();
        for (var fuel : EngineFuel.values())
            assertThat(rungs).as("engine fuel " + fuel).contains(fuel.name());
        for (var essence : ReactorEssence.values())
            if (essence.consumesContravoid())
                assertThat(rungs).as("reactor essence " + essence).contains(essence.name());
    }

    @Test
    void theContravoidReturnIsTheBestPair()
    {
        assertThat(bestReturns().get(DistillRung.CONTRAVOID)).isEqualTo(ReactorEssence.SUFFERING.pairEnergy());
    }

    @Test
    void everyBandCostsTwiceWhatItsRungReturns()
    {
        bestReturns().forEach((rung, best) ->
                assertThat(rung.energy() + EPSILON).as(rung.name()).isGreaterThanOrEqualTo(best * MARGIN));
    }

    @Test
    void theBestCatalystStillLeavesEveryBandAboveItsReturn()
    {
        var best = Arrays.stream(DistillCatalyst.values()).mapToDouble(DistillCatalyst::costFactor).min().orElseThrow();
        bestReturns().forEach((rung, back) ->
                assertThat(rung.energy() * best + EPSILON).as(rung.name()).isGreaterThanOrEqualTo(back * CATALYST_MARGIN));
    }

    @Test
    void noPaceComesCheaperThanSteady()
    {
        for (var pace : DistillPace.values())
            assertThat(pace.cost()).as(pace.name()).isGreaterThanOrEqualTo(DistillPace.STEADY.cost());
    }

    @Test
    void aFasterPaceCostsMore()
    {
        var paces = DistillPace.values();
        for (int i = 1; i < paces.length; i++)
        {
            assertThat(paces[i].speed()).as(paces[i].name()).isGreaterThan(paces[i - 1].speed());
            assertThat(paces[i].cost()).as(paces[i].name()).isGreaterThan(paces[i - 1].cost());
        }
    }

    @Test
    void aBiggerSavingLastsLonger()
    {
        var catalysts = DistillCatalyst.values();
        for (int i = 1; i < catalysts.length; i++)
        {
            assertThat(catalysts[i].saving()).as(catalysts[i].name()).isGreaterThan(catalysts[i - 1].saving());
            assertThat(catalysts[i].ticks()).as(catalysts[i].name()).isGreaterThan(catalysts[i - 1].ticks());
        }
    }

    @Test
    void madeContravoidCantKeepAReactorRunning()
    {
        // A full Contravoid band at full taint, its cheapest: Steady with the best catalyst
        var best = Arrays.stream(DistillCatalyst.values()).mapToDouble(DistillCatalyst::costFactor).min().orElseThrow();
        var band = new DistillStep.Band(DistillRung.CONTRAVOID, DistillBalance.MAX_COILS, DistillPace.STEADY, best, 1);
        var burned = band.maxUnits() * bestReturns().get(DistillRung.CONTRAVOID);
        assertThat(band.maxDraw()).isGreaterThan(burned);
    }
}
