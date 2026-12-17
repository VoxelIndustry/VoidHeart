package net.voxelindustry.voidheart.client.render.energy.grid;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Client startup registrar for W1 Void grid, called once by EnergyClientSetup: the grid's arcs, glow and fields, drawn for the whole level at once.
 */
public final class VoidGridClient
{
    private VoidGridClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(VoidGridRender::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(VoidGridRender::collectSubmits);
        // A pylon or lantern broken keeps its superfluid rings on its item
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) ->
        {
            int rings = stack.getOrDefault(VoidGridContent.SUPERFLUID_RINGS, 0);
            if (rings > 0)
                lines.add(1, Component.translatable(MODID + ".azurium_pylon.rings.item", rings).withStyle(ChatFormatting.AQUA));
        });
    }
}
