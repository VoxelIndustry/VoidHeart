package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Veins and flesh are each drawn on a sheet {@link #PERIOD} blocks a side, so a swath of them runs on unbroken from block to block rather than repeating
 * every block. Each block remembers where it stands within that period as its {@code piece}, and each face shows the part of the sheet its place calls
 * for, laid so that neighbouring faces in a plane continue each other. Each sheet has several drawings, picked at random face by face, which all keep the
 * same pixels along every block's edges, so any of them meets any other. Pure, so it is unit tested.
 */
public final class SheetTiling
{
    public static final int PERIOD = 4;
    public static final int PIECES = PERIOD * PERIOD * PERIOD;
    /**
     * How often each drawing of the veins' network, of the flesh and of the raft is picked for a face, the same as {@code .claude/tools/breach_textures.lua} draws
     * its samples with.
     */
    public static final int[] VEIN_WEIGHTS  = { 3, 3, 2, 2, 1, 1 };
    public static final int[] FLESH_WEIGHTS = { 4, 3, 2, 2, 1, 1 };
    // The raft's drawings share one layout of bladders and differ only inside their blocks
    public static final int[] BLOAT_WEIGHTS = { 4, 3, 2, 1 };

    private SheetTiling()
    {
    }

    public static int piece(int x, int y, int z)
    {
        return (x & PERIOD - 1) | (y & PERIOD - 1) << 2 | (z & PERIOD - 1) << 4;
    }

    /**
     * Which part of the sheet a face lying against its neighbour in a direction shows, as its column and row: a vein lying on that neighbour, or the face
     * of a block looking the other way. The column and row follow the way a model lays its texture on the side seen, so moving one block along the plane
     * moves one part along the sheet.
     */
    public static int[] slice(Direction attached, int piece)
    {
        int x = piece & PERIOD - 1, y = piece >> 2 & PERIOD - 1, z = piece >> 4 & PERIOD - 1;
        int last = PERIOD - 1;
        return switch (attached)
        {
            // Seen from above: the up face, its texture running along x and z
            case DOWN -> new int[] { x, z };
            // Seen from below: the down face, its rows running against z
            case UP -> new int[] { x, last - z };
            // Seen from the south: the south face, along x, its rows running down
            case NORTH -> new int[] { x, last - y };
            case SOUTH -> new int[] { last - x, last - y };
            case WEST -> new int[] { last - z, last - y };
            case EAST -> new int[] { z, last - y };
        };
    }

    /**
     * Every piece whose face against a direction shows a given part of the sheet.
     */
    public static List<Integer> piecesShowing(Direction attached, int column, int row)
    {
        var pieces = new ArrayList<Integer>();
        for (int piece = 0; piece < PIECES; piece++)
        {
            var slice = slice(attached, piece);
            if (slice[0] == column && slice[1] == row)
                pieces.add(piece);
        }
        return pieces;
    }
}
