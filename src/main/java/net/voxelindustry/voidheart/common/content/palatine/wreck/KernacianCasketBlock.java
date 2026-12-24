package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPayloads;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

/** The strongbox in the greatest machine's chest: its order, to read, and what its maker sent along with it, once for each who climbs to it. */
public class KernacianCasketBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** The lang key its order is under. */
    public static final String ORDER = "voidheart.kernacian_order";
    static final int SPIKES = 3;

    private static final VoxelShape ALONG_X = Block.box(1, 0, 3, 15, 11, 13);
    private static final VoxelShape ALONG_Z = Block.box(3, 0, 1, 13, 11, 15);

    public KernacianCasketBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer reader)
            open(server, pos, reader);
        return InteractionResult.SUCCESS;
    }

    /** @return whether it still held something for them */
    public static boolean open(ServerLevel level, BlockPos pos, ServerPlayer player)
    {
        boolean first = WreckMending.takes(level, pos, player);
        if (first)
        {
            player.handleExtraItemsCreatedOnUse(new ItemStack(VoidHeartItems.KERNACIAN_CORE));
            player.handleExtraItemsCreatedOnUse(new ItemStack(WreckContent.DISRUPTION_SPIKE, SPIKES));
        }
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, first ? 0.6F : 0.75F);
        if (player.connection != null)
            ServerPlayNetworking.send(player, new AtelierPayloads.Read(ORDER));
        return first;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }
}
