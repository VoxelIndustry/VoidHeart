package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DaedalusDrawersTest
{
    private static final long[] SEEDS = { 0L, 1234L, -987654321L, 7L, 42L };
    private static final int PER_THEME = 6;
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

    @Test
    void anArchivesRegistrarRoomHasFourToSixDrawersInItsWalls_eachWithRoomToStandBeforeIt()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.ARCHIVE, PER_THEME))
            {
                var plan = DistrictPlanner.generate(seed, pos);
                String where = pos + " seed " + seed;
                var room = DaedalusDrawers.registrarRoom(plan);
                assertNotNull(room, "No Registrar's room in " + where);
                var drawers = plan.drawers();
                assertTrue(drawers.size() >= DaedalusDrawers.MIN && drawers.size() <= DaedalusDrawers.MAX, drawers.size() + " drawers in " + where);

                var canvas = painted(plan);
                var walker = new DaedalusWalker(canvas);
                var landing = plan.landings().getFirst();
                int along = landing.direction() == Compass.NORTH || landing.direction() == Compass.WEST ? 0 : DistrictPos.CELL - 1;
                walker.walkFrom(plan.pos.originX() + landing.i() * DistrictPos.CELL + (Compass.isAlongX(landing.direction()) ? along : 3),
                        DistrictPos.floorY(landing.k()) + 1,
                        plan.pos.originZ() + landing.j() * DistrictPos.CELL + (Compass.isAlongX(landing.direction()) ? 3 : along));
                int minX = plan.pos.originX() + room.minI() * DistrictPos.CELL, maxX = plan.pos.originX() + (room.maxI() + 1) * DistrictPos.CELL - 1;
                int minZ = plan.pos.originZ() + room.minJ() * DistrictPos.CELL, maxZ = plan.pos.originZ() + (room.maxJ() + 1) * DistrictPos.CELL - 1;
                for (var drawer : drawers)
                {
                    var at = drawer + " in " + where;
                    assertEquals(DistrictPos.floorY(room.minK()) + DaedalusDrawers.HEIGHT, drawer.y(), "Drawer at the wrong height: " + at);
                    var wall = canvas.get(drawer.x(), drawer.y(), drawer.z());
                    assertTrue(wall == DaedalusMaterial.WALL || wall == DaedalusMaterial.PANEL, "Drawer set in " + wall + ": " + at);
                    int x = drawer.frontX(), z = drawer.frontZ(), feet = drawer.y() - 1;
                    assertTrue(x >= minX && x <= maxX && z >= minZ && z <= maxZ, "Drawer facing out of its room: " + at);
                    assertEquals(DaedalusMaterial.AIR, canvas.get(x, feet, z), "Nothing to stand in before " + at);
                    assertFalse(DaedalusDrawers.inBay(plan, drawer), "A bay of stacks rolls before " + at);
                    assertEquals(DaedalusMaterial.AIR, canvas.get(x, feet + 1, z), "Nothing to stand in before " + at);
                    assertTrue(walker.hasReached(x, feet, z), "No way to the drawer " + at);
                    for (var other : drawers)
                    {
                        if (other != drawer)
                            assertTrue(Math.max(Math.abs(other.x() - drawer.x()), Math.abs(other.z() - drawer.z())) >= DaedalusDrawers.SPACING,
                                    "Drawers crowded: " + other + " beside " + at);
                    }
                }
            }
        }
    }

    @Test
    void districtsWithoutARegistrarHaveNoDrawers()
    {
        for (var theme : DaedalusTheme.values())
        {
            if (theme == DaedalusTheme.ARCHIVE)
                continue;
            for (var pos : districtsOf(theme, 2))
                assertTrue(DistrictPlanner.generate(SEEDS[0], pos).drawers().isEmpty(), "Drawers in a " + theme + " district at " + pos);
        }
    }

    @Test
    void drawersAreTheSameWhereverTheyAreAsked()
    {
        var pos = districtsOf(DaedalusTheme.ARCHIVE, 1).getFirst();
        assertEquals(DistrictPlanner.generate(SEEDS[1], pos).drawers(), DistrictPlanner.generate(SEEDS[1], pos).drawers());
    }
}
