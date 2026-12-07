package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.ScenePictureRender;
import net.voxelindustry.voidheart.client.scene.RuneForesight;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.scene.SceneTimeline;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;

/**
 * The Graving Table's Foresight: a short film of the rune on the table at work, beside the table under the hoard, played from the start again whenever the
 * rune, its carrier or the item change, and for a glyph held over the slate, what the rune would do with it. It opens wide over the screen with the
 * foretelling beside it. A bare Lesser slate that could become an armor piece's rune or a Graven Mark is shown as whichever of the two its toggle names.
 */
final class ForesightPane
{
    static final int TITLE_H  = 18;
    static final int INSET    = 7;
    static final int ICON     = 9;
    static final int TOGGLE   = 16;

    private static final int   EXPAND_U        = 30;
    private static final int   SHRINK_U        = 40;
    private static final int   ICON_V          = 141;
    private static final int   ICON_COLOR      = 0xFFA899BC;
    private static final int   ICON_HOVER      = 0xFFEDE6FF;
    private static final int   STAGE_COLOR     = 0xFF3F3A4A;
    private static final int   STAGE_LIGHT     = 0xFF5A4E73;
    private static final int   GLOW_RGB        = 0xB9A6D9;
    private static final int   WHAT_IF_COLOR   = 0xFF7CE8D6;
    private static final int   SHADE           = 0xC8050308;
    private static final int   WIDE_W          = 460;
    private static final int   WIDE_H          = 250;
    private static final int   WIDE_MARGIN     = 16;
    // The card beside the wide film has room for its lines to hold together
    private static final float WIDE_STAGE      = 0.55F;
    private static final float TICKS_PER_MILLI = 20 / 1000F;
    private static final int   PICKED_EDGE     = 0xFF7CE8D6;
    private static final int   TOGGLE_BACK     = 0xF40B0810;
    private static final int   TOGGLE_ON       = 0xFF2A2038;
    /** How far the film has run, a line along the stage's foot. */
    private static final int   PROGRESS_COLOR  = 0xA0B9A6D9;
    private static final int   CARD_GAP        = 4;
    /** Lines of the foretelling the pane must have room for before it fits its stage to the film and writes them under it. */
    private static final int   CARD_LEAST      = 3;

    /** What a film was worked out for, so it is worked out again only when one of them changes. */
    private record Shown(Rune rune, RuneCarrier carrier, ItemStack stack, boolean inVoid, @Nullable Identifier litany)
    {
        boolean same(Rune rune, RuneCarrier carrier, ItemStack stack, boolean inVoid, @Nullable Identifier litany)
        {
            return this.rune.equals(rune) && this.carrier == carrier && this.inVoid == inVoid && ItemStack.isSameItemSameComponents(this.stack, stack)
                   && Objects.equals(this.litany, litany);
        }
    }

    /**
     * One way a bare slate can be read, as a button of the toggle.
     */
    record Choice(RuneCarrier carrier, ItemStack icon, Component name)
    {
    }

    private final Font font;

    private @Nullable Shown         shown;
    private @Nullable Scene         scene;
    private @Nullable SceneTimeline timeline;
    private long                    startedAt;
    private boolean                 wide;
    private @Nullable RuneCarrier   chosen;
    private boolean                 whatIf;
    private @Nullable Component     flaw;

    private Bounds          stage = new Bounds(0, 0, 0, 0);
    private Bounds          icon  = new Bounds(0, 0, 0, 0);
    private Bounds          wideBounds = new Bounds(0, 0, 0, 0);
    private List<Choice>    choices = List.of();
    private List<Bounds>    toggles = List.of();
    private @Nullable Runnable rehearse;
    private Bounds          rehearseBounds = new Bounds(0, 0, 0, 0);

    ForesightPane(Font font)
    {
        this.font = font;
    }

