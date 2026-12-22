package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.TEXT_COLOR;

/**
 * The research screen's search: a plate cut at the top of the slab that takes a query, and under it the best of what the screen shows by that name or
 * text. The arrow keys move through the results and Enter opens one, as a click does.
 */
final class ResearchSearchPlate
{
    static final int LIMIT = 8;

    private static final int WIDTH        = 150;
    private static final int HEIGHT       = 14;
    private static final int TOP          = 6;
    /** Where the plate ends, which what must stay in sight keeps under. */
    static final int         BOTTOM       = TOP + HEIGHT;
    private static final int RESULTS_W    = 230;
    private static final int ROW          = 21;
    private static final int ICON         = 16;
    private static final int EXCERPT_ROOM = 44;

    private static final int PLATE_COLOR   = 0xFF0B0810;
    private static final int BORDER_COLOR  = 0xFF4A3860;
    private static final int LIVE_COLOR    = 0xFF36C5B0;
    private static final int RESULTS_COLOR = 0xF40B0810;
    private static final int CHOSEN_COLOR  = 0xFF16463F;

    /** How a hit shows: what it is drawn with, and in what colour its name stands. */
    interface Look
    {
        void icon(GuiGraphicsExtractor graphics, ResearchSearch.Entry entry, int x, int y);

        int nameColor(ResearchSearch.Entry entry);
    }

    private final Font                              font;
    private final Supplier<ResearchSearch>          index;
    private final Look                              look;
    private final Consumer<ResearchSearch.Entry>    open;
    final EditBox                                   field;

    private @Nullable ResearchSearch search;
    private List<ResearchSearch.Hit> hits = List.of();
    private int                      chosen;
    private int                      centre;
    private String                   hint = "";

    /**
     * @param index builds what may be found, from what the screen shows now; it is built again after {@link #forget()}
     */
    ResearchSearchPlate(Font font, Supplier<ResearchSearch> index, Look look, Consumer<ResearchSearch.Entry> open)
    {
        this.font = font;
        this.index = index;
        this.look = look;
        this.open = open;
        field = new EditBox(font, 0, 0, WIDTH - 8, font.lineHeight, Component.translatable(MODID + ".research.search"));
        field.setBordered(false);
        field.setMaxLength(48);
        field.setTextColor(TEXT_COLOR);
        field.setHint(Component.translatable(MODID + ".research.search").withColor(MUTED_COLOR));
        field.setResponder(query -> refresh());
    }

    /** Places the plate at the top of the hole, centred between its edges. */
    void place(int centre)
    {
        this.centre = centre;
        var plate = plate();
        field.setX(plate.x() + 4);
        field.setY(plate.y() + (HEIGHT - font.lineHeight) / 2 + 1);
    }

    /** What the screen shows changed, so the next search reads it again. */
    void forget()
    {
        search = null;
        if (field.getValue().isEmpty())
            return;
        // The same query found again keeps the result chosen, as long as it is still among them
        var was = chosen < hits.size() ? hits.get(chosen).entry() : null;
        refresh();
        for (int row = 0; was != null && row < hits.size(); row++)
            if (hits.get(row).entry().equals(was))
                chosen = row;
    }

    boolean focused()
    {
        return field.isFocused();
    }

    void focus()
    {
        field.setFocused(true);
        refresh();
    }

    void letGo()
    {
        field.setFocused(false);
    }

    String hint()
    {
        return hint;
    }

    List<ResearchSearch.Hit> hits()
    {
        return hits;
    }

    int chosen()
    {
        return chosen;
    }

    Bounds plate()
    {
        return new Bounds(centre - WIDTH / 2, TOP, WIDTH, HEIGHT);
    }

    private boolean resultsShown()
    {
        return focused() && !field.getValue().isBlank();
    }

    private Bounds results()
    {
        int rows = Math.max(1, hits.size());
        return new Bounds(centre - RESULTS_W / 2, TOP + HEIGHT + 2, RESULTS_W, rows * ROW + 4);
    }

    private void refresh()
    {
        if (search == null)
            search = index.get();
        hits = search.search(field.getValue(), LIMIT);
        chosen = 0;
        // What is found best is suggested first, then any name at all
        var names = new java.util.ArrayList<String>();
        hits.forEach(hit -> names.add(hit.entry().name()));
        names.addAll(search.entryNames());
        hint = SearchHint.complete(field.getValue(), names);
    }

    /** Takes the suggestion shown, if any. */
    private boolean acceptHint()
    {
        if (hint.isEmpty() || !SearchHint.shown(field))
            return false;
        field.setValue(field.getValue() + hint);
        field.moveCursorToEnd(false);
        return true;
    }

