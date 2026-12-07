package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * How a line crosses each of its faces, from the node it leaves to the node it feeds: the edge it enters by and the edge it leaves by. It runs from the
 * middle of one to the middle of the other, straight across or turning around the corner between them, so at every edge, inner corners included, one face's
 * line meets the next one's.
 */
public final class LinePath
{
    /**
     * @param in  the side of the face toward where the line comes from
     * @param out the side of the face toward where it goes
     */
    public record Crossing(RuneFace face, Direction in, Direction out)
    {
        public boolean turns()
        {
            return in != out.getOpposite();
        }
    }

    /**
     * A point on a line's course and the face it lies on. Where the course passes from one face onto another, the same point appears once for each.
     */
    public record Point(Vec3 at, Direction normal)
    {
    }

    private LinePath()
    {
    }

    /**
     * @return a crossing for each face of the line, or null if the faces don't join up
     */
    public static @Nullable List<Crossing> of(List<RuneFace> from, List<RuneFace> line, List<RuneFace> to)
    {
        if (line.isEmpty())
            return null;
        var crossings = new ArrayList<Crossing>();
        for (int i = 0; i < line.size(); i++)
        {
            var face = line.get(i);
            var in = i == 0 ? side(face, from) : face.toward(line.get(i - 1));
            var out = i + 1 < line.size() ? face.toward(line.get(i + 1)) : side(face, to);
            if (in == null || out == null || in == out)
                return null;
            crossings.add(new Crossing(face, in, out));
        }
        return crossings;
    }

    private static @Nullable Direction side(RuneFace face, List<RuneFace> node)
    {
        for (var own : node)
        {
            var side = face.toward(own);
            if (side != null)
                return side;
        }
        return null;
    }

    /** The middle of a face, where a block's side lies. */
    public static Vec3 centre(RuneFace face)
    {
        return Vec3.atCenterOf(face.block()).add(step(face.facing(), 0.5));
    }

    private static Vec3 step(Direction direction, double by)
    {
        return new Vec3(direction.getStepX() * by, direction.getStepY() * by, direction.getStepZ() * by);
    }
}