    /**
     * The rune to film this frame.
     *
     * @param whatIf whether it holds a glyph the player only holds over the slate
     * @param flaw   why the rune does nothing yet, when it doesn't
     * @param litany the litany it answers as for the one looking, played in place of its glyphs, or null
     */
    void show(@Nullable Rune rune, RuneCarrier carrier, ItemStack stack, boolean inVoid, boolean whatIf, @Nullable Component flaw, @Nullable Identifier litany)
    {
        this.whatIf = whatIf;
        this.flaw = flaw;
        if (rune == null || rune.isEmpty())
        {
            shown = null;
            scene = null;
            return;
        }
        if (shown != null && shown.same(rune, carrier, stack, inVoid, litany))
            return;
        shown = new Shown(rune, carrier, stack.copy(), inVoid, litany);
        scene = RuneForesight.scene(rune, carrier, stack, inVoid, litany);
        timeline = new SceneTimeline(new int[] { RuneForesight.FILM_TICKS });
        startedAt = Util.getMillis();
    }

    /** The ways a bare slate may be read, or none when the item on the table decides. */
    void choices(List<Choice> choices)
    {
        this.choices = choices;
        if (chosen != null && choices.stream().noneMatch(choice -> choice.carrier() == chosen))
            chosen = null;
    }

    /** The carrier the toggle names, or null to let the slate's own reading stand. */
    @Nullable RuneCarrier chosen()
    {
        return choices.isEmpty() ? null : chosen;
    }

    boolean wide()
    {
        return wide;
    }

    void close()
    {
        wide = false;
    }

    private float ticks()
    {
        return (Util.getMillis() - startedAt) * TICKS_PER_MILLI % RuneForesight.FILM_TICKS;
    }

    /**
     * @param card the foretelling of what the film shows, written under the stage where the pane has room for it
     */
    void extract(GuiGraphicsExtractor graphics, Bounds panel, List<Component> card, int mouseX, int mouseY)
    {
        graphics.text(font, Component.translatable(MODID + ".graving_screen.foresight"), panel.x() + INSET + 1, panel.y() + (TITLE_H - font.lineHeight) / 2 + 1,
                KNOWN_COLOR, false);
        icon = new Bounds(panel.x() + panel.width() - INSET - ICON, panel.y() + (TITLE_H - ICON) / 2, ICON, ICON);
        if (scene != null)
            icon(graphics, icon, wide ? SHRINK_U : EXPAND_U, mouseX, mouseY);

        int togglesH = choices.isEmpty() && rehearse == null ? 0 : TOGGLE + 3;
        int room = panel.height() - TITLE_H - INSET - togglesH;
        // A tall pane fits its stage to the film and writes the foretelling under it; a short one gives the film all it has
        int fitted = RuneForesight.fittingHeight(panel.width() - 2 * INSET - 2) + 2;
        boolean writes = scene != null && !card.isEmpty() && room - fitted >= CARD_GAP + CARD_LEAST * font.lineHeight;
        var tablet = new Bounds(panel.x() + INSET, panel.y() + TITLE_H, panel.width() - 2 * INSET, writes ? fitted : room);
        ResearchScreen.tablet(graphics, tablet);
        stage = new Bounds(tablet.x() + 1, tablet.y() + 1, tablet.width() - 2, tablet.height() - 2);
        extractStage(graphics, stage, true);
        int below = tablet.y() + tablet.height() + 3;
        extractToggles(graphics, panel, below, mouseX, mouseY);
        extractRehearse(graphics, panel, below, mouseX, mouseY);
        if (writes)
        {
            int top = (togglesH > 0 ? below + TOGGLE : tablet.y() + tablet.height()) + CARD_GAP;
            extractCard(graphics, card, new Bounds(panel.x() + INSET, top, panel.width() - 2 * INSET, panel.y() + panel.height() - INSET - top));
        }
    }

    /**
     * The foretelling's lines under the stage, its own title left out since the pane names itself, as many whole lines as fit; the stage's hover gives the
     * whole card.
     */
    private void extractCard(GuiGraphicsExtractor graphics, List<Component> card, Bounds at)
    {
        int y = at.y();
        for (int index = 1; index < card.size(); index++)
        {
            var pieces = font.split(card.get(index), at.width());
            // A line that doesn't fit whole is left to the hover, never cut off mid-sentence
            if (y + pieces.size() * font.lineHeight > at.y() + at.height())
                return;
            for (var piece : pieces)
            {
                graphics.text(font, piece, at.x(), y, MUTED_COLOR, false);
                y += font.lineHeight;
            }
            y += 2;
        }
    }

