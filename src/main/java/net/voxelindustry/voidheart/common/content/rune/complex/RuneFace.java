package net.voxelindustry.voidheart.common.content.rune.complex;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/**
 * One block face a complex can lie on: the side of {@code block} that looks out along {@code facing}.
 */
public record RuneFace(BlockPos block, Direction facing)
{
    public static final Codec<RuneFace> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("block").forGetter(RuneFace::block),
            Direction.CODEC.fieldOf("facing").forGetter(RuneFace::facing)
    ).apply(instance, RuneFace::new));

    public static final StreamCodec<ByteBuf, RuneFace> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RuneFace::block,
            Direction.STREAM_CODEC, RuneFace::facing,
            RuneFace::new);

    public static final Comparator<RuneFace> ORDER = Comparator.<RuneFace>comparingInt(face -> face.block().getY())
            .thenComparingInt(face -> face.block().getZ())
            .thenComparingInt(face -> face.block().getX())
            .thenComparingInt(face -> face.facing().ordinal());

    public static RuneFace of(int x, int y, int z, Direction facing)
    {
        return new RuneFace(new BlockPos(x, y, z), facing);
    }

    /**
     * The face's first axis in its plane, along which a footprint's columns run.
     */
    public Direction across()
    {
        return facing.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
    }

    /**
     * The face's second axis in its plane, along which a footprint's rows run.
     */
    public Direction down()
    {
        return facing.getAxis() == Direction.Axis.Y ? Direction.SOUTH : Direction.UP;
    }

    /**
     * The face in the same plane, {@code columns} along {@link #across()} and {@code rows} along {@link #down()}.
     */
    public RuneFace shifted(int columns, int rows)
    {
        return new RuneFace(block.relative(across(), columns).relative(down(), rows), facing);
    }

    /**
     * The way across this face's edge to {@code other}, when the two join as {@link FaceSurface} joins them: side by side in one plane, or meeting at an
     * inner corner. The edge they share lies half a block that way from this face's centre.
     */
    public @Nullable Direction toward(RuneFace other)
    {
        for (var side : Direction.values())
        {
            if (side.getAxis() == facing.getAxis())
                continue;
            if (other.facing() == facing && other.block().equals(block.relative(side)))
                return side;
            if (other.facing() == side.getOpposite() && other.block().equals(block.relative(facing).relative(side)))
                return side;
        }
        return null;
    }
}
