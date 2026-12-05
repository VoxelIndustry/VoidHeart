package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Rune;

/**
 * Where a node's rune lies in the world: the square of faces it covers, with the slate's grid centred on it at a quarter block a cell, its top toward north on
 * the ground and up on a wall, and never mirrored for whoever faces it.
 *
 * @param corner the slate's top left corner, on the face
 * @param across one block toward the slate's right
 * @param down   one block toward the slate's bottom
 * @param normal out of the face
 * @param margin blocks between the square's edge and the slate's grid
 */
public record NodeSquare(Vec3 corner, Vec3 across, Vec3 down, Direction normal, double margin)
{
    /** Blocks a slate's cell spans in the world. */
    public static final double CELL = 0.25;

    public static NodeSquare of(LaidComplex.Node node)
    {
        int span = node.span();
        var anchor = node.faces().getFirst();
        var facing = anchor.facing();
        var across = vector(anchor.across());
        var down = vector(anchor.down());
        var corner = Vec3.atCenterOf(anchor.block()).add(vector(facing).scale(0.5)).subtract(across.scale(0.5)).subtract(down.scale(0.5));
        // Turned so it reads unmirrored from outside the face, a ceiling's seen from below included
        if (facing == Direction.NORTH || facing == Direction.EAST || facing == Direction.DOWN)
        {
            corner = corner.add(across.scale(span));
            across = across.reverse();
        }
        if (anchor.down() == Direction.UP)
        {
            corner = corner.add(down.scale(span));
            down = down.reverse();
        }
        return new NodeSquare(corner, across, down, facing, margin(node.rune(), span));
    }

    public static double margin(Rune rune, int span)
    {
        return (span - rune.slate().grid() * CELL) / 2;
    }

    /** The point on the face at a place on the slate, in cells from its grid's top left. */
    public Vec3 at(double cellX, double cellY)
    {
        return corner.add(across.scale(margin + cellX * CELL)).add(down.scale(margin + cellY * CELL));
    }

    /** Where a point on the face lies on the slate, in cells from its grid's top left. */
    public PieceOutline.Point cells(Vec3 point)
    {
        var offset = point.subtract(corner);
        return new PieceOutline.Point((offset.dot(across) - margin) / CELL, (offset.dot(down) - margin) / CELL);
    }

    private static Vec3 vector(Direction direction)
    {
        return new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }
}
