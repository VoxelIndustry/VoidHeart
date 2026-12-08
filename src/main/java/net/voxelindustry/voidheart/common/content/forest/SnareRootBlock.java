package net.voxelindustry.voidheart.common.content.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A thick root hanging from an inverted tree's crown just over head height. Whatever walks under it makes it twitch, then lash down and tangle round it
 * (see {@link SnareRootTile}); it then hangs drawn up a while before it can catch again. Its stage is a block state, so every client sees it twitch and
 * draw up.
 */
public class SnareRootBlock extends Block implements EntityBlock
{
    public enum Stage implements StringRepresentable
    {
        ARMED, TWITCH, LASHED, DRAWN;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    private static final VoxelShape HANGING = Block.box(5, 2, 5, 11, 16, 11);
    private static final VoxelShape DRAWN = Block.box(5, 9, 5, 11, 16, 11);

    public SnareRootBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.ARMED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(STAGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        var stage = state.getValue(STAGE);
        return stage == Stage.LASHED || stage == Stage.DRAWN ? DRAWN : HANGING;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(STAGE) == Stage.TWITCH)
        {
            for (int i = 0; i < 3; i++)
                level.addParticle(ParticleTypes.FALLING_SPORE_BLOSSOM, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.2, pos.getZ() + 0.3 + random.nextDouble() * 0.4,
                        0, 0, 0);
        }
        else if (state.getValue(STAGE) == Stage.ARMED && random.nextInt(8) == 0)
            level.addParticle(ParticleTypes.FALLING_SPORE_BLOSSOM, pos.getX() + 0.5, pos.getY() + 0.15, pos.getZ() + 0.5, 0, 0, 0);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new SnareRootTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != ForestContent.SNARE_ROOT_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((SnareRootTile) tile).tick(tickLevel, tickState);
    }
}
