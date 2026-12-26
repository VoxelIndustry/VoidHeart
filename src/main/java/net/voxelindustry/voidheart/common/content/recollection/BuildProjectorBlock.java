package net.voxelindustry.voidheart.common.content.recollection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.block.FittedShape;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

/**
 * A Boundless Memoriam set upright on a voidstone plinth, showing the building it remembers as a ghost in front of it, turned the way it faces. It is set
 * down by using the recorded memoriam on a block and breaks back into the memoriam, its recording kept.
 */
public class BuildProjectorBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    /** The crystal turns over its stand, drawn by its renderer. */
    private static final VoxelShape SHAPE = Shapes.or(FittedShape.ofModel("build_projector"), Block.box(5, 8, 5, 11, 16, 11));

    public BuildProjectorBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new BuildProjectorTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? createTickerHelper(type, RecollectionContent.BUILD_PROJECTOR_TILE, BuildProjectorTile::clientTick) : null;
    }

    /** Picked, it gives its memoriam with the recording. */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData)
    {
        var stack = new ItemStack(BoundlessContent.BOUNDLESS_MEMORIAM);
        if (level.getBlockEntity(pos) instanceof BuildProjectorTile projector && projector.recordingId() != null)
            stack.set(RecollectionContent.BUILD_RECORDING, projector.recordingId());
        return stack;
    }
}
