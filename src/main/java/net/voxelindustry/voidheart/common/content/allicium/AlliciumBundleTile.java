package net.voxelindustry.voidheart.common.content.allicium;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.BiConsumer;

/**
 * Holds nothing: it is there so a bundle is filed in its level's {@link AlliciumShade.Sources} on both sides whenever it is loaded, and taken out when
 * it is broken or unloaded, as the chunk brings and drops its block entities. Bundles written by the Daedalus and the Shores' tombs come with theirs.
 */
public class AlliciumBundleTile extends BlockEntity
{
    /**
     * Redraws the sections of the client's level a bundle's dark reached, installed by the client registrar so the server never loads it.
     */
    public static BiConsumer<Level, int[]> clientRedraw = (level, sections) ->
    {
    };

    /** What it filed, taken out by identity so a tile replacing it at the same block keeps its own. */
    private AlliciumShade.Source filed;

    public AlliciumBundleTile(BlockPos pos, BlockState state)
    {
        super(AlliciumContent.ALLICIUM_BUNDLE_TILE, pos, state);
    }

    @Override
    public void clearRemoved()
    {
        super.clearRemoved();
        file();
    }

    @Override
    public void setLevel(Level level)
    {
        super.setLevel(level);
        if (!isRemoved())
            file();
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        if (filed == null || !(level instanceof AlliciumShade.Holder holder))
            return;
        var sections = holder.voidheart$alliciumSources().remove(filed);
        filed = null;
        if (sections != null && level.isClientSide())
            clientRedraw.accept(level, sections);
    }

    private void file()
    {
        if (filed != null || !(level instanceof AlliciumShade.Holder holder) || !(getBlockState().getBlock() instanceof AlliciumBundleBlock bundle))
            return;
        filed = new AlliciumShade.Source(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), bundle.size());
        var sections = holder.voidheart$alliciumSources().add(filed);
        if (level.isClientSide())
            clientRedraw.accept(level, sections);
    }
}
