package net.voxelindustry.voidheart.client.abomination;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.wraith.WraithBody;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a player sees from the back of a creature carrying them through a wall, or out of its eyes: ink closing over the view in pixel blocks as it goes in,
 * drifting slowly in a few near black steps while the stone goes by, and tearing open as it comes out.
 */
public final class WraithVeilClient
{
    /** One block of ink, in GUI pixels. */
    private static final int   CELL       = 10;
    private static final float CLOSE_STEP = 0.25F;
    private static final float OPEN_STEP  = 0.15F;
    private static final float ALPHA      = 0.94F;
    private static final float FOG_END    = 1.5F;
    private static final int[] INKS       = { 0x07050B, 0x0E0917, 0x170E26 };
    /** How many cells across a drift of ink is, and how many it climbs a tick. */
    private static final float DRIFT_SIZE = 7;
    private static final float DRIFT_RATE = 0.12F;

    private static float covered;
    private static float coveredO;
    private static int   ticks;

    private WraithVeilClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            ticks++;
            coveredO = covered;
            boolean inside = client.level != null && behind() != null;
            covered = client.level == null ? 0 : Mth.clamp(covered + (inside ? CLOSE_STEP : -OPEN_STEP), 0, 1);
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath(MODID, "wraith_veil"), WraithVeilClient::extract);
    }

    /** The creature going through a wall that this client's view goes with, or null. */
    public static @Nullable Abomination behind()
    {
        var client = Minecraft.getInstance();
        if (client.player == null)
            return null;
        var under = WraithBody.crossingUnder(client.player);
        var camera = client.getCameraEntity();
        return under != null || camera == null ? under : WraithBody.crossingUnder(camera);
    }

    /** How much of the view the ink covers, from 0 to 1, for tests. */
    public static float covered()
    {
        return covered;
    }

    /** Whether the view needs the ink: out of its rider's eyes, or from behind while the camera, which the stone leaves no room to stand back, is in it. */
    private static boolean closes()
    {
        var client = Minecraft.getInstance();
        return client.options.getCameraType().isFirstPerson()
               || client.level != null && client.level.getBlockState(client.gameRenderer.mainCamera().blockPosition()).isSolidRender();
    }

    /** Closes the fog in to a block and a half of the same ink, seen where the HUD is hidden. */
    public static void fog(FogData fog, float partialTick)
    {
        float shown = Mth.lerp(partialTick, coveredO, covered);
        if (shown <= 0 || !closes())
            return;
        float end = Math.min(fog.environmentalEnd, fog.renderDistanceEnd);
        fog.environmentalStart = Mth.lerp(shown, Math.min(fog.environmentalStart, end), 0);
        fog.environmentalEnd = Mth.lerp(shown, end, FOG_END);
        fog.skyEnd = Math.min(fog.skyEnd, fog.environmentalEnd);
        fog.cloudEnd = Math.min(fog.cloudEnd, fog.environmentalEnd);
        fog.color.set(Mth.lerp(shown, fog.color.x, ARGB.red(INKS[1]) / 255F), Mth.lerp(shown, fog.color.y, ARGB.green(INKS[1]) / 255F),
                Mth.lerp(shown, fog.color.z, ARGB.blue(INKS[1]) / 255F), fog.color.w);
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        float shown = Mth.lerp(partialTick, coveredO, covered);
        // From behind, the creature is seen going in
        if (shown <= 0 || !closes())
            return;
        int columns = Mth.positiveCeilDiv(graphics.guiWidth(), CELL);
        int rows = Mth.positiveCeilDiv(graphics.guiHeight(), CELL);
        float climbed = (ticks + partialTick) * DRIFT_RATE;
        for (int row = 0; row < rows; row++)
        {
            int from = 0;
            int before = 0;
            for (int column = 0; column <= columns; column++)
            {
                int colour = column == columns ? 0 : ink(column, row, columns, rows, climbed, shown);
                if (colour == before)
                    continue;
                if (before != 0)
                    graphics.fill(from * CELL, row * CELL, column * CELL, (row + 1) * CELL, before);
                from = column;
                before = colour;
            }
        }
    }

    /** The ink over one cell, or 0 where the view still shows: it closes from the edges in, raggedly. */
    private static int ink(int column, int row, int columns, int rows, float climbed, float shown)
    {
        float x = (column + 0.5F) / columns * 2 - 1;
        float y = (row + 0.5F) / rows * 2 - 1;
        float middle = 1 - Math.min(1, Mth.sqrt(x * x + y * y) / 1.42F);
        if (shown < 1 && middle * 0.75F + hash(column, row) * 0.25F > shown)
            return 0;
        float drift = noise(column / DRIFT_SIZE, (row + climbed) / DRIFT_SIZE);
        return ARGB.color(ALPHA, INKS[Math.min(INKS.length - 1, (int) (drift * drift * 1.4F * INKS.length))]);
    }

    private static float noise(float x, float y)
    {
        int x0 = Mth.floor(x);
        int y0 = Mth.floor(y);
        float u = (float) Mth.smoothstep(x - x0);
        float v = (float) Mth.smoothstep(y - y0);
        return Mth.lerp(v, Mth.lerp(u, hash(x0, y0), hash(x0 + 1, y0)), Mth.lerp(u, hash(x0, y0 + 1), hash(x0 + 1, y0 + 1)));
    }

    private static float hash(int x, int y)
    {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535F;
    }
}
