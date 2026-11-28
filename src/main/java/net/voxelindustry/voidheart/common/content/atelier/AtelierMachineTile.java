package net.voxelindustry.voidheart.common.content.atelier;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;

/** A machine of the atelier that stands still until the Core's power reaches it, then spins up from the moment it woke. */
public class AtelierMachineTile extends TileBase
{
    public static final long ASLEEP = -1;

    @Getter
    private long wokeAt = ASLEEP;

    public AtelierMachineTile(BlockEntityType<?> type, BlockPos pos, BlockState state)
    {
        super(type, pos, state);
    }

    public boolean isAwake()
    {
        return wokeAt != ASLEEP;
    }

    public void wake(long now)
    {
        if (isAwake())
            return;
        wokeAt = now;
        setChanged();
        sync();
    }

    public void sleep()
    {
        if (!isAwake())
            return;
        wokeAt = ASLEEP;
        setChanged();
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        wokeAt = tag.getLongOr("woke_at", ASLEEP);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.putLong("woke_at", wokeAt);
        super.saveAdditional(tag);
    }
}
