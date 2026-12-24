package net.voxelindustry.voidheart.common.content.palatine;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

/**
 * No liquid stands in the palatine halls, so a water column or a lava fall never shortcuts their heights. A bucket of anything emptied there is
 * refused and kept full, fizzing where it would have poured ({@code MixinBucketItemPalatine}); water from ice evaporates as in the Nether, by the
 * dimension type's {@code water_evaporates}; and liquid come in any other way, a machine's or a command's, is drained the tick after it appears
 * ({@code MixinLevelChunkPalatineLiquids}): a liquid block taken away, a waterlogged block dried. A block holding a liquid of its own kind is left as
 * it is.
 */
public final class PalatineLiquids
{
    /** Where liquid appeared this tick, drained at its end. */
    private static final LongOpenHashSet APPEARED = new LongOpenHashSet();

    private PalatineLiquids()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(PalatineLiquids::drain);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> APPEARED.clear());
    }

    /** Whether liquid may not be placed in a level: the halls' alone. */
    public static boolean refuses(Level level)
    {
        return level.dimension() == VoidPalatine.WORLD_KEY;
    }

    /** Told of every block changed in the halls once it has changed. */
    public static void changed(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (refuses(level) && !state.getFluidState().isEmpty())
            APPEARED.add(pos.asLong());
    }

    /** The hiss and smoke of liquid the halls refuse, at the block it would have stood in, heard by everyone but whoever poured it on the server. */
    public static void fizz(@Nullable Entity pourer, Level level, BlockPos pos)
    {
        var random = level.getRandom();
        level.playSound(pourer, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 2.6F + (random.nextFloat() - random.nextFloat()) * 0.8F);
        if (level instanceof ServerLevel server)
            server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX(), pos.getY(), pos.getZ(), 8, 1.0, 1.0, 1.0, 0.0,
                    ClientboundLevelParticlesPacket.RandomizationType.ALTERNATIVE);
    }

    private static void drain(ServerLevel level)
    {
        if (APPEARED.isEmpty() || !refuses(level))
            return;
        long[] appeared = APPEARED.toLongArray();
        APPEARED.clear();
        for (long packed : appeared)
        {
            var pos = BlockPos.of(packed);
            var state = level.getBlockState(pos);
            if (state.getFluidState().isEmpty())
                continue;
            if (state.hasProperty(BlockStateProperties.WATERLOGGED))
                level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.WATERLOGGED, false));
            else if (state.getBlock() instanceof LiquidBlock)
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            else
                continue;
            fizz(null, level, pos);
        }
    }
}
