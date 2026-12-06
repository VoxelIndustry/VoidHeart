package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.HashSet;
import java.util.Set;

/**
 * Small block worlds for the layout tests and preview: the exposed faces of a set of solid blocks.
 */
final class ComplexWorlds
{
    private ComplexWorlds()
    {
    }

    static FaceSurface surface(Set<BlockPos> solid)
    {
        var faces = new HashSet<RuneFace>();
        for (var block : solid)
            for (var side : Direction.values())
                if (!solid.contains(block.relative(side)))
                    faces.add(new RuneFace(block, side));
        return new FaceSurface(faces);
    }

    /** A flat floor of width x depth blocks at y 0. */
    static Set<BlockPos> floor(int width, int depth)
    {
        var solid = new HashSet<BlockPos>();
        for (int x = 0; x < width; x++)
            for (int z = 0; z < depth; z++)
                solid.add(new BlockPos(x, 0, z));
        return solid;
    }

    /** A pit with a width x depth floor at y 0, sunk depth deep into ground one block thick around it. */
    static Set<BlockPos> pit(int width, int depth, int deep)
    {
        var solid = new HashSet<BlockPos>();
        for (int x = -1; x <= width; x++)
            for (int z = -1; z <= depth; z++)
            {
                solid.add(new BlockPos(x, 0, z));
                boolean inside = x >= 0 && x < width && z >= 0 && z < depth;
                if (!inside)
                    for (int y = 1; y <= deep; y++)
                        solid.add(new BlockPos(x, y, z));
            }
        return solid;
    }
}
