package net.voxelindustry.voidheart.client.render.star;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry.Box;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryGeometry;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the light of a star falls on its nursery: the faces of the ring, the ribs and the lance that look toward the mouth, cut into strips a few pixels
 * wide and no longer than a block, each lit evenly, so the light falls off in steps. Worked out once. Pure, so it is unit tested.
 */
public final class NurseryLight
{
    /** How wide a strip is, in pixels, and into how many steps its light is rounded. */
    private static final int   STRIP  = 4;
    private static final int   BLOCK  = 16;
    private static final int   LEVELS = 8;
    /** How far off the middle of the mouth, in pixels, its light has halved. */
    private static final float HALVED = 44;
    private static final int   TURNS  = 4;

    /**
     * A strip of a face, in blocks from the middle of the mouth's glass.
     *
     * @param corners x, y and z of each, counter-clockwise seen from outside
     * @param level   how strongly it is lit, 0 to 1
     */
    public record Strip(Direction face, float[] corners, float level)
    {
        public float height()
        {
            return (corners[1] + corners[7]) / 2;
        }
    }

    private record Solid(int[] low, int[] high)
    {
        boolean holds(double x, double y, double z)
        {
            return x > low[0] && x < high[0] && y > low[1] && y < high[1] && z > low[2] && z < high[2];
        }
    }

    private static final List<Strip> STRIPS = strips();

    private NurseryLight()
    {
    }

    public static List<Strip> all()
    {
        return STRIPS;
    }

    private static List<Strip> strips()
    {
        int side = (2 * NurseryLayout.REACH + 1) * 16;
        int middle = side / 2;
        var solids = new ArrayList<Solid>();
        for (var box : NurseryGeometry.quarter())
        {
            var solid = solid(box, -middle, -NurseryGeometry.SURFACE, -middle);
            for (int turn = 0; turn < TURNS; turn++)
            {
                solids.add(solid);
                solid = turned(solid);
            }
        }
        for (var box : NurseryGeometry.lance())
            solids.add(solid(box, -8, NurseryLayout.HEIGHT * 16 - NurseryGeometry.SURFACE, -8));

        var strips = new ArrayList<Strip>();
        for (var solid : solids)
            for (var face : Direction.values())
                cut(solid, face, solids, strips);
        return List.copyOf(strips);
    }

    private static Solid solid(Box box, int x, int y, int z)
    {
        return new Solid(new int[] { box.x0() + x, box.y0() + y, box.z0() + z }, new int[] { box.x1() + x, box.y1() + y, box.z1() + z });
    }

    /** A quarter round the middle. */
    private static Solid turned(Solid solid)
    {
        return new Solid(new int[] { -solid.high[2], solid.low[1], solid.low[0] }, new int[] { -solid.low[2], solid.high[1], solid.high[0] });
    }

    private static void cut(Solid solid, Direction face, List<Solid> solids, List<Strip> strips)
    {
        int normal = face.getAxis().ordinal();
        int first = (normal + 1) % 3, second = (normal + 2) % 3;
        // Across what runs away from the mouth: up the upright faces, outward along the level ones
        int along = normal == 1 ? Math.max(Math.abs(solid.low[0]), Math.abs(solid.high[0])) > Math.max(Math.abs(solid.low[2]), Math.abs(solid.high[2])) ? 0 : 2 : 1;
        int across = along == first ? second : first;
        boolean outward = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        int plane = outward ? solid.high[normal] : solid.low[normal];
        for (int from = solid.low[along]; from < solid.high[along]; from += STRIP)
        {
            for (int left = solid.low[across]; left < solid.high[across]; left += BLOCK)
            {
                int to = Math.min(from + STRIP, solid.high[along]);
                int right = Math.min(left + BLOCK, solid.high[across]);
                var at = new double[3];
                at[normal] = plane + (outward ? 0.5 : -0.5);
                at[along] = (from + to) / 2.0;
                at[across] = (left + right) / 2.0;
                double away = Math.sqrt(at[0] * at[0] + at[1] * at[1] + at[2] * at[2]);
                double facing = -at[normal] * (outward ? 1 : -1) / away;
                // Under the glass, or looking away from it
                if (facing <= 0 || at[1] < 0 || solids.stream().anyMatch(other -> other.holds(at[0], at[1], at[2])))
                    continue;
                float level = (float) Math.round(facing / (1 + away * away / (HALVED * HALVED)) * LEVELS) / LEVELS;
                if (level <= 0)
                    continue;
                strips.add(new Strip(face, corners(normal, along, across, plane, from, to, left, right, outward), level));
            }
        }
    }

    private static float[] corners(int normal, int along, int across, int plane, int from, int to, int left, int right, boolean outward)
    {
        // Two sides whose cross is the way the face looks
        boolean ordered = (along + 1) % 3 == across == outward;
        var corners = new float[12];
        for (int corner = 0; corner < 4; corner++)
        {
            boolean far = corner == 1 || corner == 2;
            boolean high = corner >= 2;
            corners[corner * 3 + normal] = plane / 16F;
            corners[corner * 3 + along] = ((ordered ? far : high) ? to : from) / 16F;
            corners[corner * 3 + across] = ((ordered ? high : far) ? right : left) / 16F;
        }
        return corners;
    }
}
