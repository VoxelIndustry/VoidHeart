package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

class FruitTasteTest
{
    @Test
    void everyTemperButAnInertOneGivesItsFruitATaste()
    {
        assertThat(FruitTaste.of(Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, YIELDS, FIXED))).isNull();
        assertThat(FruitTaste.of(Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, NOURISHING, YIELDS, FIXED))).isEqualTo(FruitTaste.STILL);
        assertThat(FruitTaste.of(Genome.pure(CARPET, SESSILE, SEEP, FRUIT, NOURISHING, YIELDS, FIXED))).isEqualTo(FruitTaste.DRAWN);
        for (var temper : Allele.of(Locus.TEMPER))
        {
            var taste = FruitTaste.of(Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, temper, YIELDS, FIXED));
            assertThat(taste == null).isEqualTo(temper == INERT);
            if (taste != null)
                assertThat(taste.temper()).isEqualTo(temper);
        }
    }

    @Test
    void onlyHarshFruitIsThrownAndBaitOutlastsItsRest()
    {
        for (var taste : FruitTaste.values())
        {
            assertThat(taste.thrown()).isEqualTo(taste.temper() != NOURISHING);
            assertThat(taste.restTicks() > 0).isEqualTo(taste.thrown());
        }
        // One bait lies out at a time, its flight included
        assertThat(FruitTaste.GAPING.restTicks()).isGreaterThan(GlebeBalance.BAIT_TICKS + 40);
    }

    @Test
    void runnersCatchFeetOnTheirGroundOnly()
    {
        var ground = new Vec3(0.5, 64, 0.5);
        double reach = GlebeBalance.FRUIT_RUNNERS_REACH;
        assertThat(FruitBursts.caught(ground, body(0.5, 64, 0.5), reach)).isTrue();
        // By the edge of a body, not its middle
        assertThat(FruitBursts.caught(ground, body(0.5 + reach + 0.29, 64, 0.5), reach)).isTrue();
        assertThat(FruitBursts.caught(ground, body(0.5 + reach + 0.31, 64, 0.5), reach)).isFalse();
        // A step down is still among them, a jump or a floor below isn't
        assertThat(FruitBursts.caught(ground, body(1.5, 63, 0.5), reach)).isTrue();
        assertThat(FruitBursts.caught(ground, body(0.5, 65, 0.5), reach)).isFalse();
        assertThat(FruitBursts.caught(ground, body(0.5, 62, 0.5), reach)).isFalse();
    }

    private static AABB body(double x, double y, double z)
    {
        return new AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
    }

    @Test
    void onlyFruitGrownOnSeepDrawsCorruptionOff()
    {
        assertThat(FruitTaste.STILL.drawsOff()).isZero();
        assertThat(FruitTaste.DRAWN.drawsOff()).isPositive();
    }

    @Test
    void onlyTheShownTemperDecides()
    {
        var crossed = Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, YIELDS, FIXED).with(Locus.TEMPER, NOURISHING, false);
        // Whichever of the pair shows decides, never the one carried hidden
        var shown = crossed.expressed(Locus.TEMPER);
        assertThat(FruitTaste.of(crossed)).isEqualTo(shown == NOURISHING ? FruitTaste.STILL : null);
        assertThat(crossed.hidden(Locus.TEMPER)).isNotEqualTo(shown);
    }
}
