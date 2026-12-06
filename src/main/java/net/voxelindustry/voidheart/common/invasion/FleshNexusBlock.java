package net.voxelindustry.voidheart.common.invasion;

import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

/**
 * The knot of flesh a spreader planted, the heart of a secondary infestation. While it stands, its {@link FleshNexusTile} spreads the flesh round it;
 * broken, the infestation stops where it reached.
 */
public class FleshNexusBlock extends Block implements EntityBlock
{
    public FleshNexusBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new FleshNexusTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, InvasionContent.FLESH_NEXUS_TILE, FleshNexusTile::tick);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (!level.getBlockState(pos).is(this))
        {
            Infestations.lost(level, pos);
            Milestone.INFESTATION_CLEARED.reachNear(level, Vec3.atCenterOf(pos), 16);
        }
    }
}
