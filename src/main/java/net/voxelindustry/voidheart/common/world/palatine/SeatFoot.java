package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.CellPlan.Spot;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;

/**
 * The foot of the Seat, one for the whole world, which the sealed doors lead to once they open: a wide eight-sided floor alone over the abyss on a stem of
 * dark stone, the Seat standing right over it. A low dais lies in its middle, broken piers round it, and at the edge away from the Seat a frame holds the way
 * back. Its places are given across the way to the Seat ({@code u}) and away from it ({@code w}) from the middle of its floor.
 */
public final class SeatFoot
{
    /** The height of its floor, how far that runs from its middle straight on, and what a corner's two offsets may come to. */
    public static final int FLOOR = 64, HALF = 80, CORNER = 136;
    /** Its dais: how far it runs from the middle, and how high it is. */
    public static final int DAIS = 8, DAIS_TALL = 1;
    /** Where the frame with the way back stands, and where whoever comes in does. */
    public static final int DOOR = 66, STAND = 58;
    /** The broken piers somebody can shelter behind, how thick each is from its middle, and how high. */
    private static final int[][] PIERS = { { 28, 12, 17 }, { -28, 12, 11 }, { 28, -12, 9 }, { -28, -12, 15 }, { 12, 28, 10 }, { -12, 28, 14 }, { 12, -28, 13 }, { -12, -28, 9 },
            { 52, 52, 22 }, { -52, 52, 31 }, { 52, -52, 27 }, { -52, -52, 19 } };
    public static final int PIER_HALF = 2;
    private static final int KERB = 1;
    private static final int DOOR_HALF = 1, DOOR_TALL = 4;
    private static final int[] RINGS = { 20, 44, 70 };
    /** The stem: how much narrower each tier is than the one over it, how deep a tier runs, and how narrow it may grow. */
    private static final int TIER_IN = 9, TIER_DEEP = 14, STEM = 26;

    private SeatFoot()
    {
    }

    public static int middleX()
    {
        return PalatineReserve.SEAT.centreX();
    }

    public static int middleZ()
    {
        return PalatineReserve.SEAT.centreZ();
    }

    /** Whether a place is on its floor, over it, or falling from it. */
    public static boolean holds(double x, double y, double z)
    {
        return Math.abs(x - middleX() - 0.5) <= HALF + 24 && Math.abs(z - middleZ() - 0.5) <= HALF + 24 && y < Palatine.MAX_Y;
    }

    /** Whether an offset lies on its floor, so far in from the edge. */
    public static boolean floor(double u, double w, double in)
    {
        return Math.abs(u) <= HALF - in && Math.abs(w) <= HALF - in && Math.abs(u) + Math.abs(w) <= CORNER - in * 1.42;
    }

    /** World x and z of an offset, by which quarter the Seat lies in. */
    public static double x(int quarter, double u, double w)
    {
        return switch (quarter)
        {
            case 0 -> u;
            case 1 -> -w;
            case 2 -> -u;
            default -> w;
        };
    }

    public static double z(int quarter, double u, double w)
    {
        return switch (quarter)
        {
            case 0 -> w;
            case 1 -> u;
            case 2 -> -w;
            default -> -u;
        };
    }

    /** The piers, {u, w, how high}. */
    public static List<int[]> piers()
    {
        return List.of(PIERS);
    }

    private record Layer(int quarter, List<PlanBox> boxes)
    {
        private void lay(int u0, int y0, int w0, int u1, int y1, int w1, PalatineMaterial material, int mode)
        {
            boxes.add(PlanBox.of(middleX() + (int) x(quarter, u0, w0), FLOOR + y0, middleZ() + (int) z(quarter, u0, w0),
                    middleX() + (int) x(quarter, u1, w1), FLOOR + y1, middleZ() + (int) z(quarter, u1, w1), material, mode));
        }

        private void lay(int u0, int y0, int w0, int u1, int y1, int w1, PalatineMaterial material)
        {
            lay(u0, y0, w0, u1, y1, w1, material, PlanBox.SET);
        }

