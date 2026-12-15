package net.voxelindustry.voidheart.common.content.allicium;

import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AlliciumShadeTest
{
    @Test
    void theDarkIsWholeAtABundlesHeart_andFadesToNothingAtItsReach()
    {
        for (var size : BundleSize.values())
        {
            assertEquals(15, AlliciumShade.dim(size, 0), size + " at its heart");
            var reach = AlliciumShade.reach(size);
            assertEquals(0, AlliciumShade.dim(size, reach * reach), size + " at its reach");
            var last = 15;
            for (int distSq = 0; distSq < reach * reach; distSq++)
            {
                var dim = AlliciumShade.dim(size, distSq);
                assertTrue(dim <= last, size + " grows darker going out at " + distSq);
                last = dim;
            }
        }
    }

    @Test
    void aLargerBundleReachesFartherAndDarker()
    {
        for (int distSq = 0; distSq < 64; distSq++)
        {
            assertTrue(AlliciumShade.dim(BundleSize.MEDIUM, distSq) >= AlliciumShade.dim(BundleSize.SMALL, distSq));
            assertTrue(AlliciumShade.dim(BundleSize.LARGE, distSq) >= AlliciumShade.dim(BundleSize.MEDIUM, distSq));
        }
        assertTrue(AlliciumShade.reach(BundleSize.LARGE) > AlliciumShade.reach(BundleSize.SMALL));
    }

    @Test
    void lightIsTakenOffNearASource_onlyThere_andNeverBelowNothing()
    {
        var sources = new AlliciumShade.Sources();
        assertTrue(sources.isEmpty());
        assertEquals(12, AlliciumShade.shaded(sources, 0, 64, 0, 12));

        sources.add(new AlliciumShade.Source(100, 64, 100, BundleSize.LARGE));
        assertEquals(0, AlliciumShade.shaded(sources, 100, 64, 100, 14), "At the bundle itself");
        assertEquals(0, AlliciumShade.shaded(sources, 102, 64, 100, 9), "Within its core");
        assertEquals(12, AlliciumShade.shaded(sources, 100, 64, 120, 12), "Out of reach");
        var halfway = AlliciumShade.shaded(sources, 105, 64, 100, 15);
        assertTrue(halfway > 0 && halfway < 15, "Halfway out reads " + halfway);
        assertEquals(0, AlliciumShade.shaded(sources, 100, 64, 100, 0));
    }

    @Test
    void theDarkCrossesSectionBorders_andTheNearestOrDarkestSourceWins()
    {
        var sources = new AlliciumShade.Sources();
        // Right on a section's edge, so its dark reaches the neighbouring sections on every side
        sources.add(new AlliciumShade.Source(16, 16, 16, BundleSize.MEDIUM));
        assertEquals(15 - AlliciumShade.dim(BundleSize.MEDIUM, 9), AlliciumShade.shaded(sources, 13, 16, 16, 15));
        assertEquals(15 - AlliciumShade.dim(BundleSize.MEDIUM, 9), AlliciumShade.shaded(sources, 16, 13, 16, 15));

        sources.add(new AlliciumShade.Source(10, 16, 16, BundleSize.SMALL));
        assertEquals(0, AlliciumShade.shaded(sources, 10, 16, 16, 15), "Beside the second one");
        assertEquals(15 - AlliciumShade.dim(BundleSize.MEDIUM, 9), AlliciumShade.shaded(sources, 13, 16, 16, 15),
                "The medium one is darker there than the small one");
    }

    @Test
    void removingASourceGivesTheLightBack_andGivesTheSectionsToRedraw()
    {
        var sources = new AlliciumShade.Sources();
        var added = sources.add(new AlliciumShade.Source(-5, 70, 40, BundleSize.SMALL));
        assertArrayEquals(new int[] { -1, 4, 2, -1, 4, 2 }, added);
        sources.add(new AlliciumShade.Source(-5, 70, 40, BundleSize.SMALL));
        assertEquals(0, AlliciumShade.shaded(sources, -5, 70, 40, 15));

        assertArrayEquals(added, sources.remove(-5, 70, 40));
        assertTrue(sources.isEmpty(), "Filed twice, it still comes out whole");
        assertEquals(15, AlliciumShade.shaded(sources, -5, 70, 40, 15));
        assertNull(sources.remove(-5, 70, 40));
    }

    @Test
    void onlyASourceThatDarkensTheSkyShadesSkyLight()
    {
        var sources = new AlliciumShade.Sources();
        sources.add(new AlliciumShade.Source(0, 64, 0, BundleSize.LARGE));
        assertFalse(sources.darkensSky(), "A bundle leaves the sky alone");
        assertEquals(15, AlliciumShade.shaded(sources, 0, 64, 0, 15, true));
        assertEquals(0, AlliciumShade.shaded(sources, 0, 64, 0, 15, false));

        var scar = new AlliciumShade.Source(40, 64, 0, 24, 6, true);
        sources.add(scar);
        assertTrue(sources.darkensSky());
        assertEquals(0, AlliciumShade.shaded(sources, 45, 64, 0, 15, true), "Within its core the sky is wholly dark");
        assertEquals(15, AlliciumShade.shaded(sources, 64, 64, 0, 15, true), "At its reach the sky is whole");
        assertTrue(AlliciumShade.shaded(sources, 55, 64, 0, 15, true) > 0 && AlliciumShade.shaded(sources, 55, 64, 0, 15, true) < 15);

        sources.remove(scar);
        assertFalse(sources.darkensSky(), "Taken out, it leaves the sky alone again");
    }
}
