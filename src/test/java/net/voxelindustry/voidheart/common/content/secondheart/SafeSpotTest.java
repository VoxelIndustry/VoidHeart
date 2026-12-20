package net.voxelindustry.voidheart.common.content.secondheart;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SafeSpotTest
{
    private static final Vec3 DEATH     = new Vec3(10.5, 64, -3.5);
    private static final Vec3 LAST_SAFE = new Vec3(8.5, 70, -1.5);
    private static final Vec3 FALLBACK  = new Vec3(10.5, 90, -3.5);

    @Test
    void choose_givenSafeDeathSpot_thenReformsThere()
    {
        assertThat(SafeSpot.choose(DEATH, SafeSpot.Hazards.NONE, LAST_SAFE, SafeSpot.Hazards.NONE, FALLBACK)).isEqualTo(DEATH);
    }

    @Test
    void choose_givenEachHazard_thenLastSafeSpot()
    {
        var hazards = new SafeSpot.Hazards[]{
                new SafeSpot.Hazards(true, false, false, false),
                new SafeSpot.Hazards(false, true, false, false),
                new SafeSpot.Hazards(false, false, true, false),
                new SafeSpot.Hazards(false, false, false, true)};
        for (var hazard : hazards)
            assertThat(SafeSpot.choose(DEATH, hazard, LAST_SAFE, SafeSpot.Hazards.NONE, FALLBACK)).as("%s", hazard).isEqualTo(LAST_SAFE);
    }

    @Test
    void choose_givenUnsafeAndNoLastSafe_thenFallback()
    {
        assertThat(SafeSpot.choose(DEATH, new SafeSpot.Hazards(false, true, false, false), null, SafeSpot.Hazards.NONE, FALLBACK)).isEqualTo(FALLBACK);
    }

    @Test
    void choose_givenLastSafeNowUnsafe_thenFallback()
    {
        var walledIn = new SafeSpot.Hazards(false, false, true, false);
        assertThat(SafeSpot.choose(DEATH, new SafeSpot.Hazards(true, false, false, false), LAST_SAFE, walledIn, FALLBACK)).isEqualTo(FALLBACK);
    }

    @Test
    void remember_onlyOnDryGroundWithoutHazards()
    {
        assertThat(SafeSpot.remember(true, false, SafeSpot.Hazards.NONE)).isTrue();
        assertThat(SafeSpot.remember(false, false, SafeSpot.Hazards.NONE)).isFalse();
        assertThat(SafeSpot.remember(true, true, SafeSpot.Hazards.NONE)).isFalse();
        assertThat(SafeSpot.remember(true, false, new SafeSpot.Hazards(false, true, false, false))).isFalse();
    }

    @Test
    void choose_givenSafeDeathSpot_thenNeverWorksOutTheFallback()
    {
        assertThat(SafeSpot.choose(DEATH, SafeSpot.Hazards.NONE, null, SafeSpot.Hazards.NONE, () ->
        {
            throw new AssertionError("The fallback searches the world, so it should only be worked out when needed");
        })).isEqualTo(DEATH);
    }

    @Test
    void nearby_startsAtTheSpotAndWidensOutward()
    {
        var order = SafeSpot.nearby();
        assertThat(order.getFirst()).containsExactly(0, 0, 0);
        assertThat(order).hasSize((2 * SafeSpot.NEARBY_ACROSS + 1) * (2 * SafeSpot.NEARBY_ACROSS + 1) * (2 * SafeSpot.NEARBY_UP_DOWN + 1));
        for (int i = 1; i < order.size(); i++)
            assertThat(distance(order.get(i))).isGreaterThanOrEqualTo(distance(order.get(i - 1)));
    }

    @Test
    void nearby_triesLevelGroundBeforeAboveOrBelowAtTheSameDistance()
    {
        var order = SafeSpot.nearby();
        assertThat(indexOf(order, 1, 0, 0)).isLessThan(indexOf(order, 0, 1, 0));
    }

    @Test
    void column_goesOutFromTheSpotBelowFirst()
    {
        assertThat(SafeSpot.column(60, 1, 126)).startsWith(60, 59, 61, 58, 62);
    }

    @Test
    void column_neverReachesPastItsBounds()
    {
        var heights = SafeSpot.column(120, 1, 126);
        assertThat(heights).hasSize(126).doesNotHaveDuplicates();
        assertThat(heights).allMatch(y -> y >= 1 && y <= 126);
        assertThat(heights.getLast()).isEqualTo(1);
    }

    @Test
    void column_givenSpotAboveTheCeiling_thenStillCoversTheWholeColumnBelowIt()
    {
        assertThat(SafeSpot.column(140, 1, 126)).hasSize(126).first().isEqualTo(126);
    }

    private static int distance(int[] o)
    {
        return o[0] * o[0] + o[1] * o[1] + o[2] * o[2];
    }

    private static int indexOf(java.util.List<int[]> order, int x, int y, int z)
    {
        for (int i = 0; i < order.size(); i++)
            if (order.get(i)[0] == x && order.get(i)[1] == y && order.get(i)[2] == z)
                return i;
        return -1;
    }
}
