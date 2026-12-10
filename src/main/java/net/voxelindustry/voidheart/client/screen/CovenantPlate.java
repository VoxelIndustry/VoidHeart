package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.Act;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.Person;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.View;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The covenant, as a tablet over the map: its name, its members, the invitations received and sent, and who else is about to invite, each with what the
 * viewer may do to it written beside it. Nothing here decides anything: every word pressed is a request the server checks, and what came of it is told
 * on the screen's whisper line.
 * <p>
 * Words that cost something, ejecting and leaving, ask for a second press, their prompt fading as the time to give it runs out. Up and Down walk the
 * words, Enter presses the one lit.
 */
final class CovenantPlate
{
    static final int WIDTH = 214;
    static final int ROWS  = 14;

    private static final int  LINE          = 11;
    private static final int  PAD           = 8;
    private static final int  GROUP_GAP     = 5;
    private static final int  INDENT        = 4;
    private static final int  SUB_INDENT    = 10;
    private static final int  ACTION_GAP    = 8;
    private static final int  CHEVRON       = 5;
    private static final int  HEAD_AIR      = 2;
    private static final int  TITLE_COLOR   = 0xFFEDE6FF;
    private static final int  HEAD_COLOR    = 0xFFA899BC;
    private static final int  RULE_COLOR    = 0xFF3A2D4D;
    private static final int  NAME_COLOR    = 0xFFEDE6FF;
    private static final int  AWAY_COLOR    = 0xFF8E84A0;
    private static final int  NOTE_COLOR    = 0xFF7E7092;
    private static final int  ACTION_COLOR  = ResearchScreen.FRONTIER_COLOR;
    private static final int  HOVER_COLOR   = 0xFFC4FBE2;
    private static final int  WARN_COLOR    = ResearchScreen.LACK_COLOR;
    private static final int  WARN_HOVER    = 0xFFFBC4CC;
    private static final int  WARN_SPENT    = 0xFF6E3A44;
    /** How long a word that costs something waits for the second press that confirms it. */
    private static final long CONFIRM_MILLIS = 3000;

    private enum Kind
    {
        TITLE,
        NOTE,
        HEAD,
        ENTRY,
        SUB
    }

    /**
     * What pressing a word does: a request to the server, or opening the name for editing.
     *
     * @param confirm the words that ask for the second press, or null when one press does it
     */
    private record Action(String key, Component label, boolean warning, @Nullable Act act, boolean rename, @Nullable Component confirm)
    {
        static Action send(String key, boolean warning, Act act)
        {
            return new Action(key, Component.translatable(MODID + ".covenant.action." + key), warning, act, false, null);
        }

        static Action guarded(String key, Act act)
        {
            return new Action(key, Component.translatable(MODID + ".covenant.action." + key), true, act, false,
                    Component.translatable(MODID + ".covenant.action." + key + "_confirm"));
        }

        /** Tells two guarded words apart, so confirming one member's ejection never ejects another. */
        String id()
        {
            return key + (act == null ? "" : act.target().map(Object::toString).orElse(""));
        }
    }

    private record Row(Kind kind, Component text, int color, List<Action> actions)
    {
        static Row of(Kind kind, Component text, int color)
        {
            return new Row(kind, text, color, List.of());
        }
    }

