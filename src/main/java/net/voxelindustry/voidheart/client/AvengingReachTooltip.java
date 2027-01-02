package net.voxelindustry.voidheart.client;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.ReagentItem;
import net.voxelindustry.voidheart.common.content.avengingreach.AvengingReach;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.ExtensionItem;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A graft of the Avenging Reach, or a Shadow Flesh, tells the player looking at it when they bear it already, since eating it again would be refused.
 */
public final class AvengingReachTooltip
{
    private static final int TAKEN_COLOR = 0xEF8A98, FEEDS_COLOR = 0xC98BEB;

    private AvengingReachTooltip()
    {
    }

    public static void register()
    {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> append(stack, lines));
    }

    private static void append(ItemStack stack, List<Component> lines)
    {
        if (AvengingReach.bears(Minecraft.getInstance().player, stack))
            lines.add(taken());
        else if (ShadowFlesh.bears(Minecraft.getInstance().player, stack))
            lines.add(Component.translatable(MODID + ".shadow_flesh.already").withColor(TAKEN_COLOR));
        else if (Body.bears(Minecraft.getInstance().player, stack) && stack.getItem() instanceof ExtensionItem item)
            lines.add(Component.translatable(MODID + "." + item.extension().getSerializedName() + ".already").withColor(TAKEN_COLOR));
        else if (stack.getItem() instanceof ReagentItem reagent)
            feeds(reagent, lines);
    }

    /** A reagent tells whoever has Unfinished Flesh that they could eat it. */
    private static void feeds(ReagentItem reagent, List<Component> lines)
    {
        var player = Minecraft.getInstance().player;
        var organ = Organ.of(reagent.part());
        if (organ == null || player == null || !Body.bears(player, BodyExtension.UNFINISHED_FLESH))
            return;
        boolean borne = Body.of(player).organ().filter(organ::equals).isPresent();
        lines.add(Component.translatable(MODID + ".unfinished_flesh." + (borne ? "borne" : "raw")).withColor(borne ? TAKEN_COLOR : FEEDS_COLOR));
    }

    public static Component taken()
    {
        return Component.translatable(MODID + ".avenging_reach.already").withColor(TAKEN_COLOR);
    }
}