    /**
     * Keys while the field is focused, all kept from the map: Escape clears the query, then lets go.
     */
    boolean keyPressed(KeyEvent event)
    {
        switch (event.key())
        {
            case InputConstants.KEY_ESCAPE ->
            {
                if (field.getValue().isEmpty())
                    letGo();
                else
                    field.setValue("");
            }
            case InputConstants.KEY_TAB -> acceptHint();
            case InputConstants.KEY_UP -> chosen = hits.isEmpty() ? 0 : Math.floorMod(chosen - 1, hits.size());
            case InputConstants.KEY_DOWN -> chosen = hits.isEmpty() ? 0 : Math.floorMod(chosen + 1, hits.size());
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER ->
            {
                if (!hits.isEmpty())
                    choose(chosen);
            }
            default -> field.keyPressed(event);
        }
        return true;
    }

    /**
     * A press on the plate focuses it, on a result opens it, and anywhere else lets the field go.
     *
     * @return whether the press was taken
     */
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        double mouseX = event.x();
        double mouseY = event.y();
        if (resultsShown() && results().contains(mouseX, mouseY))
        {
            int row = (int) (mouseY - results().y() - 2) / ROW;
            if (row >= 0 && row < hits.size())
                choose(row);
            return true;
        }
        if (plate().contains(mouseX, mouseY))
        {
            // A right press clears what was typed
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT)
            {
                field.setValue("");
                focus();
                return true;
            }
            focus();
            // Within the text, the press places the caret too
            field.mouseClicked(event, doubleClick);
            return true;
        }
        letGo();
        return false;
    }

    /** Whether the results are open under this point; they are drawn over everything else on the screen, the plate under them is not. */
    boolean overResults(double mouseX, double mouseY)
    {
        return resultsShown() && results().contains(mouseX, mouseY);
    }

    boolean covers(double mouseX, double mouseY)
    {
        return plate().contains(mouseX, mouseY) || resultsShown() && results().contains(mouseX, mouseY);
    }

    private void choose(int row)
    {
        var entry = hits.get(row).entry();
        field.setValue("");
        letGo();
        open.accept(entry);
    }

    void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var plate = plate();
        boolean lit = focused() || plate.contains(mouseX, mouseY);
        graphics.fill(plate.x(), plate.y(), plate.x() + plate.width(), plate.y() + plate.height(), PLATE_COLOR);
        graphics.outline(plate.x(), plate.y(), plate.width(), plate.height(), lit ? LIVE_COLOR : BORDER_COLOR);
    }

    /** The results, drawn over everything else on the screen as a tooltip is. */
    void extractResults(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (field.visible)
            SearchHint.extract(graphics, font, field, hint);
        if (!resultsShown())
            return;
        var results = results();
        graphics.nextStratum();
        graphics.fill(results.x(), results.y(), results.x() + results.width(), results.y() + results.height(), RESULTS_COLOR);
        graphics.outline(results.x(), results.y(), results.width(), results.height(), BORDER_COLOR);
        if (hits.isEmpty())
        {
            graphics.text(font, Component.translatable(MODID + ".research.search.none"), results.x() + 6, results.y() + (results.height() - font.lineHeight) / 2 + 1, MUTED_COLOR, false);
            return;
        }

        for (int row = 0; row < hits.size(); row++)
        {
            var hit = hits.get(row);
            int x = results.x() + 2;
            int y = results.y() + 2 + row * ROW;
            boolean hovered = mouseX >= x && mouseX < x + results.width() - 4 && mouseY >= y && mouseY < y + ROW;
            if (row == chosen || hovered)
                graphics.fill(x, y, x + results.width() - 4, y + ROW, row == chosen ? CHOSEN_COLOR : 0x40000000 | (CHOSEN_COLOR & 0xFFFFFF));
            look.icon(graphics, hit.entry(), x + 2, y + (ROW - ICON) / 2);

            int textX = x + ICON + 6;
            int textW = results.width() - ICON - 12;
            var kind = Component.translatable(MODID + ".research.search.kind." + hit.entry().kind().name().toLowerCase(Locale.ROOT));
            int kindW = font.width(kind);
            graphics.text(font, font.plainSubstrByWidth(hit.entry().name(), textW - kindW - 6), textX, y + 2, look.nameColor(hit.entry()), false);
            graphics.text(font, kind, x + results.width() - 6 - kindW, y + 2, MUTED_COLOR, false);
            if (hit.rank() == ResearchSearch.Rank.BODY)
                extractExcerpt(graphics, hit.excerpt(EXCERPT_ROOM), textX, y + 11, textW);
        }
    }

    /** A line of the text a hit was found in, its match lit. */
    private void extractExcerpt(GuiGraphicsExtractor graphics, ResearchSearch.Excerpt excerpt, int x, int y, int width)
    {
        var text = excerpt.text();
        var before = text.substring(0, excerpt.matchStart());
        var match = text.substring(excerpt.matchStart(), excerpt.matchEnd());
        var after = text.substring(excerpt.matchEnd());
        var line = Component.literal(before).withColor(MUTED_COLOR).append(Component.literal(match).withColor(FRONTIER_COLOR)).append(Component.literal(after).withColor(MUTED_COLOR));
        FormattedCharSequence cut = font.split(line, width).getFirst();
        graphics.text(font, cut, x, y, MUTED_COLOR, false);
    }
}
