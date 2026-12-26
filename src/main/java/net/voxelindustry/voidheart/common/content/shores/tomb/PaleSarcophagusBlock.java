package net.voxelindustry.voidheart.common.content.shores.tomb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/**
 * A sarcophagus of pale stone lying head first in a tomb's niche, two blocks long, an Unraised void-walker in it and their gear about them. The head keeps
 * what it holds and wakes its husk; the foot opens onto the head. Its lid lies shut until its husk rises, then slid half off. Nothing breaks it.
 */
public class PaleSarcophagusBlock extends BaseEntityBlock
{
    public enum Part implements StringRepresentable
    {
        HEAD,
        FOOT;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Which way its head lies from its foot. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part>      PART   = EnumProperty.create("part", Part.class);
    public static final BooleanProperty         OPEN   = BooleanProperty.create("open");

    /** How tall its box stands with the lid on, in sixteenths. */
    public static final int HEIGHT = 12;

    /** The two halves meet with no gap between them. */
    private static final Map<Direction, VoxelShape> HEAD_SHAPES = Shapes.rotateHorizontal(Block.box(1, 0, 1, 15, HEIGHT, 16));
    private static final Map<Direction, VoxelShape> FOOT_SHAPES = Shapes.rotateHorizontal(Block.box(1, 0, 0, 15, HEIGHT, 15));

    public PaleSarcophagusBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(PART, Part.HEAD).setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, PART, OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return (state.getValue(PART) == Part.HEAD ? HEAD_SHAPES : FOOT_SHAPES).get(state.getValue(FACING));
    }

    /** Where the head of a sarcophagus lies, from either half. */
    public static BlockPos head(BlockPos pos, BlockState state)
    {
        return state.getValue(PART) == Part.HEAD ? pos : pos.relative(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(head(pos, state)) instanceof PaleSarcophagusTile tile))
            return InteractionResult.PASS;
        if (!level.isClientSide())
            player.openMenu(tile);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(PART) == Part.HEAD ? new PaleSarcophagusTile(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || state.getValue(PART) != Part.HEAD)
            return null;
        return createTickerHelper(type, ShoresContent.PALE_SARCOPHAGUS_TILE, (tickLevel, pos, tickState, tile) -> tile.serverTick((ServerLevel) tickLevel));
    }
}
