package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;

/**
 * A hall whose walls are lined with alcoves at its floor and at every tier, each holding a figure of living metal standing upright, more than four
 * times a player's height, facing the hall's middle: the court's attendants asleep in their places. An alcove is cut into the wall only where the
 * wall is whole and a floor or a tier's deck lies before it, so none opens into another space. Its tiers stay as a bare hall's, climbed up its walls.
 */
final class SleepersCourt
{
    /** The alcoves stand on a world grid this far apart along each wall. */
    static final int PITCH = 8;
    /** An alcove's width, height and depth into the wall, which is {@link PalatineVolumes#WALL} thick. */
    static final int WIDTH = 5;
    static final int HEIGHT = 9;
    static final int DEPTH = 3;
    /** A figure's height, standing on the alcove's floor. */
    static final int FIGURE = Sleeper.HEIGHT;
    /** How far from the hall's corners the alcoves keep. */
    private static final int CORNER = 4;

    private final HallInterior.Site site;
    private final Volume hall;
    private final HallInterior interior;

    private SleepersCourt(HallInterior.Site site)
    {
        this.site = site;
        this.hall = site.hall;
        this.interior = new HallInterior(HallInterior.Kind.SLEEPERS, hall);
    }

    static @Nullable HallInterior plan(HallInterior.Site site)
    {
        var court = new SleepersCourt(site);
        for (int level : site.standing)
        {
            for (int wall = 0; wall < 4; wall++)
                court.wall(wall, level);
        }
        return !court.interior.sleepers.isEmpty() ? court.interior : null;
    }

    /** The alcoves along one wall at a level: wall 0 and 1 the low and high x, 2 and 3 the low and high z. */
    private void wall(int wall, int level)
    {
        int y = level * STOREY;
        var floor = level == site.standing.getFirst() ? hall : site.tiers.get(level);
        if (floor == null)
            return;
        boolean alongZ = wall < 2;
        int low = alongZ ? hall.z0() : hall.x0();
        int high = alongZ ? hall.z1() : hall.x1();
        for (int a = Math.ceilDiv(low + CORNER, PITCH) * PITCH; a + WIDTH - 1 <= high - CORNER; a += PITCH)
            alcove(wall, y, a, floor);
    }

    /** An alcove at a place along a wall, if the wall is whole round it and a floor lies before it. */
    private void alcove(int wall, int y, int a, Volume floor)
    {
        // The alcove and a block round it, into the wall as deep as it goes, must meet no other space, its walls included, nor any cut
        int[] room = cell(wall, a - 1, a + WIDTH, y - 1, y + HEIGHT, 0, PalatineVolumes.WALL);
        if (site.blocked(room[0], room[1], room[2], room[3], room[4], room[5]) || site.meetsBeyond(room[0], room[1], room[2], room[3], room[4], room[5])
                || interior.takes(room[0], room[1], room[2], room[3], room[4], room[5]))
            return;
        for (int along = a; along < a + WIDTH; along++)
        {
            int[] before = cell(wall, along, along, y, y, 0, 0);
            if (!site.floorAt(floor, before[0], before[2]))
                return;
        }
        add(interior.solid, cell(wall, a, a + WIDTH - 1, y, y + HEIGHT - 1, 1, DEPTH), AIR);
        // The figure against the alcove's back, its robe and shoulders three wide and two deep, its head one wide
        add(interior.solid, cell(wall, a + 1, a + 3, y, y + 5, DEPTH - 1, DEPTH), METAL);
        add(interior.solid, cell(wall, a + 2, a + 2, y + 6, y + FIGURE - 1, DEPTH - 1, DEPTH), METAL);
        // A dark carved frame round its mouth, a lit stone at its lintel's middle
        int[] frame = cell(wall, a - 1, a + WIDTH, y - 1, y + HEIGHT, 1, 1);
        interior.detail.add(PlanBox.of(frame[0], frame[1], frame[2], frame[3], frame[4], frame[5], CARVED_DARK, PlanBox.DRESS_STONE));
        int[] lintel = cell(wall, a + 2, a + 2, y + HEIGHT, y + HEIGHT, 1, 1);
        interior.detail.add(PlanBox.of(lintel[0], lintel[1], lintel[2], lintel[3], lintel[4], lintel[5], CARVED, PlanBox.DRESS_STONE));
        if (interior.sleepers.isEmpty())
        {
            int[] spot = cell(wall, a + 2, a + 2, y, y, -4, -4);
            interior.spots.add(new CellPlan.Spot(spot[0], y, spot[2], "sleeper"));
        }
        int[] front = cell(wall, a + 2, a + 2, y, y, DEPTH - 1, DEPTH - 1);
        interior.sleepers.add(new Sleeper(front[0], y, front[2], wall == 0 ? 1 : wall == 1 ? -1 : 0, wall == 2 ? 1 : wall == 3 ? -1 : 0, false));
    }

    private void add(List<PlanBox> list, int[] b, PalatineMaterial material)
    {
        var box = PlanBox.of(b[0], b[1], b[2], b[3], b[4], b[5], material, PlanBox.SET);
        list.add(box);
        interior.room(box);
    }

    /**
     * A box by a wall: {@code a} along it, {@code y} up, {@code d} into it from the hall, 1 the wall's first block and 0 or less inside the hall, as
     * world corners.
     */
    private int[] cell(int wall, int a0, int a1, int y0, int y1, int d0, int d1)
    {
        return switch (wall)
        {
            case 0 -> new int[] { hall.x0() - d1, y0, a0, hall.x0() - d0, y1, a1 };
            case 1 -> new int[] { hall.x1() + d0, y0, a0, hall.x1() + d1, y1, a1 };
            case 2 -> new int[] { a0, y0, hall.z0() - d1, a1, y1, hall.z0() - d0 };
            default -> new int[] { a0, y0, hall.z1() + d0, a1, y1, hall.z1() + d1 };
        };
    }
}
