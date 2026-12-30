package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.voxelindustry.voidheart.common.content.abomination.AbominationLegacy;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

/**
 * The Amalgamation Organ's console, a dark wooden lectern bound in bronze. It faces whoever placed it: its ranks of pipes rise behind it and its font
 * stands two blocks out from its face. Used, it opens the organ's screen.
 */
public class AmalgamationOrganBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** How much flesh has spilled over it from the ranks behind. */
    public static final IntegerProperty         CREEP  = OrganPipeBlock.CREEP;

    public AmalgamationOrganBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(CREEP, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, CREEP);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param)
    {
        super.triggerEvent(state, level, pos, id, param);
        return level.getBlockEntity(pos) instanceof AmalgamationOrganTile organ && organ.triggerEvent(id, param);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof AmalgamationOrganTile organ))
            return InteractionResult.PASS;
        if (player.isSecondaryUseActive())
        {
            if (!level.isClientSide())
                organ.stepPreview(player);
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer)
        {
            organ.survey();
            serverPlayer.openMenu(new ExtendedMenuProvider<OrganOpening>()
            {
                @Override
                public OrganOpening getScreenOpeningData(ServerPlayer player)
                {
                    var server = player.level().getServer();
                    return new OrganOpening(pos, AbominationRoster.get(server).keptOf(server, player.getUUID()),
                            AbominationRoster.openTo(server, player.getUUID()), AbominationLegacy.get(server).of(player.getUUID()));
                }

                @Override
                public Component getDisplayName()
                {
                    return state.getBlock().getName();
                }

                @Override
                public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player)
                {
                    return new AmalgamationOrganMenu(containerId, inventory, pos);
                }
            });
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new AmalgamationOrganTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, AbominationContent.AMALGAMATION_ORGAN_TILE, AmalgamationOrganTile::tick);
    }
}
