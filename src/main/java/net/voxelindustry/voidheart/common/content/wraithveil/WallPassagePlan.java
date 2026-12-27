package net.voxelindustry.voidheart.common.content.wraithveil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a Wraith Veil can open a tunnel through a wall, floor or ceiling. The world is only read through {@link Cells}, so this is unit tested
 * without a level. A tunnel goes straight in from the face that was used, at most {@link #MAX_DEPTH} blocks, and opens at the first spot past it
 * where a standing body fits. Anything forbidden on the way, such as lava, bedrock, a pocket wall or a block entity, rules the whole tunnel out.
 * Water is never crossed, but either mouth may open into it.
 * Everything else in it, whole blocks, slabs, glass or air, is erased from its bearer's sight while it is open, so whatever was in the way is
 * simply gone.
 * <p>
 * Through a wall it is as tall as its {@link Bore}, two blocks for a Wraith Veil and three for a Wraith Pall. It starts where a body can stand at the mouth, so a step in front is stood on, and it comes out
 * at the first spot past the face where a body stands on the same floor or one up, such as on a step. Anything a body would stand on too high
 * for the mouth, a slab underfoot or the step at the far side, is taken into the tunnel and erased with the rest, so the body walks in on the
 * tunnel's floor and steps or jumps up where the tunnel ends. The realm itself only spans the wall, between the two marks.
 * <p>
 * Once the mark has spread the tunnel bores in from both mouths over {@link #BORE_TICKS} and stays open for {@link #OPEN_TICKS}, and its bearer
 * walks or climbs in it as they like. Then it collapses over {@link #COLLAPSE_TICKS}, pinching shut from its middle out to the mouths, which
 * pushes them out of whichever end is nearer.
 */
public final class WallPassagePlan
{
    public static final int    MAX_DEPTH      = 10;
    public static final int    MARK_TICKS     = 16;
    public static final int    OPEN_TICKS     = 160;
    public static final int    COLLAPSE_TICKS = 20;
    public static final int    REST_TICKS     = 40;
    public static final double BODY_HEIGHT    = 1.8;
    // Climbing up into a ceiling starts this many blocks below it at most
    public static final int    CLIMB_REACH    = 4;
    // The mouth's share of its mark, so the ink spreads past the mouth onto the surface around it. The ink masks are drawn for this
    public static final double MARK_COVER     = 0.6;
    // How long the tunnel takes to bore in from its mouths and meet in the middle once the marks have spread
    public static final int    BORE_TICKS     = 22;
    // How far the narrowing ahead of a pinch reaches, as a share of half the tunnel
    public static final float  PINCH          = 0.4F;

    // How far above or below the feet a wall's mouth may stand, about a jump
    public static final double ENTRY_REACH    = 1.3;

    private static final double FEET_EPSILON = 1e-4;

    /**
     * OPEN has nothing to bump into, SOLID is a whole opaque block a tunnel can cross, PARTIAL is anything else in the way, such as a slab,
     * carpet, fence or glass, WATER can be come out into but not crossed, and FORBIDDEN rules a tunnel out.
     */
    public enum Cell
    {
        OPEN, PARTIAL, SOLID, WATER, FORBIDDEN
    }

    public interface Cells
    {
        Cell at(BlockPos pos);

        /**
         * @return how high above the bottom of this cell feet would rest, for carpet and the like
         */
        double standHeight(BlockPos pos);

        boolean fits(Vec3 feet);
    }

    /**
     * @param face  the way the marked surface faces, out of the wall
     * @param halfU half the mark's size along the first axis of its surface: x, or z on a wall facing east or west
     * @param halfV half its size along the second: y on a wall, z on a floor or ceiling
     */
    public record Mark(Vec3 center, Direction face, double halfU, double halfV)
    {
    }

    public enum Phase
    {
        MARKING, OPEN, COLLAPSING, CLOSED;

        public boolean passable()
        {
            return this == OPEN || this == COLLAPSING;
        }
    }

    /**
     * @param tubeMin   the corner of the blocks crossed, inclusive
     * @param tubeMax   the opposite corner, inclusive
     * @param entrySpot where feet stand just outside the mouth that was marked
     * @param exitSpot  where they stand just outside the far mouth
     * @param climbFrom for a tunnel up into a ceiling, the lowest block of open air under it from which one can climb in
     */
    public record Plan(BlockPos tubeMin, BlockPos tubeMax, Direction into, int depth, Mark entry, Mark exit, Vec3 entrySpot, Vec3 exitSpot, BlockPos climbFrom)
    {
        public static Phase phaseAt(float ticks)
        {
            if (ticks < MARK_TICKS)
                return Phase.MARKING;
            if (ticks < MARK_TICKS + OPEN_TICKS)
                return Phase.OPEN;
            if (ticks < totalTicks())
                return Phase.COLLAPSING;
            return Phase.CLOSED;
        }

        /**
         * The tunnel opens like the reverse of its collapse: shut everywhere while the marks spread, it opens at the mouths first and bores in to
         * meet in the middle, then pinches shut from the middle out. A narrowing runs ahead of the pinch, so it closes as a funnel.
         *
         * @param fromMiddle 0 at the tunnel's middle, 1 at either mouth
         * @return how shut the tunnel is there, 0 open to 1 shut
         */
        public static float closure(float ticks, float fromMiddle)
        {
            float bored = Mth.clamp((ticks - MARK_TICKS) / BORE_TICKS, 0, 1);
            float front = Math.max(1 - bored, collapse(ticks)) * (1 + PINCH);
            float t = Mth.clamp((front - fromMiddle) / PINCH, 0, 1);
            return t * t * (3 - 2 * t);
        }

        /**
         * @return how far the hole in each mark has opened: shut while the ink spreads, open first as the tunnel bores in, shut last as it collapses
         */
        public static float holeOpen(float ticks)
        {
            return 1 - closure(ticks, 1);
        }

        public static int totalTicks()
        {
            return MARK_TICKS + OPEN_TICKS + COLLAPSE_TICKS;
        }

        public static int cooldownTicks()
        {
            return totalTicks() + REST_TICKS;
        }

        /**
         * @return 0 until the collapse begins, 1 once it is over
         */
        public static float collapse(float ticks)
        {
            return Mth.clamp((ticks - MARK_TICKS - OPEN_TICKS) / COLLAPSE_TICKS, 0, 1);
        }

        public boolean contains(BlockPos pos)
        {
            return pos.getX() >= tubeMin.getX() && pos.getX() <= tubeMax.getX()
                   && pos.getY() >= tubeMin.getY() && pos.getY() <= tubeMax.getY()
                   && pos.getZ() >= tubeMin.getZ() && pos.getZ() <= tubeMax.getZ();
        }

        public AABB box()
        {
            return new AABB(tubeMin.getX(), tubeMin.getY(), tubeMin.getZ(), tubeMax.getX() + 1, tubeMax.getY() + 1, tubeMax.getZ() + 1);
        }

        /**
         * @return the part of the tunnel the realm fills, between its two marks: past them it may cross what a body stands on, which is only erased
         */
        public AABB realm()
        {
            var box = box();
            var axis = into.getAxis();
            double a = axis.choose(entry.center().x, entry.center().y, entry.center().z), b = axis.choose(exit.center().x, exit.center().y, exit.center().z);
            double from = Math.min(a, b), to = Math.max(a, b);
            return switch (axis)
            {
                case X -> box.setMinX(from).setMaxX(to);
                case Y -> box.setMinY(from).setMaxY(to);
                case Z -> box.setMinZ(from).setMaxZ(to);
            };
        }

        public boolean vertical()
        {
            return into.getAxis() == Direction.Axis.Y;
        }

        /**
         * @return the column one can climb in: the tunnel, and for one going up the open air below it
         */
        public AABB climbBox()
        {
            var box = box();
            return into == Direction.UP ? box.setMinY(climbFrom.getY()) : box;
        }

        /**
         * @return the spot outside whichever mouth is nearer along the tunnel
         */
        public Vec3 nearestEnd(Vec3 feet)
        {
            var axis = into.getAxis();
            double at = axis.choose(feet.x, feet.y, feet.z);
            double toEntry = Math.abs(at - axis.choose(entrySpot.x, entrySpot.y, entrySpot.z));
            double toExit = Math.abs(at - axis.choose(exitSpot.x, exitSpot.y, exitSpot.z));
            return toEntry <= toExit ? entrySpot : exitSpot;
        }
    }

    /**
     * How big a tunnel is bored. A Wraith Veil's fits a body {@link #BODY_HEIGHT} tall in one block across, two tall through a wall; a Wraith Pall's
     * fits a Void Armor wearer, two blocks across, three tall through a wall and two by two through a floor or ceiling.
     *
     * @param width      blocks across, 1 or 2
     * @param height     blocks tall through a wall
     * @param bodyHeight how tall the body it is bored for stands
     */
    public record Bore(int width, int height, double bodyHeight)
    {
        public static final Bore VEIL = new Bore(1, 2, BODY_HEIGHT);
        public static final Bore PALL = new Bore(2, 3, ArmorBalance.WEARER_HEIGHT);

        public Bore
        {
            if (width < 1 || width > 2)
                throw new IllegalArgumentException("A tunnel is one or two blocks across, not " + width);
        }

        /**
         * @return this tunnel bored for a body of this height, or null when it is taller than the tunnel
         */
        public @Nullable Bore forBody(double height)
        {
            return height > this.height + 1e-3 ? null : new Bore(width, this.height, height);
        }

        /**
         * @return how high feet may rest above a wall's tunnel floor with the head still under its top
         */
        public double headroom()
        {
            return height - bodyHeight;
        }

        double markHalf(int blocks)
        {
            return blocks * 0.5 / MARK_COVER;
        }
    }

    /**
     * The blocks a tunnel spans across, as offsets from the column on the face that was used, and where a body stands among them.
     */
    private record Footprint(List<Vec3i> offsets, Vec3 centre)
    {
        static Footprint of(Vec3i... offsets)
        {
            double x = 0, z = 0;
            for (var offset : offsets)
            {
                x += offset.getX();
                z += offset.getZ();
            }
            return new Footprint(List.of(offsets), new Vec3(x / offsets.length, 0, z / offsets.length));
        }
    }

    private WallPassagePlan()
    {
    }

    /**
     * A Wraith Veil's tunnel, used at the middle of the face.
     */
    public static @Nullable Plan plan(Cells cells, BlockPos clicked, Direction face, Vec3 feet)
    {
        return plan(cells, Bore.VEIL, clicked, face, feet, Vec3.atCenterOf(clicked).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5));
    }

    /**
     * @param clicked the block whose face was used
     * @param face    the face that was used, pointing out of the wall toward whoever used it
     * @param feet    where they stand
     * @param hit     where on the face it was used: a tunnel wider than a block spreads from the used block toward that side first, and the other
     *                way when that side can't be crossed
     * @return the tunnel, or null when the wall cannot be crossed from there
     */
    public static @Nullable Plan plan(Cells cells, Bore bore, BlockPos clicked, Direction face, Vec3 feet, Vec3 hit)
    {
        var used = cells.at(clicked);
        if (used == Cell.OPEN || bars(used))
            return null;
        for (var footprint : footprints(bore, clicked, face, hit))
        {
            Plan plan;
            if (face.getAxis().isHorizontal())
                plan = throughWall(cells, bore, footprint, clicked, face, feet);
            // The used block's row is in the tube too, and past the used block only the footprint's other columns can bar it
            else if (bars(row(cells, footprint, clicked)))
                plan = null;
            else
                plan = face == Direction.UP ? throughFloor(cells, bore, footprint, clicked) : throughCeiling(cells, bore, footprint, clicked);
            if (plan != null)
                return plan;
        }
        return null;
    }

    /**
     * @return the spans a tunnel may take from the used block, the one leaning toward where the face was used first
     */
    private static List<Footprint> footprints(Bore bore, BlockPos clicked, Direction face, Vec3 hit)
    {
        if (bore.width() == 1)
            return List.of(Footprint.of(Vec3i.ZERO));
        var centre = Vec3.atCenterOf(clicked);
        if (face.getAxis().isHorizontal())
        {
            var side = face.getClockWise();
            var axis = side.getAxis();
            double lean = (axis.choose(hit.x, hit.y, hit.z) - axis.choose(centre.x, centre.y, centre.z)) * side.getAxisDirection().getStep();
            var first = lean >= 0 ? side : side.getOpposite();
            return List.of(Footprint.of(Vec3i.ZERO, first.getUnitVec3i()), Footprint.of(Vec3i.ZERO, first.getOpposite().getUnitVec3i()));
        }
        var x = hit.x >= centre.x ? Direction.EAST : Direction.WEST;
        var z = hit.z >= centre.z ? Direction.SOUTH : Direction.NORTH;
        var spans = new ArrayList<Footprint>();
        for (var sx : List.of(x, x.getOpposite()))
            for (var sz : List.of(z, z.getOpposite()))
                spans.add(Footprint.of(Vec3i.ZERO, sx.getUnitVec3i(), sz.getUnitVec3i(), sx.getUnitVec3i().offset(sz.getUnitVec3i())));
        return spans;
    }

    /**
     * Starts from the spot nearest the feet where a body stands at the mouth with the used face in front of it, and comes out on the far side
     * at that floor or one up.
     */
    private static @Nullable Plan throughWall(Cells cells, Bore bore, Footprint footprint, BlockPos clicked, Direction face, Vec3 feet)
    {
        var into = face.getOpposite();
        int rows = bore.height();
        Vec3 entrySpot = null;
        for (int y = clicked.getY() - (rows - 1); y <= clicked.getY(); y++)
        {
            var outside = clicked.atY(y).relative(face);
            var spot = standingSpot(cells, footprint, outside);
            if (spot == null || Math.abs(spot.y - feet.y) > ENTRY_REACH || clicked.getY() < bottomRow(spot) || clicked.getY() > bottomRow(spot) + rows - 1)
                continue;
            if (standHeight(cells, footprint, outside) == 0 && allOpen(cells, footprint, outside.below()))
                continue;
            if (entrySpot == null || Math.abs(spot.y - feet.y) < Math.abs(entrySpot.y - feet.y))
                entrySpot = spot;
        }
        if (entrySpot == null)
            return null;

        int floor = bottomRow(entrySpot);
        var base = clicked.atY(floor);
        for (int k = 0; k <= MAX_DEPTH; k++)
        {
            var column = base.relative(into, k);
            if (k > 0)
            {
                var exit = exitAt(cells, bore, footprint, column, floor);
                if (exit != null)
                    return wallTunnel(cells, bore, footprint, face, into, base, k, entrySpot, exit);
            }
            if (k == MAX_DEPTH || bars(column(cells, footprint, column, floor, floor + rows - 1)))
                return null;
        }
        return null;
    }

    /**
     * @return where a body stands in this column on the tunnel's floor or one up, in the open or in water, or null
     */
    private static @Nullable Vec3 exitAt(Cells cells, Bore bore, Footprint footprint, BlockPos column, int floor)
    {
        for (int rise = 0; rise <= 1; rise++)
        {
            var spot = standingSpot(cells, footprint, column.atY(floor + rise));
            if (spot != null && column(cells, footprint, column, bottomRow(spot), topRow(spot, bore)) != Cell.FORBIDDEN)
                return spot;
        }
        return null;
    }

    /**
     * Ends at column k. A slab underfoot at the mouth, or what the body stands on at column k when it is above the tunnel's floor, is taken into
     * the tunnel, so the body walks in level and steps up where it ends.
     */
    private static @Nullable Plan wallTunnel(Cells cells, Bore bore, Footprint footprint, Direction face, Direction into, BlockPos base, int k, Vec3 entrySpot,
                                             Vec3 exit)
    {
        int floor = base.getY();
        int top = floor + bore.height() - 1;
        int first = entrySpot.y - floor > bore.headroom() ? -1 : 0;
        int last = exit.y - floor > bore.headroom() ? k : k - 1;
        for (int i = first; i <= last; i++)
        {
            var crossed = column(cells, footprint, base.relative(into, i), floor, top);
            // What is stood on outside either mouth may lie under water, which stays while it is erased
            boolean outside = i < 0 || i >= k;
            if (outside ? crossed == Cell.FORBIDDEN : bars(crossed))
                return null;
        }

        double halfU = bore.markHalf(bore.width()), halfV = bore.markHalf(bore.height());
        double rise = bore.height() / 2.0;
        var nearFace = Vec3.atBottomCenterOf(base).add(footprint.centre()).add(-into.getStepX() * 0.5, rise, -into.getStepZ() * 0.5);
        var farFace = Vec3.atBottomCenterOf(base.relative(into, k)).add(footprint.centre()).add(-into.getStepX() * 0.5, rise, -into.getStepZ() * 0.5);
        var from = base.relative(into, first);
        var to = base.relative(into, last).atY(top);
        return tube(footprint, from, to, into, k, new Mark(nearFace, face, halfU, halfV), new Mark(farFace, into, halfU, halfV), entrySpot, exit, base);
    }

    /**
     * @return a plan whose tube runs from one corner column to the other, spread across the footprint
     */
    private static Plan tube(Footprint footprint, BlockPos from, BlockPos to, Direction into, int depth, Mark entry, Mark exit, Vec3 entrySpot, Vec3 exitSpot,
                             BlockPos climbFrom)
    {
        var low = min(from, to);
        var high = max(from, to);
        int minX = low.getX(), minZ = low.getZ(), maxX = high.getX(), maxZ = high.getZ();
        for (var offset : footprint.offsets())
        {
            minX = Math.min(minX, low.getX() + offset.getX());
            minZ = Math.min(minZ, low.getZ() + offset.getZ());
            maxX = Math.max(maxX, high.getX() + offset.getX());
            maxZ = Math.max(maxZ, high.getZ() + offset.getZ());
        }
        return new Plan(new BlockPos(minX, low.getY(), minZ), new BlockPos(maxX, high.getY(), maxZ), into, depth, entry, exit, entrySpot, exitSpot, climbFrom);
    }

    /**
     * @return FORBIDDEN if any of these rows is anywhere across the footprint, or else WATER if any is, SOLID if all are, OPEN otherwise
     */
    private static Cell column(Cells cells, Footprint footprint, BlockPos at, int fromY, int toY)
    {
        var result = Cell.SOLID;
        for (var offset : footprint.offsets())
            for (int y = fromY; y <= toY; y++)
            {
                var cell = cells.at(at.offset(offset).atY(y));
                if (cell == Cell.FORBIDDEN)
                    return Cell.FORBIDDEN;
                if (cell == Cell.WATER)
                    result = Cell.WATER;
                else if (cell != Cell.SOLID && result != Cell.WATER)
                    result = Cell.OPEN;
            }
        return result;
    }

    private static Cell row(Cells cells, Footprint footprint, BlockPos at)
    {
        return column(cells, footprint, at, at.getY(), at.getY());
    }

    /**
     * @return whether a tunnel can't cross this
     */
    private static boolean bars(Cell cell)
    {
        return cell == Cell.FORBIDDEN || cell == Cell.WATER;
    }

    /**
     * @return whether nothing here is in a body's way as it comes out, water aside
     */
    private static boolean allClear(Cells cells, Footprint footprint, BlockPos at)
    {
        for (var offset : footprint.offsets())
        {
            var cell = cells.at(at.offset(offset));
            if (cell != Cell.OPEN && cell != Cell.WATER)
                return false;
        }
        return true;
    }

    private static boolean allOpen(Cells cells, Footprint footprint, BlockPos at)
    {
        for (var offset : footprint.offsets())
            if (cells.at(at.offset(offset)) != Cell.OPEN)
                return false;
        return true;
    }

    private static double standHeight(Cells cells, Footprint footprint, BlockPos at)
    {
        double height = 0;
        for (var offset : footprint.offsets())
            height = Math.max(height, cells.standHeight(at.offset(offset)));
        return height;
    }

    private static int bottomRow(Vec3 feet)
    {
        return Mth.floor(feet.y + FEET_EPSILON);
    }

    private static int topRow(Vec3 feet, Bore bore)
    {
        return Mth.floor(feet.y + bore.bodyHeight() - FEET_EPSILON);
    }

    /**
     * Comes out hanging just under the floor, then falls.
     */
    private static @Nullable Plan throughFloor(Cells cells, Bore bore, Footprint footprint, BlockPos clicked)
    {
        for (int k = 1; k <= MAX_DEPTH; k++)
        {
            var upper = clicked.below(k);
            var under = row(cells, footprint, upper);
            // Anything in the way, or a pocket too small to hang in, is crossed
            var exit = allClear(cells, footprint, upper) ? hangingSpot(cells, bore, footprint, upper, under == Cell.WATER) : null;
            if (exit == null)
            {
                if (bars(under))
                    return null;
                continue;
            }

            double half = bore.markHalf(bore.width());
            var top = Vec3.atBottomCenterOf(clicked).add(footprint.centre()).add(0, 1, 0);
            var last = clicked.below(k - 1);
            return tube(footprint, last, clicked, Direction.DOWN, k, new Mark(top, Direction.UP, half, half),
                    new Mark(Vec3.atBottomCenterOf(last).add(footprint.centre()), Direction.DOWN, half, half), top, exit, last);
        }
        return null;
    }

    /**
     * @param submerged whether water lies right under the floor. A body too tall to hang there with its feet a block down goes deeper then, since
     *                  the tunnel can't be taken on through the water to make room for its head
     * @return where a body hangs with its feet in the block under this one, or null when it doesn't fit
     */
    private static @Nullable Vec3 hangingSpot(Cells cells, Bore bore, Footprint footprint, BlockPos upper, boolean submerged)
    {
        int deepest = submerged ? Math.max(1, Mth.ceil(bore.bodyHeight() - FEET_EPSILON) - 1) : 1;
        for (int down = 1; down <= deepest; down++)
        {
            var feet = upper.below(down);
            if (row(cells, footprint, feet) == Cell.FORBIDDEN)
                return null;
            var spot = standingSpot(cells, footprint, feet);
            if (spot != null)
                return spot;
        }
        return null;
    }

    /**
     * Climbed into from below, and left standing on top.
     */
    private static @Nullable Plan throughCeiling(Cells cells, Bore bore, Footprint footprint, BlockPos clicked)
    {
        for (int k = 1; k <= MAX_DEPTH; k++)
        {
            var cell = clicked.above(k);
            // Climbing out needs the block on top clear; anything there is crossed and erased instead
            var exit = Vec3.atBottomCenterOf(cell).add(footprint.centre());
            if (!allClear(cells, footprint, cell) || column(cells, footprint, cell, cell.getY(), topRow(exit, bore)) == Cell.FORBIDDEN || !cells.fits(exit))
            {
                if (bars(row(cells, footprint, cell)))
                    return null;
                continue;
            }

            var climbFrom = clicked;
            for (int down = 1; down <= CLIMB_REACH && allOpen(cells, footprint, clicked.below(down)); down++)
                climbFrom = clicked.below(down);

            double half = bore.markHalf(bore.width());
            var bottom = Vec3.atBottomCenterOf(clicked).add(footprint.centre());
            var last = clicked.above(k - 1);
            return tube(footprint, clicked, last, Direction.UP, k, new Mark(bottom, Direction.DOWN, half, half),
                    new Mark(Vec3.atBottomCenterOf(cell).add(footprint.centre()), Direction.UP, half, half), bottom.subtract(0, bore.bodyHeight(), 0), exit,
                    climbFrom);
        }
        return null;
    }

    /**
     * @return where feet rest in this block, on top of anything low across the footprint such as a slab, when a body fits there, or null
     */
    private static @Nullable Vec3 standingSpot(Cells cells, Footprint footprint, BlockPos pos)
    {
        var feet = Vec3.atBottomCenterOf(pos).add(footprint.centre()).add(0, standHeight(cells, footprint, pos), 0);
        return cells.fits(feet) ? feet : null;
    }

    private static BlockPos min(BlockPos a, BlockPos b)
    {
        return new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
    }

    private static BlockPos max(BlockPos a, BlockPos b)
    {
        return new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
    }
}
