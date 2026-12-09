package net.voxelindustry.voidheart.common.content.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Roots a snare has lashed round something: they hold whatever is in them all but still until cut (a sword at once, an axe quickly, a hand slowly) or
 * until they let go by themselves.
 */
public class SnareTangleBlock extends Block
{
    private static final Vec3 HELD = new Vec3(0.02, 0.02, 0.02);

    public SnareTangleBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise)
    {
        if (!entity.isSpectator())
            entity.makeStuckInBlock(state, HELD);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        // A spring lays only into air, so a tangle caught in the tide hands its cell back to the flood while that ring is still wet
        if (TideSpringTile.floods(level, pos))
            level.setBlock(pos, ForestContent.TOXIC_FLOOD.defaultBlockState(), Block.UPDATE_CLIENTS);
        else
            level.removeBlock(pos, false);
    }
}
