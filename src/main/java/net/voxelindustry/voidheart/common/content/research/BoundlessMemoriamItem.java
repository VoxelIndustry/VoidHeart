package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.voxelindustry.voidheart.common.item.LoreItem;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Memoriam folded into itself on stored thought, holding more than its size. Set into a Knowledge Column by its owner once they know the Boundless Archive, it
 * makes that column boundless, for good.
 */
public class BoundlessMemoriamItem extends LoreItem
{
    private static final float SET_PITCH = 0.7F;

    public BoundlessMemoriamItem(Properties properties)
    {
        super(properties, MODID + ".boundless_memoriam.lore");
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof KnowledgeColumnBlock))
            return super.useOn(context);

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
}
