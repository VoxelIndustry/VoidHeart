package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DaedalusWeedsTest
{
    private static final long[] SEEDS = { 0L, 1234L, -987654321L };
    private static final int PER_THEME = 4;
    private static final int SEARCH_RADIUS = 30;

    private static final int[] FACE_DX = { 0, 0, 0, 0, -1, 1 };
    private static final int[] FACE_DY = { -1, 1, 0, 0, 0, 0 };
    private static final int[] FACE_DZ = { 0, 0, -1, 1, 0, 0 };

    private static List<DistrictPos> districtsOf(DaedalusTheme theme, int wanted)
    {
        var found = new ArrayList<DistrictPos>();
        for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS && found.size() < wanted; z++)
        {
            for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS && found.size() < wanted; x++)
            {
                var pos = new DistrictPos(x, z);
                if (DaedalusTheme.at(pos) == theme)
                    found.add(pos);
            }
        }
        return found;
    }

    @Test
    void eachThemeButTheWrithingSproutsItsGrowth_onWholeStone_outOfDoorwaysAndTreads()
    {
        for (var theme : DaedalusTheme.values())
        {
            int grown = 0;
            for (long seed : SEEDS)
            {
                for (var pos : districtsOf(theme, PER_THEME))
                {
                    var plan = DistrictPlanner.generate(seed, pos);
                    var patches = DaedalusWeeds.of(plan);
                    var where = theme + " " + pos + " seed " + seed;
                    if (theme == DaedalusTheme.WRITHING)
                    {
                        assertTrue(patches.isEmpty(), where + " sprouted growth of its own");
                        continue;
                    }
                    grown += patches.size();
                    var canvases = new DaedalusAllicium.Canvases(plan);
                    var seen = new HashSet<String>();
                    for (var patch : patches)
                    {
                        var at = where + " at " + patch;
                        assertTrue(seen.add(patch.x() + "," + patch.y() + "," + patch.z()), at + " grows twice");
                        assertEquals(patch.wet() ? DaedalusMaterial.WATER : DaedalusMaterial.AIR, canvases.get(patch.x(), patch.y(), patch.z()), at);
                        assertEquals(theme == DaedalusTheme.CISTERN, patch.wet(), at);
                        var behind = canvases.get(patch.x() + FACE_DX[patch.face()], patch.y() + FACE_DY[patch.face()], patch.z() + FACE_DZ[patch.face()]);
                        assertTrue(DaedalusAllicium.SUPPORT.contains(behind), at + " clings to " + behind);
                        for (int side = 0; side < Compass.COUNT; side++)
                            assertFalse(DaedalusAllicium.PASSAGE.contains(canvases.get(patch.x() + Compass.dx(side), patch.y(), patch.z() + Compass.dz(side))),
                                    at + " stands in a doorway");
                        for (int below = 1; below <= 3; below++)
                            assertFalse(DaedalusAllicium.PASSAGE.contains(canvases.get(patch.x(), patch.y() - below, patch.z())), at + " takes a tread's headroom");
                        for (var bay : plan.stacks())
                        {
                            int[] zone = DaedalusStacks.zone(bay);
                            assertFalse(patch.x() >= zone[0] && patch.x() <= zone[2] && patch.z() >= zone[1] && patch.z() <= zone[3]
                                        && patch.y() >= bay.y() - 1 && patch.y() <= bay.y() + DaedalusStacks.HEIGHT, at + " grows in a bay of stacks");
                        }
                    }
                    assertEquals(patches, DaedalusWeeds.of(DistrictPlanner.generate(seed, pos)), where + " grows differently when asked again");
                }
            }
            if (theme != DaedalusTheme.WRITHING)
                assertTrue(grown > PER_THEME * SEEDS.length, theme + " sprouted only " + grown + " patches over all its districts");
        }
    }
}
