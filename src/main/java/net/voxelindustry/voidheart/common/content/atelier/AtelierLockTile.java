package net.voxelindustry.voidheart.common.content.atelier;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;

/**
 * Whether a Core sits in the lock's socket, and since when, which sets its rings turning into line.
 */
public class AtelierLockTile extends TileBase
{
    /** How far round the lock looks for its door. */
    private static final int DOOR_REACH = 12;
    private static final long EMPTY = -1;

    @Getter
    private long coreSince = EMPTY;

    public AtelierLockTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.ATELIER_LOCK_TILE, pos, state);
    }

    public boolean hasCore()
    {
        return coreSince != EMPTY;
    }

    /** @return whether the Core went in, which it only does while a shut door stands near to open */
    public boolean setCore(long now)
    {
        if (hasCore() || level == null)
            return false;
        var door = AtelierLattices.find(level, worldPosition, DOOR_REACH, (TubeLatticeBlock) AtelierContent.ATELIER_DOOR);
        if (door == null || !(level.getBlockEntity(door) instanceof TubeLatticeTile tile) || !tile.open(now))
            return false;
        coreSince = now;
        level.playSound(null, worldPosition, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.BLOCKS, 1, 0.6F);
        setChanged();
        sync();
        return true;
    }

    /** Takes the Core back out, for review. */
    public void clearCore()
    {
        coreSince = EMPTY;
        setChanged();
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        coreSince = tag.getLongOr("core_since", EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.putLong("core_since", coreSince);
        super.saveAdditional(tag);
    }
}