        /** Eight sides filled, running {@code half} straight on and cut where the offsets come to more than {@code corner}. */
        private void fill(int half, int corner, int y0, int y1, PalatineMaterial material)
        {
            int straight = corner - half;
            lay(-half, y0, -straight, half, y1, straight, material);
            for (int w = straight + 1; w <= half; w++)
            {
                for (int side = -1; side <= 1; side += 2)
                    lay(w - corner, y0, side * w, corner - w, y1, side * w, material);
            }
        }

        /** The outline of the same, its cut sides two wide a row so that they join. */
        private void outline(int half, int corner, int y0, int y1, PalatineMaterial material, int mode)
        {
            int straight = corner - half;
            for (int side = -1; side <= 1; side += 2)
            {
                lay(side * half, y0, -straight, side * half, y1, straight, material, mode);
                lay(-straight, y0, side * half, straight, y1, side * half, material, mode);
                for (int w = straight + 1; w < half; w++)
                {
                    for (int end = -1; end <= 1; end += 2)
                        lay(side * (corner - w - 1), y0, end * w, side * (corner - w), y1, end * w, material, mode);
                }
            }
        }

        private PalatineMaterial stair(int u, int w)
        {
            return PalatineMaterial.stair((int) x(quarter, u, w), (int) z(quarter, u, w));
        }
    }

    static CellPlan plan(long key)
    {
        var to = new Layer(PalatineSeat.quarter(key), new ArrayList<>());
        stem(to);
        floor(to);
        dais(to);
        for (int[] pier : PIERS)
            pier(to, pier[0], pier[1], pier[2]);
        door(to);
        int quarter = to.quarter;
        var spots = List.of(new Spot(middleX() + (int) x(quarter, 0, STAND), FLOOR, middleZ() + (int) z(quarter, 0, STAND), "seat_foot"));
        return CellPlan.of(PalatineReserve.SEAT, to.boxes, spots);
    }

    private static void stem(Layer to)
    {
        int half = HALF - 2, corner = CORNER - 4, top = -Palatine.DECK - 1;
        while (half > STEM)
        {
            to.fill(half, corner, top - TIER_DEEP + 1, top, STONE);
            to.outline(half, corner, top - TIER_DEEP + 3, top - TIER_DEEP + 3, LIGHT, PlanBox.INLAY);
            half -= TIER_IN;
            corner -= TIER_IN * 5 / 3;
            top -= TIER_DEEP;
        }
        int foot = Palatine.MIN_Y - FLOOR;
        to.lay(-STEM, foot, -STEM, STEM, top, STEM, STONE);
        for (int side = -1; side <= 1; side += 2)
        {
            for (int n = -1; n <= 1; n++)
            {
                to.lay(side * STEM, foot, n * 13, side * STEM, top, n * 13, LIGHT, PlanBox.INLAY);
                to.lay(n * 13, foot, side * STEM, n * 13, top, side * STEM, LIGHT, PlanBox.INLAY);
            }
        }
    }

    private static void floor(Layer to)
    {
        to.fill(HALF, CORNER, -Palatine.DECK, -1, DECK);
        for (int n = 1; n <= 3; n++)
            to.outline(HALF - n, CORNER - n, -1, -1, MOSAIC_SLATE, PlanBox.INLAY);
        to.outline(HALF, CORNER, 0, KERB - 1, METAL, PlanBox.SET);
        // Spokes to the Seat, away from it and to either side, and between them
        for (int side = -1; side <= 1; side += 2)
        {
            for (int n = -2; n <= 2; n++)
            {
                var material = Math.abs(n) == 2 ? LIGHT : MOSAIC_SLATE;
                to.lay(n, -1, side * (DAIS + 2), n, -1, side * RINGS[2], material, PlanBox.INLAY);
                to.lay(side * (DAIS + 2), -1, n, side * RINGS[2], -1, n, material, PlanBox.INLAY);
            }
        }
        for (int ring : RINGS)
        {
            int corner = ring * CORNER / HALF;
            to.outline(ring - 1, corner - 1, -1, -1, MOSAIC_SLATE, PlanBox.INLAY);
            to.outline(ring + 1, corner + 1, -1, -1, MOSAIC_SLATE, PlanBox.INLAY);
            to.outline(ring, corner, -1, -1, LIGHT, PlanBox.INLAY);
        }
    }

