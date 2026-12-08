package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.rune.Glyph;

import org.joml.Vector2f;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A research finished while its player was away from the repository: a tablet like the repository screen's slides in with the research as the map shows
 * it, still running, its fill rising to the top, then turned finished with the map's rings of light leaving it.
 */
public class ResearchToast implements Toast
{
    private static final int  MIN_WIDTH   = 160;
    private static final int  MAX_TEXT    = 190;
    private static final int  PAD         = 4;
    private static final int  TEXT_GAP    = 12;
    private static final int  TEXT_TOP    = 7;
    private static final int  LINE        = 10;
    private static final int  BOTTOM      = 5;

    private static final float FILL_FROM     = 0.55F;
    private static final long  FILL_MILLIS   = 700;
    private static final long  RING_MILLIS   = 1300;
    private static final float RING_REACH    = 12;
    /** Kept clear between the rings and the text, so no light crosses a letter. */
    private static final int   RING_CLEAR    = 3;
    private static final int   RING_DOTS     = 48;
    private static final float RING_LAG      = 0.16F;
    private static final int   RINGS         = 3;
    private static final float RING_SHRINK   = 0.2F;
    private static final int   FILL_ALPHA    = 170;
    private static final long  DISPLAY_MILLIS = 6500;

    private static final float CHIME_VOLUME = 0.7F;
    private static final float CHIME_PITCH  = 1.4F;

    /** The toast showing now, which the read key opens on. */
    private static @org.jspecify.annotations.Nullable ResearchToast showing;
    /** When the toast showing was last updated: one the manager dropped while still up, on leaving a world, is no longer updated. */
    private static long showingSeen;
    private static final long SHOWING_STALE_MILLIS = 500;

    private final Identifier                  id;
    private final Research                    research;
    private final List<Glyph>                 glyphs;
    private final List<FormattedCharSequence> names;
    private final List<FormattedCharSequence> hints;
    private final int                         width;
    private final int                         height;

    private Visibility visibility = Visibility.HIDE;
    private boolean    chimed;
    private boolean    glyphsQueued;
    private final boolean idle;

    public ResearchToast(Font font, Identifier id, Research research, boolean more, List<Glyph> glyphs)
    {
        this.id = id;
        this.research = research;
        this.glyphs = List.copyOf(glyphs);
        names = font.split(Component.translatable(Research.nameKey(id)), MAX_TEXT);
        var hints = new ArrayList<FormattedCharSequence>();
        if (more)
            hints.addAll(font.split(Component.translatable(MODID + ".research.toast.idle"), MAX_TEXT));
        if (!ReadKey.READ.isUnbound())
            hints.addAll(font.split(Component.translatable(MODID + ".research.toast.read", ReadKey.READ.getTranslatedKeyMessage()), MAX_TEXT));
        this.hints = hints;
        idle = more;

        var widths = new ArrayList<Integer>();
        widths.add(font.width(Component.translatable(MODID + ".research.toast.title")));
        names.forEach(line -> widths.add(font.width(line)));
        hints.forEach(line -> widths.add(font.width(line)));
        int text = widths.stream().mapToInt(Integer::intValue).max().orElse(0);
        width = Math.max(MIN_WIDTH, textX() + text + PAD * 2);
        height = Math.max(SLOT_HEIGHT, TEXT_TOP + (1 + names.size() + hints.size()) * LINE + BOTTOM);
    }

