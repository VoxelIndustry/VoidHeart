package net.voxelindustry.voidheart.common.content.shores.flotsam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.natives.Gleaner;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.shores.ShoresFlotsam;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * A bundle the tide of nothing left on the strand: an overworld's crate roped shut, a Daedalus case banded in steel, or a dungeon's bundle netted in its
 * theme's cloth, all soaked dark and crusted with salt, wet and glinting while fresh. Its things are rolled the first time anything reaches in, and it is
 * taken back as the next tide covers it ({@link FlotsamTile}). Broken by hand it spills them, waking the Gleaners near as opening it does.
 */
public class FlotsamBlock extends BaseEntityBlock
{
    public static final EnumProperty<Shape>      SHAPE  = EnumProperty.create("shape", Shape.class);
    public static final EnumProperty<Direction>  FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty          FRESH  = BooleanProperty.create("fresh");
    /** A dungeon bundle's theme, which its cloth is dyed by. */
    public static final IntegerProperty          CLOTH  = IntegerProperty.create("cloth", 0, DungeonTheme.values().length - 1);
    /** How long it stays wet after the tide leaves it. */
    public static final int                      FRESH_TICKS = 60 * 20;

    private static final VoxelShape CRATE_NS  = Block.box(2, 0, 3, 14, 10, 13);
    private static final VoxelShape CRATE_EW  = Block.box(3, 0, 2, 13, 10, 14);
    private static final VoxelShape CASE_NS   = Shapes.or(Block.box(1, 0, 4, 15, 7, 12), Block.box(6, 7, 7, 10, 8.5, 9));
    private static final VoxelShape CASE_EW   = Shapes.or(Block.box(4, 0, 1, 12, 7, 15), Block.box(7, 7, 6, 9, 8.5, 10));
    private static final VoxelShape BUNDLE    = Block.box(3, 0, 3, 13, 12, 13);

    public enum Shape implements StringRepresentable
    {
        CRATE,
        CASE,
        BUNDLE;

        public static Shape of(ShoresFlotsam.Kind kind)
        {
            return values()[kind.ordinal()];
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public FlotsamBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(SHAPE, Shape.CRATE).setValue(FACING, Direction.NORTH).setValue(FRESH, false)
                .setValue(CLOTH, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SHAPE, FACING, FRESH, CLOTH);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        boolean across = state.getValue(FACING).getAxis() == Direction.Axis.X;
        return switch (state.getValue(SHAPE))
        {
            case CRATE -> across ? CRATE_EW : CRATE_NS;
            case CASE -> across ? CASE_EW : CASE_NS;
            case BUNDLE -> BUNDLE;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof FlotsamTile tile))
            return InteractionResult.PASS;
        if (!level.isClientSide())
            player.openMenu(tile);
        return InteractionResult.SUCCESS;
    }

    /** Broken open by hand, it wakes the Gleaners near as opening it does. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (level instanceof ServerLevel server)
            Gleaner.alarm(server, player, Vec3.atCenterOf(pos));
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** It dries a while after the tide leaves it. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(FRESH))
            level.setBlockAndUpdate(pos, state.setValue(FRESH, false));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new FlotsamTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide())
            return null;
        return createTickerHelper(type, ShoresContent.FLOTSAM_TILE, (tickLevel, pos, tickState, tile) -> tile.serverTick((ServerLevel) tickLevel));
    }
}
