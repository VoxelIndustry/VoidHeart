package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.CellPlan.Spot;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;

/**
 * The forge under the halls, one for the whole world, which the door at the foot of every descent leads to: a tall dark hall with four piers, an anvil before a
 * hearth as wide as a house in its north wall, two lit channels in the floor between them, and the door back in its south wall. The hearth holds the only fire
 * in the halls. Its places are given as offsets from the middle of its floor.
 */
public final class ForgeHall
{
    /** How far its floor runs from its middle, how high its vault is, and the height of its floor. */
    public static final int HALF = 26, TALL = 30, FLOOR = Palatine.ABYSS_TOP + 64;
    /** Its anvil's middle, how far that reaches along and across, and the height of its face over the floor. */
    public static final int ANVIL_Z = -10, ANVIL_X = 2, ANVIL_DEEP = 1, ANVIL_TALL = 2;
    /** The hearth's opening, its depth into the wall and its height. */
    public static final int HEARTH_HALF = 8, HEARTH_DEEP = 8, HEARTH_TALL = 13;
    /** How far from the middle each pier's middle stands, both ways, and how thick it is from there. */
    public static final int PIER = 15, PIER_HALF = 1;
    /** Where whoever comes in stands. */
    public static final int STAND_Z = HALF - 4;
    private static final int SHELL = 4;
    private static final int DOOR_HALF = 1, DOOR_TALL = 4;
    private static final int BAY = 10, NICHE_DEEP = 2;
    /** How bright the hearth's glow is, a row at a time away from it, how far apart its rows lie and how high. */
    private static final int[] GLOW = { 15, 14, 13, 12, 11, 10 };
    private static final int GLOW_STEP = 9, GLOW_HIGH = 5;

    private ForgeHall()
    {
    }

    public static int middleX()
    {
        return PalatineReserve.FORGE.centreX();
    }

    public static int middleZ()
    {
        return PalatineReserve.FORGE.centreZ();
    }

    /** Whether a place lies on its floor, out of the niches in its walls. */
    public static boolean isFloor(double x, double y, double z)
    {
        return Math.abs(x - middleX() - 0.5) <= HALF + 0.5 && holds(x, y, z);
    }

    /** Whether a place lies within its walls, their niches too. */
    public static boolean holds(double x, double y, double z)
    {
        double u = x - middleX() - 0.5, w = z - middleZ() - 0.5;
        return Math.abs(u) <= HALF + NICHE_DEEP + 0.5 && w <= HALF + SHELL && w >= -HALF - HEARTH_DEEP - 1 && y >= FLOOR - 1 && y <= FLOOR + TALL;
    }

    /** Whether a fire burns on the hearth's coals at an offset, which is left to chance but always the same. */
    public static boolean burns(int u, int w)
    {
        return Math.abs(u) <= HEARTH_HALF - 1 && w <= -HALF - 2 && w >= -HALF - HEARTH_DEEP + 1 && Math.floorMod(PalatineRandom.hash(u, w, 0x666F726765L), 100L) < 58;
    }

    /**
     * What the hearth throws over the floor while it burns, brightest before it and dying away toward the door.
     *
     * @return offsets from the middle of the floor and how bright each is, none of them inside anything
     */
    public static List<int[]> glow()
    {
        var glow = new ArrayList<int[]>();
        for (int row = 0; row < GLOW.length; row++)
        {
            for (int u = -2; u <= 2; u++)
                glow.add(new int[] { u * GLOW_STEP, GLOW_HIGH, -HALF + 4 + row * GLOW_STEP, GLOW[row] - Math.abs(u) });
        }
        return glow;
    }

    /** Lays boxes given as offsets from the middle of the floor. */
    private static final class Layer
    {
        private final List<PlanBox> boxes = new ArrayList<>();

        private void lay(int u0, int y0, int w0, int u1, int y1, int w1, PalatineMaterial material, int mode)
        {
            boxes.add(PlanBox.of(middleX() + u0, FLOOR + y0, middleZ() + w0, middleX() + u1, FLOOR + y1, middleZ() + w1, material, mode));
        }

        private void lay(int u0, int y0, int w0, int u1, int y1, int w1, PalatineMaterial material)
        {
            lay(u0, y0, w0, u1, y1, w1, material, PlanBox.SET);
        }

        /** A square ring one block wide. */
        private void ring(int half, int y, int w, PalatineMaterial material)
        {
            lay(-half, y, w - half, half, y, w - half, material, PlanBox.INLAY);
            lay(-half, y, w + half, half, y, w + half, material, PlanBox.INLAY);
            lay(-half, y, w - half, -half, y, w + half, material, PlanBox.INLAY);
            lay(half, y, w - half, half, y, w + half, material, PlanBox.INLAY);
        }
    }

