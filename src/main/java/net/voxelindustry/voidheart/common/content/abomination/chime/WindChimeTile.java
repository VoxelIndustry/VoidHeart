package net.voxelindustry.voidheart.common.content.abomination.chime;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * A wind chime's lower half. The server only knows when its guardians last fought, and tells its clients; each client turns the ring and sounds the
 * tubes on its own, by {@link ChimeVoice}, faster and louder while the guardians fight.
 */
public class WindChimeTile extends TileBase
{
    public static final int EVENT_LINK = 1;

    /** How long a fight keeps it ringing out after the guardian's last call. */
    public static final int   ALARM_TICKS = 60;
    /** Degrees a tick: a turn in eight seconds at rest, four times faster ringing out. */
    public static final float QUIET_SPIN  = 360F / 160;
    public static final float ALARM_SPIN  = QUIET_SPIN * 4;
    public static final float SPIN_EASE   = 0.04F;

    /** Where the ring hangs: over the face, a quarter block out from the middle, under the crook's hook in the upper half. */
    public static final double RING_OUT = 4 / 16D;
    public static final double RING_Y   = 1 + 6 / 16D;

    private long alarmUntil;

    // Client only
    private       float                       angle;
    private       float                       angleO;
    private       float                       spin = QUIET_SPIN;
    private       int                         untilCluster = -1;
    private       int                         clusterAge;
    private final ArrayDeque<ChimeVoice.Note> pending  = new ArrayDeque<>();
    private final long[]                      struckAt = new long[ChimeVoice.TUBES];
    private       Random                      voice;

    public WindChimeTile(BlockPos pos, BlockState state)
    {
        super(AbominationContent.WIND_CHIME_TILE, pos, state);
        java.util.Arrays.fill(struckAt, Long.MIN_VALUE / 2);
    }

    public Vec3 ringCenter()
    {
        var facing = getBlockState().getValue(WindChimeBlock.FACING);
        return Vec3.atBottomCenterOf(worldPosition).add(facing.getStepX() * RING_OUT, RING_Y, facing.getStepZ() * RING_OUT);
    }

    public boolean isAlarmed()
    {
        return level != null && level.getGameTime() < alarmUntil;
    }

    /** Called by a guardian of this chime while it fights: the chime turns fast and rings out a while longer. */
    public void alarm()
    {
        if (level == null || level.isClientSide())
            return;
        boolean was = isAlarmed();
        alarmUntil = level.getGameTime() + ALARM_TICKS;
        setChanged();
        if (!was)
            sync();
    }

    /** Called when a guardian takes it as its own: it answers with a cluster at once. */
    public void linked()
    {
        if (level != null && !level.isClientSide())
            level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_LINK, 0);
    }

    @Override
    public boolean triggerEvent(int id, int param)
    {
        if (id != EVENT_LINK)
            return super.triggerEvent(id, param);
        if (level != null && level.isClientSide())
        {
            pending.clear();
            pending.addAll(ChimeVoice.cluster(voice(), false));
            clusterAge = -1;
        }
        return true;
    }

    // Client ----------------------------------------------------------------------------------------------------------

    public void tickClient()
    {
        if (level == null)
            return;
        boolean alarmed = isAlarmed();
        spin += ((alarmed ? ALARM_SPIN : QUIET_SPIN) - spin) * SPIN_EASE;
        angleO = angle;
        angle += spin;
        if (angle >= 360)
        {
            angle -= 360;
            angleO -= 360;
        }

        if (pending.isEmpty())
        {
            if (untilCluster < 0 || alarmed && untilCluster > ChimeVoice.ALARM_GAP_MAX)
                untilCluster = ChimeVoice.gap(voice(), alarmed);
            if (--untilCluster <= 0)
            {
                pending.addAll(ChimeVoice.cluster(voice(), alarmed));
                clusterAge = -1;
            }
        }
        if (!pending.isEmpty())
        {
            clusterAge++;
            while (!pending.isEmpty() && pending.peek().delay() <= clusterAge)
                strike(pending.poll());
            if (pending.isEmpty())
                untilCluster = ChimeVoice.gap(voice(), alarmed);
        }
    }

    private void strike(ChimeVoice.Note note)
    {
        struckAt[note.tube()] = level.getGameTime();
        var at = ringCenter().subtract(0, 0.4, 0);
        level.playLocalSound(at.x, at.y, at.z, VoidHeartSounds.WIND_CHIME_TUBE, SoundSource.BLOCKS, note.volume(), note.pitch(), false);
        level.playLocalSound(at.x, at.y, at.z, VoidHeartSounds.WIND_CHIME_TOLL, SoundSource.BLOCKS, note.volume() * 0.6F,
                note.pitch() * (1 + ChimeVoice.DETUNE), false);
    }

    private Random voice()
    {
        if (voice == null)
            voice = new Random(worldPosition.asLong() * 31 + (level == null ? 0 : level.getGameTime()));
        return voice;
    }

    /** The ring's turn in degrees, between the last tick and this one. */
    public float angle(float partialTick)
    {
        return angleO + (angle - angleO) * partialTick;
    }

    /** Degrees the ring turns a tick, easing between rest and ringing out. */
    public float spin()
    {
        return spin;
    }

    /** Ticks since a tube was last struck, to swing it. */
    public float sinceStruck(int tube, float partialTick)
    {
        return level == null ? Float.MAX_VALUE : level.getGameTime() - struckAt[tube] + partialTick;
    }

    // Saving ----------------------------------------------------------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        alarmUntil = input.getLongOr("alarm_until", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putLong("alarm_until", alarmUntil);
    }
}
