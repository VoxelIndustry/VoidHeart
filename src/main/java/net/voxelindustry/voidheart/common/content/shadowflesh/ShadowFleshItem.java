package net.voxelindustry.voidheart.common.content.shadowflesh;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Eaten to have the {@link ShadowFlesh} grafted. It asks no other graft first, and refuses a body that has it already, being kept then.
 */
public class ShadowFleshItem extends Item
{
    private static final int SICKNESS_TICKS = 200;

    public ShadowFleshItem(Properties properties)
    {
        super(properties
                .rarity(Rarity.EPIC)
                .stacksTo(1)
                .food(new FoodProperties.Builder().alwaysEdible().build()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".shadow_flesh.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".shadow_flesh.flaw").withStyle(ChatFormatting.DARK_RED));
        tooltip.accept(Component.translatable(MODID + ".shadow_flesh.gift").withStyle(ChatFormatting.DARK_PURPLE));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user)
    {
        if (!(user instanceof ServerPlayer player))
            return stack;

        if (ShadowFlesh.isGrafted(player))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".shadow_flesh.already"));
            return stack;
        }

        player.setAttached(ShadowFlesh.GRAFTED, true);
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, SICKNESS_TICKS));
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, SICKNESS_TICKS / 2));
        world.playSound(null, player.blockPosition(), VoidHeartSounds.SHADOW_FLESH_GATHER, SoundSource.PLAYERS, 1, 0.6F);
        player.sendSystemMessage(Component.translatable(MODID + ".shadow_flesh.taken"));

        stack.consume(1, player);
        return stack;
    }
}