    private void extractStage(GuiGraphicsExtractor graphics, Bounds at, boolean small)
    {
        graphics.fillGradient(at.x(), at.y(), at.x() + at.width(), at.y() + at.height(), STAGE_COLOR, STAGE_LIGHT);
        if (scene == null || timeline == null)
        {
            // Said in the middle of the stage, in the bright colour, so it reads as what to do rather than a footnote
            var lines = font.split(Component.translatable(MODID + ".graving_screen.foresight.empty"), at.width() - 8);
            int y = at.y() + (at.height() - lines.size() * font.lineHeight) / 2;
            for (FormattedCharSequence line : lines)
            {
                graphics.text(font, line, at.x() + (at.width() - font.width(line)) / 2, y, KNOWN_COLOR, true);
                y += font.lineHeight;
            }
            return;
        }
        float ticks = ticks();
        // The pane beside the table is narrow and tall, and the film is framed to it; opened wide it plays from the film's own side, drawn back to fit
        var view = small ? RuneForesight.framed(at.width(), at.height()) : RuneForesight.framedSide(at.width(), at.height());
        var frame = SceneFrame.of(scene, timeline, ticks);
        graphics.guiRenderState.addPicturesInPictureState(new ScenePictureRender.State(scene, frame, view, view.blockSize(at.width(), at.height()), ticks,
                GLOW_RGB, at.x(), at.y(), at.x() + at.width(), at.y() + at.height(), null));
        // How far the film has run, along the stage's foot
        graphics.fill(at.x(), at.y() + at.height() - 1, at.x() + Math.round(at.width() * ticks / RuneForesight.FILM_TICKS), at.y() + at.height(), PROGRESS_COLOR);
        if (whatIf)
            graphics.text(font, Component.translatable(MODID + ".graving_screen.foresight.what_if"), at.x() + 3, at.y() + 3, WHAT_IF_COLOR, true);
        if (flaw != null)
            lines(graphics, flaw, small ? at : new Bounds(at.x(), at.y() + at.height() / 2, at.width(), at.height() / 2), MUTED_COLOR);
    }

    /** Words over the stage's lower part, wrapped to it. */
    private void lines(GuiGraphicsExtractor graphics, Component text, Bounds at, int color)
    {
        var lines = font.split(text, at.width() - 6);
        int y = at.y() + at.height() - 3 - lines.size() * font.lineHeight;
        for (FormattedCharSequence line : lines)
        {
            graphics.text(font, line, at.x() + (at.width() - font.width(line)) / 2, y, color, true);
            y += font.lineHeight;
        }
    }

    /**
     * Buttons set side by side with no gap, the chosen one sunk and outlined: one toggle, not separate switches.
     */
    private void extractToggles(GuiGraphicsExtractor graphics, Bounds panel, int y, int mouseX, int mouseY)
    {
        if (choices.isEmpty())
        {
            toggles = List.of();
            return;
        }
        var current = chosen != null ? chosen : choices.getFirst().carrier();
        int width = choices.size() * TOGGLE;
        int x = panel.x() + INSET;
        var bounds = new java.util.ArrayList<Bounds>();
        graphics.fill(x - 1, y - 1, x + width + 1, y + TOGGLE + 1, ResearchScreen.RULE_COLOR);
        for (int i = 0; i < choices.size(); i++)
        {
            var choice = choices.get(i);
            var at = new Bounds(x + i * TOGGLE, y, TOGGLE, TOGGLE);
            bounds.add(at);
            boolean on = choice.carrier() == current;
            graphics.fill(at.x(), at.y(), at.x() + TOGGLE, at.y() + TOGGLE, on ? TOGGLE_ON : TOGGLE_BACK);
            if (on)
                graphics.outline(at.x(), at.y(), TOGGLE, TOGGLE, PICKED_EDGE);
            graphics.item(choice.icon(), at.x(), at.y());
        }
        toggles = List.copyOf(bounds);
        var name = choices.stream().filter(choice -> choice.carrier() == current).findFirst().orElseThrow().name();
        graphics.text(font, font.plainSubstrByWidth(name.getString(), panel.width() - 2 * INSET - width - 4), x + width + 4, y + (TOGGLE - font.lineHeight) / 2 + 1,
                MUTED_COLOR, false);
    }

