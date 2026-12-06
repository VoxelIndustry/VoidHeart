package net.voxelindustry.voidheart.client.render.portal;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Coming through a portal, the void closes in at the edges of the view and lets go: dark teal, gone in half a second.
 */
public final class PortalCrossingHud
{
    private static final Identifier VIGNETTE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/second_heart_vignette.png");
    private static final int VIGNETTE_SIZE = 128;

    private static final float TICKS    = 10;
    private static final float DARK_MAX = 0.85F;
    private static final int   TEAL     = 0x03100F;

    private static long crossedAt = Long.MIN_VALUE;

    private PortalCrossingHud()
    {
    }

    public static void crossed()
    {
        crossedAt = PortalSurfaces.ticks();
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        if (crossedAt == Long.MIN_VALUE || Minecraft.getInstance().player == null)
            return;
        float since = PortalSurfaces.ticks() - crossedAt + delta.getGameTimeDeltaPartialTick(false);
        if (since < 0 || since >= TICKS)
            return;
        float left = 1 - since / TICKS;
        float alpha = Mth.clamp(left * left, 0, 1) * DARK_MAX;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        graphics.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0, 0, w, h, VIGNETTE_SIZE, VIGNETTE_SIZE, VIGNETTE_SIZE, VIGNETTE_SIZE, ARGB.color(alpha, TEAL));
        graphics.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0, 0, w, h, VIGNETTE_SIZE, VIGNETTE_SIZE, VIGNETTE_SIZE, VIGNETTE_SIZE, ARGB.color(alpha * 0.6F, TEAL));
    }
}
