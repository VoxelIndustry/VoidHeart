package net.voxelindustry.voidheart.common.content.rune.mark;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A rune the altar has made ready for the flesh, from an inscribed Lesser slate. Eaten like a graft, it becomes one of its eater's Graven Marks. A body with
 * no graft left unmarked, or that can't bear its weight, refuses it, and it is kept then.
 */
public class GravenMarkItem extends Item
{
    private static final int SICKNESS_TICKS = 100;

    public GravenMarkItem(Properties properties)
    {
        super(properties
                .rarity(Rarity.RARE)
                .stacksTo(1)
                .food(new FoodProperties.Builder().alwaysEdible().build()));
    }

    public static Rune rune(ItemStack stack)
    {
        var rune = stack.get(VoidHeartDataComponents.RUNE);
        return rune != null ? rune : Rune.blank(SlateSize.LESSER);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        RuneText.tooltip(rune(stack), RuneCarrier.BODY, tooltip);
        var litany = Litanies.shownName(rune(stack), RuneCarrier.BODY);
        if (litany != null)
            tooltip.accept(Component.translatable(MODID + ".rune.litany", litany).withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable(MODID + ".graven_mark.lore").withStyle(ChatFormatting.DARK_PURPLE));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user)
    {
        if (!(user instanceof ServerPlayer player))
            return stack;

        var rune = rune(stack);
        var refusal = GravenMarks.take(player, rune);
        if (refusal != null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".graven_mark.refused." + refusal.key()));
            return stack;
        }

        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, SICKNESS_TICKS));
        player.addEffect(new MobEffectInstance(MobEffects.WITHER, SICKNESS_TICKS / 4));
        world.playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1, 0.8F);
        player.sendSystemMessage(Component.translatable(MODID + ".graven_mark.taken", RuneText.describe(rune)));

        stack.consume(1, player);
        return stack;
    }
}
