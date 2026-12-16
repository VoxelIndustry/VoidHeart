package net.voxelindustry.voidheart.common.content.abomination.perennial;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import org.jspecify.annotations.Nullable;

/**
 * A Perennial Cabbage, grown from a seed of a fallow creature: it swells through its stages while fed by its form's feed and, ripe, opens on the creature
 * remade, or heaves where it lacks room. Only its maker's side can break it, which gives the seed back; a blast or a creeper can't.
 */
public class PerennialCabbageBlock extends Block implements EntityBlock
{
    public static final BooleanProperty  FLESH   = BooleanProperty.create("flesh");
    public static final IntegerProperty  STAGE   = IntegerProperty.create("stage", 0, PerennialCabbageTile.LAST_STAGE);
    public static final BooleanProperty  HEAVING = BooleanProperty.create("heaving");
    /** Opening: its leaves peel back, drawn by its renderer alone, until its creature climbs out. */
    public static final BooleanProperty  PEELING = BooleanProperty.create("peeling");

    private static final VoxelShape[] SHAPES = {
            Block.box(5, 0, 5, 11, 5, 11),
            Block.box(4, 0, 4, 12, 7, 12),
            Block.box(2, 0, 2, 14, 10, 14),
            Block.box(1, 0, 1, 15, 13, 15) };

    public PerennialCabbageBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FLESH, false).setValue(STAGE, 0).setValue(HEAVING, false).setValue(PEELING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FLESH, STAGE, HEAVING, PEELING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(STAGE)];
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new PerennialCabbageTile(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != AbominationContent.PERENNIAL_CABBAGE_TILE)
            return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<PerennialCabbageTile>) (tickLevel, pos, tickState, cabbage) -> cabbage.tick((ServerLevel) tickLevel, tickState);
    }

    /** Only its maker's side breaks it. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos)
    {
        if (!(level.getBlockEntity(pos) instanceof PerennialCabbageTile cabbage) || cabbage.seed() == null || !Allies.allied(player, cabbage.seed().maker()))
            return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    /** Broken before it opened, it gives its seed back. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PerennialCabbageTile cabbage && cabbage.seed() != null)
            Block.popResource(level, pos, PerennialSeedItem.of(cabbage.seed()));
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** A flesh cabbage drinks a bottle of Quickened Blood poured on it as a death near it. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!state.getValue(FLESH) || !stack.is(AbominationContent.QUICKENED_BLOOD))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof PerennialCabbageTile cabbage)
        {
            cabbage.pour(server);
            if (!player.hasInfiniteMaterials())
            {
                stack.shrink(1);
                player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE), net.minecraft.util.Prediction.SERVER_ONLY);
            }
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1, 0.6F);
        }
        return InteractionResult.SUCCESS;
    }

    /** A ripe cabbage heaving for room shudders now and then. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(HEAVING) && random.nextInt(3) == 0)
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR, pos.getX() + random.nextDouble(), pos.getY() + 0.9,
                    pos.getZ() + random.nextDouble(), 0, 0.02, 0);
    }
}
