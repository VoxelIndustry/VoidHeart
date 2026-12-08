package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * Watches for a player near enough to wake the crab, then shakes the mound for {@link #WAKE_TICKS} before the crab bursts out. Keeps nothing: a mound
 * found waking after a reload starts its shaking over.
 */
public class CrabMoundTile extends TileBase
{
    public static final double WAKE_RANGE = 5;
    public static final int WAKE_TICKS = 10;
    /** A claw twitch every three to six seconds, held for a few ticks. */
    public static final int TWITCH_MIN_TICKS = 60;
    public static final int TWITCH_SPREAD_TICKS = 61;
    public static final int TWITCH_HOLD_TICKS = 4;

    private static final int CHECK_INTERVAL = 5;
    private static final int SPRAY_PER_TICK = 3;

    private long wakeStart = Long.MIN_VALUE;

    public CrabMoundTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.CRAB_MOUND, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CrabMoundTile mound)
    {
        long time = level.getGameTime();
        boolean waking = state.getValue(CrabMoundBlock.WAKING);
        if (!waking)
        {
            mound.wakeStart = Long.MIN_VALUE;
            if (level instanceof ServerLevel server && (time + pos.asLong()) % CHECK_INTERVAL == 0 && server.getDifficulty() != Difficulty.PEACEFUL
                    && server.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, WAKE_RANGE, EntitySelector.NO_CREATIVE_OR_SPECTATOR) != null)
                server.setBlock(pos, state.setValue(CrabMoundBlock.WAKING, true), Block.UPDATE_ALL);
            return;
        }

        // Timed from when each side sees it start, since the client's clock can trail the server's
        if (mound.wakeStart == Long.MIN_VALUE)
            mound.wakeStart = time;
        if (level instanceof ServerLevel server)
        {
            if (time - mound.wakeStart >= WAKE_TICKS)
                CrabMoundBlock.burst(server, pos, state);
            return;
        }
        mound.spray(level, pos, time);
    }

    private void spray(Level level, BlockPos pos, long time)
    {
        var random = level.getRandom();
        var sand = new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.VOID_SAND.defaultBlockState());
        for (int i = 0; i < SPRAY_PER_TICK; i++)
            level.addParticle(sand, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.25, pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                    (random.nextDouble() - 0.5) * 0.2, 0.15 + random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.2);
        if ((time - wakeStart) % 3 == 0)
            level.playLocalSound(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, SoundEvents.SAND_HIT, SoundSource.HOSTILE, 0.7F, 0.8F, false);
    }

    /** Ticks since the client saw the mound start waking, or a negative number while it sleeps. */
    public float wakingFor(long gameTime, float partialTick)
    {
        return wakeStart == Long.MIN_VALUE ? -1 : gameTime - wakeStart + partialTick;
    }

    /** Whether the claws are raised in a twitch at this moment. */
    public static boolean isTwitching(BlockPos pos, long gameTime)
    {
        long hash = pos.asLong() * 0x9E3779B97F4A7C15L;
        int period = TWITCH_MIN_TICKS + (int) Math.floorMod(hash >>> 17, TWITCH_SPREAD_TICKS);
        return Math.floorMod(gameTime + (hash >>> 33), period) < TWITCH_HOLD_TICKS;
    }
}
