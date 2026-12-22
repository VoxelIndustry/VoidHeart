package net.voxelindustry.voidheart.common.content.atelier;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The Great Orrery's boss, which it is drawn from: still and its sun dark until the atelier wakes, and turning faster once the Mess bares its core. */
public class AtelierOrreryTile extends AtelierMachineTile
{
    @Getter
    private long hastenedAt = ASLEEP;
    /** When it began to slow to a stop, as the Mess fell. */
    @Getter
    private long stoppedAt = ASLEEP;

    /** The brake the alarm puts on it: when it last began to bite or let go, how far it had bitten by then, and the ticks of turning lost before. */
    private long brakeSince = ASLEEP;
    private boolean braked;
    private float brakeFrom, brakeLost;

    public AtelierOrreryTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.ATELIER_ORRERY_TILE, pos, state);
    }

    /** Woken, it forgets what the brake did before, so one put on while it stood dark bites only from now and never turns it back. */
    @Override
    public void wake(long now)
    {
        if (!isAwake())
        {
            brakeSince = braked ? now : ASLEEP;
            brakeFrom = brakeLost = 0;
        }
        super.wake(now);
    }

    public boolean isHastened()
    {
        return hastenedAt != ASLEEP;
    }

    public void hasten(long now)
    {
        if (isHastened())
            return;
        hastenedAt = now;
        setChanged();
        sync();
    }

    /** Back to its usual pace at once, as when the fight is laid out again. */
    public void calm()
    {
        if (!isHastened() && !isStopped())
            return;
        hastenedAt = ASLEEP;
        stoppedAt = ASLEEP;
        setChanged();
        sync();
    }

    /** Slows it to a stand as the alarm runs, or lets it pick its pace up again. */
    public void brake(long now, boolean on)
    {
        if (braked == on)
            return;
        float bite = brakeBite(now, 0), lost = brakeLost(now, 0);
        brakeFrom = bite;
        brakeLost = lost;
        brakeSince = now;
        braked = on;
        setChanged();
        sync();
    }

    public boolean isBraked()
    {
        return braked;
    }

    /** @return how far the brake bites by a time, from 0 for its own pace to 1 for a stand */
    public float brakeBite(long now, float partialTicks)
    {
        return brakeSince == ASLEEP ? 0 : OrreryBrake.bite(brakeFrom, braked, now - brakeSince + partialTicks);
    }

    /** @return the ticks of turning the brake has cost it by a time */
    public float brakeLost(long now, float partialTicks)
    {
        return brakeSince == ASLEEP ? 0 : brakeLost + OrreryBrake.lost(brakeFrom, braked, now - brakeSince + partialTicks);
    }

    public boolean isStopped()
    {
        return stoppedAt != ASLEEP;
    }

    /** Slows to a stop from now and stays still, as the Mess falls. */
    public void stop(long now)
    {
        if (isStopped())
            return;
        stoppedAt = now;
        setChanged();
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        hastenedAt = tag.getLongOr("hastened_at", ASLEEP);
        stoppedAt = tag.getLongOr("stopped_at", ASLEEP);
        brakeSince = tag.getLongOr("brake_since", ASLEEP);
        braked = tag.getBooleanOr("braked", false);
        brakeFrom = tag.getFloatOr("brake_from", 0);
        brakeLost = tag.getFloatOr("brake_lost", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.putLong("hastened_at", hastenedAt);
        tag.putLong("stopped_at", stoppedAt);
        tag.putLong("brake_since", brakeSince);
        tag.putBoolean("braked", braked);
        tag.putFloat("brake_from", brakeFrom);
        tag.putFloat("brake_lost", brakeLost);
        super.saveAdditional(tag);
    }
}
