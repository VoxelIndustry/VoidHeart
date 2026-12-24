package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;

/**
 * The greatest of the machines, sat down against a court's wall and never got up: some 110 blocks standing, 75 slumped. One arm is thrown up along the
 * wall, its wrist grown over with the halls' own steel, the other hangs to the floor before it, and stairs of split plate climb that one to the torn flank
 * and the chamber where its core hangs dead. Built of blocks, so it is seen from as far as the halls are. Pure.
 * <p>
 * Its own terms: {@code f} out from the wall's face into the court, {@code p} across it, to its left as it sits, {@code y} up from the floor.
 *
 * @param axis   the axis its {@code f} runs along
 * @param wall   the first block inside the court at the wall it sits against
 * @param out    which way along the axis the court lies
 * @param middle its middle across the axis
 */
public record Titan(int axis, int wall, int out, int middle, int floor)
{
    /** The height of its crown over the floor, slumped, and of the hand it threw up. */
    public static final int CROWN = 75, HAND = 95;
    /** How far it reaches out from the wall, and to either side. */
    static final int REACH = 70, HALF = 37;
    /** The flight up its arm: its strip across, its foot out from the wall and how high it climbs, to the landing at its elbow. */
    private static final int ARM = 24, FOOT = 58, RISE = 27, STRIP = 2;
    /** The chamber: how far out it runs, how wide it is, its floor and its height. */
    private static final int ROOM_BACK = 6, ROOM_FRONT = 24, ROOM_HALF = 11, ROOM_HIGH = 13;
    /** What it takes room in, {f0, y0, p0, f1, y1, p1}: its trunk, its shoulders and head, the raised arm, the arm it is climbed by, its legs. */
    private static final int[][] ROOMS = {
            { 0, -1, -26, 34, 52, 21 },
            { 0, 34, -HALF, 30, CROWN + 2, HALF },
            { 0, 48, -HALF, 20, HAND + 3, -20 },
            { 0, 0, 17, 36, 48, HALF },
            { 20, -1, 18, FOOT + 6, RISE + 5, 31 },
            { 20, -1, -17, REACH, 28, 17 },
    };

    /** Where one stands in the chamber, before its core, and where one stands before its hand to climb it. */
    CellPlan.Spot chamber()
    {
        return spot(ROOM_FRONT - 3, RISE, 5, "titan");
    }

    CellPlan.Spot foot()
    {
        return spot(FOOT + 2, 0, ARM, "titan_foot");
    }

    /** Where what the chamber holds stands, against its back, facing out. */
    public int[] stash()
    {
        return at(ROOM_BACK, RISE, 0);
    }

    /** The middle of its chest. */
    public int[] heart()
    {
        return at(14, 34, 0);
    }

    /** Where the pylons' field crawls over its plates and lights them: before its chest, its face, its knee, its hand and its elbow, and in its chamber. */
    List<int[]> glow()
    {
        return List.of(at(33, 37, -8), at(33, 37, 8), at(32, 59, -4), at(32, 59, 5), at(44, 28, -10), at(14, 80, -30), at(10, 90, -29), at(27, 44, 25), at(27, 44, -25),
                at(54, 17, 10), at(ROOM_BACK + 3, RISE + 3, 5), at(ROOM_FRONT - 3, RISE + 4, 0));
    }

    /** The middle of what it covers, on the floor. */
    int[] centre()
    {
        return at(REACH / 2, 0, 0);
    }

    private CellPlan.Spot spot(int f, int y, int p, String kind)
    {
        int[] at = at(f, y, p);
        return new CellPlan.Spot(at[0], at[1], at[2], kind);
    }

    private int[] at(int f, int y, int p)
    {
        int along = wall + out * f, across = middle + p;
        return axis == X ? new int[] { along, floor + y, across } : new int[] { across, floor + y, along };
    }

