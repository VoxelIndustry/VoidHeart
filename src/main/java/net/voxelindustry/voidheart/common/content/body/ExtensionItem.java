package net.voxelindustry.voidheart.common.content.body;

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
import net.voxelindustry.voidheart.common.advancement.Milestone;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Eaten to have a {@link BodyExtension} for good. A body that has it already refuses it, and it is kept. */
public class ExtensionItem extends Item
{
    private static final int SICKNESS_TICKS = 200;

    private final BodyExtension extension;

    public ExtensionItem(Properties properties, BodyExtension extension)
    {
        super(properties
                .rarity(Rarity.EPIC)
                .stacksTo(1)
                .food(new FoodProperties.Builder().alwaysEdible().build()));
        this.extension = extension;
    }

    public BodyExtension extension()
    {
        return extension;
    }

    private String key(String line)
    {
        return MODID + "." + extension.getSerializedName() + "." + line;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(key("lore")).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(key("shows")).withStyle(ChatFormatting.DARK_RED));
        tooltip.accept(Component.translatable(key("gift")).withStyle(ChatFormatting.DARK_PURPLE));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user)
    {
        if (!(user instanceof ServerPlayer player))
            return stack;

        if (Body.bears(player, extension))
        {
            player.sendOverlayMessage(Component.translatable(key("already")));
            return stack;
        }

        Body.set(player, Body.of(player).with(extension));
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, SICKNESS_TICKS));
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, SICKNESS_TICKS / 2));
        world.playSound(null, player.blockPosition(), extension.takenSound(), SoundSource.PLAYERS, 1, 1);
        player.sendSystemMessage(Component.translatable(key("taken")));
        Milestone.BODY_EXTENDED.reach(player);
        if (Body.of(player).whole())
            Milestone.BODY_WHOLE.reach(player);
        if (BodyAct.worksAny(extension))
            player.sendSystemMessage(Component.translatable(key("key"), Component.keybind("key." + MODID + ".body")).withStyle(ChatFormatting.GRAY));

        stack.consume(1, player);
        return stack;
    }
}
