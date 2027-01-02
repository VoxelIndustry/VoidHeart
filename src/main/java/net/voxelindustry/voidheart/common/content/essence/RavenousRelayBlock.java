package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableTile;
import net.voxelindustry.voidheart.common.invasion.BreachCoreTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

public class RavenousRelayBlock extends Block implements EntityBlock
{
    /**
     * Mounted on the face it was placed against, its core always at the block center where beams meet.
     */
    private static final Map<Direction, VoxelShape> SHAPES = Map.of(
            Direction.UP, Block.box(5, 0, 5, 11, 11, 11),
            Direction.DOWN, Block.box(5, 5, 5, 11, 16, 11),
            Direction.NORTH, Block.box(5, 5, 5, 11, 11, 16),
            Direction.SOUTH, Block.box(5, 5, 0, 11, 11, 11),
            Direction.WEST, Block.box(5, 5, 5, 16, 11, 11),
            Direction.EAST, Block.box(0, 5, 5, 11, 11, 11));

    public RavenousRelayBlock(Properties settings)
    {
        super(settings);

        this.registerDefaultState(getStateDefinition().any()
                .setValue(BlockStateProperties.FACING, Direction.UP)
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(BlockStateProperties.FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(BlockStateProperties.FACING, context.getClickedFace());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context)
    {
        return SHAPES.get(state.getValue(BlockStateProperties.FACING));
    }

    /**
     * Sneaking with an empty hand binds it to the fissures and breaches it sees, so it pours Contravoid into them, and to a Dominion Lens, or lets go
     * of them again.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof RavenousRelayTile relay))
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer)
        {
            boolean wasBound = !relay.bound().isEmpty();
            boolean lens = boundToLens(level, relay);
            int bound = relay.toggleBound();
            lens |= boundToLens(level, relay);
            String key = wasBound ? "released" : bound == 0 ? "none" : bound == 1 ? "bound_one" : "bound";
            // One held open by its sky tear takes the Contravoid but doesn't close, which has to be read
            if (!wasBound && relay.isBoundToBreach(BreachCoreTile::isHeldBySky))
                VoidVoice.sendUrgent(serverPlayer, Component.translatable("voidheart.ravenous_relay.bound_held"));
            else
                serverPlayer.sendOverlayMessage(Component.translatable("voidheart.ravenous_relay." + (lens ? wasBound ? "released_lens" : "bound_lens" : key),
                        bound));
            level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.5F, bound > 0 ? 0.6F : 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean boundToLens(Level level, RavenousRelayTile relay)
    {
        return relay.bound().stream().anyMatch(pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof OculusTableTile);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new RavenousRelayTile(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type)
    {
        return createTickerHelper(type, VoidHeartTiles.RAVENOUS_RELAY, RavenousRelayTile::tick);
    }
}
