package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A flat plate squads march by, its arrow turned to the next one, its glint lit while some perch's road comes by it. */
public class WaymarkBlock extends Block
{
    /** Which way its arrow points, as a yaw in sixteenths of a turn. */
    public static final IntegerProperty POINTS = BlockStateProperties.ROTATION_16;
    public static final BooleanProperty LIT    = BlockStateProperties.LIT;

    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 1, 14);

    public WaymarkBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POINTS, 0).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(POINTS, LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(POINTS, RotationSegment.convertToSegment(context.getRotation()));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
                                     BlockState neighbourState, RandomSource random)
    {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel server) || !(placer instanceof Player player))
            return;
        var sights = MusterState.of(server).sights();
        if (Musters.mark(server, pos, sights.last(player)) == Roads.Laid.ALONE)
            player.sendOverlayMessage(Component.translatable(MODID + ".waymark.alone", Roads.REACH));
        sights.goOn(player, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        Musters.remove(level, pos);
    }

    /** Points it along its road, or on the way the one before it came at its end. */
    static void turn(ServerLevel level, BlockPos mark, Roads roads)
    {
        var state = level.getBlockState(mark);
        var next = roads.next(mark);
        var before = next == null ? roads.before(mark) : null;
        int points = next != null ? toward(mark, next) : before != null ? toward(before, mark) : state.getValue(POINTS);
        var turned = state.setValue(POINTS, points).setValue(LIT, roads.walked(mark));
        if (turned != state)
            level.setBlock(mark, turned, Block.UPDATE_CLIENTS);
    }

    /** Which way one points whose road goes on to another place. */
    public static int toward(BlockPos from, BlockPos to)
    {
        return RotationSegment.convertToSegment((float) Math.toDegrees(Math.atan2(from.getX() - to.getX(), to.getZ() - from.getZ())));
    }
}
