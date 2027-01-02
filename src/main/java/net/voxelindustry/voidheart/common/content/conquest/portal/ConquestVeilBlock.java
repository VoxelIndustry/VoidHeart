package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;

/**
 * What stands in an open portal's opening, giving the light of the day beyond it. Its core draws the world seen through it. Nothing but a soldier passes:
 * whoever else walks into it is stopped here and thrown back by the core, as is whatever flies at it.
 */
public class ConquestVeilBlock extends Block
{
    /** The way the opening runs. */
    public static final EnumProperty<Axis> ALONG = BlockStateProperties.HORIZONTAL_AXIS;
    public static final IntegerProperty    LIGHT = BlockStateProperties.LEVEL;

    /** Half as thick as it is to whoever is stopped by it. */
    static final double HALF = 1 / 16D;

    private static final VoxelShape X = Block.box(0, 0, 7, 16, 16, 9), Z = Block.box(7, 0, 0, 9, 16, 16);

    public ConquestVeilBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ALONG, Axis.X).setValue(LIGHT, 15));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(ALONG, LIGHT);
    }

    private static VoxelShape sheet(BlockState state)
    {
        return state.getValue(ALONG) == Axis.X ? X : Z;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return sheet(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return context instanceof EntityCollisionContext of && passes(of.getEntity()) ? Shapes.empty() : sheet(state);
    }

    /** Whether the core rather than this block minds an entity. */
    static boolean passes(Entity entity)
    {
        return entity instanceof Soldier || entity instanceof Projectile;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state)
    {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type)
    {
        return false;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (Gates.around(level, pos) == null)
            level.removeBlock(pos, false);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData)
    {
        return ItemStack.EMPTY;
    }
}
