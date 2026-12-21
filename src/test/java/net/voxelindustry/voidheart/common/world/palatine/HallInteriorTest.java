package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HallInteriorTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    /** The area searched round the middle, this far each way. */
    private static final int REACH = 640;
    /** The least share of the halls drawn to hold an interior that find room for it. */
    private static final double FILLED = 0.9;

    /** The halls scattered round the middle drawn to hold an interior of this kind. */
    private static List<Volume> halls(long seed, HallInterior.Kind kind)
    {
        var halls = new ArrayList<Volume>();
        for (var v : PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH).volumes())
        {
            if (HallInterior.kindOf(seed, v) == kind)
                halls.add(v);
        }
        return halls;
    }

    @Test
    void mostHallsFindRoomForTheirInterior()
    {
        Map<HallInterior.Kind, int[]> counts = new EnumMap<>(HallInterior.Kind.class);
        for (long seed : SEEDS)
        {
            for (var kind : List.of(HallInterior.Kind.CARCERI, HallInterior.Kind.HYPOSTYLE))
            {
                for (var hall : halls(seed, kind))
                {
                    var count = counts.computeIfAbsent(kind, key -> new int[2]);
                    count[1]++;
                    if (HallInterior.of(seed, hall, null) != null)
                        count[0]++;
                }
            }
        }
        counts.forEach((kind, count) -> System.out.printf("%d of %d %s halls filled%n", count[0], count[1], kind));
        assertThat(counts).containsKeys(HallInterior.Kind.CARCERI, HallInterior.Kind.HYPOSTYLE);
        int filled = counts.values().stream().mapToInt(count -> count[0]).sum();
        int drawn = counts.values().stream().mapToInt(count -> count[1]).sum();
        assertThat(filled).as("halls filled of %d", drawn).isGreaterThanOrEqualTo((int) Math.ceil(drawn * FILLED));
    }

    @Test
    void reachEveryTier()
    {
        for (long seed : SEEDS)
        {
            for (var kind : List.of(HallInterior.Kind.CARCERI, HallInterior.Kind.HYPOSTYLE))
            {
                for (var hall : halls(seed, kind))
                {
                    var interior = HallInterior.of(seed, hall, null);
                    if (interior == null)
                        continue;
                    var site = HallInterior.Site.of(HallInterior.around(seed, hall), hall);
                    assertThat(site).isNotNull();
                    assertThat(interior.joined).as("%s at %d %d", kind, hall.centreX(), hall.centreZ()).containsAll(site.tiers.values());
                    assertThat(interior.flights).as("%s at %d %d", kind, hall.centreX(), hall.centreZ()).isNotEmpty();
                }
            }
        }
    }

    /** A region's plan and the plan round a hall alone lay the same interior in it, so deciding and laying agree. */
    @Test
    void areTheSameWhateverPlanTheyAreWorkedOutIn()
    {
        for (long seed : SEEDS)
        {
            var field = PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH);
            var whole = new VolumePlan(seed, false, -REACH, -REACH, REACH, REACH, VolumePlan.settle(field, v -> Fate.KEPT), field.lightwells(), field.rifts());
            whole.prepare();
            int compared = 0;
            for (var kind : List.of(HallInterior.Kind.CARCERI, HallInterior.Kind.HYPOSTYLE))
            {
                for (var hall : halls(seed, kind))
                {
                    if (!whole.covers(hall, HallInterior.MARGIN))
                        continue;
                    HallInterior.clear();
                    var inWhole = HallInterior.of(seed, hall, whole);
                    HallInterior.clear();
                    var alone = HallInterior.of(seed, hall, null);
                    String name = kind + " at " + hall.centreX() + " " + hall.centreZ();
                    if (inWhole == null || alone == null)
                    {
                        assertThat(inWhole).as(name).isNull();
                        assertThat(alone).as(name).isNull();
                        continue;
                    }
                    assertThat(inWhole.solid).as(name).isEqualTo(alone.solid);
                    assertThat(inWhole.decks).as(name).isEqualTo(alone.decks);
                    assertThat(inWhole.detail).as(name).isEqualTo(alone.detail);
                    assertThat(inWhole.flights).as(name).isEqualTo(alone.flights);
                    assertThat(inWhole.spots).as(name).isEqualTo(alone.spots);
                    assertThat(inWhole.joined).as(name).isEqualTo(alone.joined);
                    compared++;
                }
            }
            assertThat(compared).as("interiors compared for seed %d", seed).isPositive();
        }
        HallInterior.clear();
    }
}
