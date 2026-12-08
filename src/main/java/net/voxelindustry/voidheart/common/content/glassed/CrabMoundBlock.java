package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.mob.CorruptedCrab;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

/**
 * A crab buried in the sand: a low mound with the tips of its claws showing, which twitch now and then. Someone coming near, or digging it up, wakes it:
 * the mound shakes and sprays for half a second, then the crab bursts out and the mound is gone. It drops nothing, as the mound was the crab.
 */
public class CrabMoundBlock extends Block implements EntityBlock
{
    /** Small, medium or large, as the crab under it. */
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 2);
    public static final BooleanProperty WAKING = BooleanProperty.create("waking");

    private static final VoxelShape[] SHAPES = {
            Block.box(3, 0, 3, 13, 2, 13),
            Block.box(2, 0, 2, 14, 3, 14),
            Block.box(0, 0, 0, 16, 4, 16),
    };
    private static final int BURST_PARTICLES = 30;

    public CrabMoundBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(SIZE, 0).setValue(WAKING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SIZE, WAKING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(SIZE)];
    }

    /** A mound is sand to walk over, not a step to climb. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    public static EntityType<CorruptedCrab> crabType(int size)
    {
        return switch (size)
        {
            case 0 -> VoidHeartEntities.CORRUPTED_CRAB_SMALL;
            case 1 -> VoidHeartEntities.CORRUPTED_CRAB_MEDIUM;
            default -> VoidHeartEntities.CORRUPTED_CRAB_LARGE;
        };
    }

    /** Takes the mound away and sends its crab out of the sand. */
    public static @Nullable CorruptedCrab burst(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (!state.is(VoidHeartBlocks.CRAB_MOUND))
            return null;
        level.removeBlock(pos, false);

        var sand = new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.VOID_SAND.defaultBlockState());
        level.sendParticles(sand, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, BURST_PARTICLES, 0.4, 0.2, 0.4, 0.25);
        level.playSound(null, pos, SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.2F, 0.6F);

        var crab = crabType(state.getValue(SIZE)).create(level, EntitySpawnReason.TRIGGERED);
        if (crab == null)
            return null;
        float yaw = level.getRandom().nextFloat() * 360;
        crab.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        crab.settleOn(pos, Direction.DOWN);
        crab.setDeltaMovement(0, 0.35, 0);
        crab.setPersistenceRequired();
        crab.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.TRIGGERED, null);
        level.addFreshEntity(crab);
        return crab;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        var destroyed = super.playerWillDestroy(level, pos, state, player);
        if (level instanceof ServerLevel server && !player.isCreative())
            burst(server, pos, state);
        return destroyed;
    }

    /** Blown open, the mound sends out the crab of its own size, as digging it up would. */
    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit)
    {
        if (explosion.getBlockInteraction() == Explosion.BlockInteraction.TRIGGER_BLOCK)
            super.onExplosionHit(state, level, pos, explosion, onHit);
        else
            burst(level, pos, state);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData)
    {
        // Picking it in survival gives nothing away
        return includeData ? super.getCloneItemStack(level, pos, state, true) : new ItemStack(VoidHeartBlocks.VOID_SAND);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new CrabMoundTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return createTickerHelper(type, VoidHeartTiles.CRAB_MOUND, CrabMoundTile::tick);
    }
}
