package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Where each block of an Abyss Well stands around its heart. Pure, so it is unit tested.
 * <p>
 * It is three blocks a side: nine panes across the whole front, one mirror; the heart in the middle and the throat behind it; stays up the four edges
 * running back from the front's corners and casings between them. Laid out here with its mirror facing north and turned to the way the heart faces.
 */
public final class WellLayout
{
    public enum Kind
    {
        PANE,
        STAY,
        CASING,
        THROAT
    }

    /**
     * One block of the well but its heart.
     *
     * @param offset from the heart, the mirror facing north
     * @param spot   which of its kind it is, from 1: 0 stands for a loose block
     */
    public record Part(BlockPos offset, Kind kind, int spot)
    {
        /** Where it stands from the heart of a well whose mirror faces this way. */
        public BlockPos offset(Direction facing)
        {
            return turn(offset, facing);
        }
    }

    public static final int PANES   = 9;
    public static final int STAYS   = 8;
    public static final int CASINGS = 8;

    private static final List<Part> PARTS;

    static
    {
        var parts = new ArrayList<Part>();
        int pane = 0, stay = 0, casing = 0;
        for (int z = -1; z <= 1; z++)
        {
            for (int y = -1; y <= 1; y++)
            {
                for (int x = -1; x <= 1; x++)
                {
                    var offset = new BlockPos(x, y, z);
                    if (z == -1)
                        parts.add(new Part(offset, Kind.PANE, ++pane));
                    else if (x != 0 && y != 0)
                        parts.add(new Part(offset, Kind.STAY, ++stay));
                    else if (x != 0 || y != 0)
                        parts.add(new Part(offset, Kind.CASING, ++casing));
                    else if (z == 1)
                        parts.add(new Part(offset, Kind.THROAT, 1));
                }
            }
        }
        PARTS = List.copyOf(parts);
    }

    private WellLayout()
    {
    }

    /** Every block of the well but its heart. */
    public static List<Part> parts()
    {
        return PARTS;
    }

    /** The part of a kind at a spot. */
    public static Part part(Kind kind, int spot)
    {
        for (var part : PARTS)
        {
            if (part.kind() == kind && part.spot() == spot)
                return part;
        }
        throw new IllegalArgumentException("No " + kind + " at spot " + spot);
    }

    /** How many quarters clockwise, seen from above, turn a thing facing north to face this way. */
    public static int turns(Direction facing)
    {
        return switch (facing)
        {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    static BlockPos turn(BlockPos offset, Direction facing)
    {
        int x = offset.getX();
        int z = offset.getZ();
        for (int turn = 0; turn < turns(facing); turn++)
        {
            int was = x;
            x = -z;
            z = was;
        }
        return new BlockPos(x, offset.getY(), z);
    }

    /** Where the heart of a well holding a block of a kind here could stand, every way it could face. */
    public static List<BlockPos> heartsAround(BlockPos pos, Kind kind)
    {
        var hearts = new LinkedHashSet<BlockPos>();
        for (var part : PARTS)
        {
            if (part.kind() != kind)
                continue;
            for (var facing : Direction.Plane.HORIZONTAL)
                hearts.add(pos.subtract(part.offset(facing)));
        }
        return List.copyOf(hearts);
    }
}
