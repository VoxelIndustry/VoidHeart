package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * How much black blood the Weeper's Veil spills when its wearer is struck, and where: one pool under the foe who struck them if it stands near, the rest
 * scattered round them, never two in one place. Pure, so it is unit tested.
 */
public final class VeilSpill
{
    /** Pools a blow spills at the least and at the most, one more than the least for each {@link #HARM_PER_POOL} of harm. */
    public static final int    FEWEST        = 2;
    public static final int    MOST          = 6;
    public static final float  HARM_PER_POOL = 4;
    /** How far from its wearer, in blocks, the blood scatters. */
    public static final double REACH         = 2.5;
    /** How near its wearer a foe must stand for blood to spill under it. */
    public static final double FOE_REACH     = 3;

    private VeilSpill()
    {
    }

    /** How many pools a blow doing so much harm spills. */
    public static int pools(float harm)
    {
        return Math.clamp(FEWEST + (long) (Math.max(0, harm) / HARM_PER_POOL), FEWEST, MOST);
    }

    /**
     * Where the pools lie, as offsets in whole blocks from the wearer's block: the foe's cell first when it is given and near enough, then cells round the
     * wearer within {@link #REACH}, each once.
     *
     * @param foe the foe's offset from the wearer's block, or null for none
     */
    public static List<int[]> cells(Random random, int count, int @Nullable [] foe)
    {
        var cells = new ArrayList<int[]>(count);
        if (foe != null && count > 0 && foe[0] * foe[0] + foe[1] * foe[1] <= FOE_REACH * FOE_REACH)
            cells.add(new int[] { foe[0], foe[1] });
        int reach = (int) Math.ceil(REACH);
        for (int tries = 0; cells.size() < count && tries < count * 16; tries++)
        {
            int dx = random.nextInt(reach * 2 + 1) - reach;
            int dz = random.nextInt(reach * 2 + 1) - reach;
            if (dx * dx + dz * dz <= REACH * REACH && cells.stream().noneMatch(cell -> cell[0] == dx && cell[1] == dz))
                cells.add(new int[] { dx, dz });
        }
        return cells;
    }
}