    private static void dais(Layer to)
    {
        to.lay(-DAIS, 0, -DAIS, DAIS, DAIS_TALL - 1, DAIS, DECK);
        for (int side = -1; side <= 1; side += 2)
        {
            to.lay(-DAIS, 0, side * (DAIS + 1), DAIS, 0, side * (DAIS + 1), to.stair(0, -side));
            to.lay(side * (DAIS + 1), 0, -DAIS, side * (DAIS + 1), 0, DAIS, to.stair(-side, 0));
            for (int n : new int[] { DAIS, 5 })
            {
                var material = n == DAIS ? METAL : LIGHT;
                to.lay(-n, 0, side * n, n, 0, side * n, material, PlanBox.INLAY);
                to.lay(side * n, 0, -n, side * n, 0, n, material, PlanBox.INLAY);
            }
        }
        to.lay(-1, 0, -1, 1, 0, 1, METAL);
        to.lay(0, 0, 0, 0, 0, 0, SOCKET);
    }

    /** One of the piers, snapped off: its top worn away a corner more each block. */
    private static void pier(Layer to, int u, int w, int tall)
    {
        int turn = Math.floorMod(PalatineRandom.hash(u, w, 0x70696572L), 4);
        to.lay(u - PIER_HALF, 0, w - PIER_HALF, u + PIER_HALF, tall - 4, w + PIER_HALF, STONE);
        for (int n = 1; n <= 3; n++)
        {
            boolean across = turn % 2 == 0;
            int low = turn < 2 ? n : 0, high = turn < 2 ? 0 : n;
            to.lay(u - PIER_HALF + (across ? low : 0), tall - 4 + n, w - PIER_HALF + (across ? 0 : low), u + PIER_HALF - (across ? high : 0), tall - 4 + n,
                    w + PIER_HALF - (across ? 0 : high), CRACKED);
        }
        for (int a = -1; a <= 1; a += 2)
        {
            for (int b = -1; b <= 1; b += 2)
                to.lay(u + a * PIER_HALF, 0, w + b * PIER_HALF, u + a * PIER_HALF, tall - 5, w + b * PIER_HALF, REEDED);
        }
        to.lay(u - PIER_HALF, 0, w - PIER_HALF, u + PIER_HALF, 0, w + PIER_HALF, METAL);
        to.lay(u - PIER_HALF, 5, w - PIER_HALF, u + PIER_HALF, 5, w + PIER_HALF, CARVED_DARK);
        to.lay(u - PIER_HALF, 6, w - PIER_HALF, u + PIER_HALF, 6, w + PIER_HALF, LIGHT);
        // What came off it lies by it, too low to shelter anyone
        int side = u > 0 ? 1 : -1;
        to.lay(u + side * (PIER_HALF + 2), 0, w - 1, u + side * (PIER_HALF + 3), 0, w + 1, CRACKED);
    }

    private static void door(Layer to)
    {
        to.lay(-DOOR_HALF - 3, 0, DOOR, DOOR_HALF + 3, DOOR_TALL + 5, DOOR + 1, METAL);
        to.lay(-DOOR_HALF - 1, 0, DOOR, DOOR_HALF + 1, DOOR_TALL, DOOR, CARVED);
        to.lay(-DOOR_HALF - 1, DOOR_TALL + 1, DOOR, DOOR_HALF + 1, DOOR_TALL + 3, DOOR, CARVED_DARK);
        to.lay(0, DOOR_TALL + 2, DOOR, 0, DOOR_TALL + 2, DOOR, SOCKET);
        to.lay(-DOOR_HALF, 0, DOOR, DOOR_HALF, DOOR_TALL - 1, DOOR, PASSAGE);
    }
}
