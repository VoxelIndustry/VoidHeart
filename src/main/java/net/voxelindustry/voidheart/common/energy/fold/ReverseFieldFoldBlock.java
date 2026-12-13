package net.voxelindustry.voidheart.common.energy.fold;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A glass globe on a voidstone foot, into which a memoriam grown in a cradle is set: the globe then holds the place it grew in, in small, and the
 * pylons and lanterns standing there now draw on the field round the fold. Sneaking with an empty hand takes the memoriam back.
 */
public class ReverseFieldFoldBlock extends Block implements EntityBlock
{
    /** The globe's middle and radius in pixels, shared with its renderer. */
    public static final float GLOBE_CENTER_Y = 9.5F;
    public static final float GLOBE_RADIUS   = 6.5F;

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 3, 14),
            Block.box(3, 3, 3, 13, 16, 13),
            Block.box(1.5, 6, 3, 14.5, 13, 13),
            Block.box(3, 6, 1.5, 13, 13, 14.5));

    public ReverseFieldFoldBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.isEmpty())
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!ReverseFieldFoldTile.remembersAPlace(stack))
        {
            boolean memoriam = CrystalBundles.bundleOf(stack) instanceof Block bundle && CrystalBundles.kindOfBundle(bundle) == CrystalKind.MEMORIAM;
            if (!memoriam)
                return InteractionResult.PASS;
            if (!level.isClientSide())
                player.sendOverlayMessage(Component.translatable(MODID + ".reverse_field_fold.memory.none"));
            return InteractionResult.FAIL;
        }
        if (level.isClientSide())
            return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof ReverseFieldFoldTile fold))
            return InteractionResult.PASS;
        if (!fold.memory().isEmpty())
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".reverse_field_fold.memory.full"));
            return InteractionResult.FAIL;
        }
        fold.setMemory(stack);
        stack.consume(1, player);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1, 0.6F);
        if (fold.target().isEmpty())
            player.sendOverlayMessage(Component.translatable(MODID + ".reverse_field_fold.memory.lost"));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof ReverseFieldFoldTile fold) || fold.memory().isEmpty())
            return InteractionResult.PASS;
        if (level.isClientSide())
            return InteractionResult.SUCCESS;
        var stack = fold.memory().copy();
        fold.setMemory(ItemStack.EMPTY);
        if (!player.addItem(stack))
            player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.8F, 1.1F);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new ReverseFieldFoldTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, FoldContent.REVERSE_FIELD_FOLD_TILE, ReverseFieldFoldTile::tickServer);
    }

    /**
     * The memoriam set in it falls out when it is broken.
     */
    static void dropMemory(ServerLevel level, BlockPos pos, ReverseFieldFoldTile fold)
    {
        if (!fold.memory().isEmpty())
            net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, fold.memory().copy());
    }
}
