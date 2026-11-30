package net.voxelindustry.voidheart.common.content.recollection;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A building as a Boundless Memoriam remembers it: the block states in a box of up to {@value #MAX_SIDE} blocks a side, and the way its recorder faced.
 * Only states are kept, never what a block entity holds nor any entity, so a recording can't copy items. Cells run x first, then z, then y, each an index
 * into the palette, air first.
 */
public record BuildRecording(int sizeX, int sizeY, int sizeZ, Direction facing, List<BlockState> palette, int[] cells)
{
    public static final int MAX_SIDE = 32;

    public static final Codec<BuildRecording> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, MAX_SIDE).fieldOf("size_x").forGetter(BuildRecording::sizeX),
            Codec.intRange(1, MAX_SIDE).fieldOf("size_y").forGetter(BuildRecording::sizeY),
            Codec.intRange(1, MAX_SIDE).fieldOf("size_z").forGetter(BuildRecording::sizeZ),
            Direction.CODEC.fieldOf("facing").forGetter(BuildRecording::facing),
            BlockState.CODEC.listOf().fieldOf("palette").forGetter(BuildRecording::palette),
            Codec.INT_STREAM.xmap(IntStream::toArray, Arrays::stream).fieldOf("cells").forGetter(BuildRecording::cells)
    ).apply(instance, BuildRecording::new));

    public BuildRecording
    {
        if (cells.length != sizeX * sizeY * sizeZ)
            throw new IllegalArgumentException("A recording of " + sizeX + "x" + sizeY + "x" + sizeZ + " has " + cells.length + " cells");
    }

    /** Whether a box between two corners is small enough to record. */
    public static boolean fits(BlockPos first, BlockPos second)
    {
        return Math.abs(first.getX() - second.getX()) < MAX_SIDE && Math.abs(first.getY() - second.getY()) < MAX_SIDE
                && Math.abs(first.getZ() - second.getZ()) < MAX_SIDE;
    }

    /** Remembers the box between two corners, which must fit, as seen by a recorder facing that way. */
    public static BuildRecording record(Level level, BlockPos first, BlockPos second, Direction facing)
    {
        var min = BlockPos.min(first, second);
        var max = BlockPos.max(first, second);
        int sizeX = max.getX() - min.getX() + 1, sizeY = max.getY() - min.getY() + 1, sizeZ = max.getZ() - min.getZ() + 1;
        var palette = new ArrayList<BlockState>();
        var indices = new HashMap<BlockState, Integer>();
        palette.add(Blocks.AIR.defaultBlockState());
        indices.put(Blocks.AIR.defaultBlockState(), 0);
        var cells = new int[sizeX * sizeY * sizeZ];
        var cursor = new BlockPos.MutableBlockPos();
        for (int y = 0; y < sizeY; y++)
            for (int z = 0; z < sizeZ; z++)
                for (int x = 0; x < sizeX; x++)
                {
                    var state = level.getBlockState(cursor.set(min.getX() + x, min.getY() + y, min.getZ() + z));
                    if (state.isAir())
                        state = Blocks.AIR.defaultBlockState();
                    cells[index(sizeX, sizeZ, x, y, z)] = indices.computeIfAbsent(state, added ->
                    {
                        palette.add(added);
                        return palette.size() - 1;
                    });
                }
        return new BuildRecording(sizeX, sizeY, sizeZ, facing.getAxis().isHorizontal() ? facing : Direction.NORTH, List.copyOf(palette), cells);
    }

    private static int index(int sizeX, int sizeZ, int x, int y, int z)
    {
        return (y * sizeZ + z) * sizeX + x;
    }

    public BlockState at(int x, int y, int z)
    {
        return palette.get(cells[index(sizeX, sizeZ, x, y, z)]);
    }

    /** How many of its cells hold a block, air left out. */
    public int blocks()
    {
        int blocks = 0;
        for (int cell : cells)
            if (cell != 0)
                blocks++;
        return blocks;
    }

    @Override
    public boolean equals(Object other)
    {
        return other instanceof BuildRecording recording && sizeX == recording.sizeX && sizeY == recording.sizeY && sizeZ == recording.sizeZ
                && facing == recording.facing && palette.equals(recording.palette) && Arrays.equals(cells, recording.cells);
    }

    @Override
    public int hashCode()
    {
        return 31 * (31 * palette.hashCode() + Arrays.hashCode(cells)) + facing.hashCode();
    }
}
