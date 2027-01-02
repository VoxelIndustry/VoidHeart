package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TableDarkTest
{
    private static final Vec3 EYE = new Vec3(1.5, 0.9, 4);

    private static OculusFootprint table()
    {
        return OculusFootprint.of(BlockPos.betweenClosedStream(0, 0, 0, 2, 0, 2).map(BlockPos::immutable).toList());
    }

    private static void ticks(TableDark dark, int ticks, boolean shown, boolean waits, int nearness)
    {
        for (int tick = 0; tick < ticks; tick++)
            dark.tick(shown, waits, nearness);
    }

    @Test
    void goesOutInTwoSecondsThenLightsItsGold()
    {
        var dark = new TableDark();
        assertThat(dark.tick(true, true, 0)).isTrue();
        assertThat(dark.tick(true, true, 0)).isFalse();
        ticks(dark, 37, true, true, 0);
        assertThat(dark.out()).isFalse();
        assertThat(dark.gold(table(), EYE, 1)[3]).isZero();
        ticks(dark, 2, true, true, 0);
        assertThat(dark.out()).isTrue();
        ticks(dark, 40, true, true, 0);
        assertThat(dark.gold(table(), EYE, 1)[3]).isEqualTo(1);
    }

    @Test
    void lightsUpAgainOnceItIsHeardOrShowsAWar()
    {
        var dark = new TableDark();
        ticks(dark, 90, true, true, 0);
        ticks(dark, 60, true, false, 0);
        assertThat(dark.dark(1)).isZero();
        assertThat(dark.gold(table(), EYE, 1)[3]).isZero();
        ticks(dark, 90, true, true, 0);
        ticks(dark, 60, false, true, 0);
        assertThat(dark.dark(1)).isZero();
    }

    @Test
    void itsGoldIsOutAtOnceOnceTheSceneIsOver()
    {
        var dark = new TableDark();
        ticks(dark, 100, true, true, 0);
        dark.quench();
        assertThat(dark.gold(table(), EYE, 0)[3]).isZero();
        assertThat(dark.out()).isTrue();
    }

    @Test
    void theSpeckNearsAndBrightensAndStaysFainterThanWhatWaits()
    {
        for (int nearness = 1; nearness < 12; nearness++)
        {
            assertThat(TableDark.deep(nearness + 1)).isLessThanOrEqualTo(TableDark.deep(nearness));
            assertThat(TableDark.speck(nearness + 1)).isGreaterThanOrEqualTo(TableDark.speck(nearness));
            assertThat(TableDark.speck(nearness)).isBetween(0.2F, 0.8F);
            assertThat(TableDark.deep(nearness)).isGreaterThan(8);
        }
        var dark = new TableDark();
        ticks(dark, 60, true, false, 1);
        assertThat(dark.dark(1)).isZero();
        float far = dark.gold(table(), EYE, 1)[1];
        ticks(dark, 200, true, false, 3);
        assertThat(dark.gold(table(), EYE, 1)[1]).isLessThan(far - 10);
    }

    @Test
    void itsGoldIsSeenThroughTheTopFromWhereverItIsLookedAt()
    {
        var dark = new TableDark();
        ticks(dark, 100, true, true, 0);
        for (int way = 0; way < 16; way++)
        {
            double turn = way * Math.PI / 8;
            var gold = dark.gold(table(), new Vec3(1.5 + 4 * Math.cos(turn), 0.9, 1.5 + 4 * Math.sin(turn)), 1);
            assertThat(gold[0]).isBetween(0.5F, 2.5F);
            assertThat(gold[2]).isBetween(0.5F, 2.5F);
        }
        var over = dark.gold(table(), new Vec3(1.5, 2, 1.5), 1);
        assertThat(over[0]).isEqualTo(1.5F);
        assertThat(over[1]).isEqualTo(8);
    }
}
