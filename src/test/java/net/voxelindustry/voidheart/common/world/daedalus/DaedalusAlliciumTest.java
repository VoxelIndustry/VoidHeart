package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DaedalusAlliciumTest
{
    private static final long[] SEEDS = { 0L, 1234L, -987654321L };
    private static final int PER_THEME = 3;
    private static final int SEARCH_RADIUS = 30;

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

    private static DaedalusCanvas painted(DistrictPlan plan)
    {
        var canvas = new DaedalusCanvas(DistrictPos.SIZE, DistrictPos.SIZE);
        canvas.reset(plan.pos.originX(), plan.pos.originZ());
        DistrictPainter.paint(plan, canvas);
        return canvas;
    }

    private static DaedalusWalker walked(DistrictPlan plan, DaedalusCanvas canvas)
    {
        var walker = new DaedalusWalker(canvas);
        var landing = plan.landings().getFirst();
        int along = landing.direction() == Compass.NORTH || landing.direction() == Compass.WEST ? 0 : DistrictPos.CELL - 1;
        walker.walkFrom(plan.pos.originX() + landing.i() * DistrictPos.CELL + (Compass.isAlongX(landing.direction()) ? along : 3),
                DistrictPos.floorY(landing.k()) + 1,
                plan.pos.originZ() + landing.j() * DistrictPos.CELL + (Compass.isAlongX(landing.direction()) ? 3 : along));
        return walker;
    }

    @Test
    void everyThemeGrowsAFewClustersOnWholeStone_inAirAndOutOfEveryPassage()
    {
        for (long seed : SEEDS)
        {
            for (var theme : DaedalusTheme.values())
            {
                for (var pos : districtsOf(theme, PER_THEME))
                {
                    var plan = DistrictPlanner.generate(seed, pos);
                    var where = theme + " " + pos + " seed " + seed;
                    var bundles = plan.allicium();
                    long hearts = bundles.stream().filter(bundle -> bundle.size() != net.voxelindustry.voidheart.common.content.crystal.BundleSize.SMALL).count();
                    assertTrue(bundles.size() >= DaedalusAllicium.MIN, bundles.size() + " bundles in " + where);
                    assertTrue(hearts >= 1, "No cluster's heart in " + where);

                    var canvas = painted(plan);
                    for (var bundle : bundles)
                    {
                        var at = bundle + " in " + where;
                        assertEquals(DaedalusMaterial.AIR, canvas.get(bundle.x(), bundle.y(), bundle.z()), "Grown inside something: " + at);
                        int[] behind = behind(bundle);
                        var support = canvas.get(behind[0], behind[1], behind[2]);
                        assertTrue(support != DaedalusMaterial.AIR && support.isPassable() == false, "Grown on " + support + ": " + at);
                        assertEquals(1, bundles.stream().filter(other -> other.x() == bundle.x() && other.y() == bundle.y() && other.z() == bundle.z()).count(),
                                "Two bundles in one block: " + at);
                    }
                }
            }
        }
    }

    @Test
    void noClusterCutsOffAnyPlaceAPlayerCouldReach_beyondTheBlocksItStandsIn()
    {
        for (long seed : SEEDS)
        {
            for (var theme : DaedalusTheme.values())
            {
                for (var pos : districtsOf(theme, 1))
                {
                    var plan = DistrictPlanner.generate(seed, pos);
                    var where = theme + " " + pos + " seed " + seed;
                    var canvas = painted(plan);
                    var before = walked(plan, canvas);

                    var bundles = plan.allicium();
                    for (var bundle : bundles)
                        canvas.set(bundle.x(), bundle.y(), bundle.z(), DaedalusMaterial.COLUMN);
                    var after = walked(plan, canvas);

                    for (int x = canvas.minX(); x <= canvas.maxX(); x++)
                    {
                        for (int z = canvas.minZ(); z <= canvas.maxZ(); z++)
                        {
                            for (int y = 1; y < DistrictPos.TOP_Y - 1; y++)
                            {
                                if (!before.hasReached(x, y, z) || after.hasReached(x, y, z))
                                    continue;
                                int fx = x, fy = y, fz = z;
                                // Only the blocks a bundle takes, and the spot under one hung at head height, may be lost
                                assertTrue(bundles.stream().anyMatch(bundle -> bundle.x() == fx && bundle.z() == fz && bundle.y() >= fy && bundle.y() <= fy + 2),
                                        "A cluster cut off " + x + " " + y + " " + z + " in " + where);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void theSameDistrictGrowsTheSameAllicium()
    {
        var pos = new DistrictPos(3, -2);
        assertEquals(DistrictPlanner.generate(99L, pos).allicium(), DistrictPlanner.generate(99L, pos).allicium());
    }

    @Test
    void aBundleHungFromACeilingLeavesTwoBlocksOfAirUnderIt_andNoneTakesATreadsHeadroom()
    {
        for (long seed : SEEDS)
        {
            for (var theme : DaedalusTheme.values())
            {
                for (var pos : districtsOf(theme, PER_THEME))
                {
                    var plan = DistrictPlanner.generate(seed, pos);
                    var canvas = painted(plan);
                    for (var bundle : plan.allicium())
                    {
                        var at = bundle + " in " + theme + " " + pos + " seed " + seed;
                        for (int below = 1; below <= 3; below++)
                        {
                            var under = canvas.get(bundle.x(), bundle.y() - below, bundle.z());
                            assertFalse(under.isStep(), "Over a tread: " + at);
                            if (bundle.facing() == DaedalusAllicium.DOWN && below <= 2)
                                assertEquals(DaedalusMaterial.AIR, under, "Hung too low: " + at);
                        }
                    }
                }
            }
        }
    }

    private static int[] behind(DaedalusAllicium.Bundle bundle)
    {
        return switch (bundle.facing())
        {
            case DaedalusAllicium.DOWN -> new int[] { bundle.x(), bundle.y() + 1, bundle.z() };
            case DaedalusAllicium.UP -> new int[] { bundle.x(), bundle.y() - 1, bundle.z() };
            case DaedalusAllicium.NORTH -> new int[] { bundle.x(), bundle.y(), bundle.z() + 1 };
            case DaedalusAllicium.SOUTH -> new int[] { bundle.x(), bundle.y(), bundle.z() - 1 };
            case DaedalusAllicium.WEST -> new int[] { bundle.x() + 1, bundle.y(), bundle.z() };
            default -> new int[] { bundle.x() - 1, bundle.y(), bundle.z() };
        };
    }
}