    private record Hit(int x, int y, int width, Action action)
    {
        boolean contains(double px, double py)
        {
            return px >= x - 2 && px < x + width + 2 && py >= y - 1 && py < y + LINE - 1;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private int     scroll;
    private boolean renaming;
    private @Nullable String confirming;
    private long    confirmUntil;
    /** The word lit by the keyboard, as an index into what is on the plate, or -1. Found again by its identity each frame, as words come and go. */
    private @Nullable String focusId;
    private int     nameRowY;

    static Component nameOf(Person person)
    {
        return person.name().isEmpty() ? Component.translatable(MODID + ".covenant.unknown") : Component.literal(person.name());
    }

    /** The rows for what the viewer sees, the title row first. */
    private List<Row> rows(View view)
    {
        var rows = new ArrayList<Row>();

        if (view.inCovenant())
        {
            var title = view.name().<Component>map(Component::literal).orElse(Component.translatable(MODID + ".covenant.unnamed"));
            var rename = new Action("rename", Component.translatable(MODID + ".covenant.action.rename"), false, null, true, null);
            rows.add(new Row(Kind.TITLE, title, TITLE_COLOR, view.owner() ? List.of(rename) : List.of()));
        }
        else
        {
            rows.add(Row.of(Kind.TITLE, Component.translatable(MODID + ".covenant.none"), TITLE_COLOR));
            var font = net.minecraft.client.Minecraft.getInstance().font;
            for (var line : font.getSplitter().splitLines(Component.translatable(MODID + ".covenant.explain"), WIDTH - PAD * 2, net.minecraft.network.chat.Style.EMPTY))
                rows.add(Row.of(Kind.NOTE, Component.literal(line.getString()), NOTE_COLOR));
        }

        if (view.inCovenant())
        {
            rows.add(Row.of(Kind.HEAD, Component.translatable(MODID + ".covenant.members"), HEAD_COLOR));
            for (var member : view.members())
            {
                var text = nameOf(member.person()).copy();
                if (member.owner())
                    text.append(Component.translatable(MODID + ".covenant.owner_mark"));
                else if (member.inviter())
                    text.append(Component.translatable(MODID + ".covenant.inviter_mark"));
                if (!member.person().online())
                    text.append(Component.translatable(MODID + ".covenant.away_mark"));
                var actions = new ArrayList<Action>();
                if (view.owner() && !member.owner())
                {
                    actions.add(member.inviter()
                            ? Action.send("deny_invites", false, Act.on(Act.Kind.DENY_INVITES, member.person().id()))
                            : Action.send("allow_invites", false, Act.on(Act.Kind.ALLOW_INVITES, member.person().id())));
                    actions.add(Action.guarded("eject", Act.on(Act.Kind.EJECT, member.person().id())));
                }
                rows.add(new Row(Kind.ENTRY, text, member.person().online() ? NAME_COLOR : AWAY_COLOR, actions));
                // Whether their works may draw on the covenant's hoard, the owner's always, which the owner grants as they do invites
                if (!member.owner())
                    rows.add(new Row(Kind.SUB, Component.translatable(MODID + ".covenant.drawing." + (member.drawer() ? "on" : "off")), NOTE_COLOR,
                            !view.owner() ? List.of() : List.of(member.drawer()
                                    ? Action.send("deny_drawing", false, Act.on(Act.Kind.DENY_DRAWING, member.person().id()))
                                    : Action.send("allow_drawing", false, Act.on(Act.Kind.ALLOW_DRAWING, member.person().id())))));
            }
        }

        if (!view.received().isEmpty())
        {
            rows.add(Row.of(Kind.HEAD, Component.translatable(MODID + ".covenant.received"), HEAD_COLOR));
            for (var received : view.received())
            {
                // What they would join comes first: it is what the answer turns on
                var covenant = received.covenant().<Component>map(Component::literal).orElse(Component.translatable(MODID + ".covenant.new"));
                rows.add(new Row(Kind.ENTRY, covenant, NAME_COLOR, List.of(
                        // Joining another leaves the covenant the viewer owns dissolved behind them, so that asks for the second press too
                        view.owner()
                                ? new Action("accept", Component.translatable(MODID + ".covenant.action.accept"), false, Act.on(Act.Kind.ACCEPT, received.from().id()), false,
                                Component.translatable(MODID + ".covenant.action.accept_dissolve_confirm"))
                                : Action.send("accept", false, Act.on(Act.Kind.ACCEPT, received.from().id())),
                        Action.send("decline", true, Act.on(Act.Kind.DECLINE, received.from().id())))));
                rows.add(Row.of(Kind.SUB, Component.translatable(MODID + ".covenant.from", nameOf(received.from())), NOTE_COLOR));
            }
        }

        if (!view.sent().isEmpty())
        {
            rows.add(Row.of(Kind.HEAD, Component.translatable(MODID + ".covenant.sent"), HEAD_COLOR));
            for (var sent : view.sent())
            {
                var text = nameOf(sent).copy();
                if (!sent.online())
                    text.append(Component.translatable(MODID + ".covenant.away_mark"));
                rows.add(new Row(Kind.ENTRY, text, sent.online() ? NAME_COLOR : AWAY_COLOR,
                        List.of(Action.send("withdraw", true, Act.on(Act.Kind.WITHDRAW, sent.id())))));
            }
        }

        if (view.mayInvite())
        {
            rows.add(Row.of(Kind.HEAD, Component.translatable(MODID + ".covenant.invitable"), HEAD_COLOR));
            if (view.invitable().isEmpty())
                rows.add(Row.of(Kind.ENTRY, Component.translatable(MODID + ".covenant.nobody"), NOTE_COLOR));
            for (Person person : view.invitable())
                rows.add(new Row(Kind.ENTRY, nameOf(person), NAME_COLOR, List.of(Action.send("invite", false, Act.on(Act.Kind.INVITE, person.id())))));
        }

        if (view.inCovenant())
        {
            var leave = Action.guarded(view.owner() ? "dissolve" : "leave", new Act(Act.Kind.LEAVE, Optional.empty(), ""));
            rows.add(new Row(Kind.HEAD, Component.empty(), NOTE_COLOR, List.of(leave)));
        }
        return rows;
    }

    int rowCount(View view)
    {
        return rows(view).size();
    }

    static int height(int shownRows)
    {
        return shownRows * (LINE + HEAD_AIR) + GROUP_GAP * 4 + PAD * 2;
    }

    /** How tall the plate stands for what the viewer sees, the same way its rows are laid out. */
    int height(View view, int shownRows)
    {
        var rows = rows(view);
        int fixed = 1;
        while (fixed < rows.size() && rows.get(fixed).kind() == Kind.NOTE)
            fixed++;
        int start = fixed + Math.clamp(scroll, 0, Math.max(0, rows.size() - shownRows));
        int height = PAD * 2 + fixed * LINE + GROUP_GAP;
        for (int index = start; index < rows.size() && index - (start - fixed) < shownRows; index++)
        {
            var row = rows.get(index);
            if (row.kind() == Kind.HEAD && index > start)
                height += GROUP_GAP;
            height += LINE + (row.kind() == Kind.HEAD ? HEAD_AIR : 0);
        }
        return height - 2;
    }

    static int rowsFitting(int maxHeight)
    {
        return Math.max(3, (maxHeight - height(0)) / (LINE + HEAD_AIR));
    }

    void scroll(int by, View view, int shown)
    {
        scroll = Math.clamp(scroll + by, 0, Math.max(0, rowCount(view) - shown));
    }

    boolean renaming()
    {
        return renaming;
    }

    void stopRenaming()
    {
        renaming = false;
    }

    /** Forgets the keyboard's place and any prompt waiting, as the plate closes. */
    void reset()
    {
        focusId = null;
        confirming = null;
        renaming = false;
    }

    /** Where the name field lies while the owner renames: over the title row, left of its words. */
    ResearchScreen.Bounds nameField(ResearchScreen.Bounds bounds)
    {
        return new ResearchScreen.Bounds(bounds.x() + PAD - 2, nameRowY - 2, WIDTH - PAD * 2 - 36, LINE + 2);
    }

    void extract(GuiGraphicsExtractor graphics, Font font, ResearchScreen.Bounds bounds, int shownRows, View view, int mouseX, int mouseY)
    {
        if (confirming != null && Util.getMillis() >= confirmUntil)
            confirming = null;
        hits.clear();
        var rows = rows(view);
        // The title, and for someone in no covenant what one is for, always show; the rest scrolls under them
        int fixed = 1;
        while (fixed < rows.size() && rows.get(fixed).kind() == Kind.NOTE)
            fixed++;
        scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - shownRows));

