package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The faces a complex may lie on, and how they join. Across each edge a face meets at most one other: the wall rising from it where the corner is inside a
 * hole, otherwise the next face of its own plane. Outer corners don't join, so a complex never wraps around a block.
 */
public record FaceSurface(Set<RuneFace> faces)
{
    public record Step(RuneFace face, boolean fold)
    {
    }

    public FaceSurface
    {
        faces = Set.copyOf(faces);
    }

    public boolean has(RuneFace face)
    {
        return faces.contains(face);
    }

    public List<Step> steps(RuneFace face)
    {
        var found = new ArrayList<Step>(4);
        for (var side : Direction.values())
        {
            if (side.getAxis() == face.facing().getAxis())
                continue;
            var wall = new RuneFace(face.block().relative(face.facing()).relative(side), side.getOpposite());
            if (faces.contains(wall))
            {
                found.add(new Step(wall, true));
                continue;
            }
            var flat = new RuneFace(face.block().relative(side), face.facing());
            if (faces.contains(flat))
                found.add(new Step(flat, false));
        }
        return found;
    }
}
