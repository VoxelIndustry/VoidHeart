package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * What relays may feed at a position: the block entity standing there, or a receiver with no block of its own, such as a rune graved on a face, which
 * answers for the open block in front of it.
 */
public final class EssenceReceivers
{
    public interface Unblocked
    {
        @Nullable IEssenceReceiver at(ServerLevel level, BlockPos pos);

        List<BlockPos> within(ServerLevel level, BlockPos origin, int range);
    }

    private static Unblocked unblocked = new Unblocked()
    {
        @Override
        public @Nullable IEssenceReceiver at(ServerLevel level, BlockPos pos)
        {
            return null;
        }

        @Override
        public List<BlockPos> within(ServerLevel level, BlockPos origin, int range)
        {
            return List.of();
        }
    };

    private EssenceReceivers()
    {
    }

    public static void install(Unblocked receivers)
    {
        unblocked = Objects.requireNonNull(receivers);
    }

    public static @Nullable IEssenceReceiver at(Level level, BlockPos pos)
    {
        if (level.getBlockEntity(pos) instanceof IEssenceReceiver receiver)
            return receiver;
        return level instanceof ServerLevel server ? unblocked.at(server, pos) : null;
    }

    public static List<BlockPos> unblockedWithin(Level level, BlockPos origin, int range)
    {
        return level instanceof ServerLevel server ? unblocked.within(server, origin, range) : List.of();
    }
}
