package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An old cargo net slung under a terrace's edge. It catches whoever falls from above, who takes a fifth of the fall's damage, as on hay.
 */
public class NettingBlock extends Block
{
    public static final float FALL_DAMAGE_FACTOR = 0.2F;
    private static final VoxelShape NET = Block.box(0, 4, 0, 16, 6, 16);

    public NettingBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return NET;
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance)
    {
        entity.causeFallDamage(fallDistance, FALL_DAMAGE_FACTOR, level.damageSources().fall());
    }
}
