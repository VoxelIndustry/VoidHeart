package net.voxelindustry.voidheart.common.content.carving;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;

/**
 * Where a fragment held against a wall goes. Into the carving whose panel it is held on, filling the cell there or the nearest empty one; nowhere while an
 * unfinished carving lies near but the fragment is held off its panel; else it begins a new carving, its block the middle of the bottom row.
 */
public final class CarvingPlacement
{
    /** How near, in blocks from its middle, an unfinished carving keeps a fragment from starting another. */
    public static final double RANGE = 8;

    public sealed interface Target
    {
    }

    public record Fill(Carving carving, int cell) implements Target
    {
    }

    /** A new carving, still to be checked against the wall it would lie on. */
    public record Start(CarvingFrame frame, int cell) implements Target
    {
    }

    public enum Refusal implements Target
    {
        NOT_A_WALL,
        /** The wall under the cell a fragment would fill has gone or been covered. */
        BROKEN_WALL,
        COMPLETE,
        OFF_THE_PANEL,
        OVERLAPS,
        /** Held on a mural of another kind: fragments only fill their own. */
        OTHER_MURAL
    }

    private CarvingPlacement()
    {
    }

    public static Target target(CarvingKind kind, Collection<Carving> carvings, BlockPos pos, Direction face, Vec3 hit)
    {
        if (!face.getAxis().isHorizontal())
            return Refusal.NOT_A_WALL;

        for (var carving : carvings)
        {
            var pixel = carving.frame().pixelOf(pos, face, hit);
            if (pixel == null)
                continue;
            if (carving.kind() != kind)
                return Refusal.OTHER_MURAL;
            int cell = kind.pattern().cellFor(pixel[0], pixel[1], carving.filled());
            return cell < 0 ? Refusal.COMPLETE : new Fill(carving, cell);
        }

        for (var carving : carvings)
            if (carving.kind() == kind && !carving.isComplete() && carving.frame().centre().closerThan(hit, RANGE))
                return Refusal.OFF_THE_PANEL;

        var frame = CarvingFrame.of(kind, pos, face);
        for (var carving : carvings)
            if (carving.frame().overlaps(frame))
                return Refusal.OVERLAPS;
        var pixel = frame.pixelOf(pos, face, hit);
        if (pixel == null)
            return Refusal.NOT_A_WALL;
        return new Start(frame, kind.pattern().cellAt(pixel[0], pixel[1]));
    }
}
