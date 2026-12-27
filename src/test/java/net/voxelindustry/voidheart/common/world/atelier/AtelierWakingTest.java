package net.voxelindustry.voidheart.common.world.atelier;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static org.assertj.core.api.Assertions.assertThat;

class AtelierWakingTest
{
    private final AtelierPlan plan = AtelierPlan.get();
    private final AtelierWaking waking = AtelierWaking.get();

    /** Played out, the wave leaves every lamp inside the door lit, but the vault's and the study's, and leaves the forecourt's alone. */
    @Test
    void theWaveLightsEveryLampButTheVaultsAndTheStudys()
    {
        var last = new HashMap<Long, Boolean>();
        for (int tick = 0; tick < waking.duration(); tick++)
            for (var event : waking.at(tick))
                if (event.kind() == AtelierWaking.Kind.LAMP)
                    last.put(key(event.x(), event.y(), event.z()), event.on());
        int lamps = 0;
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int z = 0; z < LENGTH; z++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    int placed = plan.prop(x, y, z);
                    if (placed == NO_PROP || isUnderwayProp(placed) || !AtelierProp.of(propOrdinal(placed)).isLamp())
                        continue;
                    lamps++;
                    boolean later = AtelierWaking.afterTheFight(x, y, z);
                    boolean outside = AtelierWaking.outside(z);
                    assertThat(last.get(key(x, y, z))).as("lamp at %d %d %d", x, y, z).isEqualTo(later || outside ? null : Boolean.TRUE);
                    int lx = x, ly = y, lz = z;
                    if (later)
                        assertThat(waking.afterTheFight()).anyMatch(event -> event.x() == lx && event.y() == ly && event.z() == lz);
                }
            }
        }
        assertThat(lamps).isGreaterThan(300);
        assertThat(waking.afterTheFight()).isNotEmpty();
    }

    /** An atelier written before the vault's window has a lamp where it hangs now, which still lights with the rest of the vault. */
    @Test
    void theLampTheWindowReplacedStillLights()
    {
        assertThat(plan.takenLamps()).isNotEmpty().allSatisfy(lamp ->
        {
            assertThat(AtelierWaking.afterTheFight(lamp[0], lamp[1], lamp[2])).isTrue();
            assertThat(waking.afterTheFight()).contains(new AtelierWaking.Event(AtelierWaking.Kind.LAMP, lamp[0], lamp[1], lamp[2], true));
        });
    }

    /** The power runs in from the door: the Hall of Instruments is lit before the factory, and the whole wave takes about five seconds. */
    @Test
    void itRunsInFromTheDoor()
    {
        var first = firstCatches();
        var hall = plan.room(AtelierRoomKind.HALL_OF_INSTRUMENTS);
        var boilers = plan.room(AtelierRoomKind.BOILER_HALL);
        int hallLatest = 0, boilersEarliest = Integer.MAX_VALUE;
        for (var entry : first.entrySet())
        {
            int x = (int) (entry.getKey() >> 40), z = (int) (entry.getKey() >> 20 & 0xFFFFF), y = (int) (entry.getKey() & 0xFFFFF);
            if (hall.contains(x, y, z))
                hallLatest = Math.max(hallLatest, entry.getValue());
            if (boilers.contains(x, y, z))
                boilersEarliest = Math.min(boilersEarliest, entry.getValue());
        }
        assertThat(hallLatest).isLessThan(boilersEarliest);
        assertThat(waking.duration()).isBetween(AtelierWaking.WAVE_TICKS, AtelierWaking.WAVE_TICKS + 25);
    }

    /** Most lamps stutter before they hold, and a few only catch on a second try well after their neighbours. */
    @Test
    void lampsStutterAndSomeCatchLate()
    {
        var events = new HashMap<Long, Integer>();
        var lateOnes = 0;
        var catches = new HashMap<Long, Integer>();
        for (int tick = 0; tick < waking.duration(); tick++)
        {
            for (var event : waking.at(tick))
            {
                if (event.kind() != AtelierWaking.Kind.LAMP)
                    continue;
                long key = key(event.x(), event.y(), event.z());
                events.merge(key, 1, Integer::sum);
                if (event.on() && catches.containsKey(key) && tick - catches.get(key) > 5)
                    lateOnes++;
                catches.putIfAbsent(key, tick);
            }
        }
        assertThat(events.values()).allMatch(count -> count >= 3);
        assertThat(lateOnes).isPositive();
    }

    @Test
    void theStarChartTheOrreryTheFlywheelAndTheManifoldsWake()
    {
        int stars = 0, tiles = 0;
        boolean orrery = false, flywheel = false;
        int hisses = 0;
        for (int tick = 0; tick < waking.duration(); tick++)
        {
            for (var event : waking.at(tick))
            {
                switch (event.kind())
                {
                    case STAR -> stars++;
                    case ORRERY -> orrery = event.x() == CENTRE_X && event.y() == ORRERY_Y && event.z() == CENTRE_Z;
                    case FLYWHEEL -> flywheel = true;
                    case HISS -> hisses++;
                    default ->
                    {
                    }
                }
            }
        }
        for (int z = 0; z < LENGTH; z++)
            for (int x = 0; x < WIDTH; x++)
                if (plan.material(x, FOUNDRY_FLOOR, z) == AtelierMaterial.STAR_FLOOR)
                    tiles++;
        assertThat(stars).isEqualTo(tiles);
        assertThat(orrery).isTrue();
        assertThat(flywheel).isTrue();
        assertThat(hisses).isGreaterThanOrEqualTo(4);
    }

    private Map<Long, Integer> firstCatches()
    {
        var first = new HashMap<Long, Integer>();
        for (int tick = 0; tick < waking.duration(); tick++)
            for (var event : waking.at(tick))
                if (event.kind() == AtelierWaking.Kind.LAMP && event.on())
                    first.putIfAbsent(key(event.x(), event.y(), event.z()), tick);
        return first;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) | ((long) z << 20) | y;
    }
}
