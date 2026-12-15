package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.InsideBlockEffectType;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.mausoleum.FuneraryFire;
import net.voxelindustry.voidheart.mixin.FireBlockOddsAccessor;

import java.util.Map;
import java.util.function.Function;

/**
 * The green fire a failed Fiery reactor throws out of its wound. It burns what vanilla fire burns, by vanilla's rules, but ticks twice as often, rain
 * never puts it out, and it only catches new blocks while a Fiery scar's aftermath covers them: past its reach, or once it ends, it burns out as
 * vanilla fire does. Whatever stands in it burns with the wisps' green fire ({@link FuneraryFire}).
 */
public class WoundFireBlock extends BaseFireBlock
{
    public static final IntegerProperty AGE = FireBlock.AGE;
    public static final Map<Direction, BooleanProperty> PROPERTY_BY_DIRECTION = FireBlock.PROPERTY_BY_DIRECTION;

    private final Function<BlockState, VoxelShape> shapes;

    public WoundFireBlock(Properties properties)
    {
        super(properties, 1.0F);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(FireBlock.NORTH, false).setValue(FireBlock.EAST, false)
                .setValue(FireBlock.SOUTH, false).setValue(FireBlock.WEST, false).setValue(FireBlock.UP, false));
        var faces = Shapes.rotateAll(Block.boxZ(16.0, 0.0, 1.0));
        shapes = getShapeForEachState(state ->
        {
            var shape = Shapes.empty();
            for (var entry : PROPERTY_BY_DIRECTION.entrySet())
                if (state.getValue(entry.getValue()))
                    shape = Shapes.or(shape, faces.get(entry.getKey()));
            return shape.isEmpty() ? SHAPE : shape;
        }, AGE);
    }

    private static FireBlockOddsAccessor fire()
    {
        return (FireBlockOddsAccessor) Blocks.FIRE;
    }

    private static int igniteOdds(BlockState state)
    {
        return fire().voidheart$igniteOdds(state);
    }

    private static int burnOdds(BlockState state)
    {
        return fire().voidheart$burnOdds(state);
    }

    @Override
    protected boolean canBurn(BlockState state)
    {
        return igniteOdds(state) > 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(AGE, FireBlock.NORTH, FireBlock.EAST, FireBlock.SOUTH, FireBlock.WEST, FireBlock.UP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return shapes.apply(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return stateFor(context.getLevel(), context.getClickedPos(), 0);
    }

    /** The fire's state at pos: lying on the floor, or clinging to the burnable blocks round it when there's no floor to stand on. */
    public BlockState stateFor(BlockGetter level, BlockPos pos, int age)
    {
        var below = pos.below();
        var belowState = level.getBlockState(below);
        var state = defaultBlockState().setValue(AGE, age);
        if (canBurn(belowState) || belowState.isFaceSturdy(level, below, Direction.UP))
            return state;
        for (var entry : PROPERTY_BY_DIRECTION.entrySet())
            state = state.setValue(entry.getValue(), canBurn(level.getBlockState(pos.relative(entry.getKey()))));
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
                                     BlockState neighbourState, RandomSource random)
    {
        return canSurvive(state, level, pos) ? stateFor(level, pos, state.getValue(AGE)) : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        var below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || nextToBurnable(level, pos);
    }

    private boolean nextToBurnable(BlockGetter level, BlockPos pos)
    {
        for (var direction : Direction.values())
            if (canBurn(level.getBlockState(pos.relative(direction))))
                return true;
        return false;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        level.scheduleTick(pos, this, tickDelay(level.getRandom()));
    }

    private static int tickDelay(RandomSource random)
    {
        return ReactorBalance.WOUND_FIRE_TICK_MIN + random.nextInt(ReactorBalance.WOUND_FIRE_TICK_SPREAD);
    }

    /**
     * Vanilla fire's tick, but for rain and for catching new blocks only within a Fiery aftermath.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        level.scheduleTick(pos, this, tickDelay(random));
        if (!level.canSpreadFireAround(pos))
            return;
        if (!state.canSurvive(level, pos))
        {
            level.removeBlock(pos, false);
            return;
        }

        var infiniBurn = level.getBlockState(pos.below()).is(level.dimensionType().infiniburn());
        int age = state.getValue(AGE);
        int newAge = Math.min(15, age + random.nextInt(3) / 2);
        if (age != newAge)
        {
            state = state.setValue(AGE, newAge);
            level.setBlock(pos, state, Block.UPDATE_INVISIBLE | Block.UPDATE_KNOWN_SHAPE);
        }

        var catches = ReactorScars.aftermathAt(level, ReactorEssence.FIERY, pos.getX(), pos.getY(), pos.getZ()) != null;
        if (!infiniBurn)
        {
            if (!nextToBurnable(level, pos))
            {
                var below = pos.below();
                if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || age > 3)
                    level.removeBlock(pos, false);
                return;
            }
            if (age == 15 && random.nextInt(4) == 0 && !canBurn(level.getBlockState(pos.below())))
            {
                level.removeBlock(pos, false);
                return;
            }
        }

        burnOut(level, pos.east(), 300, random, age, catches);
        burnOut(level, pos.west(), 300, random, age, catches);
        burnOut(level, pos.below(), 250, random, age, catches);
        burnOut(level, pos.above(), 250, random, age, catches);
        burnOut(level, pos.north(), 300, random, age, catches);
        burnOut(level, pos.south(), 300, random, age, catches);
        if (!catches)
            return;

        var test = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                for (int dy = -1; dy <= 4; dy++)
                {
                    if (dx == 0 && dy == 0 && dz == 0)
                        continue;
                    int rate = 100 + (dy > 1 ? (dy - 1) * 100 : 0);
                    test.setWithOffset(pos, dx, dy, dz);
                    int odds = igniteOddsAround(level, test);
                    if (odds <= 0)
                        continue;
                    odds = (odds + 40 + level.getDifficulty().getId() * 7) / (age + 30);
                    if (odds > 0 && random.nextInt(rate) <= odds
                        && ReactorScars.aftermathAt(level, ReactorEssence.FIERY, test.getX(), test.getY(), test.getZ()) != null)
                        level.setBlockAndUpdate(test, stateFor(level, test, Math.min(15, age + random.nextInt(5) / 4)));
                }
            }
        }
    }

    private int igniteOddsAround(LevelReader level, BlockPos pos)
    {
        if (!level.isEmptyBlock(pos))
            return 0;
        int odds = 0;
        for (var direction : Direction.values())
            odds = Math.max(odds, igniteOdds(level.getBlockState(pos.relative(direction))));
        return odds;
    }

    /** A neighbour burning away, as vanilla's, taking the fire's place only where it may still catch. */
    private void burnOut(ServerLevel level, BlockPos pos, int chance, RandomSource random, int age, boolean catches)
    {
        var old = level.getBlockState(pos);
        if (random.nextInt(chance) >= burnOdds(old))
            return;
        if (catches && random.nextInt(age + 10) < 5)
            level.setBlockAndUpdate(pos, stateFor(level, pos, Math.min(age + random.nextInt(5) / 4, 15)));
        else
            level.removeBlock(pos, false);
        if (old.getBlock() instanceof TntBlock)
            TntBlock.prime(level, pos);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise)
    {
        super.entityInside(state, level, pos, entity, effectApplier, isPrecise);
        effectApplier.runAfter(InsideBlockEffectType.FIRE_IGNITE, FuneraryFire::mark);
    }
}
