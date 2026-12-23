package net.voxelindustry.voidheart.client.render.glassed;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.glassed.SandfallSourceTile;

/**
 * Under a sandfall the eyes are in the sand: the sheet's texture runs down the whole screen, near opaque, at its pixel size across the screen's width.
 */
public final class SandfallOverlay
{
    private static final int TEXTURE_WIDTH = 32;
    private static final int TEXTURE_HEIGHT = 64;
    private static final float ALPHA = 0.94F;
    /** Darker than the sheet in daylight, as little light reaches inside it. */
    private static final int SHADE = 0x8A7468;
    /** Ticks the sand stays over the eyes after leaving the sheet. */
    private static final int LINGER_TICKS = 3;

    private SandfallOverlay()
    {
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson())
            return;
        long time = minecraft.level.getGameTime();
        // Negative before the eyes were ever buried, or in a world whose clock is behind the last one's
        long since = time - SandfallSourceTile.eyesBuriedAt;
        if (since < 0 || since > LINGER_TICKS)
            return;

        int width = graphics.guiWidth(), height = graphics.guiHeight();
        float texel = width / (float) TEXTURE_WIDTH;
        int rows = Mth.ceil(height / texel);
        float scroll = GameClock.looping(time, delta.getGameTimeDeltaPartialTick(false)) * SandfallRender.SCROLL_SPEED * TEXTURE_WIDTH;
        int v = Math.floorMod(-(int) scroll, TEXTURE_HEIGHT);
        int color = ARGB.color(ALPHA, SHADE);

        // In whole texel rows, split where the texture wraps
        int drawn = 0;
        while (drawn < rows)
        {
            int run = Math.min(rows - drawn, TEXTURE_HEIGHT - v);
            int y0 = Math.round(drawn * texel), y1 = Math.round((drawn + run) * texel);
            graphics.blit(RenderPipelines.GUI_TEXTURED, SandfallRender.TEXTURE, 0, y0, 0, v, width, y1 - y0, TEXTURE_WIDTH, run, TEXTURE_WIDTH, TEXTURE_HEIGHT, color);
            drawn += run;
            v = 0;
        }
    }
}