    static CellPlan plan()
    {
        var to = new Layer();
        // The rock it is cut in, and the room
        to.lay(-HALF - SHELL, -SHELL - 4, -HALF - HEARTH_DEEP - SHELL, HALF + SHELL, TALL + SHELL, HALF + SHELL, STONE);
        to.lay(-HALF, 0, -HALF, HALF, TALL - 1, HALF, AIR);
        floor(to);
        walls(to);
        vault(to);
        hearth(to);
        for (int side = -1; side <= 1; side += 2)
        {
            for (int end = -1; end <= 1; end += 2)
                pier(to, side * PIER, end * PIER);
        }
        anvil(to);
        door(to);
        var spots = List.of(new Spot(middleX(), FLOOR, middleZ() + STAND_Z, "forge"));
        return CellPlan.of(PalatineReserve.FORGE, to.boxes, spots);
    }

    private static void floor(Layer to)
    {
        to.lay(-HALF, -Palatine.DECK, -HALF, HALF, -1, HALF, DECK);
        for (int n = 0; n < 2; n++)
            to.ring(HALF - n, -1, 0, MOSAIC_SLATE);
        to.ring(HALF - 4, -1, 0, LIGHT);
        // The ground he works on, dressed darker round the anvil
        for (int n = 6; n <= 7; n++)
            to.ring(n, -1, ANVIL_Z, MOSAIC_SLATE);
        to.ring(8, -1, ANVIL_Z, METAL);
        // What runs out of the hearth to the anvil
        for (int side = -1; side <= 1; side += 2)
        {
            to.lay(side * 5, -1, -HALF, side * 5, -1, ANVIL_Z, LIGHT, PlanBox.INLAY);
            to.lay(side * (ANVIL_X + 1), -1, ANVIL_Z, side * 5, -1, ANVIL_Z, LIGHT, PlanBox.INLAY);
            // And from there down either side of the way in, round the whole floor
            to.lay(side * 3, -1, ANVIL_Z + 9, side * 3, -1, HALF - 4, LIGHT, PlanBox.INLAY);
            to.lay(side * 4, -1, ANVIL_Z + 9, side * (HALF - 4), -1, ANVIL_Z + 9, LIGHT, PlanBox.INLAY);
        }
        // A way of slate from the door
        to.lay(-2, -1, ANVIL_Z + 9, 2, -1, HALF - 2, MOSAIC_SLATE, PlanBox.INLAY);
    }

    private static void walls(Layer to)
    {
        for (int side = -1; side <= 1; side += 2)
        {
            int face = side * (HALF + 1);
            to.lay(face, 0, -HALF, face, 0, HALF, METAL, PlanBox.DRESS_STONE);
            to.lay(face, 12, -HALF, face, 12, HALF, CARVED_DARK, PlanBox.DRESS_STONE);
            to.lay(face, 14, -HALF, face, 14, HALF, GLYPH, PlanBox.DRESS_STONE);
            to.lay(face, 16, -HALF, face, 16, HALF, CARVED_DARK, PlanBox.DRESS_STONE);
            // Two tall niches a side where what he made once hung, each with an empty socket in its back
            for (int n = -1; n <= 1; n += 2)
            {
                int w = n * BAY;
                to.lay(face, 1, w - 4, face, 10, w + 4, CARVED, PlanBox.DRESS_STONE);
                to.lay(face, 1, w - 3, face + side * (NICHE_DEEP - 1), 9, w + 3, AIR);
                to.lay(face + NICHE_DEEP * side, 1, w - 3, face + NICHE_DEEP * side, 9, w + 3, METAL);
                to.lay(face + NICHE_DEEP * side, 6, w, face + NICHE_DEEP * side, 6, w, SOCKET);
            }
            for (int w = -HALF; w <= HALF; w += 2 * BAY)
                pilaster(to, side * HALF, Math.clamp(w, -HALF + 1, HALF - 1), true);
            to.lay(side * HALF, 0, -1, side * HALF, TALL - 1, 1, REEDED);
        }
        for (int side = -1; side <= 1; side += 2)
        {
            int face = side * (HALF + 1);
            to.lay(-HALF, 0, face, HALF, 0, face, METAL, PlanBox.DRESS_STONE);
            to.lay(-HALF, 16, face, HALF, 16, face, CARVED_DARK, PlanBox.DRESS_STONE);
            to.lay(-HALF, 18, face, HALF, 18, face, GLYPH, PlanBox.DRESS_STONE);
            to.lay(-HALF, 20, face, HALF, 20, face, CARVED_DARK, PlanBox.DRESS_STONE);
            for (int u = -1; u <= 1; u += 2)
                pilaster(to, u * (HEARTH_HALF + 4), side * HALF, false);
        }
    }

