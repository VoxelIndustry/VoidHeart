package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A spar of amethyst steeped in Contravoid on a voidstone foot, carried and set down where the void must be held off. It can't be broken: sneaking with an
 * empty hand folds it back up, which takes as long as deploying it did.
 */
public class ContravoidPylonBlock extends Block implements EntityBlock
{
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 3, 14),
            Block.box(5, 3, 5, 11, 16, 11));

    public ContravoidPylonBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof ContravoidPylonTile pylon))
            return InteractionResult.PASS;
        if (level.isClientSide())
            return InteractionResult.SUCCESS;

        pylon.toggleFold();
        boolean folding = pylon.rise().folding();
        level.playSound(null, pos, folding ? SoundEvents.AMETHYST_BLOCK_STEP : SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.BLOCKS, 1, folding ? 0.6F : 0.9F);
        player.sendOverlayMessage(Component.translatable(MODID + ".contravoid_pylon." + (folding ? "folding" : "deploying")));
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
        return new ContravoidPylonTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return createTickerHelper(type, PylonContent.CONTRAVOID_PYLON_TILE, level.isClientSide() ? ContravoidPylonTile::tickClient : ContravoidPylonTile::tickServer);
    }
}
