package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape.Trouble;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchors;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

/** Set in a brick of an upright ring of voidstone, the ring becomes a portal onto other worlds. */
public class ConquestCoreItem extends BlockItem
{
    public ConquestCoreItem(Block block, Properties properties)
    {
        super(block, properties);
    }

    private static boolean isBrick(Level level, BlockPos pos)
    {
        return level.getBlockState(pos).is(VoidHeartBlocks.VOIDSTONE_BRICKS);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var player = context.getPlayer();
        var pos = context.getClickedPos();
        if (player == null || !player.mayBuild())
            return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        var refused = refuses(level, pos);
        if (refused != null)
        {
            player.sendOverlayMessage(Gates.told(refused));
            return InteractionResult.FAIL;
        }
        set(level, pos, player.getUUID());
        level.playSound(null, pos, VoidHeartSounds.GATE_SET, SoundSource.BLOCKS, 1, 1);
        player.sendOverlayMessage(Gates.told("set"));
        context.getItemInHand().consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Sets a core in a brick of a ring that is known to hold a portal. */
    public static void set(ServerLevel level, BlockPos pos, UUID setter)
    {
        var shape = find(level, pos).shape();
        level.setBlock(pos, GateContent.CORE.defaultBlockState().setValue(ConquestFrameBlock.INWARD, shape.inward(pos)), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof ConquestCoreTile core)
            core.set(shape, setter);
    }

    static GateShape.Found find(Level level, BlockPos pos)
    {
        return GateShape.find(pos, brick -> isBrick(level, brick), level::isEmptyBlock);
    }

    private static String refuses(ServerLevel level, BlockPos pos)
    {
        if (!isBrick(level, pos))
            return "no_brick";
        if (TravelAnchors.inDepths(level.dimension()))
            return "too_deep";
        var trouble = find(level, pos).trouble();
        return trouble == Trouble.NONE ? null : "ring." + trouble.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Gates.told("lore").copy().withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        tooltip.accept(Gates.told("use").copy().withStyle(ChatFormatting.GRAY));
    }
}
