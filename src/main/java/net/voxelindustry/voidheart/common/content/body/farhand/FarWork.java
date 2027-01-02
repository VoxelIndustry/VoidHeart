package net.voxelindustry.voidheart.common.content.body.farhand;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The last thing a far hand was put to, and the game time it was last at it, so that working on tells anew. */
public record FarWork(BlockPos at, Direction face, boolean off, long when)
{
    public static final StreamCodec<ByteBuf, FarWork> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FarWork::at,
            Direction.STREAM_CODEC, FarWork::face,
            ByteBufCodecs.BOOL, FarWork::off,
            ByteBufCodecs.VAR_LONG, FarWork::when,
            FarWork::new);

    public boolean sameAs(FarWork other)
    {
        return at.equals(other.at) && face == other.face && off == other.off;
    }
}
