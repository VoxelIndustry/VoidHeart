package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Glyphs a player came to know, from a finished research or a carving read: the research toast's tablet, each glyph written in the script in its own colour
 * with its name beside it, one after another. Queued like any toast, so it waits behind the research that taught them.
 */
public class GlyphToast implements Toast
{
    private static final int WIDTH    = 160;
    private static final int PAD      = 4;
    private static final int ICON     = 24;
    private static final int TEXT_GAP = 8;
    private static final int TEXT_TOP = 7;
    private static final int LINE     = 10;
    /** The largest a character of the script is drawn, twice its size in the atlas, so a lone one still reads. */
    private static final int MAX_CELL = GravingScreen.SCRIPT_CELL * 2;

    private static final long  GLYPH_MILLIS   = 1600;
    private static final long  MIN_MILLIS     = 5000;
    private static final long  TAIL_MILLIS    = 1500;
    private static final long  FADE_IN_MILLIS = 250;
    private static final float CELL_TINT      = 0.18F;
    private static final double MIN_TIME_SCALE = 0.1;

    private final List<Glyph> glyphs;
    private final Component   title;

    private Visibility visibility = Visibility.HIDE;
    /** The player's notification time, which stretches every step of the toast alike, so a shorter one still shows each glyph. */
    private double     timeScale  = 1;
    private int        reached;

    public GlyphToast(List<Glyph> glyphs)
    {
        this.glyphs = List.copyOf(glyphs);
        title = glyphs.size() == 1 ? Component.translatable(MODID + ".glyph.toast.title")
                                   : Component.translatable(MODID + ".glyph.toast.titles", glyphs.size());
    }

    public static void show(KnowledgePayloads.GlyphsGained payload)
    {
        if (!payload.glyphs().isEmpty())
            Minecraft.getInstance().gui.toastManager().addToast(new GlyphToast(payload.glyphs()));
    }

    public List<Glyph> glyphs()
    {
        return glyphs;
    }

    /** The furthest glyph drawn so far, counted from 0. */
    public int reached()
    {
        return reached;
    }

    private long displayMillis()
    {
        return Math.max(MIN_MILLIS, glyphs.size() * GLYPH_MILLIS + TAIL_MILLIS);
    }

    @Override
    public Visibility getWantedVisibility()
    {
        return visibility;
    }

    @Override
    public void update(ToastManager manager, long fullyVisibleForMs)
    {
        timeScale = Math.max(MIN_TIME_SCALE, manager.getNotificationDisplayTimeMultiplier());
        visibility = fullyVisibleForMs >= displayMillis() * timeScale ? Visibility.HIDE : Visibility.SHOW;
    }

    @Override
    public int width()
    {
        return WIDTH;
    }

    @Override
    public int height()
    {
        return SLOT_HEIGHT;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs)
    {
        ResearchScreen.tablet(graphics, new ResearchScreen.Bounds(0, 0, WIDTH, SLOT_HEIGHT));

        double glyphMillis = GLYPH_MILLIS * timeScale;
        int index = (int) Math.min(glyphs.size() - 1, fullyVisibleForMs / glyphMillis);
        var glyph = glyphs.get(index);
        reached = Math.max(reached, index);
        double shown = fullyVisibleForMs - index * glyphMillis;
        int alpha = index == 0 ? 0xFF : (int) (0xFF * Math.min(1, shown / (FADE_IN_MILLIS * timeScale)));
        extractGlyph(graphics, glyph, PAD * 2, (SLOT_HEIGHT - ICON) / 2, alpha);

        int x = PAD * 2 + ICON + TEXT_GAP;
        graphics.text(font, title, x, TEXT_TOP, ResearchScreen.KNOWN_COLOR, false);
        graphics.text(font, Component.translatable(MODID + ".glyph." + glyph.getSerializedName()), x, TEXT_TOP + LINE,
                ARGB.color(alpha, ResearchScreen.TEXT_COLOR), false);
    }

    /** The glyph as the script writes it, a character in each of its cells, centred in the icon box and as large as fits. */
    private static void extractGlyph(GuiGraphicsExtractor graphics, Glyph glyph, int boxX, int boxY, int alpha)
    {
        var marks = RuneScript.marks(glyph, 0);
        int columns = marks.stream().mapToInt(RuneScript.Mark::x).max().orElse(0) + 1;
        int rows = marks.stream().mapToInt(RuneScript.Mark::y).max().orElse(0) + 1;
        int cell = Math.min(MAX_CELL, ICON / Math.max(columns, rows));
        int x0 = boxX + (ICON - columns * cell) / 2;
        int y0 = boxY + (ICON - rows * cell) / 2;
        int rgb = 0xFF000000 | GravingScreen.rgb(glyph);
        int fill = ARGB.color(alpha * 0xE0 / 0xFF, ARGB.srgbLerp(CELL_TINT, GravingScreen.PLATE_COLOR, rgb));
        for (var mark : marks)
        {
            int x = x0 + mark.x() * cell;
            int y = y0 + mark.y() * cell;
            graphics.fill(x, y, x + cell, y + cell, fill);
            graphics.blit(RenderPipelines.GUI_TEXTURED, GravingScreen.SCRIPT, x, y, mark.character() * GravingScreen.SCRIPT_CELL, mark.turn() * GravingScreen.SCRIPT_CELL,
                    cell, cell, GravingScreen.SCRIPT_CELL, GravingScreen.SCRIPT_CELL, GravingScreen.SCRIPT_W, GravingScreen.SCRIPT_H, ARGB.color(alpha, rgb));
        }
    }
}
