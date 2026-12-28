package net.voxelindustry.voidheart.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassBlock;
import net.voxelindustry.voidheart.mixin.client.BlockItemPlacementInvoker;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * What a click would place, found by the placement code the click itself runs, so a ghost drawn from it agrees with the click.
 */
public final class PlacementPrediction
{
    public record Placed(BlockPos pos, BlockState state)
    {
    }

    private PlacementPrediction()
    {
    }

    /** What a click with the block held in that hand would place, or null when it would place nothing. */
    public static @Nullable Placed of(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        var stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BlockItem item) || takesClick(player, level, hit.getBlockPos()))
            return null;
        if (!player.mayBuild() && !stack.canPlaceOnBlockInAdventureMode(new BlockInWorld(level, hit.getBlockPos(), false)))
            return null;

        var context = item.updatePlacementContext(new BlockPlaceContext(player, hand, stack, hit));
        if (context == null || !context.canPlace())
            return null;
        var invoker = (BlockItemPlacementInvoker) item;
        var state = invoker.voidheart$getPlacementState(context);
        if (state == null || !invoker.voidheart$canPlace(context, state))
            return null;
        return new Placed(context.getClickedPos().immutable(), state);
    }

    /** The hand a click would place such an item from: the main one, or the other while the main one is empty. */
    public static @Nullable InteractionHand hand(Player player, Predicate<ItemStack> item)
    {
        if (item.test(player.getMainHandItem()))
            return InteractionHand.MAIN_HAND;
        if (player.getMainHandItem().isEmpty() && item.test(player.getOffhandItem()))
            return InteractionHand.OFF_HAND;
        return null;
    }

    /**
     * Whether the block aimed at takes the click before anything could be placed, as a repository, a chest or a crafting table do. Unless the player
     * sneaks, the block is asked first, and asking it here could change it, so blocks with an entity or a menu are taken to answer, but for those
     * known not to, and so are the game's that open, press or switch by hand.
     */
    private static boolean takesClick(Player player, Level level, BlockPos pos)
    {
        if (player.isSecondaryUseActive())
            return false;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof KnowledgeColumnBlock || state.getBlock() instanceof StainedGlassBlock)
            return false;
        return state.hasBlockEntity() || state.getMenuProvider(level, pos) != null || switchesByHand(state);
    }

    private static boolean switchesByHand(BlockState state)
    {
        return state.is(BlockTags.MOB_INTERACTABLE_DOORS) || state.is(BlockTags.TRAPDOORS) && !state.is(Blocks.IRON_TRAPDOOR) || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.BUTTONS) || state.is(BlockTags.BEDS) || state.is(Blocks.LEVER);
    }
}
