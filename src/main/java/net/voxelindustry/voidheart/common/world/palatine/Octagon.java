package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.List;

/**
 * A square of half-size {@code radius} with its corners cut by {@code chamfer} along each side, the plan of a well, its ring and its terraces. Cut into rows of boxes, with rows of the same extent merged.
 */
public final class Octagon
{
    private Octagon()
    {
    }

    /** How far the row at {@code dz} reaches either side of the middle, or -1 past the octagon. */
    public static int halfWidth(int radius, int chamfer, int dz)
    {
        int across = Math.abs(dz);
        if (across > radius)
            return -1;
        return Math.min(radius, 2 * radius - chamfer - across);
    }

    public static boolean contains(int radius, int chamfer, int dx, int dz)
    {
        int half = halfWidth(radius, chamfer, dz);
        return half >= 0 && Math.abs(dx) <= half;
    }

    /** The chamfer of the octagon one ring of {@code thickness} out, keeping its diagonal faces parallel. */
    public static int chamferOut(int chamfer, int thickness)
    {
        return chamfer + Math.round(thickness * (2 - (float) Math.sqrt(2)));
    }

    /** Solid octagon rows, as boxes from y0 to y1. */
    public static List<PlanBox> solid(int centreX, int centreZ, int radius, int chamfer, int y0, int y1, PalatineMaterial material)
    {
        return ring(centreX, centreZ, radius, chamfer, -1, 0, y0, y1, material, false);
    }

    /**
     * The rows between an outer octagon and an inner one, as boxes from y0 to y1. An inner radius below zero leaves the whole outer octagon.
     */
    public static List<PlanBox> ring(int centreX, int centreZ, int outer, int outerChamfer, int inner, int innerChamfer, int y0, int y1, PalatineMaterial material, boolean inlay)
    {
        var boxes = new ArrayList<PlanBox>();
        int runStart = -outer;
        int runOuter = halfWidth(outer, outerChamfer, -outer);
        int runInner = inner < 0 ? -1 : halfWidth(inner, innerChamfer, -outer);
        for (int dz = -outer + 1; dz <= outer + 1; dz++)
        {
            int halfOuter = dz > outer ? Integer.MIN_VALUE : halfWidth(outer, outerChamfer, dz);
            int halfInner = dz > outer || inner < 0 ? -1 : halfWidth(inner, innerChamfer, dz);
            if (halfOuter == runOuter && halfInner == runInner)
                continue;
            emitRows(boxes, centreX, centreZ, runStart, dz - 1, runOuter, runInner, y0, y1, material, inlay);
            runStart = dz;
            runOuter = halfOuter;
            runInner = halfInner;
        }
        return boxes;
    }

    private static void emitRows(List<PlanBox> boxes, int centreX, int centreZ, int dz0, int dz1, int halfOuter, int halfInner, int y0, int y1, PalatineMaterial material, boolean inlay)
    {
        if (halfOuter < 0)
            return;
        if (halfInner < 0)
        {
            boxes.add(PlanBox.of(centreX - halfOuter, y0, centreZ + dz0, centreX + halfOuter, y1, centreZ + dz1, material, inlay));
            return;
        }
        if (halfInner >= halfOuter)
            return;
        boxes.add(PlanBox.of(centreX - halfOuter, y0, centreZ + dz0, centreX - halfInner - 1, y1, centreZ + dz1, material, inlay));
        boxes.add(PlanBox.of(centreX + halfInner + 1, y0, centreZ + dz0, centreX + halfOuter, y1, centreZ + dz1, material, inlay));
    }
}
