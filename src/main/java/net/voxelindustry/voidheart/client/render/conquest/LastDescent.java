package net.voxelindustry.voidheart.client.render.conquest;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.last.HallRender;
import net.voxelindustry.voidheart.client.render.conquest.last.LastStanding;
import net.voxelindustry.voidheart.client.render.conquest.last.LastWay;
import net.voxelindustry.voidheart.client.render.conquest.last.TableSink;
import net.voxelindustry.voidheart.client.screen.LastScreen;
import net.voxelindustry.voidheart.common.content.conquest.last.LastPayloads;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A player leaning over a table gone dark: their view sinks through its top into the last scene, and comes back up from it once that is over. Left early, it
 * is over at once.
 */
public final class LastDescent
{
    private static final double REACH       = 6;
    private static final double HELD_WITHIN = 1;

    private static @Nullable LastDescent now;

    private final BlockPos   anchor;
    private final Vec3       stood;
    private final LastScreen screen;
    private int              rising = -1;

    private LastDescent(BlockPos anchor, Vec3 stood, LastScreen screen)
    {
        this.anchor = anchor;
        this.stood = stood;
        this.screen = screen;
    }

    /** @return whether the player leans over a dark table, so that the use must not reach the world */
    public static boolean open()
    {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || now != null || WarLean.leaning() || player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty())
            return false;
        var eye = player.getEyePosition();
        var hit = client.hitResult;
        double reach = hit == null || hit.getType() == HitResult.Type.MISS ? REACH : hit.getLocation().distanceTo(eye) + 0.01;
        var anchor = WarTables.darkAimed(eye, eye.add(player.getViewVector(1).scale(Math.min(REACH, reach))));
        if (anchor == null)
            return false;
        now = new LastDescent(anchor, player.position(), new LastScreen(LastStanding.hues(LastStanding.get().seat())));
        client.getSoundManager().play(SimpleSoundInstance.forUI(VoidHeartSounds.CONQUEST_LAST_SINKS, 1));
        client.gui.setScreen(now.screen);
        return true;
    }

    public static boolean leaning()
    {
        return now != null;
    }

    public static void clear()
    {
        now = null;
    }

    public static void tick(Minecraft client)
    {
        if (now != null && !now.goesOn(client))
            now = null;
    }

    private boolean goesOn(Minecraft client)
    {
        var player = client.player;
        if (player == null || WarTables.middle(anchor) == null)
        {
            if (client.gui.screen() == screen)
                client.gui.setScreen(null);
            return false;
        }
        if (rising >= 0)
            return ++rising <= LastWay.RISES;
        boolean kept = player.position().distanceTo(stood) < HELD_WITHIN && player.isAlive() && (player.hurtTime == 0 || player.hurtTime < player.hurtDuration - 1);
        if (client.gui.screen() == screen && kept)
            return true;
        if (client.gui.screen() == screen)
            client.gui.setScreen(null);
        if (screen.heard() && ClientPlayNetworking.canSend(LastPayloads.Heard.TYPE))
            ClientPlayNetworking.send(new LastPayloads.Heard(anchor));
        rising = screen.over() ? 0 : -1;
        if (screen.over())
            WarTables.quench(anchor);
        return screen.over();
    }

    /** How much of the way down to the table is gone, or -1 while the view is the player's own. */
    private double share(float partial)
    {
        if (rising >= 0)
            return 1 - Mth.smoothstep(Math.clamp((rising + partial) / LastWay.RISES, 0, 1));
        return Math.clamp((screen.ticks(partial) - LastWay.FROM) / LastWay.SINKS, 0, 1);
    }

    /** Where the view is taken from instead of the player's eye, or null while they don't lean. */
    public static WarLean.@Nullable View from(Vec3 eye, float yaw, float pitch, float partial)
    {
        var top = now == null ? null : WarTables.middle(now.anchor);
        if (top == null)
            return null;
        double share = now.share(partial);
        return new WarLean.View(TableSink.at(eye, top, share), yaw, TableSink.pitch(pitch, share));
    }

    public static float fov(float fov, float partial)
    {
        return now == null ? fov : (float) Mth.lerp(now.share(partial), fov, HallRender.FOV);
    }
}
