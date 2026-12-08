package net.voxelindustry.voidheart.client.render.theatre;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Caught in a limelight, the screen washes warm white, strongest looking straight into the lens and gone a few ticks after leaving the beam: the light
 * the mobs see the player by.
 */
public final class LimelightGlare
{
    private static final int GLARE_RGB = 0xFFF1D6;
    /** How white the screen goes looking into the lens, and looking away from it. */
    private static final float MAX_ALPHA = 0.55F;
    private static final float MIN_ALPHA = 0.12F;
    private static final int LINGER_TICKS = 6;

    private static long caughtAt = Long.MIN_VALUE;
    private static float facing;

    private LimelightGlare()
    {
    }

    /** Called while drawing a limelight whose beam holds the local player's eyes. */
    static void caught(long time, Vec3 lens, Vec3 direction)
    {
        var player = Minecraft.getInstance().player;
        if (player == null)
            return;
        // The beam's direction is from the lens, so looking into it is looking against it
        float into = (float) -player.getLookAngle().dot(direction);
        if (time != caughtAt)
            facing = 0;
        facing = Math.max(facing, Mth.clamp(into, 0, 1));
        caughtAt = time;
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson())
            return;
        float since = minecraft.level.getGameTime() - caughtAt + delta.getGameTimeDeltaPartialTick(false);
        if (since < 0 || since > LINGER_TICKS)
            return;
        float fade = 1 - since / LINGER_TICKS;
        float alpha = Mth.lerp(facing * facing, MIN_ALPHA, MAX_ALPHA) * fade;
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), ARGB.color(alpha, GLARE_RGB));
    }
}
