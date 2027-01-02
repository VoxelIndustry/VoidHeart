package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.client.render.conquest.Voxels.Stuff;

import java.util.ArrayList;
import java.util.List;

/** One territory cell by cell, with whatever stands on each, for what the rites poured on it raise there. */
final class RitePlot
{
    static final int DEEPEST = 6;
    static final int BESIDE  = 2;

    /**
     * @param crown the first empty voxel over all that stands on it
     * @param deep  cells to the edge of the territory, 1 on it, and for one just outside how far out, below 0
     * @param order the share of the territory a rite reaches before it
     */
    record Cell(int x, int z, int ground, int crown, boolean wet, boolean leafy, boolean built, int deep, float order, float own)
    {
        boolean open()
        {
            return !wet && crown == ground;
        }
    }

    final List<Cell> cells  = new ArrayList<>();
    final List<Cell> beside = new ArrayList<>();
    final float      x;
    final float      foot;
    final float      z;

    RitePlot(WarLand land, int territory)
    {
        var middle = land.plan.territory(territory);
        for (int cell = 0; cell < land.span * land.span; cell++)
        {
            int atX = cell % land.span;
            int atZ = cell / land.span;
            if (land.top(atX, atZ) < 0)
                continue;
            boolean own = land.plan.owner(atX, atZ) == territory;
            int far = distance(land, territory, atX, atZ, own, own ? DEEPEST : BESIDE + 1);
            if (own)
                cells.add(cell(land, atX, atZ, far, land.thirst[cell]));
            else if (far <= BESIDE)
                beside.add(cell(land, atX, atZ, -far, 1));
        }
        x = middle.x() + 0.5F;
        z = middle.z() + 0.5F;
        foot = cells.stream().filter(cell -> cell.x == middle.x() && cell.z == middle.z()).findFirst().map(Cell::crown).orElse(0);
    }

    private static int distance(WarLand land, int territory, int x, int z, boolean own, int most)
    {
        for (int ring = 1; ring < most; ring++)
            for (int aside = -ring; aside <= ring; aside++)
                for (int along = -ring; along <= ring; along++)
                    if ((land.plan.owner(x + aside, z + along) == territory) != own)
                        return ring;
        return most;
    }

    private static Cell cell(WarLand land, int x, int z, int deep, float order)
    {
        int ground = land.top(x, z);
        int crown = WarLand.TALL;
        while (crown > ground && !land.voxels.filled(x, crown - 1, z))
            crown--;
        var top = crown > ground ? land.voxels.stuff(x, crown - 1, z) : null;
        return new Cell(x, z, ground, crown, land.wet(x, z), top == Stuff.LEAF, top != null && top != Stuff.LEAF, deep, order,
                (float) WarLand.chance(x, 31, z));
    }
}
