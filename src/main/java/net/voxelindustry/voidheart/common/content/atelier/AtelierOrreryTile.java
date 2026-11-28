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

    public AtelierOrreryTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.ATELIER_ORRERY_TILE, pos, state);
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
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.putLong("hastened_at", hastenedAt);
        tag.putLong("stopped_at", stoppedAt);
        super.saveAdditional(tag);
    }
}
