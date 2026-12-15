package net.voxelindustry.voidheart.common.content.shatterforge;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Set on an idle Shatter Forge, it turns it into a Stellar Shatter Forge, whose overclock goes a step further. A crafting grid does the same to the
 * forge as an item.
 */
public class StellarCoronaItem extends Item
{
    public StellarCoronaItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ShatterForgeBlock forge) || !(level.getBlockEntity(pos) instanceof ShatterForgeTile tile))
            return InteractionResult.PASS;

        var player = context.getPlayer();
        if (forge.tier() != ForgeTier.GRAVEN)
        {
            if (player != null && !level.isClientSide())
                player.sendOverlayMessage(Component.translatable(MODID + ".stellar_corona." + (forge.tier() == ForgeTier.OLD ? "old_forge" : "already")));
            return InteractionResult.FAIL;
        }
        // Taken whole into the new block, so nothing it holds or works on may be lost on the way
        if (tile.isCrafting() || !tile.getStack().isEmpty())
        {
            if (player != null && !level.isClientSide())
                player.sendOverlayMessage(Component.translatable(MODID + ".stellar_corona.busy"));
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide())
        {
            var overclock = tile.getOverclock();
            level.setBlockAndUpdate(pos, VoidHeartBlocks.STELLAR_SHATTER_FORGE.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_AXIS, state.getValue(BlockStateProperties.HORIZONTAL_AXIS)));
            if (level.getBlockEntity(pos) instanceof ShatterForgeTile stellar)
                stellar.keepOverclock(overclock);
            level.playSound(null, pos, VoidHeartSounds.FORGE_FORGED_RING, SoundSource.BLOCKS, 1, 0.7F);
            context.getItemInHand().consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }
}
