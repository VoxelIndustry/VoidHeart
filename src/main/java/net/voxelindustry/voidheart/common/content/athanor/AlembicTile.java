package net.voxelindustry.voidheart.common.content.athanor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * The alembic stands above the core, clear of where players put the intake, so relays may link to it as well. Like the intake, it only ever takes what
 * the brew of the core below still lacks, and gives nothing back.
 */
public class AlembicTile extends TileBase implements IEssenceReceiver
{
    public AlembicTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.ALEMBIC, pos, state);
    }

    private AthanorTile core()
    {
        return level != null && level.getBlockEntity(worldPosition.below()) instanceof AthanorTile athanor ? athanor : null;
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        var core = core();
        return core == null ? 0 : core.missingAspect(type);
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        var core = core();
        return core == null ? 0 : core.receiveAspect(type, amount);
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
}
