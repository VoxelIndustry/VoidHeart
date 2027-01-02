package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylight;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A station of a line, one item filling three blocks square and four high or more, set down and broken whole. The middle of its floor keeps its tile. The parts
 * nothing stands in are blocks all the same, so that nobody builds where a body hangs.
 */
public class StationBlock extends Block implements EntityBlock, WorldlyContainerHolder
{
    /** The side it is worked from, its rail running across it. */
    public static final EnumProperty<Direction> FRONT = HorizontalDirectionalBlock.FACING;
    /** Only the kiln has it, and only its foot is ever lit. */
    public static final BooleanProperty         LIT   = BlockStateProperties.LIT;

    private final Station         station;
    private final IntegerProperty part;

    public StationBlock(Station station, Properties properties)
    {
        // Set before the superclass asks for the block's states
        this.station = station;
        this.part = IntegerProperty.create("part", 0, StationGeometry.parts(station) - 1);
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FRONT, Direction.SOUTH).setValue(part, StationGeometry.FOOT).trySetValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FRONT, part);
        if (station == Station.KILN)
            builder.add(LIT);
    }

    public Station station()
    {
        return station;
    }

    public IntegerProperty partProperty()
    {
        return part;
    }

    public int part(BlockState state)
    {
        return state.getValue(part);
    }

    public boolean isFoot(BlockState state)
    {
        return part(state) == StationGeometry.FOOT;
    }

    public BlockPos foot(BlockPos pos, BlockState state)
    {
        return pos.subtract(StationGeometry.offset(part(state), state.getValue(FRONT)));
    }

    // The rail through it ---------------------------------------------------------------------------------------------

    /** Whether an end of its rail lies on that side of this part. The drum's chain comes out at one end alone. */
    public boolean meets(BlockState state, Direction side)
    {
        int part = part(state);
        if (!StationGeometry.onRail(part))
            return false;
        var along = StationGeometry.along(state.getValue(FRONT));
        return StationGeometry.x(part) == StationGeometry.SIDE - 1 && side == along
                || StationGeometry.x(part) == 0 && side == along.getOpposite() && station != Station.DRUM;
    }

    /** The length of rail in this part, or null for none a chain can come in on. */
    public LinePath.@Nullable Length length(BlockState state, BlockPos pos)
    {
        int part = part(state);
        if (station == Station.DRUM || !StationGeometry.onRail(part))
            return null;
        var along = StationGeometry.along(state.getValue(FRONT));
        boolean middle = StationGeometry.x(part) == 1;
        return new LinePath.Length(along, along.getOpposite(), middle ? station : null, middle ? foot(pos, state) : null);
    }

    // Set down and broken whole ---------------------------------------------------------------------------------------

    /** Its front is toward whoever sets it down; a drum's chain goes off the way they look instead. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var looked = context.getHorizontalDirection();
        var front = station == Station.DRUM ? looked.getClockWise() : looked.getOpposite();
        for (int at = 0; at < StationGeometry.parts(station); at++)
            if (!context.getLevel().getBlockState(context.getClickedPos().offset(StationGeometry.offset(at, front))).canBeReplaced(context))
                return null;
        return defaultBlockState().setValue(FRONT, front);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        lay(level, pos, state);
    }

    private void lay(Level level, BlockPos foot, BlockState state)
    {
        for (int at = 0; at < StationGeometry.parts(station); at++)
            if (at != StationGeometry.FOOT)
                level.setBlock(foot.offset(StationGeometry.offset(at, state.getValue(FRONT))), state.setValue(part, at), Block.UPDATE_ALL);
    }

    /** Stands a whole one here, as setting it down does. */
    public void build(Level level, BlockPos foot, Direction front)
    {
        var state = defaultBlockState().setValue(FRONT, front);
        level.setBlockAndUpdate(foot, state);
        lay(level, foot, state);
    }

    /** The rest goes with its foot, however that went. */
    void takeUp(Level level, BlockPos foot, BlockState state)
    {
        for (int at = 0; at < StationGeometry.parts(station); at++)
        {
            var pos = foot.offset(StationGeometry.offset(at, state.getValue(FRONT)));
            var there = level.getBlockState(pos);
            if (at != StationGeometry.FOOT && there.is(this) && foot(pos, there).equals(foot))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide() && !isFoot(state))
        {
            var foot = foot(pos, state);
            var footState = level.getBlockState(foot);
            if (footState.is(this))
                level.destroyBlock(foot, !player.preventsBlockDrops() && player.hasCorrectToolForDrops(footState), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** A part taken by anything but a player takes the station with it too. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        var foot = foot(pos, state);
        if (!isFoot(state) && level.isLoaded(foot) && level.getBlockState(foot).is(this))
            level.destroyBlock(foot, true);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder)
    {
        return isFoot(state) ? super.getDrops(state, builder) : List.of();
    }

    // Shape and tile --------------------------------------------------------------------------------------------------

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return StationGeometry.shape(station, part(state), state.getValue(FRONT));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        var foot = foot(pos, state);
        if (Daylight.is(stack) && level.getBlockEntity(foot) instanceof Daylit lit)
            return Daylight.set(stack, lit, level, foot, player);
        if (level.getBlockEntity(foot) instanceof StationTile tile && tile.takes(stack))
        {
            if (!level.isClientSide())
                tile.give(stack, player);
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        var foot = foot(pos, state);
        if (!(level.getBlockEntity(foot) instanceof StationTile))
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer viewer)
            viewer.openMenu(new ExtendedMenuProvider<BlockPos>()
            {
                @Override
                public BlockPos getScreenOpeningData(ServerPlayer player)
                {
                    return foot;
                }

                @Override
                public Component getDisplayName()
                {
                    return Component.translatable(MODID + ".line");
                }

                @Override
                public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player)
                {
                    return new LineMenu(containerId, inventory, foot);
                }
            });
        return InteractionResult.SUCCESS;
    }

    /** The tile of the station this is part of, whichever part it is. */
    public static @Nullable StationTile tileOf(BlockGetter level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof StationBlock block && level.getBlockEntity(block.foot(pos, state)) instanceof StationTile tile ? tile : null;
    }

    /** Hoppers reach what it holds through any part of it. */
    @Override
    public @Nullable WorldlyContainer getContainer(BlockState state, LevelAccessor level, BlockPos pos)
    {
        return tileOf(level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        if (!isFoot(state))
            return null;
        return switch (station)
        {
            case DRUM -> new ScoreDrumTile(pos, state);
            case PRESS -> new StationTile(FactoryContent.PRESS_TILE, pos, state);
            case VAT -> new StationTile(FactoryContent.VAT_TILE, pos, state);
            case ARMS -> new StationTile(FactoryContent.ARMS_TILE, pos, state);
            case ARMOURY -> new ArmouryTile(pos, state);
            case KILN -> new KilnTile(pos, state);
        };
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return switch (station)
        {
            case DRUM -> createTickerHelper(type, FactoryContent.DRUM_TILE, ScoreDrumTile::tick);
            case KILN -> level.isClientSide() ? null : createTickerHelper(type, FactoryContent.KILN_TILE, KilnTile::tick);
            case PRESS, VAT, ARMS, ARMOURY -> null;
        };
    }
}