    private static void pilaster(Layer to, int u, int w, boolean alongZ)
    {
        int across = alongZ ? 0 : 1, along = alongZ ? 1 : 0;
        to.lay(u - across, 0, w - along, u + across, TALL - 1, w + along, REEDED);
        to.lay(u - across, 0, w - along, u + across, 0, w + along, METAL);
    }

    private static void vault(Layer to)
    {
        // Beams both ways under it, and four bundles of conduits down out of it by the corners
        for (int n = -2; n <= 2; n++)
        {
            to.lay(-HALF, TALL - 2, n * BAY - 1, HALF, TALL - 1, n * BAY + 1, METAL);
            to.lay(n * BAY - 1, TALL - 3, -HALF, n * BAY + 1, TALL - 1, HALF, STONE);
        }
        for (int side = -1; side <= 1; side += 2)
        {
            for (int end = -1; end <= 1; end += 2)
            {
                int u = side * (HALF - 3), w = end * (HALF - 3);
                to.lay(u - 1, 0, w - 1, u + 1, TALL - 1, w + 1, CONDUIT);
                to.lay(u, 0, w, u, TALL - 1, w, LIGHT);
                for (int y : new int[] { 0, 9, 18, TALL - 4 })
                    to.lay(u - 2, y, w - 2, u + 2, y, w + 2, METAL);
            }
        }
    }

    private static void hearth(Layer to)
    {
        int front = -HALF - 1, back = -HALF - HEARTH_DEEP;
        // Steel round its mouth, carved over it
        to.lay(-HEARTH_HALF - 2, 0, front, HEARTH_HALF + 2, HEARTH_TALL + 2, front, METAL);
        to.lay(-HEARTH_HALF - 1, HEARTH_TALL, front, HEARTH_HALF + 1, HEARTH_TALL + 1, front, CARVED);
        to.lay(-HEARTH_HALF, 0, back, HEARTH_HALF, HEARTH_TALL - 1, front, AIR);
        // It draws up a flue narrower a step at a time
        for (int n = 0; n < 5; n++)
            to.lay(-HEARTH_HALF + n + 1, HEARTH_TALL + n * 2, back, HEARTH_HALF - n - 1, HEARTH_TALL + n * 2 + 1, front - 2 - n / 2, AIR);
        to.lay(-HEARTH_HALF + 5, HEARTH_TALL + 10, back, HEARTH_HALF - 5, TALL + SHELL, back + 2, AIR);
        to.lay(-HEARTH_HALF, 0, back - 1, HEARTH_HALF, HEARTH_TALL + 8, back - 1, SCORCHED, PlanBox.DRESS_STONE);
        // Its bed: a kerb, and coals behind it a step higher at the back
        to.lay(-HEARTH_HALF, 0, front, HEARTH_HALF, 0, front, METAL);
        to.lay(-HEARTH_HALF, 0, back, HEARTH_HALF, 0, front - 1, COALS);
        for (int w = back; w < front; w++)
        {
            for (int u = -HEARTH_HALF; u <= HEARTH_HALF; u++)
            {
                if (burns(u, w))
                    to.lay(u, 1, w, u, 1, w, FIRE);
            }
        }
    }

    private static void pier(Layer to, int u, int w)
    {
        to.lay(u - PIER_HALF, 0, w - PIER_HALF, u + PIER_HALF, TALL - 1, w + PIER_HALF, REEDED);
        for (int y : new int[] { 0, 11, TALL - 4 })
            to.lay(u - PIER_HALF - 1, y, w - PIER_HALF - 1, u + PIER_HALF + 1, y, w + PIER_HALF + 1, METAL);
        to.lay(u - PIER_HALF, 12, w - PIER_HALF, u + PIER_HALF, 12, w + PIER_HALF, LIGHT);
    }

    private static void anvil(Layer to)
    {
        to.lay(-ANVIL_X + 1, 0, ANVIL_Z, ANVIL_X - 1, 0, ANVIL_Z, METAL);
        to.lay(-ANVIL_X, 1, ANVIL_Z - ANVIL_DEEP, ANVIL_X, 1, ANVIL_Z + ANVIL_DEEP, METAL);
    }

    private static void door(Layer to)
    {
        int face = HALF + 1;
        to.lay(-DOOR_HALF - 1, 0, face, DOOR_HALF + 1, DOOR_TALL, face, CARVED);
        to.lay(-DOOR_HALF - 1, DOOR_TALL + 1, face, DOOR_HALF + 1, DOOR_TALL + 3, face, CARVED_DARK);
        to.lay(0, DOOR_TALL + 2, face, 0, DOOR_TALL + 2, face, SOCKET);
        to.lay(-DOOR_HALF, 0, face, DOOR_HALF, DOOR_TALL - 1, face, AIR);
        to.lay(-DOOR_HALF, 0, face + 1, DOOR_HALF, DOOR_TALL - 1, face + 1, PASSAGE);
    }
}
