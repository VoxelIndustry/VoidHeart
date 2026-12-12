package net.voxelindustry.voidheart.client.shores;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.client.render.shores.TallyMarkRender;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallymanPattern;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.render.shores.TallyMarkRender.BAR_GAP;
import static net.voxelindustry.voidheart.client.render.shores.TallyMarkRender.BAR_H;
import static net.voxelindustry.voidheart.client.render.shores.TallyMarkRender.BAR_W;
import static net.voxelindustry.voidheart.client.render.shores.TallyMarkRender.LINE_H;
import static net.voxelindustry.voidheart.client.render.shores.TallyMarkRender.LINE_U;
import static net.voxelindustry.voidheart.client.render.shores.TallyMarkRender.LINE_W;
import static net.voxelindustry.voidheart.client.render.shores.TallyMarkRender.LOST_TICKS;

/**
 * The count the Tallyman keeps on the player, under the crosshair in first person, where the mark over their head can't be seen: the same strokes from
 * the mark's sheet at twice their pixels, losing one at each count, and the line drawn across them while they strike it off at a stone.
 */
public final class TallyHud
{
    /** GUI pixels to each of the sheet's, and how far under the crosshair the count's top lies. */
    private static final int SCALE = 2;
    private static final int UNDER = 14;
    private static final int ALPHA = 235;
    private static final int SHEET = (int) TallyMarkRender.SHEET;

    private TallyHud()
    {
    }

    public static void register()
    {
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(MODID, "tally"), TallyHud::extract);
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || !minecraft.options.getCameraType().isFirstPerson())
            return;
        var mark = markOnPlayer(minecraft);
        if (mark == null)
            return;
        float partialTicks = delta.getGameTimeDeltaPartialTick(false);
        int width = TallymanPattern.STROKES * (BAR_W + BAR_GAP) - BAR_GAP;
        int left = graphics.guiWidth() / 2 - width * SCALE / 2;
        int top = graphics.guiHeight() / 2 + UNDER;
        int strokes = mark.strokes();
        float lost = mark.lostFade(partialTicks, LOST_TICKS);
        for (int i = 0; i < TallymanPattern.STROKES; i++)
        {
            float alpha = i < strokes ? ALPHA : i == strokes ? ALPHA * lost : 0;
            if (alpha <= 0)
                continue;
            graphics.blit(RenderPipelines.GUI_TEXTURED, TallyMarkRender.TEXTURE, left + i * (BAR_W + BAR_GAP) * SCALE, top, 0, 0, BAR_W * SCALE, BAR_H * SCALE,
                    BAR_W, BAR_H, SHEET, SHEET, ARGB.color((int) alpha, 0xFFFFFF));
        }
        int striking = Math.min(LINE_W, mark.striking() * LINE_W / TallymanPattern.STRIKE_TICKS);
        if (striking > 0)
        {
            int lineLeft = graphics.guiWidth() / 2 - LINE_W * SCALE / 2;
            int lineTop = top + (BAR_H - LINE_H) * SCALE / 2;
            graphics.blit(RenderPipelines.GUI_TEXTURED, TallyMarkRender.TEXTURE, lineLeft, lineTop, LINE_U, 0, striking * SCALE, LINE_H * SCALE, striking,
                    LINE_H, SHEET, SHEET, ARGB.color(ALPHA, 0xFFFFFF));
        }
    }

    private static @Nullable TallyMark markOnPlayer(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof TallyMark mark && mark.marks(minecraft.player))
                return mark;
        return null;
    }
}