        int y = bounds.y() + PAD;
        nameRowY = y;
        for (int index = 0; index < fixed; index++)
        {
            extractRow(graphics, font, bounds, rows.get(index), y, mouseX, mouseY, index > 0 || !renaming);
            y += LINE;
        }
        y += GROUP_GAP;

        int listTop = y;
        int last = fixed + scroll;
        for (int index = fixed + scroll; index < rows.size() && index - scroll < shownRows; index++)
        {
            var row = rows.get(index);
            if (row.kind() == Kind.HEAD && index > fixed + scroll)
                y += GROUP_GAP;
            extractRow(graphics, font, bounds, row, y, mouseX, mouseY, true);
            y += LINE + (row.kind() == Kind.HEAD ? HEAD_AIR : 0);
            last = index;
        }

        int chevronX = bounds.x() + bounds.width() - PAD / 2 - CHEVRON;
        if (scroll > 0)
            chevron(graphics, chevronX, listTop - 4, true);
        if (last < rows.size() - 1)
            chevron(graphics, chevronX, bounds.y() + bounds.height() - 5, false);
    }

    /** A small arrowhead at the plate's edge, saying more lies that way. */
    private static void chevron(GuiGraphicsExtractor graphics, int x, int y, boolean up)
    {
        for (int step = 0; step < 3; step++)
        {
            int row = up ? y + step : y + 2 - step;
            graphics.fill(x + step, row, x + CHEVRON - step, row + 1, HEAD_COLOR);
        }
    }

