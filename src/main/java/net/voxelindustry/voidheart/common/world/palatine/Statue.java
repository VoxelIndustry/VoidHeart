package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * One of a processional's seated colossi as it stands in the world, and the frame it is measured in: {@code u} along the processional from its middle,
 * {@code c} out from the face of the wall it sits against and {@code y} up from the floor. Pure and unit tested.
 *
 * @param axis  the processional's long axis, {@link PalatineVolumes#X} or Z
 * @param site  where its middle lies along that axis, the first block past it
 * @param inner the first block inside the wall it sits against, across the axis
 * @param out   which way is out from that wall, 1 or -1
 * @param floor the height one stands at on the processional's floor
 */
public record Statue(int axis, int site, int inner, int out, int floor)
{
    /** Its lap's top, its chest's face and the middle of the socket cut in it. */
    public static final double LAP = 44, CHEST_OUT = 14, SOCKET_UP = 63;
    /** What of it lies in its lap and at its sides, its own arms: {u0, u1, c0, c1, y0, y1, 1 for a cuff of metal}. */
    private static final int[][] ARMS = {
            { -9, -8, 6, 12, 46, 65, 0 },
            { -8, -8, 8, 13, 44, 45, 0 },
            { -8, -8, 13, 13, 46, 46, 0 },
            { -8, -6, 14, 15, 44, 46, 0 },
            { -8, -6, 16, 16, 44, 46, 1 },
            { 7, 8, 6, 12, 46, 65, 0 },
            { 7, 7, 8, 13, 44, 45, 0 },
            { 7, 7, 13, 13, 46, 46, 0 },
            { 5, 7, 14, 15, 44, 46, 0 },
            { 5, 7, 16, 16, 44, 46, 1 },
    };

    @FunctionalInterface
    public interface Cells
    {
        void at(int x, int y, int z, PalatineMaterial material);
    }

    /** The one whose {@link #seat} and {@link #direction} these are. */
    public static Statue of(BlockPos seat, Direction direction)
    {
        boolean x = direction.getAxis() == Direction.Axis.Z;
        return new Statue(x ? PalatineVolumes.X : PalatineVolumes.Z, x ? seat.getX() : seat.getZ(), x ? seat.getZ() : seat.getX(), direction.getAxisDirection().getStep(),
                seat.getY());
    }

    /** The block its frame is counted from. */
    public BlockPos seat()
    {
        int[] at = block(0, 0, 0);
        return new BlockPos(at[0], at[1], at[2]);
    }

    /** The way it faces. */
    public Direction direction()
    {
        int[] way = facing();
        return way[0] > 0 ? Direction.EAST : way[0] < 0 ? Direction.WEST : way[1] > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** The way along its processional that {@code u} grows. */
    public Direction along()
    {
        return axis == PalatineVolumes.X ? Direction.EAST : Direction.SOUTH;
    }

    /** The block at a cell of its frame, {x, y, z}. */
    public int[] block(int u, int c, int y)
    {
        int along = site + u, across = inner + out * c;
        return axis == PalatineVolumes.X ? new int[] { along, floor + y, across } : new int[] { across, floor + y, along };
    }

    /** A place in its frame, {x, y, z}: whole numbers are the edges between blocks. */
    public double[] at(double u, double c, double y)
    {
        double along = site + u, across = out > 0 ? inner + c : inner + 1 - c;
        return axis == PalatineVolumes.X ? new double[] { along, floor + y, across } : new double[] { across, floor + y, along };
    }

    /** A place of the world in its frame, {u, c, y}. */
    public double[] local(double x, double y, double z)
    {
        double along = axis == PalatineVolumes.X ? x : z, across = axis == PalatineVolumes.X ? z : x;
        return new double[] { along - site, out > 0 ? across - inner : inner + 1 - across, y - floor };
    }

    /** Whether a block belongs to its plinth, its throne or its body, whatever stands there now. */
    public boolean holds(int x, int y, int z)
    {
        double[] local = local(x + 0.5, y, z + 0.5);
        return Math.abs(local[0]) < Processional.COLOSSUS_HALF && local[1] >= 0 && local[1] < Processional.COLOSSUS_DEPTH
                && local[2] >= 0 && local[2] < Processional.COLOSSUS_HEIGHT;
    }

    /** Every block of its arms, which are taken up while something else lends it its own. */
    public void arms(Cells out)
    {
        for (int[] part : ARMS)
        {
            for (int u = part[0]; u <= part[1]; u++)
            {
                for (int c = part[2]; c <= part[3]; c++)
                {
                    for (int y = part[4]; y <= part[5]; y++)
                    {
                        int[] at = block(u, c, y);
                        out.at(at[0], at[1], at[2], part[6] == 1 ? PalatineMaterial.METAL : PalatineMaterial.STONE);
                    }
                }
            }
        }
    }

    /** The way it faces along each axis of the world, {dx, dz}. */
    public int[] facing()
    {
        return axis == PalatineVolumes.X ? new int[] { 0, out } : new int[] { out, 0 };
    }

    /** The yaw it faces. */
    public float yaw()
    {
        int[] way = facing();
        return (float) Math.toDegrees(Math.atan2(-way[0], way[1]));
    }

    public double distance(double x, double z)
    {
        double[] middle = at(0, Processional.COLOSSUS_DEPTH, 0);
        return Math.hypot(x - middle[0], z - middle[2]);
    }
}
