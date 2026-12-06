package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;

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

    /** Where a client knows receivers with no block of its own stand, from what it was sent to draw, for a relay's link preview. */
    private static BiFunction<BlockPos, Integer, List<BlockPos>> clientWithin = (origin, range) -> List.of();

    private EssenceReceivers()
    {
    }

    public static void install(Unblocked receivers)
    {
        unblocked = Objects.requireNonNull(receivers);
    }

    public static void installClient(BiFunction<BlockPos, Integer, List<BlockPos>> within)
    {
        clientWithin = Objects.requireNonNull(within);
    }

    public static @Nullable IEssenceReceiver at(Level level, BlockPos pos)
    {
        if (level.getBlockEntity(pos) instanceof IEssenceReceiver receiver)
            return receiver;
        // A rune takes essence only through an open front, so a block set in it seals the rune off
        return level instanceof ServerLevel server && openFront(level, pos) ? unblocked.at(server, pos) : null;
    }

    /**
     * Whether a rune front lies open, so the rune behind it takes essence there. A sealed front offers no receiver, on the server and in the client's preview.
     */
    public static boolean openFront(Level level, BlockPos pos)
    {
        return level.getBlockState(pos).canBeReplaced();
    }

    public static List<BlockPos> unblockedWithin(Level level, BlockPos origin, int range)
    {
        if (level instanceof ServerLevel server)
            return unblocked.within(server, origin, range);
        // The client's preview shows only the open fronts, as the server feeds them
        return clientWithin.apply(origin, range).stream().filter(pos -> level.isLoaded(pos) && openFront(level, pos)).toList();
    }
}
