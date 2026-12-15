package net.voxelindustry.voidheart.common.energy.reactor;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ReactorScarTest
{
    private static ReactorScar scar(float contravoid, float essence, ReactorEssence aftermath)
    {
        return ReactorScar.left(1, 0, 64, 0, 1_000, contravoid, essence, aftermath);
    }

    @Test
    void theDeadZoneGrowsWithTheContravoidHeld()
    {
        assertThat(scar(0, 1, ReactorEssence.FIERY).radius()).isEqualTo(ReactorBalance.DEAD_ZONE_MIN_RADIUS);
        assertThat(scar(1, 1, ReactorEssence.FIERY).radius()).isEqualTo(ReactorBalance.DEAD_ZONE_MAX_RADIUS);
        assertThat(scar(0.5F, 1, ReactorEssence.FIERY).radius()).isEqualTo(20F);
        assertThat(scar(0, 1, ReactorEssence.FIERY).deadTicks()).isEqualTo(ReactorBalance.DEAD_ZONE_MIN_TICKS);
        assertThat(scar(1, 1, ReactorEssence.FIERY).deadTicks()).isEqualTo(ReactorBalance.DEAD_ZONE_MAX_TICKS);
    }

    @Test
    void theAftermathLastsByTheEssenceHeld_andNotAtAllWithNothingBurned()
    {
        assertThat(scar(1, 0, ReactorEssence.SUFFERING).aftermathTicks()).isEqualTo(ReactorBalance.AFTERMATH_MIN_TICKS);
        assertThat(scar(1, 1, ReactorEssence.SUFFERING).aftermathTicks()).isEqualTo(ReactorBalance.AFTERMATH_MAX_TICKS);
        var none = scar(1, 1, null);
        assertThat(none.aftermathTicks()).isZero();
        assertThat(none.aftermathAt(1_000)).isFalse();
    }

    @Test
    void fillsOutOfRangeAreClamped()
    {
        var scar = scar(3, -1, ReactorEssence.FIERY);
        assertThat(scar.contravoidFill()).isEqualTo(1);
        assertThat(scar.essenceFill()).isZero();
        assertThat(scar(Float.NaN, 0, null).contravoidFill()).isZero();
    }

    @Test
    void theDeadZoneHoldsWholeThenClosesInToNothing()
    {
        var scar = scar(1, 1, ReactorEssence.FIERY);
        var total = scar.deadTicks();
        var closing = (long) (total * (1 - ReactorBalance.DEAD_ZONE_CLOSING));
        assertThat(scar.radiusAt(1_000)).isEqualTo(scar.radius());
        assertThat(scar.radiusAt(1_000 + closing)).isEqualTo(scar.radius());
        assertThat(scar.radiusAt(1_000 + closing + (total - closing) / 2)).isCloseTo(scar.radius() / 2, within(0.1F));
        assertThat(scar.radiusAt(1_000 + total)).isZero();
        assertThat(scar.deadAt(1_000 + total)).isFalse();

        float last = scar.radius();
        for (long tick = 1_000; tick <= 1_000 + total; tick += 200)
        {
            assertThat(scar.radiusAt(tick)).isLessThanOrEqualTo(last);
            last = scar.radiusAt(tick);
        }
    }

    @Test
    void coversBlocksWithinItsRadiusOnly()
    {
        var scar = scar(0, 0, ReactorEssence.FIERY);
        assertThat(scar.deadCovers(8, 64, 0, 1_000)).isTrue();
        assertThat(scar.deadCovers(9, 64, 0, 1_000)).isFalse();
        assertThat(scar.deadCovers(5, 69, 5, 1_000)).isFalse();
        assertThat(scar.deadCovers(0, 64, 0, 1_000 + scar.deadTicks())).isFalse();
        assertThat(scar.aftermathCovers(30, 64, 0, 1_000)).isTrue();
        assertThat(scar.aftermathCovers(33, 64, 0, 1_000)).isFalse();
    }

    @Test
    void thePulseFoulsLessTheFurtherOut_andNothingAtTheEdge()
    {
        var scar = scar(1, 1, ReactorEssence.FIERY);
        assertThat(scar.foulChance(0)).isEqualTo(ReactorBalance.PULSE_FOUL_CHANCE);
        assertThat(scar.foulChance(scar.radius() / 2)).isCloseTo(ReactorBalance.PULSE_FOUL_CHANCE / 2, within(1e-6F));
        assertThat(scar.foulChance(scar.radius())).isZero();
        assertThat(scar.foulChance(scar.radius() + 5)).isZero();
        assertThat(scar.withRadius(0).foulChance(0)).isZero();
    }

    @Test
    void aRadiusCoveringABoxReachesItsFarthestCorner()
    {
        assertThat(ReactorScar.radiusCovering(0, 0, 0, -8, -8, -8, 8, 8, 8)).isEqualTo((float) Math.ceil(Math.sqrt(3 * 64)));
        var radius = ReactorScar.radiusCovering(-5, 0, -5, -8, -8, -8, 8, 8, 8);
        var scar = ReactorScar.left(1, -5, 0, -5, 0, 0, 0, null).withRadius(radius);
        for (int x = -8; x <= 8; x += 16)
            for (int y = -8; y <= 8; y += 16)
                for (int z = -8; z <= 8; z += 16)
                    assertThat(scar.deadCovers(x, y, z, 0)).isTrue();
    }

    @Test
    void itIsOverOnceTheLongerOfItsTwoParts()
    {
        var longDead = scar(1, 0, ReactorEssence.FIERY);
        assertThat(longDead.endsAt()).isEqualTo(1_000 + ReactorBalance.DEAD_ZONE_MAX_TICKS);
        var none = scar(0, 0, null);
        assertThat(none.endsAt()).isEqualTo(1_000 + ReactorBalance.DEAD_ZONE_MIN_TICKS);
        assertThat(none.over(none.endsAt() - 1)).isFalse();
        assertThat(none.over(none.endsAt())).isTrue();
    }

    @Test
    void anExitScarKeepsItsClockAndSizeAtItsOwnSpot()
    {
        var scar = scar(0.25F, 0.75F, ReactorEssence.STILLNESS).withRadius(60);
        var exit = scar.exitAt(2, 100, 70, -40);
        assertThat(exit.exit()).isTrue();
        assertThat(exit.start()).isEqualTo(scar.start());
        assertThat(exit.radius()).isEqualTo(ReactorScar.deadRadius(0.25F));
        assertThat(exit.aftermathTicks()).isEqualTo(scar.aftermathTicks());
        assertThat(exit.deadCovers(100, 70, -40, 1_000)).isTrue();
        assertThat(exit.deadCovers(0, 64, 0, 1_000)).isFalse();
    }

    @Test
    void itSurvivesSavingAndSending()
    {
        var scar = scar(0.4F, 0.6F, ReactorEssence.ALLICIUM).exitAt(7, -3, 12, 900);
        var saved = ReactorScar.CODEC.encodeStart(JsonOps.INSTANCE, scar).getOrThrow();
        assertThat(ReactorScar.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()).isEqualTo(scar);

        var none = scar(0.4F, 0.6F, null);
        var savedNone = ReactorScar.CODEC.encodeStart(JsonOps.INSTANCE, none).getOrThrow();
        assertThat(ReactorScar.CODEC.parse(JsonOps.INSTANCE, savedNone).getOrThrow()).isEqualTo(none);

        for (var sent : new ReactorScar[]{scar, none})
        {
            var buf = Unpooled.buffer();
            ReactorScar.STREAM_CODEC.encode(buf, sent);
            assertThat(ReactorScar.STREAM_CODEC.decode(buf)).isEqualTo(sent);
        }
    }

    @Test
    void foulingRipplesOutABlockATickWithARaggedFront()
    {
        assertThat(ReactorScar.foulDelay(0, 0)).isZero();
        assertThat(ReactorScar.foulDelay(0, -1)).isZero();
        assertThat(ReactorScar.foulDelay(20, 0)).isEqualTo(Math.round(20 / ReactorBalance.FOUL_RIPPLE_SPEED));
        assertThat(ReactorScar.foulDelay(20, 1) - ReactorScar.foulDelay(20, -1)).isEqualTo(2 * ReactorBalance.FOUL_RIPPLE_JITTER);
        assertThat(ReactorScar.foulDelay(32, 1)).isLessThanOrEqualTo(40);
    }
}