    /** The treads one climbs by. */
    CellPlan.Flight flight()
    {
        int[] foot = at(FOOT, 0, ARM - STRIP);
        return axis == X ? new CellPlan.Flight(foot[0], foot[1], foot[2], -out, 0, 2 * STRIP + 1, 0, 1, RISE)
                : new CellPlan.Flight(foot[0], foot[1], foot[2], 0, -out, 2 * STRIP + 1, 1, 0, RISE);
    }

    List<int[]> rooms()
    {
        var rooms = new ArrayList<int[]>();
        for (int[] room : ROOMS)
        {
            var box = box(room[0], room[3], room[1], room[4], room[2], room[5], AIR);
            rooms.add(new int[] { box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ() });
        }
        return rooms;
    }

    /** The columns of floor it rests on, {x0, z0, x1, z1}. */
    int[] ground()
    {
        var box = box(0, REACH, 0, 0, -21, 31, AIR);
        return new int[] { box.minX(), box.minZ(), box.maxX(), box.maxZ() };
    }

    /**
     * Its boxes, in the order they are written.
     *
     * @param decks the heights over the floor of the decks round the court's walls it broke down through, each a deck's top
     * @param rim   how far out from the wall those reach
     */
    List<PlanBox> boxes(List<Integer> decks, int rim)
    {
        var out = new ArrayList<PlanBox>();
        // The decks it fell through, torn off to either side of it
        for (int deck : decks)
        {
            if (deck > HAND + 3)
                continue;
            int half = deck > CROWN ? 0 : 34;
            for (int f = 0; f < rim; f++)
            {
                int ragged = ragged(f, deck);
                add(out, f, f, deck - PalatineVolumes.DECK, deck - 1, deck > 48 ? -HALF - ragged : -half + 11 - ragged, half == 0 ? -20 + ragged : half + ragged, AIR);
            }
        }
        // Its seat and hips
        add(out, 3, 24, 0, 9, -14, 14, GIRDER);
        add(out, 5, 22, 1, 10, -17, 17, PLATE);
        add(out, 8, 19, 10, 18, -8, 8, GIRDER);
        for (int y = 11; y <= 17; y += 2)
            add(out, 7, 20, y, y, -9, 9, PLATE_TORN);
        // Its trunk, wider at the chest, its back against the wall
        add(out, 2, 24, 18, 21, -14, 14, PLATE);
        add(out, 1, 27, 22, 44, -19, 19, PLATE);
        add(out, 3, 25, 45, 48, -16, 16, PLATE);
        add(out, 28, 29, 25, 43, -13, 13, PLATE);
        add(out, 30, 30, 28, 40, -9, 9, GIRDER);
        for (int y = 24; y <= 44; y += 10)
        {
            add(out, 28, 28, y, y, -17, 17, GIRDER);
            add(out, 2, 26, y, y, -20, -20, GIRDER);
        }
        // The window its core shone through, cracked open, and the grilles under it
        disc(out, 31, 35, 0, 5, GIRDER);
        disc(out, 31, 35, 0, 3, EYE);
        for (int p = -8; p <= 8; p += 2)
            add(out, 30, 30, 22, 26, p, p, GRILLE);
        // Shoulders and the stacks behind them
        for (int side = -1; side <= 1; side += 2)
        {
            across(out, 4, 22, 38, 50, side, 20, 31, PLATE);
            across(out, 6, 20, 51, 53, side, 21, 29, PLATE);
            across(out, 3, 23, 37, 37, side, 20, 32, GIRDER);
            across(out, 23, 23, 40, 47, side, 23, 28, GIRDER);
            across(out, 1, 5, 49, side > 0 ? 64 : 58, side, 9, 13, GIRDER);
            across(out, 0, 6, side > 0 ? 61 : 56, side > 0 ? 62 : 57, side, 8, 14, PLATE_TORN);
        }
        // Neck and head, sunk onto its chest and turned a little aside
        add(out, 9, 20, 49, 53, -5, 5, GIRDER);
        add(out, 9, 27, 54, 68, -8, 9, PLATE);
        add(out, 11, 29, 52, 57, -6, 7, PLATE);
        add(out, 11, 25, 69, 71, -6, 7, PLATE);
        add(out, 13, 23, 72, CROWN, -1, 2, PLATE_TORN);
        add(out, 28, 28, 60, 65, -7, 8, GIRDER);
        add(out, 28, 28, 62, 63, -5, 6, EYE);
        add(out, 30, 30, 53, 56, -4, 5, GRILLE);
        add(out, 13, 21, 57, 65, -10, -9, GIRDER);
        add(out, 13, 21, 57, 65, 10, 11, GIRDER);
        raised(out);
        legs(out);
        climbed(out);
        scars(out);
        return out;
    }

