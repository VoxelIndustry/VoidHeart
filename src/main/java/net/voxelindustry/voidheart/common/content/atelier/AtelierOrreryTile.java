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
        if (!isHastened())
            return;
        hastenedAt = ASLEEP;
        setChanged();
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        hastenedAt = tag.getLongOr("hastened_at", ASLEEP);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.putLong("hastened_at", hastenedAt);
        super.saveAdditional(tag);
    }
}
