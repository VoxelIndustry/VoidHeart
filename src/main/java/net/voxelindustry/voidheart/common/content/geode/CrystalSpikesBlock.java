package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A floor of small crystal points in the geodes and arcades. Walking through cuts the feet, once each half second as hurt allows, and slows the step;
 * sneaking crosses safely and silently. Mobs never sneak, so they can be led across. It never shatters.
 */
public class CrystalSpikesBlock extends Block
{
    public static final EnumProperty<GeodeCrystal> CRYSTAL = GeodeClusterBlock.CRYSTAL;
    public static final float DAMAGE = 1;
    public static final double SLOWDOWN = 0.6;

    private static final VoxelShape SHAPE = Block.column(14, 0, 6);
    private static final double MOVING = 0.003;

    public CrystalSpikesBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRYSTAL, GeodeCrystal.AZURIUM));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CRYSTAL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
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
        if (direction == Direction.DOWN && !state.canSurvive(level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    public static boolean treadsCarefully(Entity entity)
    {
        return entity.isSteppingCarefully();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise)
    {
        if (!(entity instanceof LivingEntity) || treadsCarefully(entity))
            return;
        entity.makeStuckInBlock(state, new Vec3(SLOWDOWN, 1, SLOWDOWN));
        if (!(level instanceof ServerLevel server))
            return;
        var movement = entity.isClientAuthoritative() ? entity.getKnownMovement() : entity.oldPosition().subtract(entity.position());
        if (Math.abs(movement.x) < MOVING && Math.abs(movement.z) < MOVING)
            return;
        var source = new DamageSource(server.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(GeodeContent.SPIKES_DAMAGE));
        entity.hurtServer(server, source, DAMAGE);
    }
}