    /** The arm thrown up along the wall, through whatever deck was there, and its hand, which the halls have begun to take into the wall. */
    private void raised(List<PlanBox> out)
    {
        limb(out, 12, 44, -27, 10, 70, -31, 4, 4, GIRDER);
        limb(out, 12, 50, -28, 10, 64, -31, 5, 5, PLATE);
        add(out, 4, 16, 67, 73, -36, -26, GIRDER);
        limb(out, 9, 74, -31, 6, 84, -29, 5, 4, PLATE);
        limb(out, 6, 85, -29, 5, 88, -29, 3, 3, GIRDER);
        add(out, 0, 5, 88, 92, -34, -24, PLATE);
        for (int p = -34; p <= -24; p += 3)
            add(out, 0, 3, 93, HAND, p, p + 1, GIRDER);
        // The halls' steel creeping over its wrist, thicker toward the wall
        for (int f = 0; f <= 8; f++)
        {
            int up = 86 - ragged(f, 3), top = 92 + ragged(f, 7) - f / 2;
            add(out, f, f, up, up + 1, -34 + f / 2, -24 - f / 3, METAL);
            add(out, f, f, up, Math.max(up, top - f), -35 + f / 3, -35 + f / 3, METAL);
            if (f < 5)
            {
                add(out, f, f, top - f, top - f + 1, -33, -25, METAL);
                add(out, f, f, up, top - f, -23, -23, CARVED_DARK);
            }
        }
    }

    /** One leg stretched out before it, the other drawn up at the knee. */
    private void legs(List<PlanBox> out)
    {
        limb(out, 20, 6, 9, 44, 5, 10, 5, 5, GIRDER);
        limb(out, 24, 7, 9, 41, 6, 10, 6, 6, PLATE);
        add(out, 42, 48, 0, 11, 5, 15, GIRDER);
        limb(out, 47, 5, 10, 62, 5, 11, 5, 5, PLATE);
        add(out, 62, 67, 0, 15, 5, 17, PLATE);
        add(out, 68, 68, 2, 14, 7, 15, GIRDER);
        limb(out, 20, 7, -9, 38, 20, -10, 5, 5, PLATE);
        add(out, 35, 42, 17, 26, -15, -5, GIRDER);
        limb(out, 41, 20, -10, 50, 3, -11, 4, 4, PLATE);
        add(out, 46, 58, 0, 4, -16, -6, PLATE);
        add(out, 59, 59, 0, 3, -14, -8, GIRDER);
    }

