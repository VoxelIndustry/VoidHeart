package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A leaf of writing found in the world, read on one tablet in the research slab's hole: its title, a rule, then its paragraphs, scrolled with the
 * wheel when they run past the tablet. Its text is under a lang key, its title at {@code .title} and its paragraphs at {@code .0}, {@code .1} and on.
 */
public class LeafScreen extends Screen
{
    private static final Identifier SLAB = Identifier.fromNamespaceAndPath(MODID, "dynamic/leaf_slab");
    private static final int DEEP_COLOR = 0xFF07050B;
    private static final int RIM_MIN = 20, RIM_MAX = 40;
    private static final int TABLET_MAX = 300;
    private static final int PAD = 12;
    private static final int PARAGRAPH_GAP = 6;
    private static final int SCROLL_STEP = 12;

    private final String leaf;
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private final List<Integer> gapsBefore = new ArrayList<>();
    private int left, right;
    private Bounds tablet;
    private int textHeight;
    private int scroll;

    public LeafScreen(String leaf)
    {
        super(Component.translatable(leaf + ".title"));
        this.leaf = leaf;
    }

    public static void open(String leaf)
    {
        Minecraft.getInstance().gui.setScreen(new LeafScreen(leaf));
    }

    @Override
    protected void init()
    {
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        left = rim;
        right = width - rim;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, left, right, height, false, leaf.hashCode());

        int tabletWidth = Math.min(TABLET_MAX, right - left - PAD * 2);
        int inner = tabletWidth - PAD * 2;
        lines.clear();
        gapsBefore.clear();
        textHeight = 0;
        for (int paragraph = 0; Language.getInstance().has(leaf + "." + paragraph); paragraph++)
        {
            boolean first = true;
            for (var line : font.split(Component.translatable(leaf + "." + paragraph), inner))
            {
                int gap = first && paragraph > 0 ? PARAGRAPH_GAP : 0;
                lines.add(line);
                gapsBefore.add(gap);
                textHeight += gap + font.lineHeight + 1;
                first = false;
            }
        }
        int head = font.lineHeight + PAD;
        int tabletHeight = Math.min(head + textHeight + PAD * 2, height - PAD * 4);
        tablet = new Bounds((width - tabletWidth) / 2, (height - tabletHeight) / 2, tabletWidth, tabletHeight);
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    private int textTop()
    {
        return tablet.y() + PAD + font.lineHeight + PAD;
    }

    private int maxScroll()
    {
        return Math.max(0, textHeight - (tablet.y() + tablet.height() - PAD - textTop()));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY)
    {
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY) * SCROLL_STEP, 0, maxScroll());
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        graphics.fill(left, 0, right, height, DEEP_COLOR);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);
        ResearchScreen.tablet(graphics, tablet);

        graphics.centeredText(font, title, width / 2, tablet.y() + PAD, ResearchScreen.KNOWN_COLOR);
        int rule = tablet.y() + PAD + font.lineHeight + PAD / 2;
        graphics.fill(tablet.x() + PAD, rule, tablet.x() + tablet.width() - PAD, rule + 1, ResearchScreen.RULE_COLOR);

        int top = textTop(), bottom = tablet.y() + tablet.height() - PAD;
        graphics.enableScissor(tablet.x(), top, tablet.x() + tablet.width(), bottom);
        int y = top - scroll;
        for (int i = 0; i < lines.size(); i++)
        {
            y += gapsBefore.get(i);
            if (y + font.lineHeight > top && y < bottom)
                graphics.text(font, lines.get(i), tablet.x() + PAD, y, ResearchScreen.TEXT_COLOR);
            y += font.lineHeight + 1;
        }
        graphics.disableScissor();
        if (maxScroll() > 0)
            ResearchScreen.whisper(graphics, font, Component.translatable(MODID + ".leaf.scroll"), ResearchScreen.MUTED_COLOR, width / 2, height);
    }

    /** How many lines of text the leaf holds, for game tests. */
    public int lineCount()
    {
        return lines.size();
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    public void removed()
    {
        super.removed();
        minecraft.getTextureManager().release(SLAB);
    }
}