    private void extractRow(GuiGraphicsExtractor graphics, Font font, ResearchScreen.Bounds bounds, Row row, int y, int mouseX, int mouseY, boolean withText)
    {
        int right = bounds.x() + bounds.width() - PAD;
        var placed = new ArrayList<Hit>();
        var actions = row.actions().stream().filter(action -> action.confirm() != null && action.id().equals(confirming)).toList();
        if (actions.isEmpty())
            actions = row.actions();
        for (int index = actions.size() - 1; index >= 0; index--)
        {
            var action = actions.get(index);
            boolean asking = action.confirm() != null && action.id().equals(confirming);
            var label = labelOf(action, asking);
            int width = font.width(label);
            int x = right - width;
            var hit = new Hit(x, y, width, action);
            placed.addFirst(hit);
            right = x - ACTION_GAP;
        }

        // Read left to right, as the keyboard walks them
        for (var hit : placed)
        {
            int at = hits.size();
            hits.add(hit);
            var action = hit.action();
            boolean asking = action.confirm() != null && action.id().equals(confirming);
            boolean lit = hit.contains(mouseX, mouseY) || action.id().equals(focusId);
            int color;
            if (asking)
            {
                // The prompt fades as the time to confirm it runs out
                float left = Math.clamp((confirmUntil - Util.getMillis()) / (float) CONFIRM_MILLIS, 0, 1);
                color = ARGB.srgbLerp(left, WARN_SPENT, lit ? WARN_HOVER : WARN_COLOR);
            }
            else
                color = action.warning() ? lit ? WARN_HOVER : WARN_COLOR : lit ? HOVER_COLOR : ACTION_COLOR;
            var label = labelOf(action, asking);
            graphics.text(font, label, hit.x(), y, color);
            if (lit)
                graphics.fill(hit.x(), y + LINE - 2, hit.x() + hit.width(), y + LINE - 1, color);
        }

        if (row.kind() == Kind.HEAD && !row.text().getString().isEmpty())
            graphics.fill(bounds.x() + PAD, y + LINE - 1, bounds.x() + bounds.width() - PAD, y + LINE, RULE_COLOR);

        if (!withText)
            return;
        int x = bounds.x() + PAD + switch (row.kind())
        {
            case ENTRY -> INDENT;
            case SUB -> SUB_INDENT;
            default -> 0;
        };
        graphics.text(font, fit(font, row.text(), right - x), x, y, row.color());
    }

    /** The text cut to fit, with an ellipsis where it was cut. */
    private static net.minecraft.util.FormattedCharSequence fit(Font font, Component text, int width)
    {
        if (font.width(text) <= width)
            return text.getVisualOrderText();
        int ellipsis = font.width(CommonComponents.ELLIPSIS);
        var cut = font.substrByWidth(text, Math.max(0, width - ellipsis));
        return Language.getInstance().getVisualOrder(FormattedText.composite(cut, CommonComponents.ELLIPSIS));
    }

    /**
     * Presses the word under the cursor, if any.
     *
     * @return whether a word was pressed
     */
    boolean click(double mouseX, double mouseY)
    {
        for (int index = 0; index < hits.size(); index++)
        {
            if (hits.get(index).contains(mouseX, mouseY))
            {
                focusId = null;
                press(hits.get(index).action());
                return true;
            }
        }
        return false;
    }

    /** A word the keyboard can light, and the row it stands on. */
    private record Reachable(int row, Action action)
    {
    }

