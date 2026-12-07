package net.voxelindustry.voidheart.client.render.altar;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Tells a player staring at an altar whose item could become several rites how to choose among them, once per stare.
 */
public final class AltarChoiceHint
{
    private static final int STARE_TICKS = 20;

    private static BlockPos staredAt;
    private static int      staredFor;

    private AltarChoiceHint()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(AltarChoiceHint::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        if (minecraft.level == null || minecraft.player == null || minecraft.isPaused())
            return;

        var looked = lookedAtChoosableAltar(minecraft);
        if (looked == null || !looked.equals(staredAt))
        {
            staredAt = looked;
            staredFor = 0;
            return;
        }

        staredFor++;
        if (staredFor == STARE_TICKS)
            minecraft.player.sendOverlayMessage(Component.translatable(MODID + ".altar.choose_hint"));
    }

    private static BlockPos lookedAtChoosableAltar(Minecraft minecraft)
    {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        // Only the one who set the item down may choose its rite
        if (minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof VoidAltarTile altar && altar.getClientChoices() > 1
                && minecraft.player.getUUID().equals(altar.getOwner()))
            return hit.getBlockPos();
        return null;
    }
}
