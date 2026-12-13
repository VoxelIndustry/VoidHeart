package net.voxelindustry.voidheart.common.invasion.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Contravoid Cannon's middle, under its yoke and barrel ({@link ContravoidCannonTile}), the eight blocks of its base round it its frame
 * ({@link CannonFrameBlock}). It needs the ground round it clear to be set down. It can't be broken: sneaking with an empty hand on any of it folds it up
 * whole, and an empty hand cycles what it fires on. Redstone on any of it fires it.
 */
public class ContravoidCannonBlock extends Block implements EntityBlock
{
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

    public ContravoidCannonBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (dx != 0 || dz != 0)
                {
                    var ring = pos.offset(dx, 0, dz);
                    // Its frame would close on whatever stands in the ring
                    if (!level.getBlockState(ring).canBeReplaced()
                        || !level.isUnobstructed(CannonContent.CANNON_FRAME.defaultBlockState(), ring, net.minecraft.world.phys.shapes.CollisionContext.empty()))
                        return null;
                }
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide())
            return;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (dx != 0 || dz != 0)
                    level.setBlock(pos.offset(dx, 0, dz), CannonContent.CANNON_FRAME.defaultBlockState(), 3);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof ContravoidCannonTile cannon)
            cannon.setOwner(player.getUUID());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        return use(level, pos, player);
    }

    /**
     * An empty hand on any of it: sneaking folds it up, otherwise it cycles what it fires on.
     */
    static InteractionResult use(Level level, BlockPos master, Player player)
    {
        if (!(level.getBlockEntity(master) instanceof ContravoidCannonTile cannon))
            return InteractionResult.PASS;
        if (level.isClientSide())
            return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown())
        {
            fold((ServerLevel) level, master);
            return InteractionResult.SUCCESS;
        }
        if (!cannon.answersTo((ServerLevel) level, player))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".contravoid_cannon.not_yours"));
            return InteractionResult.SUCCESS;
        }
        var target = cannon.cycleTarget();
        level.playSound(null, master, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.BLOCKS, 1, 0.6F);
        player.sendOverlayMessage(Component.translatable(MODID + ".contravoid_cannon.target." + target.key()));
        return InteractionResult.SUCCESS;
    }

    /**
     * Folds it up whole and gives it back as an item, the Contravoid it held lost.
     */
    static void fold(ServerLevel level, BlockPos master)
    {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
            {
                var pos = master.offset(dx, 0, dz);
                if (level.getBlockState(pos).is(CannonContent.CANNON_FRAME) || pos.equals(master))
                    level.removeBlock(pos, false);
            }
        Block.popResource(level, master, new ItemStack(CannonContent.CONTRAVOID_CANNON));
        level.playSound(null, master, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1, 0.5F);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new ContravoidCannonTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != CannonContent.CONTRAVOID_CANNON_TILE)
            return null;
        return level.isClientSide() ? (l, p, s, tile) -> ((ContravoidCannonTile) tile).tickClient()
                : (l, p, s, tile) -> ((ContravoidCannonTile) tile).tickServer((ServerLevel) l);
    }
}
