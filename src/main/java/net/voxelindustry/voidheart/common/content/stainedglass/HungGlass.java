package net.voxelindustry.voidheart.common.content.stainedglass;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;

/**
 * A window standing in a plan of a place, by its lower left block as its front is looked at and the way that front faces, a {@link Compass} direction.
 */
public record HungGlass(StainedGlass glass, int x, int y, int z, int facing)
{
    public static final int NONE = -1;

    @FunctionalInterface
    public interface CellVisitor
    {
        void visit(int x, int y, int z, int tile);
    }

    /** The way that lies to the right of whoever looks at a front facing this way. */
    public static int right(int facing)
    {
        return (facing + 3) & 3;
    }

    public void forEach(CellVisitor visitor)
    {
        int right = right(facing);
        for (int tile = 0; tile < glass.tiles(); tile++)
            visitor.visit(x + Compass.dx(right) * glass.column(tile), y + glass.row(tile), z + Compass.dz(right) * glass.column(tile), tile);
    }

    /** The tile of the window at a block, or {@link #NONE} outside it. */
    public int tileAt(int blockX, int blockY, int blockZ)
    {
        int right = right(facing);
        int dx = blockX - x, dz = blockZ - z;
        if (dx * Compass.dx(facing) + dz * Compass.dz(facing) != 0)
            return NONE;
        int column = dx * Compass.dx(right) + dz * Compass.dz(right), row = blockY - y;
        return column < 0 || column >= glass.width() || row < 0 || row >= glass.height() ? NONE : glass.tile(column, row);
    }
}