    /** The arm hanging to the floor, its plates split into treads, the landing at its elbow, the torn flank and the chamber within. */
    private void climbed(List<PlanBox> out)
    {
        int s0 = ARM - STRIP, s1 = ARM + STRIP;
        // The upper arm, down from the shoulder behind the landing
        limb(out, 13, 36, 25, 18, 24, 25, 5, 5, GIRDER);
        // Its hand on the floor to either side of the foot of the way up
        for (int side = -1; side <= 1; side += 2)
        {
            across(out, FOOT - 5, FOOT + 1, 0, 3, side, ARM * side + 4, ARM * side + 5, PLATE);
            across(out, FOOT + 1, FOOT + 5, 0, 1, side, ARM * side + 4, ARM * side + 4, GIRDER);
        }
        for (int tread = 0; tread < RISE; tread++)
        {
            int f = FOOT - tread;
            add(out, f, f, Math.max(0, tread - 8), tread - 1, s0 - 1, s1 + 1, tread % 9 == 0 ? GIRDER : PLATE);
            // Split plate standing up along either side as a rail, broken off here and there
            for (int p : new int[] { s0 - 2, s1 + 2 })
                add(out, f, f, Math.max(0, tread - 7), tread + (ragged(f, p) < 2 ? 0 : 1), p, p, PLATE);
        }
        add(out, FOOT - RISE - 7, FOOT - RISE, RISE - 6, RISE - 1, s0 - 2, s1 + 3, GIRDER);
        add(out, FOOT - RISE - 6, FOOT - RISE, RISE - 5, RISE - 1, s0 - 3, s1 + 2, PLATE);
        // Room over the way up, through whatever of it hangs there
        for (int tread = 0; tread < RISE; tread++)
        {
            int f = FOOT - tread;
            add(out, f, f, tread + 1, tread + 4, s0, s1, AIR);
            add(out, f, f, tread, tread, s0, s1, stair());
        }
        add(out, FOOT - RISE - 7, FOOT - RISE, RISE, RISE + 5, s0 - 2, s1, AIR);
        // The chamber, and the flank torn open onto the landing
        add(out, ROOM_BACK - 1, ROOM_FRONT + 1, RISE - 1, RISE + ROOM_HIGH, -ROOM_HALF - 1, ROOM_HALF + 1, GIRDER);
        add(out, ROOM_BACK, ROOM_FRONT, RISE, RISE + ROOM_HIGH - 1, -ROOM_HALF, ROOM_HALF, AIR);
        for (int f = ROOM_FRONT - 4; f <= ROOM_FRONT + 2; f++)
        {
            int top = RISE + 4 + ragged(f, 31) - Math.abs(f - ROOM_FRONT + 1);
            add(out, f, f, RISE, top, ROOM_HALF + 1, s0, AIR);
            add(out, f, f, RISE - 1, RISE - 1, ROOM_HALF + 1, s0, PLATE_TORN);
        }
        // Ribs along the chamber's walls, its core hanging dead between them, and what it broke in falling still
        for (int f = ROOM_BACK + 2; f <= ROOM_FRONT; f += 5)
        {
            add(out, f, f, RISE, RISE + ROOM_HIGH - 1, -ROOM_HALF, -ROOM_HALF, PLATE);
            if (f < ROOM_FRONT - 5)
                add(out, f, f, RISE, RISE + ROOM_HIGH - 1, ROOM_HALF, ROOM_HALF, PLATE);
            add(out, f, f, RISE + ROOM_HIGH - 1, RISE + ROOM_HIGH - 1, -ROOM_HALF, ROOM_HALF, PLATE);
        }
        int core = 13, high = RISE + 7;
        for (int d = -3; d <= 3; d++)
        {
            int reach = (int) Math.sqrt(11 - d * d);
            for (int e = -reach; e <= reach; e++)
            {
                int across = (int) Math.sqrt(Math.max(0, 11 - d * d - e * e));
                add(out, core + e, core + e, high + d, high + d, -3 - across, -3 + across, EYE);
            }
        }
        add(out, core, core, high + 4, RISE + ROOM_HIGH - 1, -3, -3, GIRDER);
        add(out, core - 5, core - 5, high - 1, high + 1, -4, -2, GIRDER);
        add(out, ROOM_BACK, core - 6, high, high, -3, -3, GIRDER);
    }

    /** Where glaives and hands of stone opened it: soot, plates torn back to the girders, and holes. */
    private void scars(List<PlanBox> out)
    {
        for (int cut = 0; cut < 22; cut++)
        {
            int y = 24 + cut * 9 / 10;
            int p = -16 + cut;
            add(out, 28, 29, y, y, p, p, GIRDER);
            add(out, 27, 27, y, y + 1, p, p, PLATE_TORN);
        }
        for (int n = 0; n < 40; n++)
        {
            int p = -18 + ragged(n, 40) * 9 + ragged(n, 41), y = 22 + (n * 7) % 22;
            dress(out, 27, 29, y, y + 1 + ragged(n, 42) / 2, p, p + 1 + ragged(n, 43) / 2);
            dress(out, 24 + (n * 11) % 38, 26 + (n * 11) % 38, 0, 24, 5 + ragged(n, 44) * 3, 6 + ragged(n, 44) * 3);
            dress(out, 24 + (n * 13) % 30, 25 + (n * 13) % 30, 0, 26, -15 + ragged(n, 45) * 3, -14 + ragged(n, 45) * 3);
            dress(out, 9 + ragged(n, 46) * 4, 10 + ragged(n, 46) * 4, 54, 72, -8 + (n * 5) % 17, -8 + (n * 5) % 17);
        }
    }

