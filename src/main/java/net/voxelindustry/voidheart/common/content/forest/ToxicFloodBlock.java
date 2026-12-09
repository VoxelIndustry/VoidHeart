package net.voxelindustry.voidheart.common.content.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pool's tide: a block deep of toxic water a spring lays over the ground and takes back up. It isn't water, so it never runs off, never puts out a fire
 * and is never drunk or bottled; it only slows and poisons whatever wades in it, mobs too. One a spring has stopped answering for dries up by itself.
 */
public class ToxicFloodBlock extends Block
{
    public static final int POISON_TICKS = 60;
    /** How much of a step a wader keeps: about a walk through shallow water. */
    private static final Vec3 WADING = new Vec3(0.6, 0.85, 0.6);
    private static final VoxelShape INSIDE = Block.box(0, 0, 0, 16, 13, 16);

    public ToxicFloodBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity)
    {
        return INSIDE;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbour, Direction side)
    {
        return neighbour.is(this) || super.skipRendering(state, neighbour, side);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state)
    {
        return true;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise)
    {
        if (entity.isSpectator())
            return;
        entity.makeStuckInBlock(state, WADING);
        if (!level.isClientSide() && entity instanceof LivingEntity living && level.getGameTime() % 20 == 0 && !living.hasEffect(MobEffects.POISON))
            living.addEffect(new MobEffectInstance((Holder<MobEffect>) MobEffects.POISON, POISON_TICKS));
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!TideSpringTile.wanted(level, pos))
            level.removeBlock(pos, false);
    }
}