    private static void icon(GuiGraphicsExtractor graphics, Bounds at, int u, int mouseX, int mouseY)
    {
        int tint = at.contains(mouseX, mouseY) ? ICON_HOVER : ICON_COLOR;
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, at.x(), at.y(), u, ICON_V, ICON, ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS,
                tint);
    }

    /**
     * Where the screen has no room for the pane: only its expand icon, on the table's own slab, which opens the film wide.
     */
    void extractCompact(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY)
    {
        icon = new Bounds(x, y, ICON, ICON);
        stage = new Bounds(0, 0, 0, 0);
        toggles = List.of();
        rehearseBounds = new Bounds(0, 0, 0, 0);
        if (scene != null)
            icon(graphics, icon, wide ? SHRINK_U : EXPAND_U, mouseX, mouseY);
    }

    /**
     * Opened wide: the film large in the middle of the screen, the foretelling beside it, and the Rehearse button under it for a rune laid in the world, so
     * a screen too narrow for the pane still rehearses.
     */
    void extractWide(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight, List<Component> card, int mouseX, int mouseY)
    {
        graphics.fill(0, 0, screenWidth, screenHeight, SHADE);
        int width = Math.min(WIDE_W, screenWidth - 2 * WIDE_MARGIN);
        int height = Math.min(WIDE_H, screenHeight - 2 * WIDE_MARGIN);
        wideBounds = new Bounds((screenWidth - width) / 2, (screenHeight - height) / 2, width, height);
        ResearchScreen.tablet(graphics, wideBounds);
        graphics.text(font, Component.translatable(MODID + ".graving_screen.foresight"), wideBounds.x() + INSET, wideBounds.y() + (TITLE_H - font.lineHeight) / 2 + 1,
                KNOWN_COLOR, false);
        icon = new Bounds(wideBounds.x() + width - INSET - ICON, wideBounds.y() + (TITLE_H - ICON) / 2, ICON, ICON);
        icon(graphics, icon, SHRINK_U, mouseX, mouseY);
        var fold = Component.translatable(MODID + ".graving_screen.foresight.fold");
        graphics.text(font, fold, icon.x() - 4 - font.width(fold), wideBounds.y() + (TITLE_H - font.lineHeight) / 2 + 1, MUTED_COLOR, false);

        int stageW = Math.round((width - 3 * INSET) * WIDE_STAGE);
        var big = new Bounds(wideBounds.x() + INSET, wideBounds.y() + TITLE_H, stageW, height - TITLE_H - INSET);
        extractStage(graphics, big, false);

        int textX = big.x() + big.width() + INSET;
        int textW = wideBounds.x() + width - INSET - textX;
        int bottom = big.y() + big.height();
        if (rehearse != null && choices.isEmpty())
        {
            bottom -= TOGGLE + 3;
            extractRehearse(graphics, new Bounds(textX - INSET, 0, textW + 2 * INSET, 0), bottom + 3, mouseX, mouseY);
        }
        else
            rehearseBounds = new Bounds(0, 0, 0, 0);
        int y = big.y();
        for (var line : card)
        {
            for (var piece : font.split(line, textW))
            {
                if (y + font.lineHeight > bottom)
                    return;
                graphics.text(font, piece, textX, y, y == big.y() ? KNOWN_COLOR : MUTED_COLOR, false);
                y += font.lineHeight;
            }
        }
    }

    /** What asks for a rehearsal in the world, for a face rune or a tablet, or null where there is none. */
    void rehearsal(@Nullable Runnable rehearse)
    {
        this.rehearse = rehearse;
    }

    /**
     * A button across the pane under the stage, for runes laid in the world: it closes the table and shows the rune where the player looks.
     */
    private void extractRehearse(GuiGraphicsExtractor graphics, Bounds panel, int y, int mouseX, int mouseY)
    {
        if (rehearse == null || !choices.isEmpty())
        {
            rehearseBounds = new Bounds(0, 0, 0, 0);
            return;
        }
        rehearseBounds = new Bounds(panel.x() + INSET, y, panel.width() - 2 * INSET, TOGGLE);
        boolean over = rehearseBounds.contains(mouseX, mouseY);
        graphics.fill(rehearseBounds.x() - 1, y - 1, rehearseBounds.x() + rehearseBounds.width() + 1, y + TOGGLE + 1, ResearchScreen.RULE_COLOR);
        graphics.fill(rehearseBounds.x(), y, rehearseBounds.x() + rehearseBounds.width(), y + TOGGLE, over ? TOGGLE_ON : TOGGLE_BACK);
        if (over)
            graphics.outline(rehearseBounds.x(), y, rehearseBounds.width(), TOGGLE, PICKED_EDGE);
        var text = font.plainSubstrByWidth(Component.translatable(MODID + ".graving_screen.foresight.rehearse").getString(), rehearseBounds.width() - 4);
        graphics.text(font, text, rehearseBounds.x() + (rehearseBounds.width() - font.width(text)) / 2, y + (TOGGLE - font.lineHeight) / 2 + 1,
                over ? KNOWN_COLOR : MUTED_COLOR, false);
    }

    boolean overRehearse(double mouseX, double mouseY)
    {
        return rehearse != null && rehearseBounds.contains(mouseX, mouseY);
    }

    /**
     * A click on the pane or, while it is wide, anywhere. Returns whether the pane took it.
     */
    boolean mouseClicked(double mouseX, double mouseY)
    {
        if (wide)
        {
            if (overRehearse(mouseX, mouseY))
            {
                wide = false;
                rehearse.run();
            }
            else if (icon.contains(mouseX, mouseY) || !wideBounds.contains(mouseX, mouseY))
                wide = false;
            return true;
        }
        if (scene != null && icon.contains(mouseX, mouseY))
        {
            wide = true;
            return true;
        }
        for (int i = 0; i < toggles.size(); i++)
        {
            if (toggles.get(i).contains(mouseX, mouseY))
            {
                chosen = choices.get(i).carrier();
                return true;
            }
        }
        if (overRehearse(mouseX, mouseY))
        {
            rehearse.run();
            return true;
        }
        // A click on the stage plays the film again from its start
        if (overStage(mouseX, mouseY))
        {
            startedAt = Util.getMillis();
            return true;
        }
        return false;
    }

    /** Opens the film wide, or folds it back, as its key does; nothing while there is no film. */
    void toggleWide()
    {
        wide = !wide && scene != null;
    }

    boolean overIcon(double mouseX, double mouseY)
    {
        return scene != null && icon.contains(mouseX, mouseY);
    }

    boolean overStage(double mouseX, double mouseY)
    {
        return scene != null && stage.contains(mouseX, mouseY);
    }

    /** The name of the toggle button under the pointer, or null. */
    @Nullable Component toggleUnder(double mouseX, double mouseY)
    {
        for (int i = 0; i < toggles.size(); i++)
            if (toggles.get(i).contains(mouseX, mouseY))
                return choices.get(i).name();
        return null;
    }

    // For tests

    int[] iconCenter()
    {
        return new int[] { icon.x() + ICON / 2, icon.y() + ICON / 2 };
    }

    int[] stageCenter()
    {
        return new int[] { stage.x() + stage.width() / 2, stage.y() + stage.height() / 2 };
    }

    int[] rehearseCenter()
    {
        return new int[] { rehearseBounds.x() + rehearseBounds.width() / 2, rehearseBounds.y() + rehearseBounds.height() / 2 };
    }

    int[] toggleCenter(int index)
    {
        var at = toggles.get(index);
        return new int[] { at.x() + TOGGLE / 2, at.y() + TOGGLE / 2 };
    }

    @Nullable Scene scene()
    {
        return scene;
    }

    boolean whatIf()
    {
        return whatIf;
    }
}
