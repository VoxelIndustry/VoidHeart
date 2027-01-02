package net.voxelindustry.voidheart.common.content.works;

import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.recollection.RecollectionContent;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Placed under a Void Altar, under the source pillar of a Shatter Forge or under a crafting table, it works that station for its placer. Used, it
 * says what it serves and what it is doing.
 */
public class OfficiantBlock extends Block implements EntityBlock
{
    public OfficiantBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CovenantLook.COVENANT, false).setValue(CovenantLook.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CovenantLook.COVENANT, CovenantLook.LIT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player && level.getBlockEntity(pos) instanceof OfficiantTile officiant)
            officiant.setOwner(player.getUUID());
    }

    /** A memoriam remembering a building is set down on the Officiant as its projector, rather than asking what the Officiant does. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.has(RecollectionContent.BUILD_RECORDING))
            return InteractionResult.PASS;
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof OfficiantTile officiant))
            return InteractionResult.SUCCESS;

        // Sneaking widens it to its placer's covenant, or keeps it for them again
        if (player.isShiftKeyDown())
        {
            officiant.toggleWidening((ServerPlayer) player);
            return InteractionResult.SUCCESS;
        }

        var kind = officiant.stationKind();
        if (officiant.servesLine())
            player.sendOverlayMessage(Component.translatable(MODID + ".officiant.idle.line"));
        else if (kind == null)
            player.sendOverlayMessage(Component.translatable(MODID + ".officiant.no_station"));
        else if (officiant.getClaim() == null)
            player.sendOverlayMessage(Component.translatable(MODID + ".officiant.idle." + kind.name().toLowerCase(Locale.ROOT)));
        else
            player.sendOverlayMessage(Component.translatable(MODID + ".officiant.working", officiant.getClaim().recipe()));
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new OfficiantTile(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, WorksContent.OFFICIANT_TILE, OfficiantTile::tick);
    }
}
