package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import org.jspecify.annotations.Nullable;

/**
 * The throat of an Abyss Well, at the middle of its back: what relays bring it goes to the heart, which stands walled in where no relay sees it.
 */
public class WellThroatTile extends TileBase implements IEssenceReceiver
{
    public WellThroatTile(BlockPos pos, BlockState state)
    {
        super(WellContent.WELL_THROAT_TILE, pos, state);
    }

    private @Nullable WellHeartTile heart()
    {
        if (level == null || getBlockState().getValue(WellPartBlock.Throat.SPOT) == 0)
            return null;
        var pos = worldPosition.relative(getBlockState().getValue(WellPartBlock.FACING));
        return level.getBlockEntity(pos) instanceof WellHeartTile heart && heart.isFormed() ? heart : null;
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        var heart = heart();
        return heart == null ? 0 : heart.spaceFor(type);
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        var heart = heart();
        return heart == null ? 0 : heart.receive(type, amount);
    }

    @Override
    public int amountOf(EssenceType type)
    {
        var heart = heart();
        return heart == null ? 0 : heart.amountOf(type);
    }

    /** What a well has drunk it keeps. */
    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }
}
