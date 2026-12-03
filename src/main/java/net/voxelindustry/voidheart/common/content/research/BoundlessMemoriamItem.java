package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.recollection.BuildProjectorBlock;
import net.voxelindustry.voidheart.common.content.recollection.BuildProjectorTile;
import net.voxelindustry.voidheart.common.content.recollection.BuildRecording;
import net.voxelindustry.voidheart.common.content.recollection.BuildRecordings;
import net.voxelindustry.voidheart.common.content.recollection.RecollectionContent;
import net.voxelindustry.voidheart.common.item.LoreItem;

import java.util.Optional;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Memoriam folded into itself on stored thought, holding more than its size. Set into a Knowledge Column by its owner once they know the Boundless Archive, it
 * makes that column boundless, for good.
 * <p>
 * Once its owner knows Recollection it also remembers buildings: used sneaking on two blocks it marks the corners of a box of up to
 * {@value BuildRecording#MAX_SIDE} blocks a side, used in the air it records the box as its holder sees it, and used on a block it is set down there as a
 * projector of what it remembers. Recording again forgets what it held.
 */
public class BoundlessMemoriamItem extends LoreItem
{
    private static final float SET_PITCH = 0.7F;

    public BoundlessMemoriamItem(Properties properties)
    {
        super(properties, MODID + ".boundless_memoriam.lore");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        super.appendHoverText(stack, context, display, tooltip, flag);
        if (stack.has(RecollectionContent.BUILD_RECORDING))
            tooltip.accept(Component.translatable(MODID + ".boundless_memoriam.remembers").withStyle(ChatFormatting.LIGHT_PURPLE));
        else if (stack.has(RecollectionContent.RECORD_CORNERS))
            tooltip.accept(Component.translatable(MODID + ".boundless_memoriam.corners").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        var player = context.getPlayer();
        if (state.getBlock() instanceof KnowledgeColumnBlock)
            return setIntoColumn(context);
        if (player == null)
            return InteractionResult.PASS;
        if (player.isSecondaryUseActive())
            return markCorner(context);
        if (context.getItemInHand().has(RecollectionContent.BUILD_RECORDING))
            return setDown(context);
        return super.useOn(context);
    }

    private InteractionResult setIntoColumn(UseOnContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        int quarter = KnowledgeColumnBlock.quarterHit(state, pos, context.getClickLocation(), context.getClickedFace());
        if (KnowledgeColumnBlock.isBoundless(state, quarter))
            return InteractionResult.PASS;
        var player = context.getPlayer();
        if (!(level instanceof ServerLevel server) || player == null)
            return InteractionResult.SUCCESS;

        if (!Knowledge.hasCompleted(server.getServer(), player.getUUID(), PlayerKnowledge.BOUNDLESS_ARCHIVE))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".boundless_memoriam.unknown"));
            return InteractionResult.FAIL;
        }
        level.setBlockAndUpdate(pos, KnowledgeColumnBlock.withBoundless(state, quarter, true));
        context.getItemInHand().consume(1, player);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1, SET_PITCH);
        return InteractionResult.SUCCESS;
    }

    /** The first corner, or the second once the first is set in this dimension; a third starts over. */
    private InteractionResult markCorner(UseOnContext context)
    {
        if (!(context.getLevel() instanceof ServerLevel server) || !(context.getPlayer() instanceof ServerPlayer player))
            return InteractionResult.SUCCESS;
        if (!knowsRecollection(server, player))
            return InteractionResult.FAIL;
        var stack = context.getItemInHand();
        var pos = context.getClickedPos().immutable();
        var corners = stack.get(RecollectionContent.RECORD_CORNERS);
        if (corners == null || corners.second().isPresent() || !corners.dimension().equals(server.dimension()))
        {
            stack.set(RecollectionContent.RECORD_CORNERS, new RecollectionContent.Corners(server.dimension(), pos, Optional.empty()));
            player.sendOverlayMessage(Component.translatable(MODID + ".boundless_memoriam.first_corner"));
        }
        else
        {
            stack.set(RecollectionContent.RECORD_CORNERS, new RecollectionContent.Corners(server.dimension(), corners.first(), Optional.of(pos)));
            var first = corners.first();
            int x = Math.abs(first.getX() - pos.getX()) + 1, y = Math.abs(first.getY() - pos.getY()) + 1, z = Math.abs(first.getZ() - pos.getZ()) + 1;
            player.sendOverlayMessage(Component.translatable(MODID + (BuildRecording.fits(first, pos) ? ".boundless_memoriam.second_corner"
                    : ".boundless_memoriam.too_big"), x, y, z, BuildRecording.MAX_SIDE));
        }
        server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.4F);
        return InteractionResult.SUCCESS;
    }

    /** Sets the memoriam down as a projector of the building it remembers, facing the way its holder looks. */
    private InteractionResult setDown(UseOnContext context)
    {
        var level = context.getLevel();
        var stack = context.getItemInHand();
        var at = level.getBlockState(context.getClickedPos()).canBeReplaced() ? context.getClickedPos() : context.getClickedPos().relative(context.getClickedFace());
        if (!level.getBlockState(at).canBeReplaced())
            return InteractionResult.FAIL;
        if (!(level instanceof ServerLevel server) || context.getPlayer() == null)
            return InteractionResult.SUCCESS;
        var id = stack.get(RecollectionContent.BUILD_RECORDING);
        var facing = context.getHorizontalDirection();
        if (!level.setBlockAndUpdate(at, RecollectionContent.BUILD_PROJECTOR.defaultBlockState().setValue(BuildProjectorBlock.FACING, facing)))
            return InteractionResult.FAIL;
        if (level.getBlockEntity(at) instanceof BuildProjectorTile projector)
        {
            projector.setRecording(id, BuildRecordings.find(server.getServer(), id));
            projector.setSetBy(context.getPlayer().getUUID());
        }
        stack.consume(1, context.getPlayer());
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 1, 0.8F);
        return InteractionResult.SUCCESS;
    }

    /** In the air: records the box between its corners; sneaking, forgets the corners. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        var corners = stack.get(RecollectionContent.RECORD_CORNERS);
        if (corners == null)
            return super.use(level, player, hand);
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer serverPlayer))
            return InteractionResult.SUCCESS;
        if (player.isSecondaryUseActive())
        {
            stack.remove(RecollectionContent.RECORD_CORNERS);
            serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".boundless_memoriam.corners_forgotten"));
            return InteractionResult.SUCCESS;
        }
        if (corners.second().isEmpty() || !corners.dimension().equals(server.dimension()) || !knowsRecollection(server, serverPlayer))
            return InteractionResult.FAIL;
        var second = corners.second().get();
        if (!BuildRecording.fits(corners.first(), second))
        {
            serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".boundless_memoriam.too_big", Math.abs(corners.first().getX() - second.getX()) + 1,
                    Math.abs(corners.first().getY() - second.getY()) + 1, Math.abs(corners.first().getZ() - second.getZ()) + 1, BuildRecording.MAX_SIDE));
            return InteractionResult.FAIL;
        }

        var recording = BuildRecording.record(server, corners.first(), second, player.getDirection());
        // One memoriam of a stack remembers, the rest stay as they were
        var remembering = stack.getCount() > 1 ? stack.split(1) : stack;
        var old = remembering.get(RecollectionContent.BUILD_RECORDING);
        if (old != null)
            BuildRecordings.forget(server.getServer(), old);
        remembering.set(RecollectionContent.BUILD_RECORDING, BuildRecordings.keep(server.getServer(), recording));
        remembering.remove(RecollectionContent.RECORD_CORNERS);
        if (remembering != stack)
            player.getInventory().placeItemBackInInventory(remembering, Prediction.SERVER_ONLY);
        serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".boundless_memoriam.recorded"));
        server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.2F);
        return InteractionResult.SUCCESS;
    }

    private static boolean knowsRecollection(ServerLevel server, ServerPlayer player)
    {
        if (Knowledge.hasCompleted(server.getServer(), player.getUUID(), RecollectionContent.RESEARCH))
            return true;
        player.sendOverlayMessage(Component.translatable(MODID + ".boundless_memoriam.recollection_unknown"));
        return false;
    }
}
