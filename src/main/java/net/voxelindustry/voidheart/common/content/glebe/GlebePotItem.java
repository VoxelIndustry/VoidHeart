package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A pot for a cutting of an Armed strain. Used on a ripe head it takes it, setting the head back to grown; used on ground it sets the cutting down to root and
 * strike there ({@link GlebePot}), a creeper's on a wall or ceiling too.
 */
public class GlebePotItem extends Item
{
    private static final int BAR_COLOR = 0xC8485A;

    /** Where a pot goes for a click: the block it stands in, and the side of that block it stands against. */
    record Spot(BlockPos foot, Direction against)
    {
    }

    public GlebePotItem(Properties properties)
    {
        super(properties);
    }

    public static @Nullable PottedCutting cutting(ItemStack stack)
    {
        return stack.get(GlebeContent.POTTED);
    }

    /** A pot holding a cutting, or an empty one. */
    public static ItemStack of(@Nullable PottedCutting cutting)
    {
        var stack = new ItemStack(GlebeContent.GLEBE_POT);
        if (cutting != null)
            stack.set(GlebeContent.POTTED, cutting);
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var player = context.getPlayer();
        if (player == null)
            return InteractionResult.PASS;
        var level = context.getLevel();
        var stack = context.getItemInHand();
        if (GlebeContent.isCell(level.getBlockState(context.getClickedPos())))
            return cut(level, context.getClickedPos(), player, stack);
        var cutting = cutting(stack);
        if (cutting == null)
            return InteractionResult.PASS;
        if (cutting.spent())
        {
            if (!level.isClientSide())
                player.sendOverlayMessage(Component.translatable(MODID + ".glebe_pot.refused.spent"));
            return InteractionResult.FAIL;
        }
        var spot = spot(context, cutting);
        if (spot == null)
            return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;

        var foot = server.getBlockState(spot.foot);
        // Grass or a flower gives way, dropping what it would when broken; water stays
        if (!foot.isAir() && foot.getFluidState().isEmpty())
            server.destroyBlock(spot.foot, true);
        if (GlebePot.set(server, spot.foot, spot.against, cutting, player.getUUID()) == null)
            return InteractionResult.FAIL;
        stack.consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Takes a ripe Armed head into the pot. */
    private static InteractionResult cut(Level level, BlockPos pos, Player player, ItemStack stack)
    {
        if (!headAt(level.getBlockState(pos)))
            return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;
        if (!GlebeState.growsIn(server))
            return InteractionResult.FAIL;
        var state = GlebeState.get(server);
        var cell = state.glebe().cell(pos.asLong());
        if (cell == null)
            return InteractionResult.FAIL;
        var genome = state.glebe().planting(cell.planting()).genome();
        boolean great = state.glebe().great(pos.asLong());
        var held = cutting(stack);
        var refusal = PottedCutting.refusal(held, genome, great);
        if (refusal != null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".glebe_pot.refused." + refusal.name().toLowerCase(Locale.ROOT)));
            return InteractionResult.FAIL;
        }
        if (!state.strike(server, pos))
            return InteractionResult.FAIL;
        stack.set(GlebeContent.POTTED, PottedCutting.taking(held, genome, great));
        server.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.7F);
        server.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.8F, 0.9F);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static boolean headAt(BlockState state)
    {
        return state.getValue(GlebeCellBlock.STAGE) == Glebe.Stage.RIPE.ordinal() && GlebeCellBlock.yieldOf(state) == Allele.ARMED;
    }

    /** Where the pot goes for this click, or null where it can't stand: against a sturdy side, only the ground for any but a creeper, with room for it. */
    private static @Nullable Spot spot(UseOnContext context, PottedCutting cutting)
    {
        var level = context.getLevel();
        var clicked = context.getClickedPos();
        var clickedState = level.getBlockState(clicked);
        boolean inPlace = clickedState.canBeReplaced();
        var against = inPlace ? Direction.DOWN : context.getClickedFace().getOpposite();
        var foot = inPlace ? clicked : clicked.relative(context.getClickedFace());
        var there = level.getBlockState(foot);
        if (against != Direction.DOWN && cutting.habit() != Allele.CREEPER || !there.canBeReplaced() || there.getFluidState().is(FluidTags.LAVA)
            || !GlebePot.holds(level, foot, against))
            return null;
        var box = GlebePot.boxAt(foot, against, cutting.habit());
        if (!level.noCollision(box) || !level.getEntitiesOfClass(GlebePot.class, box).isEmpty())
            return null;
        return new Spot(foot, against);
    }

    @Override
    public boolean isBarVisible(ItemStack stack)
    {
        var cutting = cutting(stack);
        return cutting != null && !cutting.full();
    }

    @Override
    public int getBarWidth(ItemStack stack)
    {
        var cutting = cutting(stack);
        return cutting == null ? 0 : Math.round((float) MAX_BAR_WIDTH * cutting.strikes() / GlebeBalance.POT_STRIKES);
    }

    @Override
    public int getBarColor(ItemStack stack)
    {
        return BAR_COLOR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var cutting = cutting(stack);
        if (cutting == null)
        {
            tooltip.accept(Component.translatable(MODID + ".glebe_pot.use").withStyle(ChatFormatting.GRAY));
            return;
        }
        for (var locus : List.of(Locus.HABIT, Locus.TEMPER, Locus.FEED))
            tooltip.accept(Component.translatable(ScionItem.traitKey(cutting.genome().expressed(locus))).withStyle(ChatFormatting.GRAY));
        if (cutting.great())
            tooltip.accept(Component.translatable(MODID + ".glebe_pot.great").withStyle(ChatFormatting.GOLD));
        if (cutting.spent())
            tooltip.accept(Component.translatable(MODID + ".glebe_pot.spent").withStyle(ChatFormatting.DARK_GRAY));
    }
}
