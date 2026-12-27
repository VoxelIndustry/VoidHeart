package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.star.StarBalance;

/**
 * A sluice on a corner of a nursery's rim, where relays pour what a star is bred on. It holds nothing itself: whatever the star takes goes straight
 * through, only so fast, and a redstone signal shuts it.
 */
public class NurserySluiceTile extends TileBase implements IEssenceReceiver
{
    /** How much it may pass at once, saved up while little comes. Not kept over a reload, which costs a few seconds at most. */
    private long passes;
    private long countedAt = Long.MIN_VALUE;

    public NurserySluiceTile(BlockPos pos, BlockState state)
    {
        super(NurseryContent.NURSERY_SLUICE_TILE, pos, state);
    }

    public boolean isShut()
    {
        return level != null && level.hasNeighborSignal(worldPosition);
    }

    private int passes()
    {
        long now = level.getGameTime();
        if (countedAt != now)
        {
            long since = countedAt == Long.MIN_VALUE ? 1 : Math.clamp(now - countedAt, 0, StarBalance.SLUICE_KEEPS);
            passes = Math.min(StarBalance.SLUICE_KEEPS, passes + since * StarBalance.SLUICE_PASSES);
            countedAt = now;
        }
        return (int) passes;
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        var lance = level == null ? null : NurseryPartBlock.lanceOf(level, worldPosition, getBlockState());
        return lance == null || isShut() ? 0 : Math.min(passes(), lance.appetiteFor(type));
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int asked = Math.min(amount, spaceFor(type));
        if (asked <= 0)
            return 0;
        int taken = NurseryPartBlock.lanceOf(level, worldPosition, getBlockState()).feed(type, asked, worldPosition);
        passes -= taken;
        return taken;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    /** What a star is fed changes it for good, so only what a relay brings gets in, not whatever a collector nearby gathers. */
    @Override
    public boolean directlyFed()
    {
        return false;
    }
}
