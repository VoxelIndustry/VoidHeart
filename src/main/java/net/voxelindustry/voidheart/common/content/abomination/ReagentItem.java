package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import net.voxelindustry.voidheart.common.content.body.unfinished.Unfinished;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a maker cuts from a body to give a creature one part: laid in the organ beside its frame, it is played into the making. Some, a player of Unfinished Flesh
 * eats to grow the same.
 */
public class ReagentItem extends Item
{
    private final AbominationPart part;

    public ReagentItem(Properties properties, AbominationPart part)
    {
        super(Organ.of(part) == null ? properties : properties.component(DataComponents.CONSUMABLE, Consumable.builder().build()));
        this.part = part;
    }

    public AbominationPart part()
    {
        return part;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var organ = Organ.of(part);
        if (organ == null || !Body.bears(player, BodyExtension.UNFINISHED_FLESH))
            return InteractionResult.PASS;
        var refusal = Unfinished.refusal(player, organ);
        if (refusal == null)
            return super.use(level, player, hand);
        if (player instanceof ServerPlayer server)
            server.sendOverlayMessage(Component.translatable(MODID + ".unfinished_flesh." + refusal));
        return InteractionResult.FAIL;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user)
    {
        var organ = Organ.of(part);
        if (organ == null || !(user instanceof ServerPlayer player) || Unfinished.refusal(player, organ) != null)
            return stack;
        var left = super.finishUsingItem(stack, level, user);
        Unfinished.grow(player, organ);
        return left;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable("voidheart.reagent.lore").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        tooltip.accept(Component.translatable("voidheart.reagent.part", Component.translatable(part.translationKey()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("voidheart.reagent.weight", part.weight()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
