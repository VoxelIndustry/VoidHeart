package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class RunnerRulesTest
{
    @Test
    void oneAtEdenKeepsTwoAndOneMoreForEachThreeKindsUpToFour()
    {
        assertEquals(0, RunnerRules.keeps(OvergrowthStage.EDEN.kinds - 1));
        assertEquals(2, RunnerRules.keeps(12));
        assertEquals(2, RunnerRules.keeps(14));
        assertEquals(3, RunnerRules.keeps(15));
        assertEquals(4, RunnerRules.keeps(18));
        assertEquals(4, RunnerRules.keeps(60));
    }

    @Test
    void itsRunnersGoFarOutAndWellApart()
    {
        for (int seed = 0; seed < 300; seed++)
        {
            var random = new SplittableRandom(seed);
            var sites = new ArrayList<int[]>();
            for (int i = 0; i < 4; i++)
            {
                var site = RunnerRules.site(random, sites);
                assertNotNull(site, "no way left for the " + i + "th of seed " + seed);
                double away = Math.hypot(site[0], site[1]);
                assertTrue(away >= RunnerRules.NEAREST - 1 && away <= RunnerRules.FURTHEST + 1, "one goes " + away);
                for (var other : sites)
                    assertTrue(RunnerRules.apart(site, other) >= RunnerRules.APART, "two are " + RunnerRules.apart(site, other) + " degrees apart");
                sites.add(site);
            }
        }
    }

    @Test
    void howFarRoundTwoAreGoesTheShortWay()
    {
        assertEquals(20, RunnerRules.apart(new int[] { (int) (1000 * Math.cos(Math.toRadians(170))), (int) (1000 * Math.sin(Math.toRadians(170))) },
                new int[] { (int) (1000 * Math.cos(Math.toRadians(-170))), (int) (1000 * Math.sin(Math.toRadians(-170))) }), 0.2);
    }

    @Test
    void strainsTakeTurns()
    {
        assertFalse(RunnerRules.third(0, 0));
        assertTrue(RunnerRules.third(1, 0));
        assertFalse(RunnerRules.third(1, 1));
    }

    @Test
    void aHopBrownsBeforeItFallsApart()
    {
        assertEquals(0, RunnerRules.dried(-5));
        assertEquals(1, RunnerRules.dried(RunnerRules.BROWNS));
        assertEquals(1, RunnerRules.holds(RunnerRules.BROWNS));
        assertEquals(0, RunnerRules.holds(RunnerRules.GONE));
    }

    @Test
    void aWayStartsAtItsFootAndEndsJustShortOfWhereItGoes()
    {
        for (int seed = 0; seed < 200; seed++)
        {
            var way = new RunnerWay(seed * 97, 150 - seed, 130 + seed / 3);
            assertEquals(0, way.x(0), 1.0E-6);
            assertEquals(0, way.z(0), 1.0E-6);
            double left = Math.hypot(way.x(way.length()) - way.dx(), way.z(way.length()) - way.dz());
            assertTrue(left > 1 && left < 1.8, "it ends " + left + " blocks short");
            int hops = 0;
            for (int i = 0; i < way.stretches(); i++)
            {
                assertTrue(way.hops(i) >= 1 && way.hops(i) <= RunnerWay.STRETCH);
                hops += way.hops(i);
            }
            assertEquals(way.hops(), hops);
        }
    }

    @Test
    void aPieceTouchesTheGroundBetweenHopsAndClearsWhatIsUnderThem()
    {
        var way = new RunnerWay(41, 160, -120);
        RunnerLand.Ground hills = (x, z) -> 64 + (int) Math.round(Math.sin(x * 0.15) * 4 + Math.cos(z * 0.21) * 3) + (Math.floorMod(x + z, 11) == 0 ? 3 : 0);
        for (int piece = 0; piece < way.stretches(); piece++)
        {
            var land = RunnerLand.of(way, piece, 0.5, 0.5, hills);
            float from = piece * RunnerWay.STRETCH * RunnerWay.HOP;
            int foot = hills.at((int) Math.floor(0.5 + way.x(from)), (int) Math.floor(0.5 + way.z(from)));
            for (int half = 0; half <= land.length() * 2; half++)
            {
                float along = half / 2F;
                int under = hills.at((int) Math.floor(0.5 + way.x(from + along)), (int) Math.floor(0.5 + way.z(from + along)));
                if (along % RunnerWay.HOP == 0)
                    assertEquals(under - foot, land.up(along), 1.0E-4, "it doesn't touch the ground at " + along);
                else
                    assertTrue(land.up(along) >= under - foot, "it goes through the ground at " + along + " of piece " + piece);
            }
            var again = RunnerLand.unpacked(land.packedNodes(), land.packedRises());
            assertArrayEquals(land.nodes(), again.nodes());
            assertArrayEquals(land.rises(), again.rises());
        }
    }
}
