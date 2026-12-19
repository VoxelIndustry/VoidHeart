package net.voxelindustry.voidheart.client.underway;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.underway.UnderwayArrowSignBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Shows where an Underway sign leads over the hotbar once the player has looked at it a moment, as the Shores' friezes do, and again only after they look
 * away. Client only: the line depends on nothing but the block looked at.
 */
public final class UnderwaySignReading
{
    public static final int     STARE_TICKS = 15;
    private static final double REACH       = 16;

    private static String reading;
    private static int    stare;

    private UnderwaySignReading()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(UnderwaySignReading::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        var looked = looked(minecraft);
        if (looked == null ? reading != null : !looked.equals(reading))
        {
            reading = looked;
            stare = 0;
            return;
        }
        if (reading == null || ++stare != STARE_TICKS)
            return;
        minecraft.player.sendOverlayMessage(Component.translatable(reading));
    }

    private static String looked(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.gui.screen() != null)
            return null;
        var hit = player.pick(REACH, 1, false);
        if (hit.getType() != HitResult.Type.BLOCK)
            return null;
        return line(minecraft.level.getBlockState(((BlockHitResult) hit).getBlockPos()));
    }

    /** @return the lang key of what a sign says, or null for any other block and a sign that leads nowhere */
    public static String line(BlockState state)
    {
        if (state.is(VoidHeartBlocks.underwayProp(UnderwayProp.ATELIER_SIGN)))
            return MODID + ".underway.sign.atelier_gallery";
        if (!state.is(VoidHeartBlocks.underwayProp(UnderwayProp.ARROW_SIGN)))
            return null;
        return switch (state.getValue(UnderwayArrowSignBlock.LEADS))
        {
            case NOWHERE -> null;
            case CROSSING -> MODID + ".underway.sign.crossing";
            case SHUT -> MODID + ".underway.sign.shut";
            case ATELIER -> MODID + ".underway.sign.atelier";
        };
    }
}
