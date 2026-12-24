package net.voxelindustry.voidheart.common.world.palatine;

import java.util.List;

/**
 * The halls' curved and battered forms cut into boxes: rings standing in a plane, lozenges laid in a floor, fins wound round a square pier and towers whose faces lean in as they rise. Rows that come out the same are merged, so a form costs boxes by its outline, not its volume.
 */
final class PalatineForms
{
    private PalatineForms()
    {
    }

    /** Which axis a ring's plane faces: X stands it in the z-y plane, Z in the x-y plane, Y lays it flat. */
    enum Normal
    {
        X,
        Y,
        Z
    }

    /**
     * A ring of square section: every block whose centre lies between {@code inner} and {@code outer} from the centre in the plane, {@code depth} blocks thick along the normal, centred on it.
     */
    static void ring(List<PlanBox> out, Normal normal, int cx, int cy, int cz, double inner, double outer, int depth, PalatineMaterial material, int mode)
    {
        int reach = (int) Math.ceil(outer);
        int d0 = -depth / 2;
        int d1 = d0 + depth - 1;
        for (int b = -reach; b <= reach; b++)
        {
            double bb = (b + 0.5) * (b + 0.5);
            int start = Integer.MIN_VALUE;
            for (int a = -reach; a <= reach + 1; a++)
            {
                double r = Math.sqrt((a + 0.5) * (a + 0.5) + bb);
                boolean in = a <= reach && r >= inner && r < outer;
                if (in && start == Integer.MIN_VALUE)
                    start = a;
                else if (!in && start != Integer.MIN_VALUE)
                {
                    out.add(inPlane(normal, cx, cy, cz, start, a - 1, b, d0, d1, material, mode));
                    start = Integer.MIN_VALUE;
                }
            }
        }
    }

    /** A run from a0 to a1 on row b of a plane, d0 to d1 along its normal. In the x-y and z-y planes rows run along y; flat, along z. */
    private static PlanBox inPlane(Normal normal, int cx, int cy, int cz, int a0, int a1, int b, int d0, int d1, PalatineMaterial material, int mode)
    {
        return switch (normal)
        {
            case Z -> PlanBox.of(cx + a0, cy + b, cz + d0, cx + a1, cy + b, cz + d1, material, mode);
            case X -> PlanBox.of(cx + d0, cy + b, cz + a0, cx + d1, cy + b, cz + a1, material, mode);
            case Y -> PlanBox.of(cx + a0, cy + d0, cz + b, cx + a1, cy + d1, cz + b, material, mode);
        };
    }

    /**
     * A lozenge laid one block thick at height y, reaching {@code alongReach} along a gallery running along {@code axis} ({@link PalatineVolumes#X} or
     * {@link PalatineVolumes#Z}) and {@code acrossReach} across it, in the gallery's own terms.
     */
    static void lozenge(List<PlanBox> out, int axis, int u, int v, int y, int alongReach, int acrossReach, PalatineMaterial material, int mode)
    {
        for (int du = -alongReach; du <= alongReach; du++)
        {
            int half = (int) Math.floor(acrossReach * (1 - Math.abs(du) / (double) (alongReach + 1)));
            if (axis == PalatineVolumes.X)
                out.add(PlanBox.of(u + du, y, v - half, u + du, y, v + half, material, mode));
            else
                out.add(PlanBox.of(v - half, y, u + du, v + half, y, u + du, material, mode));
        }
    }

    /**
     * A fin wound round a square pier like the thread of a screw, climbing one turn every {@code period} blocks: on each face it is a bar {@code width} wide standing {@code reach} out, sliding along the face as it climbs. Its outermost row is given to {@code edge}, if any.
     *
     * @param half the pier's half size; it spans x - half to x + half - 1
     */
    static void fin(List<PlanBox> out, List<PlanBox> edge, int x, int z, int half, int reach, int width, int period, double phase, int y0, int y1, PalatineMaterial material, PalatineMaterial edgeMaterial, int edgeMode)
    {
        int side = 2 * half;
        int perimeter = 4 * side;
        int[] last = null;
        int runStart = y0;
        for (int y = y0; y <= y1; y++)
        {
            double turn = (y - y0) / (double) period + phase;
            int along = (int) Math.floor((turn - Math.floor(turn)) * perimeter);
            int[] bar = bar(x, z, half, reach, width, side, along);
            if (last != null && !java.util.Arrays.equals(bar, last))
            {
                finRun(out, edge, last, runStart, y - 1, material, edgeMaterial, edgeMode);
                runStart = y;
            }
            last = bar;
        }
        if (last != null)
            finRun(out, edge, last, runStart, y1, material, edgeMaterial, edgeMode);
    }

    private static void finRun(List<PlanBox> out, List<PlanBox> edge, int[] bar, int y0, int y1, PalatineMaterial material, PalatineMaterial edgeMaterial, int edgeMode)
    {
        out.add(PlanBox.of(bar[0], y0, bar[1], bar[2], y1, bar[3], material));
        if (edge != null)
            edge.add(PlanBox.of(bar[4], y0, bar[5], bar[6], y1, bar[7], edgeMaterial, edgeMode));
    }

    /** The bar of a fin at a place along the pier's perimeter, counted from its north-west corner round by east, and its outermost row. */
    private static int[] bar(int x, int z, int half, int reach, int width, int side, int along)
    {
        int face = along / side;
        int at = along % side;
        int lo = x - half;
        int hi = x + half - 1;
        int loZ = z - half;
        int hiZ = z + half - 1;
        int a0 = Math.max(0, at - width / 2);
        int a1 = Math.min(side - 1, a0 + width - 1);
        return switch (face)
        {
            case 0 -> new int[] { lo + a0, loZ - reach, lo + a1, loZ - 1, lo + a0, loZ - reach, lo + a1, loZ - reach };
            case 1 -> new int[] { hi + 1, loZ + a0, hi + reach, loZ + a1, hi + reach, loZ + a0, hi + reach, loZ + a1 };
            case 2 -> new int[] { hi - a1, hiZ + 1, hi - a0, hiZ + reach, hi - a1, hiZ + reach, hi - a0, hiZ + reach };
            default -> new int[] { lo - reach, hiZ - a1, lo - 1, hiZ - a0, lo - reach, hiZ - a1, lo - reach, hiZ - a0 };
        };
    }

    /**
     * A tower whose faces lean in as it rises, its plan from (x0, z0) to (x1, z1) at its foot, each face stepping in one block every {@code batter} rows, cut off where it would close.
     */
    static void battered(List<PlanBox> out, int x0, int z0, int x1, int z1, int y0, int y1, int batter, PalatineMaterial material)
    {
        for (int y = y0; y <= y1; y += batter)
        {
            int inset = (y - y0) / batter;
            if (x0 + inset > x1 - inset || z0 + inset > z1 - inset)
                return;
            out.add(PlanBox.of(x0 + inset, y, z0 + inset, x1 - inset, Math.min(y1, y + batter - 1), z1 - inset, material));
        }
    }
}