    private void dress(List<PlanBox> out, int f0, int f1, int y0, int y1, int p0, int p1)
    {
        out.add(box(f0, f1, y0, y1, p0, p1, PLATE_TORN, PlanBox.DRESS_PLATE));
    }

    /** The way a tread climbs, toward the wall. */
    private PalatineMaterial stair()
    {
        return axis == X ? PalatineMaterial.wreckStair(-out, 0) : PalatineMaterial.wreckStair(0, -out);
    }

    /** From 0 to 3, the same every time for the same two numbers. */
    private static int ragged(int a, int b)
    {
        return (int) (PalatineRandom.mix(a * 31L + b) & 3);
    }

    private void disc(List<PlanBox> out, int f, int y, int p, int radius, PalatineMaterial material)
    {
        for (int d = -radius; d <= radius; d++)
        {
            int reach = (int) Math.sqrt(radius * radius + 1 - d * d);
            add(out, f, f, y + d, y + d, p - reach, p + reach, material);
        }
    }

    /** A box on one side of its middle, given for its left. */
    private void across(List<PlanBox> out, int f0, int f1, int y0, int y1, int side, int p0, int p1, PalatineMaterial material)
    {
        add(out, f0, f1, y0, y1, Math.min(side * p0, side * p1), Math.max(side * p0, side * p1), material);
    }

    /** A limb between two points, square across, {@code half} to either side of its line and {@code thick} over and under it, or before and behind it where it stands. */
    private void limb(List<PlanBox> out, int f0, int y0, int p0, int f1, int y1, int p1, int half, int thick, PalatineMaterial material)
    {
        boolean stands = Math.abs(y1 - y0) >= Math.abs(f1 - f0);
        int steps = Math.max(Math.abs(y1 - y0), Math.abs(f1 - f0));
        for (int n = 0; n <= steps; n++)
        {
            double part = steps == 0 ? 0 : n / (double) steps;
            int f = (int) Math.round(f0 + (f1 - f0) * part), y = (int) Math.round(y0 + (y1 - y0) * part), p = (int) Math.round(p0 + (p1 - p0) * part);
            if (stands)
                add(out, Math.max(0, f - thick), f + thick, y, y, p - half, p + half, material);
            else
                add(out, f, f, Math.max(0, y - thick), y + thick, p - half, p + half, material);
        }
    }

    private void add(List<PlanBox> out, int f0, int f1, int y0, int y1, int p0, int p1, PalatineMaterial material)
    {
        if (f0 <= f1 && y0 <= y1 && p0 <= p1)
            out.add(box(f0, f1, y0, y1, p0, p1, material));
    }

    private PlanBox box(int f0, int f1, int y0, int y1, int p0, int p1, PalatineMaterial material)
    {
        return box(f0, f1, y0, y1, p0, p1, material, PlanBox.SET);
    }

    private PlanBox box(int f0, int f1, int y0, int y1, int p0, int p1, PalatineMaterial material, int mode)
    {
        return VolumePlan.slab(axis, Math.min(wall + out * f0, wall + out * f1), floor + y0, middle + p0, Math.max(wall + out * f0, wall + out * f1), floor + y1, middle + p1,
                material, mode);
    }

    /** Whether it may sit at a wall of a court at all: tall enough for its hand, wide enough for its legs. */
    static boolean fits(Volume court)
    {
        return court.y1() - court.y0() >= HAND + 6 && Math.min(court.x1() - court.x0(), court.z1() - court.z0()) >= 2 * REACH;
    }
}
