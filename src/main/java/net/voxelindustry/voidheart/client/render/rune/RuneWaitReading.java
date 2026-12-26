package net.voxelindustry.voidheart.client.render.rune;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.RuneKeying;
import net.voxelindustry.voidheart.common.content.rune.face.RuneWaits;
import org.jspecify.annotations.Nullable;

/**
 * Asks the server what a laid rune waits for once the player has looked at it a moment, and again while they keep looking, so the line over the hotbar follows
 * what they mend. Never while they sneak, as they do to key it, whose own line would be written over.
 */
public final class RuneWaitReading
{
    public static final int STARE_TICKS = 15;
    private static final int AGAIN_TICKS = 30;

    private static @Nullable RuneFace face;
    private static int stare;

    private RuneWaitReading()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(RuneWaitReading::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        var looked = looked(minecraft);
        if (looked == null || !looked.equals(face))
        {
            face = looked;
            stare = 0;
            return;
        }
        if (++stare < STARE_TICKS || (stare - STARE_TICKS) % AGAIN_TICKS != 0 || !ClientPlayNetworking.canSend(RuneWaits.Ask.TYPE))
            return;
        ClientPlayNetworking.send(new RuneWaits.Ask(looked.block(), looked.facing()));
    }

    private static @Nullable RuneFace looked(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.gui.screen() != null || player.isSpectator() || player.isSecondaryUseActive()
            || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        var at = new RuneFace(hit.getBlockPos(), hit.getDirection());
        // Looked for on every tick, so only once the face changed
        return at.equals(face) || RuneKeying.gravedOnClient.test(at) ? at : null;
    }
}
