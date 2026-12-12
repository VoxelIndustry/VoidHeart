package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimHalls;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeepersVeil;
import org.jspecify.annotations.Nullable;

/**
 * A pool of black blood the Weeping leaves on open ground. It is a film over the block under it, slowing whoever wades through, and joined to the pools
 * beside it so a blob of them reads as one puddle. It keeps checking the sky over it and dries away a while after the rain stops, unless a pilgrim's fight
 * holds it in its throne hall. A glass bottle takes it up as black blood, raising corruption.
 * <p>
 * Blood the Weeper's Veil spills is {@link #SPILLED}: it dries within seconds wherever it lies, withers and weakens the foes standing in it and lets
 * players through unslowed, see {@link WeepersVeil}.
 */
public class BlackBloodPoolBlock extends Block
{
    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST  = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST  = PipeBlock.WEST;
    public static final BooleanProperty SPILLED = BooleanProperty.create("spilled");

    /** How long a pool waits between looks at the sky, give or take {@link #CHECK_SPREAD}. */
    public static final int   CHECK        = 100;
    public static final int   CHECK_SPREAD = 100;
    /** The chance a pool dries at each look once the rain has stopped, so a puddle shrinks over a minute or two rather than all at once. */
    public static final float DRY_CHANCE   = 0.35F;
    /** Spilled blood looks as often and dries more readily, rain or none, so a spill is gone in about ten seconds. */
    public static final int   SPILL_CHECK        = 60;
    public static final int   SPILL_CHECK_SPREAD = 60;
    public static final float SPILL_DRY_CHANCE   = 0.5F;

    public static final int   BOTTLING_TAINT = 3;

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public BlackBloodPoolBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(SPILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(NORTH, EAST, SOUTH, WEST, SPILLED);
    }

    /** The pool as it would lie at a place, joined to the pools beside it, or null where it can't lie. */
    public @Nullable BlockState placed(LevelReader level, BlockPos pos)
    {
        if (!canSurvive(defaultBlockState(), level, pos))
            return null;
        var state = defaultBlockState();
        for (var side : Direction.Plane.HORIZONTAL)
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), level.getBlockState(pos.relative(side)).is(this));
        return state;
    }

    /** {@link #placed}, as blood the Weeper's Veil spilled. */
    public @Nullable BlockState spilled(LevelReader level, BlockPos pos)
    {
        var state = placed(level, pos);
        return state == null ? null : state.setValue(SPILLED, true);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return placed(context.getLevel(), context.getClickedPos());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        var below = pos.below();
        var ground = level.getBlockState(below);
        return !ground.is(this) && !ground.is(BlockTags.LEAVES) && ground.isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
                                     BlockState neighbourState, RandomSource random)
    {
        if (direction == Direction.DOWN && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        if (direction.getAxis().isHorizontal())
            return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), neighbourState.is(this));
        return state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        if (!oldState.is(this))
            level.scheduleTick(pos, this, nextCheck(state, level.getRandom()));
    }

    private static int nextCheck(BlockState state, RandomSource random)
    {
        return state.getValue(SPILLED) ? SPILL_CHECK + random.nextInt(SPILL_CHECK_SPREAD) : CHECK + random.nextInt(CHECK_SPREAD);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        boolean dries = state.getValue(SPILLED) ? random.nextFloat() < SPILL_DRY_CHANCE
                : ShoresWeepingEffects.weepingAt(level, pos.getX()) <= 0 && !PilgrimHalls.holdsBlood(level, pos) && random.nextFloat() < DRY_CHANCE;
        if (dries)
            level.removeBlock(pos, false);
        else
            level.scheduleTick(pos, this, nextCheck(state, random));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit)
    {
        if (!stack.is(Items.GLASS_BOTTLE) || state.getValue(SPILLED))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer server)
        {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(VoidHeartItems.BLACK_BLOOD)));
            level.removeBlock(pos, false);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 0.7F);
            level.gameEvent(null, GameEvent.FLUID_PICKUP, pos);
            Corruption.raise(server, BOTTLING_TAINT);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise)
    {
        if (state.getValue(SPILLED) && !level.isClientSide() && WeepersVeil.foe(entity))
            WeepersVeil.sicken((LivingEntity) entity);
    }
}
