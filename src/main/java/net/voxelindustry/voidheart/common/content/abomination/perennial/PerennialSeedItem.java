package net.voxelindustry.voidheart.common.content.abomination.perennial;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.function.Consumer;

/**
 * A seed cut of a made creature. It lies inert while its creature lives; once the creature lies fallow, planted on ground a glebe may hold, it grows the
 * cabbage that remakes it. It never decays, but a later seed of the same creature withers it.
 */
public class PerennialSeedItem extends Item
{
    public PerennialSeedItem(Properties properties)
    {
        super(properties.stacksTo(1));
    }

    public static PerennialSeed seed(ItemStack stack)
    {
        return stack.get(VoidHeartDataComponents.PERENNIAL_SEED);
    }

    public static ItemStack of(PerennialSeed seed)
    {
        var stack = new ItemStack(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.PERENNIAL_SEED);
        stack.set(VoidHeartDataComponents.PERENNIAL_SEED, seed);
        return stack;
    }

    /**
     * Planted on the top of ground a glebe may hold, where glebes grow, by its creature's maker or a mate, once the creature lies fallow: a cabbage takes
     * root there. While the creature lives, or once a later seed withered it, it is refused.
     */
    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context)
    {
        var seed = seed(context.getItemInHand());
        var player = context.getPlayer();
        if (seed == null || context.getClickedFace() != net.minecraft.core.Direction.UP)
            return net.minecraft.world.InteractionResult.PASS;
        if (!(context.getLevel() instanceof net.minecraft.server.level.ServerLevel level))
            return net.minecraft.world.InteractionResult.SUCCESS;
        if (player != null && !net.voxelindustry.voidheart.common.content.covenant.Allies.allied(player, seed.maker()))
            return net.minecraft.world.InteractionResult.FAIL;
        var roster = net.voxelindustry.voidheart.common.content.abomination.AbominationRoster.get(level.getServer());
        String refused = null;
        var pos = context.getClickedPos().above();
        if (!roster.seedLives(seed.body(), seed.number()))
            refused = "withered";
        else if (!roster.isFallow(seed.body()))
            refused = "still_lives";
        else if (net.voxelindustry.voidheart.common.content.abomination.Watch.barred(level, seed.maker(), seed.body()))
            refused = "watch";
        else if (!net.voxelindustry.voidheart.common.content.glebe.GlebeState.growsIn(level) || !level.getBlockState(pos).canBeReplaced()
                 || !net.voxelindustry.voidheart.common.content.glebe.GlebeState.get(level).holds(level, pos,
                net.voxelindustry.voidheart.common.content.glebe.Allele.CARPET, seed.maker()))
            refused = "ground";
        if (refused != null)
        {
            if (player != null)
                player.sendOverlayMessage(Component.translatable("voidheart.perennial.refused." + refused));
            return net.minecraft.world.InteractionResult.FAIL;
        }
        var cabbage = net.voxelindustry.voidheart.common.content.abomination.AbominationContent.PERENNIAL_CABBAGE.defaultBlockState()
                .setValue(PerennialCabbageBlock.FLESH, PerennialCabbageTile.fleshOf(seed));
        level.setBlock(pos, cabbage, net.minecraft.world.level.block.Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof PerennialCabbageTile tile)
            tile.plant(seed);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CROP_PLANTED, net.minecraft.sounds.SoundSource.BLOCKS, 1, 0.7F);
        context.getItemInHand().shrink(1);
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var seed = seed(stack);
        if (seed == null)
            return;
        var kind = Component.translatable("voidheart.perennial.seed_of", Component.translatable("voidheart.abomination.size." + seed.size().getSerializedName()),
                Component.translatable(seed.form().translationKey()));
        tooltip.accept((seed.name().isPresent() ? Component.literal(seed.name().get()) : kind).withStyle(ChatFormatting.GRAY));
    }
}
