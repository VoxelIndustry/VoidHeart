package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.BlockPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.HornNetwork;

/**
 * Listens for loud noises within {@link HornNetwork#HEARING} blocks and hands them to {@link SpeakingHorns} to carry. A noise carried to it sounds once its
 * way down the tubes has run out, and it then keeps quiet a while. What it heard and when it sounds are kept only while it is loaded.
 */
public class SpeakingHornTile extends BlockEntity implements GameEventListener.Provider<SpeakingHornTile.Ear>
{
    private final Ear ear;

    private long quietUntil;
    private long soundsAt = -1;
    private long silentAt;
    private Vec3 noise = Vec3.ZERO;

    public SpeakingHornTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.SPEAKING_HORN, pos, state);
        ear = new Ear(new BlockPositionSource(pos));
    }

    @Override
    public Ear getListener()
    {
        return ear;
    }

    public boolean isQuiet(long gameTime)
    {
        return gameTime < quietUntil;
    }

    /** Takes a noise carried down the tubes, to sound at the given time. */
    void carry(Vec3 noise, long soundsAt, long gameTime)
    {
        this.noise = noise;
        this.soundsAt = soundsAt;
        quietUntil = gameTime + HornNetwork.QUIET_TICKS;
    }

    /** Where its mouth opens, a little out from the wall. */
    public static Vec3 mouth(BlockPos pos, BlockState state)
    {
        return Vec3.atCenterOf(pos).relative(state.getValue(SpeakingHornBlock.FACING), 0.6);
    }

    /** Lights its throat until the given time, as when it sounds, without sounding: the Crier draws breath through it. */
    public void glowUntil(ServerLevel level, long until)
    {
        silentAt = Math.max(silentAt, until);
        var state = getBlockState();
        if (!state.getValue(SpeakingHornBlock.SOUNDING))
            level.setBlock(worldPosition, state.setValue(SpeakingHornBlock.SOUNDING, true), Block.UPDATE_CLIENTS);
    }

    /** Lets it hear again at once: for review. */
    void hush()
    {
        quietUntil = 0;
    }

    void tick(ServerLevel level, BlockState state)
    {
        long time = level.getGameTime();
        if (soundsAt >= 0 && time >= soundsAt)
        {
            soundsAt = -1;
            sound(level, state, time);
        }
        else if (state.getValue(SpeakingHornBlock.SOUNDING) && time >= silentAt)
            level.setBlock(worldPosition, state.setValue(SpeakingHornBlock.SOUNDING, false), Block.UPDATE_CLIENTS);
    }

    private void sound(ServerLevel level, BlockState state, long time)
    {
        silentAt = time + HornNetwork.SOUNDING_TICKS;
        if (!state.getValue(SpeakingHornBlock.SOUNDING))
            level.setBlock(worldPosition, state.setValue(SpeakingHornBlock.SOUNDING, true), Block.UPDATE_CLIENTS);
        var mouth = mouth(worldPosition, state);
        level.playSound(null, mouth.x, mouth.y, mouth.z, VoidHeartSounds.SPEAKING_HORN_SOUND, SoundSource.BLOCKS, 1, 0.85F + level.getRandom().nextFloat() * 0.2F);
        level.blockEvent(worldPosition, state.getBlock(), SpeakingHornBlock.PUFF, 0);
        SpeakingHorns.call(level, worldPosition, noise, time);
    }

    /**
     * Whether a game event is loud enough to carry: a block broken or shut, an explosion, a projectile striking, or a player sprinting. A blow landing is
     * heard through {@link SpeakingHorns} instead, since the game event a hurt creature makes doesn't say whether anything struck it. Walking and sneaking
     * are never heard.
     */
    static boolean isLoud(Holder<GameEvent> event, GameEvent.Context context)
    {
        if (event.is(GameEvent.STEP.key()))
            return context.sourceEntity() instanceof Player player && player.isSprinting() && !player.isSpectator();
        return event.is(GameEvent.BLOCK_DESTROY.key()) || event.is(GameEvent.EXPLODE.key()) || event.is(GameEvent.PROJECTILE_LAND.key())
                || event.is(GameEvent.BLOCK_CLOSE.key());
    }

    public final class Ear implements GameEventListener
    {
        private final PositionSource source;

        private Ear(PositionSource source)
        {
            this.source = source;
        }

        @Override
        public PositionSource getListenerSource()
        {
            return source;
        }

        @Override
        public int getListenerRadius()
        {
            return (int) HornNetwork.HEARING;
        }

        @Override
        public boolean handleGameEvent(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 sourcePosition)
        {
            if (isRemoved() || !isLoud(event, context))
                return false;
            return SpeakingHorns.hear(level, sourcePosition);
        }
    }
}
