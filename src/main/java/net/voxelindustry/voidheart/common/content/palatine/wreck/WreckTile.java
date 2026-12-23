package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;

public class WreckTile extends TileBase implements Sinks
{
    private long sinksFrom;

    public WreckTile(BlockPos pos, BlockState state)
    {
        super(WreckContent.WRECK_TILE, pos, state);
    }

    @Override
    public void sinkFrom(long time)
    {
        sinksFrom = time;
        setChanged();
        sync();
    }

    @Override
    public long sinksFrom()
    {
        return sinksFrom;
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        sinksFrom = input.getLongOr("sinks_from", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putLong("sinks_from", sinksFrom);
    }
}
