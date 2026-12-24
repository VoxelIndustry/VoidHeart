package net.voxelindustry.voidheart.client.render.sin;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.common.content.sin.DiggingProficiency;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import net.voxelindustry.voidheart.common.content.sin.SinBalance;
import net.voxelindustry.voidheart.common.content.sin.SinProficiencies;
import net.voxelindustry.voidheart.common.content.sin.SinProficiency;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.List;

/**
 * A sin weapon names its sin, then speaks one line of lore to the player looking at it, which changes as that player's proficiency passes hidden stages.
 * No number, bar or percentage is ever shown.
 */
public final class SinTooltip
{
    // The research screen's rose, for what a tool asks in return
    private static final int PRICE_COLOR = 0xEF8A98;

    private SinTooltip()
    {
    }

    public static void register()
    {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> append(stack, lines));
    }

    /**
     * A line for each upgrade the tool took and, in rose, for each price it pays, then the Hungry sap on it and the hint while it has an
     * upgrade to take.
     */
    private static void appetite(ItemStack stack, Sin sin, List<Component> lines)
    {
        var appetite = Appetites.of(stack);
        for (var upgrade : appetite.taken())
            lines.add(Component.translatable(upgrade.translationKey() + ".lore").withStyle(Style.EMPTY.withColor(sin.color()).withItalic(true)));
        for (var price : appetite.prices())
            lines.add(Component.translatable(price.translationKey() + ".lore").withStyle(Style.EMPTY.withColor(PRICE_COLOR).withItalic(true)));
        var sap = Appetites.sapOn(stack);
        if (!sap.isGone())
            lines.add(Component.translatable("voidheart.appetite.sap." + (sap.isThin() ? "thin" : "thick")).withStyle(ChatFormatting.GRAY));
        if (appetite.upgradeable(ResearchUnlocks::knows))
            lines.add(Component.translatable("voidheart.appetite.hungry").withStyle(ChatFormatting.GRAY));
    }

    private static void append(ItemStack stack, List<Component> lines)
    {
        var sin = SinProficiencies.sinOf(stack);
        if (sin == null)
            return;

        var player = Minecraft.getInstance().player;
        lines.add(Component.translatable(sin.translationKey()).withStyle(Style.EMPTY.withColor(sin.color())));

        // A tool speaks of its digging, which is its own proficiency, and no other sin resents it
        if (stack.is(VoidHeartTags.SIN_DIGGABLE))
        {
            var stage = player == null ? 1 : DiggingProficiency.stage(player);
            lines.add(Component.translatable(sin.diggingLoreKey(stage)).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            appetite(stack, sin, lines);
            return;
        }

        var proficiency = player == null ? SinProficiency.NONE : SinProficiencies.of(player);
        lines.add(Component.translatable(sin.loreKey(proficiency.stage(sin))).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));

        // A player devoted to another sin feels it resent this weapon
        var strongest = proficiency.strongest();
        if (strongest != null && strongest != sin && proficiency.stage(strongest) >= SinBalance.RESENT_STAGE && proficiency.stage(strongest) > proficiency.stage(sin))
            lines.add(Component.translatable(strongest.resentKey()).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
