package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.HashSet;
import java.util.Set;

/**
 * The faces of the world a complex may lie on.
 */
public final class ComplexSurfaces
{
    private ComplexSurfaces()
    {
    }

    /**
     * Every face within {@code radius} of {@code centre} that looks onto open space from a block solid on that side, leaving out faces other complexes
     * already cover. A chunk not loaded offers no faces, and is never loaded by looking.
     */
    public static FaceSurface around(ServerLevel level, BlockPos centre, int radius)
    {
        var taken = new HashSet<RuneFace>();
        for (var complex : LaidComplexes.get(level).complexes())
        {
            complex.nodes().forEach(node -> taken.addAll(node.faces()));
            complex.lines().forEach(line -> taken.addAll(line.faces()));
        }
        return new FaceSurface(open(level, centre, radius, taken));
    }

    private static Set<RuneFace> open(ServerLevel level, BlockPos centre, int radius, Set<RuneFace> taken)
    {
        var faces = new HashSet<RuneFace>();
        for (var pos : BlockPos.betweenClosed(centre.offset(-radius, -radius, -radius), centre.offset(radius, radius, radius)))
        {
            if (!level.isLoaded(pos))
                continue;
            var state = level.getBlockState(pos);
            if (state.isAir())
                continue;
            for (var side : Direction.values())
            {
                var front = pos.relative(side);
                if (!level.isLoaded(front) || !level.getBlockState(front).canBeReplaced() || !state.isFaceSturdy(level, pos, side))
                    continue;
                var face = new RuneFace(pos.immutable(), side);
                if (!taken.contains(face))
                    faces.add(face);
            }
        }
        return faces;
    }
}
