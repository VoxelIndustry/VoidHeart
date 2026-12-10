package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * The arc colonnades of a gallery: pairs of neighbouring columns in a colonnade's hall, banded with copper collars at chest height, that charge and arc
 * across the aisle between them ({@link ArcCycle}). About one column in {@link #ODDS} starts a pair, and a column belongs to one pair at most, so each
 * collar shows a single clock. Every colonnade with two columns side by side has at least one pair. Which they are only hangs on the plan, so it is worked
 * out the same wherever it is asked. Pure, so it is unit tested.
 */
public final class DaedalusArcs
{
    static final int ODDS = 3;
    /** How high over the floor the collars are set: a column's plinth is the first block, the collar the second. */
    public static final int COLLAR_HEIGHT = 2;
    /** A column is two blocks across, standing on the corner of four cells. */
    public static final int COLUMN_WIDTH = 2;
    /** How far apart two neighbouring columns' near faces stand: the width of the aisle an arc crosses. */
    public static final int GAP = DistrictPos.CELL - COLUMN_WIDTH;
    private static final long SALT = 0xA5C0_11A5L;

    /**
     * Two columns whose collars arc to each other.
     *
     * @param x      the lowest x of the first column, whose lowest corner leads the pair
     * @param y      the height of the collars
     * @param z      the lowest z of the first column
     * @param alongX whether the second column stands along x from the first, rather than along z
     */
    public record Pair(int x, int y, int z, boolean alongX)
    {
        /** The lowest corner of the second column. */
        public int partnerX()
        {
            return alongX ? x + DistrictPos.CELL : x;
        }

        public int partnerZ()
        {
            return alongX ? z : z + DistrictPos.CELL;
        }

        /** Each of the eight collar blocks, the first column's lowest corner leading. */
        public void forEachCollar(CollarVisitor visitor)
        {
            for (int column = 0; column < 2; column++)
            {
                int baseX = column == 0 ? x : partnerX();
                int baseZ = column == 0 ? z : partnerZ();
                for (int dz = 0; dz < COLUMN_WIDTH; dz++)
                {
                    for (int dx = 0; dx < COLUMN_WIDTH; dx++)
                        visitor.visit(baseX + dx, y, baseZ + dz, column == 0 && dx == 0 && dz == 0);
                }
            }
        }

        /** The aisle between the columns, at the height of a body standing on the floor: where an arc strikes. */
        public int[] aisle()
        {
            int floor = y - COLLAR_HEIGHT;
            if (alongX)
                return new int[] { x + COLUMN_WIDTH, floor + 1, z, x + COLUMN_WIDTH + GAP - 1, y + 1, z + COLUMN_WIDTH - 1 };
            return new int[] { x, floor + 1, z + COLUMN_WIDTH, x + COLUMN_WIDTH - 1, y + 1, z + COLUMN_WIDTH + GAP - 1 };
        }
    }

    @FunctionalInterface
    public interface CollarVisitor
    {
        void visit(int x, int y, int z, boolean lead);
    }

    private DaedalusArcs()
    {
    }

    public static List<Pair> of(DistrictPlan plan)
    {
        if (plan.theme != DaedalusTheme.GALLERY)
            return List.of();
        var pairs = new ArrayList<Pair>();
        for (var room : plan.rooms())
        {
            if (room.shape() != RoomShape.COLONNADE)
                continue;
            int columnsWide = room.cellsWide() - 1;
            int columnsDeep = room.cellsDeep() - 1;
            if (columnsWide < 1 || columnsDeep < 1 || columnsWide * columnsDeep < 2)
                continue;
            int y = DistrictPos.floorY(room.minK()) + COLLAR_HEIGHT;
            var paired = new HashSet<Integer>();
            int before = pairs.size();
            Pair fallback = null;
            for (int b = 0; b < columnsDeep; b++)
            {
                for (int a = 0; a < columnsWide; a++)
                {
                    if (paired.contains(b * columnsWide + a))
                        continue;
                    long bits = DaedalusHash.mix(plan.worldSeed, room.minI() * 31L + room.minJ(), room.variant() * 61L + b * 17L + a, SALT);
                    // A partner along x or along z, whichever the hash prefers and is free
                    boolean preferX = (bits & 1) == 0;
                    int partner = -1;
                    boolean alongX = false;
                    for (int attempt = 0; attempt < 2 && partner < 0; attempt++)
                    {
                        boolean tryX = preferX == (attempt == 0);
                        int pa = tryX ? a + 1 : a;
                        int pb = tryX ? b : b + 1;
                        if (pa < columnsWide && pb < columnsDeep && !paired.contains(pb * columnsWide + pa))
                        {
                            partner = pb * columnsWide + pa;
                            alongX = tryX;
                        }
                    }
                    if (partner < 0)
                        continue;
                    int x = plan.pos.originX() + (room.minI() + 1 + a) * DistrictPos.CELL - 1;
                    int z = plan.pos.originZ() + (room.minJ() + 1 + b) * DistrictPos.CELL - 1;
                    var pair = new Pair(x, y, z, alongX);
                    if (DaedalusHash.pick(bits >>> 1, ODDS) == 0)
                    {
                        pairs.add(pair);
                        paired.add(b * columnsWide + a);
                        paired.add(partner);
                    }
                    else if (fallback == null)
                        fallback = pair;
                }
            }
            if (pairs.size() == before && fallback != null)
                pairs.add(fallback);
        }
        return List.copyOf(pairs);
    }

    /** The pairs with a collar in the chunk whose lowest corner this is. */
    public static List<Pair> inChunk(List<Pair> pairs, int minX, int minZ)
    {
        var found = new ArrayList<Pair>();
        for (var pair : pairs)
        {
            int maxX = pair.partnerX() + COLUMN_WIDTH - 1;
            int maxZ = pair.partnerZ() + COLUMN_WIDTH - 1;
            if (pair.x() < minX + 16 && maxX >= minX && pair.z() < minZ + 16 && maxZ >= minZ)
                found.add(pair);
        }
        return found;
    }

    /** Marks each pair's aisle on the canvas, so nothing is set to stand where its arc strikes. */
    static void keepAislesClear(DistrictPlan plan, DaedalusCanvas canvas)
    {
        for (var pair : plan.arcs())
        {
            int[] box = pair.aisle();
            canvas.keepClear(box[0], box[1], box[2], box[3], box[4], box[5]);
        }
    }
}
