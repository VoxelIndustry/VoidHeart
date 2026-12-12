package net.voxelindustry.voidheart.client.shores;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.shores.PaleReliefBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresRelief;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

/**
 * Shows a frieze's line over the hotbar once the player has looked at it a moment, and again only after they look away. Friezes stand high over the way,
 * so the look reaches well past the player's own reach. Client only: the line depends on nothing but the block looked at.
 */
public final class ReliefReading
{
    public static final int    STARE_TICKS = 20;
    private static final double REACH      = 32;

    private static int picture = -1;
    private static int stare;

    private ReliefReading()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(ReliefReading::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        int looked = looked(minecraft);
        if (looked != picture)
        {
            picture = looked;
            stare = 0;
            return;
        }
        if (picture < 0 || ++stare != STARE_TICKS)
            return;
        minecraft.player.sendOverlayMessage(Component.translatable(ShoresRelief.line(picture)));
    }

    private static int looked(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.level.dimension() != VoidShores.WORLD_KEY || minecraft.gui.screen() != null)
            return -1;
        var hit = player.pick(REACH, 1, false);
        if (hit.getType() != HitResult.Type.BLOCK)
            return -1;
        var state = minecraft.level.getBlockState(((BlockHitResult) hit).getBlockPos());
        return state.is(ShoresContent.PALE_RELIEF) ? state.getValue(PaleReliefBlock.PICTURE) : -1;
    }
}