    /**
     * Every word on the plate in reading order, shown or scrolled away, as the keyboard walks them. A row asking to confirm offers only its prompt, as
     * it shows only that.
     */
    private List<Reachable> reachable(List<Row> rows)
    {
        var words = new ArrayList<Reachable>();
        for (int index = 0; index < rows.size(); index++)
        {
            var actions = rows.get(index).actions();
            var asking = actions.stream().filter(action -> action.confirm() != null && action.id().equals(confirming)).toList();
            for (var action : asking.isEmpty() ? actions : asking)
                words.add(new Reachable(index, action));
        }
        return words;
    }

    /**
     * Lights the next or previous word in the whole list, coming round past either end, and scrolls just enough to bring its row into view. The title
     * and notes stay pinned, so their words need no scrolling.
     */
    void moveFocus(int by, View view, int shown)
    {
        var rows = rows(view);
        var words = reachable(rows);
        if (words.isEmpty())
            return;
        int at = -1;
        for (int index = 0; focusId != null && index < words.size(); index++)
        {
            if (words.get(index).action().id().equals(focusId))
                at = index;
        }
        int next = at < 0 ? (by > 0 ? 0 : words.size() - 1) : Math.floorMod(at + by, words.size());
        var word = words.get(next);
        focusId = word.action().id();

        int fixed = fixedRows(rows);
        if (word.row() >= fixed)
        {
            // A list row shows while fixed + scroll <= row < scroll + shown
            if (word.row() < fixed + scroll)
                scroll = word.row() - fixed;
            else if (word.row() >= scroll + shown)
                scroll = word.row() - shown + 1;
            scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - shown));
        }
    }

    /** The title, and for someone in no covenant the notes on what one is for: the rows that never scroll. */
    private static int fixedRows(List<Row> rows)
    {
        int fixed = 1;
        while (fixed < rows.size() && rows.get(fixed).kind() == Kind.NOTE)
            fixed++;
        return fixed;
    }

    /**
     * The word the keyboard has lit, found from the plate as it stands rather than as it was last drawn, so a press right after a step takes the word
     * stepped onto. Null when none is lit, or its row has been scrolled away.
     */
    private @Nullable Action focused(View view, int shown)
    {
        if (focusId == null)
            return null;
        var rows = rows(view);
        int fixed = fixedRows(rows);
        int top = Math.clamp(scroll, 0, Math.max(0, rows.size() - shown));
        for (var word : reachable(rows))
        {
            if (!word.action().id().equals(focusId))
                continue;
            boolean showing = word.row() < fixed || word.row() >= fixed + top && word.row() < top + shown;
            return showing ? word.action() : null;
        }
        return null;
    }

    boolean hasFocus(View view, int shown)
    {
        return focused(view, shown) != null;
    }

    void pressFocused(View view, int shown)
    {
        var action = focused(view, shown);
        if (action == null)
            return;
        // What the press changes moves the words around, so the light is put out rather than left on whatever takes this place
        if (action.confirm() == null || action.id().equals(confirming))
            focusId = null;
        press(action);
    }

    private void press(Action action)
    {
        if (action.rename())
        {
            renaming = true;
            return;
        }
        if (action.confirm() != null && !action.id().equals(confirming))
        {
            confirming = action.id();
            confirmUntil = Util.getMillis() + CONFIRM_MILLIS;
            return;
        }
        confirming = null;
        if (action.act() != null)
            ClientPlayNetworking.send(action.act());
    }

    /** The word the keyboard has lit, by its identity, for game tests. */
    @Nullable String focusedId()
    {
        return focusId;
    }

    /** The middle of the first word of that kind on the plate, for game tests, or null when none shows. */
    int @Nullable [] actionPosition(String key)
    {
        return hits.stream().filter(hit -> hit.action().key().equals(key)).findFirst()
                .map(hit -> new int[] { hit.x() + hit.width() / 2, hit.y() + LINE / 2 - 1 }).orElse(null);
    }

    static void rename(String name)
    {
        ClientPlayNetworking.send(new Act(Act.Kind.RENAME, Optional.empty(), name));
    }

    /** A warning action, and the question that confirms one, carry the warning mark, so they read as warnings without their rose. */
    private static Component labelOf(Action action, boolean asking)
    {
        var label = asking ? action.confirm() : action.label();
        return asking || action.warning() ? Component.literal(ResearchScreen.WARN_MARK).append(label) : label;
    }
}