    public static void show(KnowledgePayloads.Finished payload)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return;
        var research = Knowledge.tree(minecraft.level.registryAccess()).get(payload.research());
        if (research != null)
            minecraft.gui.toastManager().addToast(new ResearchToast(minecraft.font, payload.research(), research, payload.more(), payload.glyphs()));
        else if (!payload.glyphs().isEmpty())
            minecraft.gui.toastManager().addToast(new GlyphToast(payload.glyphs()));
    }

    /** Whether it tells the repository stands idle, which it does only while something is left to start. */
    public boolean showsIdle()
    {
        return idle;
    }

    /** The research of the toast showing now, which the read key opens on, if any. */
    public static @org.jspecify.annotations.Nullable Identifier showingResearch()
    {
        // With the HUD hidden the toast still runs but is not drawn, so it names nothing to read
        if (showing == null || net.minecraft.client.Minecraft.getInstance().gui.hud.isHidden() || net.minecraft.util.Util.getMillis() - showingSeen > SHOWING_STALE_MILLIS)
            return null;
        return showing.id;
    }

    private static int textX()
    {
        return PAD * 2 + ResearchMapView.NODE_SIZE + TEXT_GAP;
    }

    @Override
    public Visibility getWantedVisibility()
    {
        return visibility;
    }

    @Override
    public void update(ToastManager manager, long fullyVisibleForMs)
    {
        visibility = fullyVisibleForMs >= DISPLAY_MILLIS * manager.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
        if (visibility == Visibility.SHOW)
        {
            showing = this;
            showingSeen = net.minecraft.util.Util.getMillis();
        }
        else if (showing == this)
            showing = null;
        // The toast manager shows queued toasts beside one still up when it has room, so the glyphs wait for this one to leave
        if (visibility == Visibility.HIDE && !glyphsQueued && !glyphs.isEmpty())
        {
            glyphsQueued = true;
            manager.addToast(new GlyphToast(glyphs));
        }
        if (!chimed && fullyVisibleForMs >= FILL_MILLIS)
        {
            chimed = true;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, CHIME_PITCH, CHIME_VOLUME));
        }
    }

    @Override
    public int width()
    {
        return width;
    }

    /** Whether a rectangle in the toast's frame shows on screen, since a scissor wholly off it, as while the toast slides out, fails the frame. */
    private static boolean onScreen(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1)
    {
        var from = graphics.pose().transformPosition(new Vector2f(x0, y0));
        var to = graphics.pose().transformPosition(new Vector2f(x1, y1));
        return Math.min(from.x, to.x) < graphics.guiWidth() && Math.max(from.x, to.x) > 0
                && Math.min(from.y, to.y) < graphics.guiHeight() && Math.max(from.y, to.y) > 0;
    }

    @Override
    public int height()
    {
        return height;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs)
    {
        ResearchScreen.tablet(graphics, new ResearchScreen.Bounds(0, 0, width, height));

        int size = ResearchMapView.NODE_SIZE;
        int nodeX = PAD * 2;
        int nodeY = (height - size) / 2;
        boolean done = fullyVisibleForMs >= FILL_MILLIS;
        if (done)
            ResearchMapView.sprite(graphics, 0, nodeX, nodeY, 0xFFFFFFFF);
        else
        {
            ResearchMapView.sprite(graphics, 2, nodeX, nodeY, 0xFFFFFFFF);
            float rise = Mth.lerp(fullyVisibleForMs / (float) FILL_MILLIS, FILL_FROM, 1);
            int filled = (int) Math.ceil(size * rise);
            if (onScreen(graphics, nodeX, nodeY + size - filled, nodeX + size, nodeY + size))
            {
                graphics.enableScissor(nodeX, nodeY + size - filled, nodeX + size, nodeY + size);
                ResearchMapView.sprite(graphics, 5, nodeX, nodeY, ARGB.color(FILL_ALPHA, ResearchScreen.ACTIVE_RGB));
                graphics.disableScissor();
            }
        }
        graphics.item(ResearchMapView.iconOf(research), nodeX + 4, nodeY + 4);
        ResearchMapView.sigil(graphics, research.constellation(), nodeX + size - ResearchMapView.SIGIL_SIZE + 1, nodeY + size - ResearchMapView.SIGIL_SIZE + 1, 255);

        if (done && onScreen(graphics, 1, 1, textX() - RING_CLEAR, height - 1))
        {
            // Kept inside the tablet and left of the text, so the light never spills over the world or crosses a letter
            float t = (fullyVisibleForMs - FILL_MILLIS) / (float) RING_MILLIS;
            graphics.enableScissor(1, 1, textX() - RING_CLEAR, height - 1);
            for (int ring = 0; ring < RINGS; ring++)
                ring(graphics, nodeX + size / 2F, nodeY + size / 2F, t - ring * RING_LAG, RING_REACH * (1 - ring * RING_SHRINK));
            graphics.disableScissor();
        }

        int x = textX();
        int y = TEXT_TOP;
        graphics.text(font, Component.translatable(MODID + ".research.toast.title"), x, y, ResearchScreen.KNOWN_COLOR, false);
        y += LINE;
        for (var line : names)
        {
            graphics.text(font, line, x, y, ResearchScreen.TEXT_COLOR, false);
            y += LINE;
        }
        for (var line : hints)
        {
            graphics.text(font, line, x, y, ResearchScreen.READOUT_COLOR, false);
            y += LINE;
        }
    }

    /** The map's ring of light leaving a finished research, smaller to suit the tablet. */
    private static void ring(GuiGraphicsExtractor graphics, float centerX, float centerY, float t, float reach)
    {
        if (t <= 0 || t >= 1)
            return;
        float eased = 1 - (1 - t) * (1 - t) * (1 - t);
        float radius = ResearchMapView.NODE_SIZE / 2F + eased * reach;
        ResearchMapView.dotRing(graphics, centerX, centerY, radius, RING_DOTS, eased, ARGB.color((int) (255 * (1 - t)), ResearchScreen.KNOWN_RGB));
    }
}
